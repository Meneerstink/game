package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.attr.VENOM_TICKS_ELAPSED_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.timer.ATTACK_DELAY
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.items.osrs.Blowpipe
import gg.rsmod.plugins.content.items.osrs.SerpentineHelm
import gg.rsmod.plugins.content.mechanics.poison.Venom
import gg.rsmod.plugins.content.mechanics.removed.RemovedItems
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

/** Isolate each attack through the combat loop, including the projectile, packet, hit and resource changes. */
internal class ToxicBlowpipeProbe(
    private val run: Conformance.Run,
    private val attacker: Client,
    private val player: Client,
    private val npc: Npc,
) {
    private val cycle get() = run.world.currentCycle
    private val recorder get() = run.recording
    private val wiki = "OSRS Wiki Toxic blowpipe: https://oldschool.runescape.wiki/w/Toxic_blowpipe"
    private val helmWiki = "OSRS Wiki Serpentine helm: https://oldschool.runescape.wiki/w/Serpentine_helm"
    private val hitPattern = Regex("""type=(\d+) dmg=(\d+)""")
    private val direct = setOf(HitType.RANGE.id, HitType.REGULAR_HIT.id, HitType.CRIT_RANGE.id, HitType.BLOCK.id)
    private val pipeId = Items.TOXIC_BLOWPIPE
    private val helmId = Items.SERPENTINE_HELM
    private val output = File(run.dir, "blowpipe-shots.tsv")
    private val scaleSamples = mutableListOf<Int>()
    private var sequence = 0

    private data class Load(val id: Int?, val darts: Int, val scales: Int, val ammo: Int, val helmScales: Int)
    private data class Shot(
        val before: Load, val after: Load, val launches: List<Recording.Ev>, val sounds: List<Recording.Ev>,
        val hits: List<Triple<Int, Int, Int>>, val venom: Boolean, val messages: List<String>,
    )

    suspend fun QueueTask.measure(): Map<Int, String> {
        val actions = File(run.dir, "blowpipe-actions.tsv")
        val traced = GearTrace.start(attacker, null, setOf(pipeId), actions).startsWith("Gear trace active:")
        return try {
            sampleShots()
        } finally {
            if (traced) {
                GearTrace.stop(attacker)
                writeAccuracy(actions)
            }
        }
    }

    private fun writeAccuracy(actions: File) {
        val lines = actions.readLines()
        if (lines.lastOrNull()?.split('\t')?.getOrNull(3) != "END") {
            run.notTested("blowpipe zero splats", "accuracy and venom", "action trace ended without an END marker")
            return
        }
        val events = lines.drop(1).map { it.split('\t', limit = 7) }.filter { it.size == 7 }
        val launches = events.filter { it[3] == "PROJECTILE_QUEUED" && it[4] == "player:${attacker.username}" }.groupBy { it[0] }
        val byAction = events.groupBy { it[2] }
        val cases = mutableMapOf<String, Int>()
        var unexplained = 0
        File(run.dir, "blowpipe-zero-accuracy.tsv").bufferedWriter().use { out ->
            out.appendLine("shot\tcase\tlaunch_tick\taction_id\taccuracy_result\tvenom_roll\tvenom_applied\thitsplats\tsource_status")
            output.useLines { shots ->
                shots.drop(1).forEach { shot ->
                    val f = shot.split('\t')
                    if (f.size < 11 || f[9].split(',').none { it.endsWith(":0") }) return@forEach
                    val tick = f[7].substringBefore(':')
                    val id = launches[tick]?.singleOrNull()?.get(2)
                    val action = byAction[id].orEmpty()
                    val landed = action.singleOrNull { it[3] == "ACCURACY_ROLL" }?.get(6)?.substringAfter("landed=")
                    val roll = action.singleOrNull { it[3] == "VENOM_ROLL" }?.get(6).orEmpty()
                    if (landed == null) unexplained++
                    if (f[10] == "true") cases.merge(landed ?: "unknown", 1, Int::plus)
                    out.appendLine(listOf(f[0], f[1], tick, id.orEmpty(), landed.orEmpty(), roll, f[10], f[9], "UNSOURCED").joinToString("\t"))
                }
            }
        }
        run.add(Conformance.Result("blowpipe zero splats", "venom by actual accuracy outcome", Conformance.Verdict.UNSOURCED,
            "$wiki; no explicit outcome for a true miss versus an accurate zero", "venom_by_accuracy=$cases; unresolved_joins=$unexplained"))
    }

    private suspend fun QueueTask.sampleShots(): Map<Int, String> {
        val setup = "blowpipe setup"
        val start = cycle
        output.writeText("shot\tcase\tattacker\ttarget\ttarget_type\ttarget_id\tstart_tick\tlaunch_tick:gfx\tsound_tick:id\t" +
            "hit_tick:type:damage\tvenom\tpipe_before\tpipe_after\tdarts_before\tdarts_after\tscales_before\tscales_after\t" +
            "ammo_before\tammo_after\thelm_scales_before\thelm_scales_after\tattacker_helm\ttarget_helm\tcape\tmessages\n")
        for (bot in listOf(attacker, player)) {
            bot.setVarp(AttackTab.DISABLE_AUTO_RETALIATE_VARP, 1)
            bot.skills.setBaseLevel(Skills.RANGED, 99)
            bot.skills.setBaseLevel(Skills.DEFENCE, 99)
        }
        npc.moveTo(attacker.tile.transform(0, 3))
        npc.lock = LockState.FULL // Remains attackable, but cannot retaliate.
        player.moveTo(attacker.tile.transform(2, 0))
        attacker.equipment[13] = Item(Items.RUNE_ARROW, 99)
        wait(2)
        val ready = equip(attacker, pipe(1000, 1000), 3, "Wield")
        run.expectTrue(setup, "charged pipe equips through inventory", ready, "weapon=${attacker.equipment[3]?.id}", "local $pipeId; $wiki")
        run.expectTrue(setup, "NPC is venom susceptible", !Venom.isImmune(npc), "npc=${npc.id} immune=${Venom.isImmune(npc)}")
        run.window(setup, start)
        if (!ready) return emptyMap()

        sample("NPC bare", npc, 120, .25)
        if (helm(attacker, "NPC with helm")) {
            sample("NPC with helm", npc, 48, 1.0)
            venomTicks()
        }
        attacker.equipment[0] = null
        player.skills.setCurrentLevel(Skills.DEFENCE, 1)
        sample("PvP bare", player, 120, .25)
        if (helm(attacker, "PvP attacker helm")) sample("PvP attacker helm", player, 120, .25)
        player.skills.setCurrentLevel(Skills.DEFENCE, 99)
        if (helm(player, "PvP immune")) {
            player.skills.setCurrentLevel(Skills.DEFENCE, 1)
            run.expectTrue("blowpipe PvP immune", "target helm confers immunity", Venom.isImmune(player),
                "head=${player.equipment[0]?.id} scales=${SerpentineHelm.scales(player.equipment[0])}", helmWiki)
            sample("PvP immune", player, 48, 0.0)
        }
        attacker.equipment[0] = null
        player.equipment[0] = null
        val cape = equip(attacker, Item(Items.AVAS_ASSEMBLER), 1, "Wear")
        run.expectTrue("blowpipe resources", "Ava's assembler equips", cape, "cape=${attacker.equipment[1]?.id}", "local ${Items.AVAS_ASSEMBLER}")
        if (cape) sample("resources", npc, 120, .25, cape = true)
        rate("blowpipe resources", "scale spent", scaleSamples.count { it == 1 }, scaleSamples.size, 2.0 / 3, wiki)
        run.expectTrue("blowpipe resources", "throw sound ID is in local cache", run.world.soundExists(Sfx.THROWN), "sound=${Sfx.THROWN}", "78legacy cache")
        run.notTested("blowpipe resources", "client audio playback and hearing distance", "headless recording captures the server sound packet")
        attacker.equipment[1] = null
        lastShot()

        val evidence = mapOf(
            pipeId to listOf("setup", "NPC bare", "NPC with helm", "venom ticks", "PvP bare", "PvP attacker helm", "PvP immune", "resources", "last shot"),
            helmId to listOf("NPC with helm", "PvP attacker helm", "PvP immune"),
            Items.AVAS_ASSEMBLER to listOf("resources"),
            Items.RUNE_DART to listOf("resources", "last shot"),
            Items.TOXIC_BLOWPIPE_EMPTY to listOf("last shot"),
        )
        return evidence.mapValues { (_, entries) ->
            val checks = run.results.filter { result -> entries.any { result.entry == "blowpipe $it" } }
            "Toxic blowpipe probe: " + checks.groupingBy { it.verdict.name }.eachCount().entries.joinToString { "${it.key}=${it.value}" }
        }
    }

    private suspend fun QueueTask.helm(bot: Client, name: String): Boolean {
        val equipped = equip(bot, SerpentineHelm.withScales(Item(helmId), 1000), 0, "Wear")
        run.expectTrue("blowpipe $name", "charged helm equips on ${recorder.label(bot)}", equipped,
            "head=${bot.equipment[0]?.id}", "local $helmId; $helmWiki")
        return equipped
    }

    private suspend fun QueueTask.sample(name: String, target: Pawn, trials: Int, chance: Double, cape: Boolean = false) {
        val entry = "blowpipe $name"
        val from = cycle
        val shots = ArrayList<Shot>(trials)
        repeat(trials) { shots += shoot(entry, target) }
        fun check(label: String, ref: String, predicate: (Shot) -> Boolean) = run.check(entry, label, shots.count(predicate), ref to trials)
        check("one launch per attack", "individual normal attacks") { it.launches.size == 1 }
        check("one throw sound linked to launch +0/+1", "78legacy throw sound ${Sfx.THROWN}") { it.sounds.size == 1 }
        check("one direct hit per launch", "one ranged hit/miss per shot") { it.hits.count { hit -> hit.second in direct } == 1 }
        check("ordinary ammo slot unchanged", "internal darts ($wiki)") { it.before.ammo == it.after.ammo }
        check("isolated attack hit types", "no poison/venom tick/burn/heal/reflect in launch window") { it.hits.all { hit -> hit.second in direct } }
        val landed = shots.filter { shot ->
            shot.launches.size == 1 && shot.hits.singleOrNull { it.second in direct }?.third?.let { it > 0 } == true
        }
        val reference = if (chance == .25) wiki else helmWiki
        if (landed.size < trials / 2) {
            run.notTested(entry, "venom on damaging hits", "at least ${trials / 2} eligible hits needed; observed ${landed.size}/$trials; $reference")
        } else rate(entry, "venom on damaging hits", landed.count(Shot::venom), landed.size, chance, reference)
        if (cape) {
            rate(entry, "Ava's assembler dart retention", shots.count { it.before.darts == it.after.darts }, shots.size, .80, wiki)
            check("internal dart cost 0 or 1", wiki) { it.before.darts - it.after.darts in 0..1 }
        } else check("exactly one internal dart spent per shot", wiki) { it.before.darts - it.after.darts == 1 }
        check("scale cost 0 or 1 per shot", wiki) { it.before.scales - it.after.scales in 0..1 }
        scaleSamples += shots.filter { it.launches.size == 1 }.map { it.before.scales - it.after.scales }
        run.window(entry, from)
    }


    private suspend fun QueueTask.venomTicks() {
        val entry = "blowpipe venom ticks"
        val from = cycle
        var proc = false
        repeat(6) { if (!proc) proc = shoot(entry, npc).venom }
        if (!proc) run.notTested(entry, "venom hitsplats", "no eligible venom application in the setup")
        else {
            val applied = cycle
            wait(65)
            val hits = recorder.of(recorder.label(npc), "out").filter { it.cycle >= applied && it.text.startsWith("hits ") }
                .flatMap { ev -> hitPattern.findAll(ev.text).map { Triple(ev.cycle, it.groupValues[1].toInt(), it.groupValues[2].toInt()) }.toList() }
            val venom = hits.filter { it.second == HitType.VENOM.id }
            val source = "OSRS Wiki Venom: https://oldschool.runescape.wiki/w/Venom"
            run.check(entry, "venom damage", venom.map { it.third }, source to listOf(6, 8))
            run.check(entry, "venom interval (ticks)", venom.zipWithNext { a, b -> b.first - a.first }, source to listOf(30))
            run.check(entry, "other damage/healing types", hits.size - venom.size, "isolated attack" to 0)
        }
        run.window(entry, from)
    }


    private suspend fun QueueTask.lastShot() {
        val entry = "blowpipe last shot"
        val start = cycle
        attacker.equipment[3] = null
        val emptyWielded = equip(attacker, Item(Items.TOXIC_BLOWPIPE_EMPTY), 3, "Wield")
        run.check(entry, "empty pipe refuses equip", emptyWielded, wiki to false)
        val loaded = equip(attacker, pipe(1, 25), 3, "Wield")
        run.expectTrue(entry, "one-dart fixture equips", loaded, "weapon=${attacker.equipment[3]?.id}")
        if (loaded) {
            val last = shoot(entry, npc)
            run.check(entry, "last dart launches", last.launches.size, wiki to 1)
            run.check(entry, "last dart still deals its ranged hit/miss", last.hits.count { it.second in direct }, wiki to 1)
            run.check(entry, "last dart removed", last.after.darts, wiki to 0)
            refusal("out of darts", Blowpipe.NO_DARTS_MESSAGE, shoot(entry, npc))
        }

        // A 1-scale fixture can save the scale. Stop on the first shot that consumes it.
        attacker.equipment[3] = null
        if (equip(attacker, pipe(24, 1), 3, "Wield")) {
            var last: Shot? = null
            repeat(12) {
                if (last == null) last = shoot(entry, npc).takeIf { it.after.scales == 0 }
            }
            val exhausted = last
            if (exhausted == null) run.notTested(entry, "last scale", "no scale was consumed in the isolated sample")
            else {
                run.check(entry, "last scale launches before depletion", exhausted.launches.size, wiki to 1)
                run.check(entry, "last scale still deals its ranged hit/miss", exhausted.hits.count { it.second in direct }, wiki to 1)
                refusal("out of scales", Blowpipe.NO_SCALES_MESSAGE, shoot(entry, npc))
            }
        } else run.notTested(entry, "last scale", "one-scale fixture did not equip")
        run.window(entry, start)
    }

    private fun refusal(reason: String, message: String, dry: Shot) {
        val entry = "blowpipe last shot"
        run.check(entry, "$reason: no projectile/sound/hit", dry.launches.size + dry.sounds.size + dry.hits.size, wiki to 0)
        run.check(entry, "$reason: all charges unchanged", dry.after, wiki to dry.before)
        run.expectTrue(entry, "$reason: refusal message", dry.messages.any { message in it }, dry.messages.joinToString(), wiki)
    }

    private suspend fun QueueTask.shoot(entry: String, target: Pawn): Shot {
        Venom.cure(target, immunityTicks = 0, announce = false)
        target.setCurrentLifepoints(if (target is Npc) 1_000_000 else target.getMaximumLifepoints())
        target.resetInteractions()
        Combat.reset(target)
        attacker.timers.remove(ATTACK_DELAY)
        val before = load()
        val from = cycle
        val targetName = recorder.label(target)
        val attackerName = recorder.label(attacker)
        val prefix = "from=${attacker.tile.x},${attacker.tile.z} to=$targetName "
        fun launches() = recorder.since(from).filter { it.kind == "proj" && prefix in it.text }
        attacker.attack(target)
        var waited = 0
        while (waited++ < 6 && launches().isEmpty()) wait(1)
        attacker.resetInteractions()
        Combat.reset(attacker)
        wait(3)
        val flight = launches()
        val launchTick = flight.firstOrNull()?.cycle
        val events = recorder.since(from)
        val thrown = events.filter { it.who == attackerName && it.kind == "msg" && it.text.startsWith("SynthSoundMessage(sound=${Sfx.THROWN},") }
        val sounds = if (launchTick == null || thrown.all { it.cycle in launchTick..launchTick + 1 }) thrown else emptyList()
        val hits = events.filter { it.who == targetName && it.kind == "out" && it.text.startsWith("hits ") }.flatMap { ev ->
            hitPattern.findAll(ev.text).map { Triple(ev.cycle, it.groupValues[1].toInt(), it.groupValues[2].toInt()) }.toList()
        }
        val messages = events.filter { it.who == attackerName && it.kind == "msg" && it.text.startsWith("MessageGameMessage") && "__RSPS_HUD__" !in it.text }.map { it.text }
        val after = load()
        val venom = target.attr.has(VENOM_TICKS_ELAPSED_ATTR)
        val fields = listOf(++sequence, entry, attackerName, targetName, if (target is Npc) "NPC" else "player",
            (target as? Npc)?.id, from, flight.joinToString(",") { "${it.cycle}:${it.text.substringBefore(' ')}" },
            thrown.joinToString(",") { "${it.cycle}:${Sfx.THROWN}" }, hits.joinToString(",") { "${it.first}:${it.second}:${it.third}" },
            venom, before.id, after.id, before.darts, after.darts, before.scales, after.scales, before.ammo, after.ammo,
            before.helmScales, after.helmScales, attacker.equipment[0]?.id, (target as? Client)?.equipment?.get(0)?.id,
            attacker.equipment[1]?.id, messages.joinToString(" | "))
        output.appendText(fields.joinToString("\t") { it?.toString()?.replace('\t', ' ') ?: "" } + "\n")
        return Shot(before, after, flight, sounds, hits, venom, messages)
    }

    private fun load(): Load {
        val pipe = attacker.equipment[3]
        return Load(pipe?.id, pipe?.let(Blowpipe::darts) ?: 0, pipe?.let(Blowpipe::scales) ?: 0,
            attacker.equipment[13]?.amount ?: 0, SerpentineHelm.scales(attacker.equipment[0]))
    }

    private fun pipe(darts: Int, scales: Int): Item {
        val loaded = Blowpipe.loadDarts(Item(Items.TOXIC_BLOWPIPE_EMPTY), Items.RUNE_DART, darts).result
        return Blowpipe.chargeScales(loaded, scales).result
    }

    private suspend fun QueueTask.equip(bot: Client, item: Item, slot: Int, option: String): Boolean {
        val def = run.world.definitions.get(ItemDef::class.java, item.id)
        check(!RemovedItems.blocksSpawn(def)) { "Probe fixture is blocked from spawning: ${item.id}" }
        bot.inventory.removeAll()
        // Preserve the fixture item and its attributes; add(Item) creates a bare item.
        bot.inventory[0] = item
        Bots.itemOption(bot, 0, option)
        wait(2)
        return bot.equipment[slot]?.id == item.id
    }

    private fun rate(entry: String, check: String, count: Int, total: Int, chance: Double, source: String) {
        if (total < 20) {
            run.notTested(entry, check, "insufficient eligible observations ($total); $source")
            return
        }
        val expected = chance * total
        val tolerance = 4 * sqrt(total * chance * (1 - chance))
        run.expectTrue(entry, check, abs(count - expected) <= tolerance, "$count/$total", "${chance * 100}% (4 standard deviations; $source)")
    }
}
