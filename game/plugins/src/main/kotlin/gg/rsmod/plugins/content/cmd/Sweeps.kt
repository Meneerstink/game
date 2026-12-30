package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.Server.Companion.logger
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.AvTrace
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.service.GameService
import gg.rsmod.game.sync.block.UpdateBlockType
import gg.rsmod.game.system.GameSystem
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.Spellbook
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.closeInputDialog
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.setSpellbook
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.combat.Combat
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.inter.attack.AttackTab
import gg.rsmod.plugins.content.magic.MagicSpells
import gg.rsmod.plugins.content.skills.summoning.FAMILIAR_SPECIAL_POINTS_ATTR
import gg.rsmod.plugins.content.skills.summoning.Familiar
import gg.rsmod.plugins.content.skills.summoning.FamiliarSpecialTarget
import gg.rsmod.plugins.content.skills.summoning.SummoningPouchData
import gg.rsmod.plugins.content.skills.summoning.SummoningSpecialMoves
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.ChannelOutboundHandlerAdapter
import io.netty.channel.ChannelPromise
import io.netty.channel.embedded.EmbeddedChannel
import io.netty.util.ReferenceCountUtil
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Debug toolkit phase 4 - automatic sweeps (manual: C:\RSPS\TRACES.md; owner 2026-09-28: "veel summoningbugs, veel combat bugs
 * pvp/pvm en sound bugs en veel visueel"). A headless test player ("Sweepbot", never saved, like BreachSim) goes through a whole
 * content set on the live server while every trace is captured, and writes one verdict per entry:
 *
 *   sweep weapons [from] [count] [pvp]   every wieldable weapon: equip, attack a dummy (or a second bot with pvp), then its special
 *                                        'spec' = only weapons with a special attack (OPERATIE FINAL soort 3: max hit normal vs special)
 *   sweep spells                         every combat spell cast on the dummy (infinite runes, the spell's own book)
 *   sweep familiars [from] [count]       every pouch: summon, follow (bot walks away), special move on the dummy or instant, dismiss
 *   sweep npcs [from] [count] [name]     every combat npc type: it attacks, is hit (block), dies - attack/block/death anim and sounds
 *   sweep locs [from] [count]            OPERATIE FINAL soort 7 (klik-alles): every option of every placed loc type, clicked for real
 *   sweep stop                           ends the running sweep after the current entry
 *
 * The sweep runs next to the admin who starts it (stand in an empty single-way field). Evidence per entry = the traced lines of
 * its window (swing/npcattack/anim/graphic/areasound/PROBLEM). Report: C:\RSPS\bugs\sweep-<what>-<stamp>.txt; every failed entry
 * is also a `[trace:sweep] PROBLEM` line, so tools\Show-Problems.ps1 lists them.
 */
object Sweeps {
    @Volatile
    var running: String? = null

    @Volatile
    private var stopRequested = false

    /** Marks the sweep's dummy target (the tick invariants skip it: its hitpoints are held above max on purpose). */
    val SWEEP_DUMMY_ATTR = AttributeKey<Boolean>()

    private const val DUMMY_NPC = 1 // Man: a plain attackable humanoid
    private const val BOT_LIFE = 20000
    private const val DUMMY_LIFE = 100000
    private val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    fun stop() {
        stopRequested = true
    }

    fun start(
        world: World,
        admin: Player,
        what: String,
        args: List<String>,
    ) {
        if (running != null) {
            admin.message("A sweep is already running ($running). Type sweep stop first.")
            return
        }
        val base = admin.tile.transform(3, 0)
        running = what
        stopRequested = false
        val report = mutableListOf<String>()
        val counts = linkedMapOf("ok" to 0, "problem" to 0)
        val previous = Trace.Cat.values().associateWith { Trace.enabled(it) }
        val previousAv = AvTrace.enabled
        Trace.Cat.values().forEach { Trace.set(it, true) }
        AvTrace.enabled = true
        val bot = bot(world, base, "Sweepbot")
        val adminName = admin.username
        admin.message("<col=178000>Sweep '$what' started</col> next to you. Progress in the chat; report in C:\\RSPS\\bugs\\. sweep stop ends it.")
        world.queue {
            try {
                when (what) {
                    "weapons" -> weapons(world, bot, base, args, report, counts)
                    "spells" -> spells(world, bot, base, report, counts)
                    "familiars" -> familiars(world, bot, base, args, report, counts)
                    "npcs", "npc" -> npcs(world, bot, base, args, report, counts)
                    "dialogues" -> dialogues(world, bot, args, report, counts)
                    "drops" -> drops(world, bot, report, counts)
                    "itemonitem", "skills" -> itemOnItem(world, bot, args, report, counts)
                    "locs", "klikalles" -> locs(world, bot, args, report, counts)
                    else -> report += "unknown sweep '$what' (weapons, spells, familiars, npcs)"
                }
            } catch (e: Throwable) {
                Trace.crash("sweep $what", e)
                report += "sweep aborted: $e"
            } finally {
                Trace.stopCapture()
                runCatching { Familiar.dismiss(bot) }
                runCatching { world.unregister(bot) }
                previous.forEach { (cat, on) -> Trace.set(cat, on) }
                AvTrace.enabled = previousAv
                val file = write(what, report, counts)
                running = null
                world.getPlayerForName(adminName)?.message("<col=178000>Sweep '$what' done:</col> ${counts["ok"]} ok, ${counts["problem"]} with problems - ${file.name}")
            }
        }
    }

    // ---- sweeps ------------------------------------------------------------------------------------------------------------

    private suspend fun QueueTask.weapons(
        world: World,
        bot: Client,
        base: Tile,
        args: List<String>,
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
    ) {
        val pvp = args.any { it.equals("pvp", true) }
        val specOnly = args.any { it.equals("spec", true) }
        val from = args.getOrNull(0)?.toIntOrNull() ?: 0
        val count = args.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
        val target: gg.rsmod.game.model.entity.Pawn = if (pvp) bot(world, base.transform(1, 0), "Sweeptarget") else dummy(world, base.transform(1, 0))
        val weapons =
            (0 until world.definitions.getCount(ItemDef::class.java)).mapNotNull { id ->
                val def = runCatching { world.definitions.getNullable(ItemDef::class.java, id) }.getOrNull() ?: return@mapNotNull null
                if (def.equipSlot != 3 || def.noted || def.isPlaceholder || def.name.isBlank() || def.name == "null") null
                else if (specOnly && !SpecialAttacks.hasSpecialAttack(def.id)) null else def
            }.drop(from).take(count)
        report += "weapons: ${weapons.size} (from index $from)${if (pvp) " vs a player" else " vs npc $DUMMY_NPC"}"
        for ((n, def) in weapons.withIndex()) {
            if (stopRequested) break
            keepAlive(bot, target)
            bot.resetInteractions()
            Combat.reset(bot)
            // SWEEP-RANGED-MELEE (30-11): through the real wear route (EquipAction), so the weapon's attack style/type is set as for
            // a player - a weapon put straight into equipment[3] kept the previous style and crossbows/ballistae swung as melee.
            // Falls back to the direct slot when the route refuses (requirements of a quest/minigame weapon).
            val weapon = Item(def.id, if (def.stackable) 5000 else 1)
            bot.equipment[3] = null
            bot.inventory.removeAll()
            // Deadman: two players only fight when both risk 100,000 coins; without it no weapon of the pvp sweep ever swung (audit 30-12).
            if (target is Player) for (p in listOf(bot, target)) while (p.inventory.getItemCount(Items.RUNE_PLATEBODY) < 5) if (p.inventory.add(Items.RUNE_PLATEBODY, 1).hasFailed()) break
            bot.inventory.add(weapon)
            val worn =
                gg.rsmod.game.action.EquipAction.equip(bot, weapon, bot.inventory.getItemIndex(def.id, skipAttrItems = false)) ==
                    gg.rsmod.game.action.EquipAction.Result.SUCCESS
            if (!worn) {
                bot.inventory.removeAll()
                bot.equipment[3] = weapon
            }
            bot.equipment[13] = ammoFor(def.name)?.let { Item(it, 5000) }
            bot.addBlock(UpdateBlockType.APPEARANCE)
            wait(1)
            val normal = window(4) { bot.attack(target) }
            val verdicts = mutableListOf<String>()
            verdicts += judgeSwing(normal, "normal")
            if (SpecialAttacks.hasSpecialAttack(def.id)) {
                Combat.reset(bot)
                keepAlive(bot, target)
                bot.timers.remove(gg.rsmod.game.model.timer.ATTACK_DELAY)
                AttackTab.setEnergy(bot, 100)
                bot.setVarp(AttackTab.SPECIAL_ATTACK_VARP, 1)
                val special = window(4) { bot.attack(target) }
                verdicts += judgeSwing(special, "special")
            }
            Combat.reset(bot)
            record("weapon ${def.id} '${def.name}'", verdicts, report, counts)
            if (n % 50 == 0) progress(world, "weapons ${n + 1}/${weapons.size}")
        }
        if (target is Client) runCatching { world.unregister(target) } else if (target is Npc) world.remove(target)
    }

    private suspend fun QueueTask.spells(
        world: World,
        bot: Client,
        base: Tile,
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
    ) {
        val dummy = dummy(world, base.transform(4, 0))
        bot.setVarbit(MagicSpells.INF_RUNES_VARBIT, 1)
        bot.skills.setBaseLevel(Skills.MAGIC, 99)
        bot.equipment[3] = null
        bot.addBlock(UpdateBlockType.APPEARANCE)
        report += "spells: ${CombatSpell.values.size}"
        for (spell in CombatSpell.values) {
            if (stopRequested) break
            keepAlive(bot, dummy)
            Combat.reset(bot)
            bot.setSpellbook(if (spell.interfaceId == 193) Spellbook.ANCIENT else Spellbook.STANDARD)
            spell.requiredWeapons.firstOrNull()?.let { bot.equipment[3] = Item(it) } ?: run { bot.equipment[3] = null }
            bot.addBlock(UpdateBlockType.APPEARANCE)
            wait(1)
            if (CombatSpell.values.indexOf(spell) % 10 == 0) progress(world, "spells ${CombatSpell.values.indexOf(spell) + 1}/${CombatSpell.values.size}")
            val lines =
                window(6) {
                    // attack() resets interactions (and the pending cast) - the spell is set after it, before the combat loop runs.
                    bot.attack(dummy)
                    gg.rsmod.plugins.content.combat.magic.Autocast.markManualCast(bot, spell, dummy)
                }
            val verdicts = judgeSwing(lines, "cast").toMutableList()
            if (spell.projectile >= 0 && lines.none { it.contains("projectile gfx=${spell.projectile}") }) verdicts += "projectile ${spell.projectile} never sent"
            spell.impactGfx?.let { g -> if (lines.none { it.contains("id=${g.id}") }) verdicts += "impact graphic ${g.id} never shown" }
            record("spell ${spell.name}", verdicts, report, counts)
        }
        world.remove(dummy)
    }

    private suspend fun QueueTask.familiars(
        world: World,
        bot: Client,
        start: Tile,
        args: List<String>,
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
    ) {
        // Combat familiars may only use their special in a multi-way area (SummoningSpecialMoves.castOnNpc, the RS rule):
        // the first run in single-way Seers' Village refused 40 specials for that reason alone. Use the nearest free multi tile.
        val base = nearestMulti(world, start) ?: start
        report += if (base == start) "arena: ${start.x},${start.z} (no multi-way tile found nearby - combat specials will be refused)" else "arena: multi-way ${base.x},${base.z}"
        bot.moveTo(base)
        val dummy = dummy(world, base.transform(4, 0))
        bot.skills.setBaseLevel(Skills.SUMMONING, 99)
        val from = args.getOrNull(0)?.toIntOrNull() ?: 0
        val count = args.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
        val pouches = SummoningPouchData.values().drop(from).take(count)
        report += "familiars: ${pouches.size}"
        for ((n, data) in pouches.withIndex()) {
            if (stopRequested) break
            keepAlive(bot, dummy)
            runCatching { Familiar.dismiss(bot) }
            bot.moveTo(base)
            bot.skills.setCurrentLevel(Skills.SUMMONING, 99)
            bot.attr[FAMILIAR_SPECIAL_POINTS_ATTR] = 60
            bot.inventory.removeAll()
            bot.inventory.add(data.pouch, 1)
            wait(1)
            val verdicts = mutableListOf<String>()
            val summonLines = window(3) { if (!Familiar.summon(bot, data)) verdicts += "summon refused" }
            val familiar = Familiar.current(bot)
            if (familiar == null) {
                verdicts += "no familiar after summon"
                record("familiar ${data.name}", verdicts, report, counts)
                continue
            }
            if (summonLines.none { it.contains("graphic") || it.contains("anim") }) verdicts += "summon showed no graphic or animation"
            if (summonLines.none { it.contains("sound") }) verdicts += "summon made no sound"
            // Follow: the bot walks 6 tiles away; the familiar must be within 3 tiles of it afterwards.
            bot.moveTo(base.transform(0, 6))
            wait(6)
            if (!familiar.tile.isWithinRadius(bot.tile, 3)) verdicts += "did not follow (still ${familiar.tile.getDistance(bot.tile)} tiles away)"
            // Special move.
            val binding = SummoningSpecialMoves.resolveBinding(bot)
            if (binding == null) {
                verdicts += "no special move binding"
            } else {
                bot.inventory.add(binding.scroll.scroll, 5)
                bot.timers.remove(SummoningSpecialMoves.SPECIAL_MOVE_DELAY_TIMER)
                val specialLines =
                    window(4) {
                        val cast =
                            when (binding.target) {
                                FamiliarSpecialTarget.INSTANT -> SummoningSpecialMoves.castInstant(bot)
                                FamiliarSpecialTarget.NPC -> SummoningSpecialMoves.castOnNpc(bot, dummy)
                                else -> null
                            }
                        if (cast == false) verdicts += "special ${binding.scroll.name} (${binding.target}) refused"
                        if (cast == null) verdicts += "special ${binding.scroll.name} targets ${binding.target} (not swept)"
                    }
                specialLines.filter { it.contains("PROBLEM") && (it.contains("Sweepbot") || it.contains("familiar ${familiar.id}")) }.forEach { verdicts += it.substringAfter("PROBLEM").trim().take(160) }
            }
            runCatching { Familiar.dismiss(bot) }
            record("familiar ${data.name}", verdicts, report, counts)
            if (n % 10 == 0) progress(world, "familiars ${n + 1}/${pouches.size}")
        }
        world.remove(dummy)
    }

    private suspend fun QueueTask.npcs(
        world: World,
        bot: Client,
        base: Tile,
        args: List<String>,
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
    ) {
        val from = args.getOrNull(0)?.toIntOrNull() ?: 0
        val count = args.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
        val filter = args.drop(2).joinToString(" ").lowercase()
        val ids = sortedSetOf<Int>()
        world.npcs.forEach { if (it.combatDef !== gg.rsmod.game.model.combat.NpcCombatDef.DEFAULT) ids += it.id }
        gg.rsmod.plugins.content.combat.attack.NpcAttacks.rows().forEach { ids += it.id }
        val list =
            ids.filter { id ->
                filter.isEmpty() || runCatching { world.definitions.get(gg.rsmod.game.fs.def.NpcDef::class.java, id).name.lowercase().contains(filter) }.getOrDefault(false)
            }.drop(from).take(count)
        report += "npcs: ${list.size}${if (filter.isNotEmpty()) " matching '$filter'" else ""}"
        for ((n, id) in list.withIndex()) {
            if (stopRequested) break
            bot.moveTo(base)
            bot.setCurrentLifepoints(BOT_LIFE)
            Combat.reset(bot)
            val npc = Npc(id, base.transform(2, 0), world)
            npc.respawnOverride = false
            npc.walkRadius = 0
            world.spawn(npc)
            wait(1)
            val name = runCatching { npc.def.name }.getOrDefault("?")
            val tag = "#${npc.index}"
            val verdicts = mutableListOf<String>()
            val attack = window(6) { npc.attack(bot); bot.setCurrentLifepoints(BOT_LIFE) }
            val mine = attack.filter { it.contains(tag) || it.contains("index=${npc.index} ") }
            if (mine.none { it.contains("npcattack") || it.contains("attack.swing") }) verdicts += "never attacked within 6 ticks"
            mine.filter { it.contains("PROBLEM") }.forEach { verdicts += it.substringAfter("PROBLEM").trim().take(140) }
            val block = window(4) { bot.attack(npc) }
            val blockAnim = npc.combatDef.blockAnimation
            if (blockAnim >= 0 && block.none { it.contains("index=${npc.index} ") && it.contains("id=$blockAnim") }) verdicts += "block animation $blockAnim not seen when hit"
            Combat.reset(bot)
            // Sound audit 2026-09-29: the kill must be credited to the bot - NpcDeathAction takes the killer from the damage map,
            // and without one on_npc_killed (the death sound) never ran, so every npc was reported "no death sound traced".
            npc.damageMap.add(bot, npc.getCurrentLifepoints())
            val death = window(npc.combatDef.deathDelay + 5) { npc.hit(npc.getCurrentLifepoints()) }
            val deaths = npc.combatDef.deathAnimation.filter { it >= 0 }
            if (deaths.isNotEmpty() && death.none { l -> deaths.any { l.contains("id=$it") } }) verdicts += "death animation ${deaths.joinToString("/")} not seen"
            if (death.none { it.contains("sound.death") || it.contains("areasound") || it.contains("sound player=${bot.username} ") }) verdicts += "no death sound traced"
            if (!npc.isDead() && world.npcs.contains(npc)) world.remove(npc)
            record("npc $id '$name'", verdicts, report, counts)
            if (n % 25 == 0) progress(world, "npcs ${n + 1}/${list.size}")
        }
    }

    /**
     * Talks to one spawned npc of every type that offers Talk-to: a generic one-line greeting (ROOT_CAUSES #27), "Nothing
     * interesting happens", an exception, or no dialogue at all within 3 ticks is reported. The bot stands next to the npc.
     */
    private suspend fun QueueTask.dialogues(
        world: World,
        bot: Client,
        args: List<String>,
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
    ) {
        val from = args.getOrNull(0)?.toIntOrNull() ?: 0
        val count = args.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
        val seen = HashSet<Int>()
        val targets = mutableListOf<Npc>()
        world.npcs.forEach { n ->
            val def = runCatching { n.def }.getOrNull() ?: return@forEach
            if (def.options.any { it.equals("Talk-to", true) } && seen.add(n.id)) targets += n
        }
        val list = targets.drop(from).take(count)
        report += "dialogues: ${list.size} npc types with Talk-to"
        for ((i, npc) in list.withIndex()) {
            if (stopRequested) break
            if (!world.npcs.contains(npc)) continue
            bot.interruptQueues()
            bot.moveTo(npc.tile.transform(npc.getSize(), 0))
            wait(1)
            val slot = npc.def.options.indexOfFirst { it.equals("Talk-to", true) } + 1
            val lines =
                window(3) {
                    bot.attr[gg.rsmod.game.model.attr.INTERACTING_NPC_ATTR] = java.lang.ref.WeakReference(npc)
                    bot.attr[gg.rsmod.game.model.attr.INTERACTING_OPT_ATTR] = slot
                    if (!world.plugins.executeNpc(bot, npc.id, slot)) verdicts(report, counts, "npc ${npc.id} '${npc.def.name}'", listOf("Talk-to has no handler"))
                }
            val v = mutableListOf<String>()
            if (lines.any { it.contains("generic one-line greeting") }) v += "only a generic one-line greeting"
            if (lines.any { it.contains("Nothing interesting happens") }) v += "Nothing interesting happens"
            lines.filter { it.contains("PROBLEM crash") }.forEach { v += it.substringAfter("PROBLEM").trim().take(140) }
            if (lines.none { it.contains("IfOpenSub") || it.contains("[trace:msg]") } && v.isEmpty()) v += "no dialogue opened within 3 ticks"
            record("npc ${npc.id} '${npc.def.name}' at ${npc.tile.x},${npc.tile.z}", v, report, counts)
            if (i % 50 == 0) progress(world, "dialogues ${i + 1}/${list.size}")
        }
        bot.interruptQueues()
    }

    /**
     * Rolls every registered drop table (kill, chest, ...) [DROP_ROLLS] times for the bot, without dropping anything: a table
     * that throws, gives an item the cache does not have, or never gives anything is reported.
     */
    private suspend fun QueueTask.drops(
        world: World,
        bot: Client,
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
    ) {
        val factory = gg.rsmod.plugins.content.drops.DropTableFactory
        for (type in gg.rsmod.plugins.content.drops.DropTableType.values()) {
            val ids = factory.tableIds(type)
            report += "drop tables $type: ${ids.size}"
            for ((n, id) in ids.withIndex()) {
                if (stopRequested) return
                val v = mutableListOf<String>()
                var gotAnything = false
                repeat(DROP_ROLLS) {
                    val items = runCatching { factory.getDrop(bot, id, type) }.onFailure { v += "roll threw ${it.javaClass.simpleName}: ${it.message}" }.getOrNull()
                    if (items == null) v += "table returned nothing (error inside the table)"
                    items?.forEach { item ->
                        gotAnything = true
                        if (runCatching { world.definitions.getNullable(ItemDef::class.java, item.id) }.getOrNull() == null) v += "item ${item.id} does not exist"
                        if (item.amount <= 0) v += "item ${item.id} with amount ${item.amount}"
                    }
                }
                if (!gotAnything) v += "no item in $DROP_ROLLS rolls"
                record("drop table $type $id", v.distinct(), report, counts)
                if (n % 100 == 0) wait(1)
            }
        }
    }

    private const val DROP_ROLLS = 20

    /**
     * OPERATIE FINAL soort 8 + 13 (LANCERING-TESTPLAN): every bound item-on-item route (fletching, crafting, herblore, cooking, ...)
     * done FOR REAL by the 99-all bot: the two items in the bag, the route run, a "make" box answered with its first item, then a
     * few ticks. Per route: xp per skill, what left/entered the bag, the GE value before/after (value counter: a big unexplained
     * gain is a dupe/loop candidate) and every crash. A route that does nothing at all (no xp, no item change, no message, no
     * window) is a PROBLEM. `sweep itemonitem [from] [count]`. Report lines: `OK|PROBLEM itemonitem <a>+<b> ... | xp ... | waarde`.
     */
    private suspend fun QueueTask.itemOnItem(
        world: World,
        bot: Client,
        args: List<String>,
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
    ) {
        val from = args.getOrNull(0)?.toIntOrNull() ?: 0
        val count = args.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
        val field = gg.rsmod.game.plugin.PluginRepository::class.java.getDeclaredField("itemOnItemPlugins").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val keys = (field.get(world.plugins) as Map<Int, Any>).keys.sorted()
        val defs = world.definitions
        fun name(id: Int) = runCatching { defs.get(ItemDef::class.java, id).name }.getOrDefault("?")
        // One route per name family ("Super attack (4)" + "Super attack (3)" = "Super attack" + "Super attack"): 24k routes are mostly
        // dose/charge variants of the same handler. 'all' as third argument runs every route.
        val all = args.any { it.equals("all", true) }
        fun family(id: Int) = name(id).replace(Regex("""\s*\((\d+|p\+*|kp|unf|[a-z]?\d+)\)"""), "").replace(Regex("""\d+$"""), "").trim().lowercase()
        val seenFamily = HashSet<String>()
        val unique = if (all) keys else keys.filter { k -> seenFamily.add(family(k ushr 16) + "|" + family(k and 0xFFFF)) }
        val list = unique.drop(from).take(count)
        report += "itemonitem: ${list.size} of ${unique.size} route families (${keys.size} routes, from $from)"
        fun value(): Long =
            bot.inventory.rawItems.filterNotNull().sumOf { item ->
                val unit = runCatching { gg.rsmod.plugins.content.mechanics.exchange.GePrice.unit(world, item.id) }.getOrDefault(0)
                unit.toLong() * item.amount
            }
        fun bag(): Map<Int, Int> = bot.inventory.rawItems.filterNotNull().groupBy { it.id }.mapValues { (_, v) -> v.sumOf { it.amount } }
        for ((i, key) in list.withIndex()) {
            if (stopRequested) break
            val a = key ushr 16
            val b = key and 0xFFFF
            val label = "itemonitem $a+$b '${name(a)}' + '${name(b)}'"
            bot.interruptQueues()
            bot.interfaces.getModal().takeIf { it != -1 }?.let { runCatching { bot.closeInterface(it) } }
            runCatching { bot.closeInputDialog() }
            bot.inventory.removeAll()
            for (skill in 0..Skills.DUNGEONEERING) {
                bot.skills.setBaseLevel(skill, 99)
                bot.skills.setCurrentLevel(skill, 99)
            }
            val stackA = runCatching { defs.get(ItemDef::class.java, a).stackable }.getOrDefault(false)
            val stackB = runCatching { defs.get(ItemDef::class.java, b).stackable }.getOrDefault(false)
            bot.inventory.add(a, if (stackA) 100 else if (a == b) 2 else 1)
            if (a != b) bot.inventory.add(b, if (stackB) 100 else 1)
            val xp0 = (0..Skills.DUNGEONEERING).map { bot.skills.getCurrentXp(it) }
            val bag0 = bag()
            val value0 = value()
            val lines =
                window(2) {
                    // The real client's route (OpHeldU on the inventory 679), like the command-port 'itemonitem'.
                    // A charged item without charges turns into its uncharged form on add (Tumeken's shadow 24658 -> 24659): then the
                    // real route is the form that is in the bag, not 'no route' (sweep 28-11: 52 false PROBLEMs).
                    val bagIds = bot.inventory.rawItems.mapNotNull { it?.id }
                    val realA = if (a in bagIds) a else bagIds.firstOrNull { it != b } ?: a
                    val realB = if (b in bagIds) b else bagIds.lastOrNull { it != realA } ?: b
                    val slotA = bot.inventory.rawItems.indexOfFirst { it?.id == realA }
                    val slotB = bot.inventory.rawItems.indexOfLast { it?.id == realB }
                    if (slotA < 0 || slotB < 0 || slotA == slotB && a != b) {
                        Trace.problem(Trace.Cat.SWEEP) { "$label: no route (items not in the bag)" }
                    } else {
                        bot.gameSystem.inject(gg.rsmod.game.message.impl.OpHeldUMessage((679 shl 16), slotA, realA, (679 shl 16), slotB, realB))
                    }
                }.toMutableList()
            var made = false
            if (bot.interfaces.isVisible(916)) {
                made = true
                lines +=
                    window(5) {
                        bot.gameSystem.inject(gg.rsmod.game.message.impl.ResumePauseButtonMessage(916, 14, 0))
                    }
            } else if (bot.interfaces.isVisible(905)) {
                made = true
                lines += window(5) { bot.gameSystem.inject(gg.rsmod.game.message.impl.ResumePauseButtonMessage(916, 14, 0)) }
            }
            val bag1 = bag()
            val xpGain = (0..Skills.DUNGEONEERING).mapNotNull { s -> (bot.skills.getCurrentXp(s) - xp0[s]).takeIf { it > 0.0 }?.let { "${Skills.getSkillName(world, s)}+${"%.1f".format(it)}" } }
            val gone = bag0.mapNotNull { (id, n) -> (n - (bag1[id] ?: 0)).takeIf { it > 0 }?.let { "-$it ${name(id)}" } }
            val came = bag1.mapNotNull { (id, n) -> (n - (bag0[id] ?: 0)).takeIf { it > 0 }?.let { "+$it ${name(id)}($id)" } }
            val value1 = value()
            val msgs = lines.filter { it.contains("[trace:msg]") && it.contains("Sweepbot") }.map { it.substringAfter("[trace:msg]").trim().take(80) }
            val v = mutableListOf<String>()
            lines.filter { it.contains("PROBLEM crash") }.forEach { v += it.substringAfter("PROBLEM").trim().take(160) }
            lines.filter { it.contains("no route") }.forEach { v += "no route" }
            val opened = lines.any { it.contains("IfOpenSub") } || made
            if (xpGain.isEmpty() && gone.isEmpty() && came.isEmpty() && msgs.isEmpty() && !opened) v += "nothing happened (no xp, no item, no message, no window)"
            // The same item on itself saying so is OSRS (a full potion on a full potion); any other pair is a dead route.
            if (msgs.any { it.contains("Nothing interesting happens") } && family(a) != family(b)) v += "Nothing interesting happens"
            val info = "xp ${xpGain.joinToString(",").ifEmpty { "-" }} | ${(gone + came).joinToString(" ").ifEmpty { "-" }} | waarde $value0->$value1" +
                (if (made) " | make-box" else "") + (msgs.firstOrNull()?.let { " | msg '$it'" } ?: "")
            record("$label | $info", v, report, counts)
            if (i % 100 == 0) progress(world, "itemonitem ${i + 1}/${list.size}")
        }
        bot.interruptQueues()
        bot.inventory.removeAll()
    }

    /**
     * OPERATIE FINAL soort 7 (KLIK-ALLES, LANCERING-TESTPLAN): walks every region that has a spawned npc (= every place players go)
     * plus the regions already loaded, and clicks each advertised option of every placed loc TYPE once (its first placement) through
     * the real client route (OpLoc1-5: walk, reach, handler, fallbacks). The 99-all bot stands next to the loc on its level.
     * PROBLEM = a crash, "Nothing interesting happens" on a BOUND option, or the bot still locked 12 ticks later (stuck).
     * SOFT (counted, not a problem; census/placement noise) = unbound + nothing interesting (soort 2 already lists those), "I can't
     * reach that", or no reaction at all. `sweep locs [from] [count]` - from/count over the sorted list of loc types.
     */
    private suspend fun QueueTask.locs(
        world: World,
        bot: Client,
        args: List<String>,
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
    ) {
        val from = args.getOrNull(0)?.toIntOrNull() ?: 0
        val count = args.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
        val regions = java.util.TreeSet<Int>()
        world.npcs.forEach { regions += it.tile.regionId }
        world.players.forEach { if (it !== bot) regions += it.tile.regionId }
        // First placement per loc type, over every chunk of those regions (loading a region = the same as a player walking in).
        val first = java.util.TreeMap<Int, gg.rsmod.game.model.entity.GameObject>()
        for (region in regions) {
            val base = Tile.fromRegion(region)
            for (cx in 0 until 8) for (cz in 0 until 8) {
                val chunk = world.chunks.getOrCreate(base.transform(cx * 8, cz * 8))
                chunk.getEntities<gg.rsmod.game.model.entity.GameObject>(gg.rsmod.game.model.EntityType.STATIC_OBJECT).forEach { o ->
                    val def = runCatching { o.getDef(world.definitions) }.getOrNull() ?: return@forEach
                    if (def.options.any { !it.isNullOrBlank() && !it.equals("Examine", true) } && o.id !in first) first[o.id] = o
                }
            }
            if (region % 64 == 0) wait(1)
        }
        val list = first.values.toList().drop(from).take(count)
        report += "locs: ${list.size} of ${first.size} loc types with options in ${regions.size} regions (from $from)"
        var soft = 0
        val cardinals = listOf(gg.rsmod.game.model.Direction.NORTH, gg.rsmod.game.model.Direction.EAST, gg.rsmod.game.model.Direction.SOUTH, gg.rsmod.game.model.Direction.WEST)
        fun standable(t: Tile) = cardinals.any { world.collision.canTraverse(t, it, projectile = false, water = false) }
        for ((i, obj) in list.withIndex()) {
            if (stopRequested) break
            val def = obj.getDef(world.definitions)
            val bound = world.plugins.boundObjectOptions(obj.id)
            val t = obj.tile
            // A free tile just outside the loc's footprint (rings 1..3), on its level.
            val stand =
                (1..3).asSequence().flatMap { r ->
                    (-r..def.width - 1 + r).asSequence().flatMap { dx -> (-r..def.length - 1 + r).asSequence().map { dz -> t.transform(dx, dz) } }
                        .filter { it.x < t.x || it.x >= t.x + def.width || it.z < t.z || it.z >= t.z + def.length }
                }.firstOrNull { standable(it) } ?: t
            for ((idx, opt) in def.options.withIndex()) {
                if (opt.isNullOrBlank() || opt.equals("Examine", true)) continue
                val slot = idx + 1
                if (slot > 5) continue
                val label = "loc ${obj.id} '${def.name}' op$slot '$opt' at ${t.x},${t.z},${t.height}"
                bot.interruptQueues()
                bot.interfaces.getModal().takeIf { it != -1 }?.let { runCatching { bot.closeInterface(it) } }
                runCatching { bot.closeInputDialog() }
                bot.unlock()
                bot.inventory.removeAll()
                bot.setCurrentLifepoints(BOT_LIFE)
                for (skill in 0..Skills.DUNGEONEERING) bot.skills.setCurrentLevel(skill, 99)
                bot.moveTo(stand)
                wait(1)
                val msg =
                    when (slot) {
                        1 -> gg.rsmod.game.message.impl.OpLoc1Message(0, t.x, obj.id, t.z)
                        2 -> gg.rsmod.game.message.impl.OpLoc2Message(obj.id, t.x, t.z, 0)
                        3 -> gg.rsmod.game.message.impl.OpLoc3Message(obj.id, t.x, t.z, 0)
                        4 -> gg.rsmod.game.message.impl.OpLoc4Message(obj.id, t.x, t.z, 0)
                        else -> gg.rsmod.game.message.impl.OpLoc5Message(obj.id, t.x, t.z, 0)
                    }
                // Door/gate/chest: the reaction is the loc itself changing (open/closed form), which leaves no trace line.
                fun locsAround(): List<Int> =
                    (-1..1).flatMap { dx -> (-1..1).map { dz -> t.transform(dx, dz) } }.flatMap { tt ->
                        world.chunks.get(tt, createIfNeeded = false)?.getEntities<gg.rsmod.game.model.entity.GameObject>(tt, gg.rsmod.game.model.EntityType.STATIC_OBJECT, gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT)?.map { it.id * 31 + it.rot } ?: emptyList()
                    }.sorted()
                val locs0 = locsAround()
                val lines = window(6) { bot.gameSystem.inject(msg) }.toMutableList()
                val locChanged = locsAround() != locs0
                if (bot.isLocked()) lines += window(12) {}
                val mine = lines.filter { it.contains("Sweepbot") }
                val msgs = mine.filter { it.contains("[trace:msg]") }.map { it.substringAfter("[trace:msg]").trim().take(80) }
                val v = mutableListOf<String>()
                lines.filter { it.contains("PROBLEM crash") }.forEach { v += it.substringAfter("PROBLEM").trim().take(160) }
                val nih = msgs.any { it.contains("Nothing interesting happens") }
                if (nih && slot in bound) v += "Nothing interesting happens (bound option)"
                if (bot.isLocked()) v += "bot still locked 18 ticks after the click (stuck)"
                // A reaction = a message, window, item, varp or plugin trace, or the bot was moved (ladder, door, shortcut, teleport).
                val reactionTags = listOf("[trace:msg]", "[trace:interface]", "[trace:item]", "[trace:var]", "[trace:plugin]", "[trace:combat]")
                val moved = bot.tile.height != stand.height || !bot.tile.isWithinRadius(stand, 3)
                val reaction = moved || locChanged || lines.any { l -> reactionTags.any { l.contains(it) } }
                val softWhy =
                    when {
                        v.isNotEmpty() -> null
                        nih -> "unbound, Nothing interesting happens (census)"
                        msgs.any { it.contains("can't reach", true) } -> "can't reach (placement)"
                        !reaction -> "no reaction at all"
                        else -> null
                    }
                val info = (if (slot in bound) "bound" else "fallback/unbound") + (msgs.firstOrNull()?.let { " | msg '$it'" } ?: "")
                if (softWhy != null) {
                    soft++
                    report += "SOFT    $label | $info: $softWhy"
                } else {
                    record("$label | $info", v, report, counts)
                }
            }
            if (i % 50 == 0) progress(world, "locs ${i + 1}/${list.size}")
        }
        counts["soft"] = soft
        bot.interruptQueues()
        bot.unlock()
        bot.inventory.removeAll()
    }

    private fun verdicts(
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
        what: String,
        v: List<String>,
    ) = record(what, v, report, counts)

    // ---- helpers -----------------------------------------------------------------------------------------------------------

    private suspend fun QueueTask.window(
        ticks: Int,
        action: () -> Unit,
    ): List<String> {
        val lines = mutableListOf<String>()
        Trace.capture(lines)
        try {
            action()
            wait(ticks)
        } finally {
            Trace.stopCapture()
        }
        return synchronized(lines) { lines.toList() }
    }

    /** The verdicts of one swing window: no swing at all, or the swing audit's PROBLEM lines (animation, silence). */
    private fun judgeSwing(
        lines: List<String>,
        kind: String,
    ): List<String> {
        val swings = lines.filter { it.contains("swing Sweepbot") }
        if (swings.isEmpty()) return listOf("$kind: no swing within the window (refused, out of range, or needs ammo/runes)")
        return lines.filter { it.contains("PROBLEM") && it.contains("Sweepbot") }.map { "$kind: " + it.substringAfter("PROBLEM").trim().take(150) }.distinct()
    }

    private fun record(
        what: String,
        verdicts: List<String>,
        report: MutableList<String>,
        counts: MutableMap<String, Int>,
    ) {
        if (verdicts.isEmpty()) {
            report += "OK      $what"
            counts["ok"] = (counts["ok"] ?: 0) + 1
        } else {
            report += "PROBLEM $what: ${verdicts.distinct().joinToString(" | ")}"
            counts["problem"] = (counts["problem"] ?: 0) + 1
            Trace.problem(Trace.Cat.SWEEP) { "$what: ${verdicts.distinct().joinToString(" | ").take(220)}" }
        }
    }

    private fun write(
        what: String,
        report: List<String>,
        counts: Map<String, Int>,
    ): File {
        val dir = File(gg.rsmod.game.RspsPaths.root("bugs"))
        dir.mkdirs()
        val file = File(dir, "sweep-$what-${LocalDateTime.now().format(STAMP)}.txt")
        file.writeText("RSPS sweep '$what' ${LocalDateTime.now()}  ok=${counts["ok"]} problem=${counts["problem"]}" + (counts["soft"]?.let { " soft=$it" } ?: "") + "\n\n" + report.joinToString("\n") + "\n")
        logger.info("Sweep {} written to {}", what, file)
        return file
    }

    private fun progress(
        world: World,
        text: String,
    ) {
        world.players.forEach { if (it !is Client || !it.username.startsWith("Sweep")) it.message("<col=7f7f7f>sweep: $text</col>") }
    }

    private fun keepAlive(
        bot: Player,
        target: gg.rsmod.game.model.entity.Pawn,
    ) {
        bot.setCurrentLifepoints(BOT_LIFE)
        // The dummy is held far above its max (a Man has 7 hitpoints; one punch killed it and every later entry had no target).
        if (target is Npc) target.setCurrentLifepoints(DUMMY_LIFE)
        if (target is Player) target.setCurrentLifepoints(BOT_LIFE)
    }

    /** The nearest tile (rings of 8 tiles outwards, up to 400) that is multi-way and where the bot and a dummy can stand. */
    private fun nearestMulti(
        world: World,
        from: Tile,
    ): Tile? {
        if (from.isMulti(world)) return from
        val cardinals = listOf(gg.rsmod.game.model.Direction.NORTH, gg.rsmod.game.model.Direction.EAST, gg.rsmod.game.model.Direction.SOUTH, gg.rsmod.game.model.Direction.WEST)
        fun free(t: Tile) = cardinals.all { world.collision.canTraverse(t, it, projectile = false, water = false) }
        for (r in 8..400 step 8) {
            for (dx in -r..r step 8) for (dz in listOf(-r, r)) {
                listOf(from.transform(dx, dz), from.transform(dz, dx)).forEach { t ->
                    if (t.isMulti(world) && free(t) && free(t.transform(4, 0))) return t
                }
            }
        }
        return null
    }

    private fun ammoFor(weaponName: String): Int? {
        val n = weaponName.lowercase()
        return when {
            n.contains("crossbow") || n.contains("c'bow") -> Items.RUNITE_BOLTS
            n.contains("karil") -> Items.BOLT_RACK
            n.contains("ballista") -> Items.OSRS_DRAGON_JAVELIN // SWEEP-RANGED-MELEE (30-11): a worn ballista fires OSRS javelins only.
            n.contains("ogre") && n.contains("bow") -> Items.OGRE_ARROW
            n.contains("bow") && !n.contains("crystal") -> Items.RUNE_ARROW
            else -> null
        }
    }

    private fun dummy(
        world: World,
        tile: Tile,
    ): Npc {
        val npc = Npc(DUMMY_NPC, tile, world)
        npc.respawnOverride = false
        npc.walkRadius = 0
        npc.attr[SWEEP_DUMMY_ATTR] = true
        world.spawn(npc)
        return npc
    }

    private fun bot(
        world: World,
        tile: Tile,
        name: String,
    ): Client {
        val channel =
            EmbeddedChannel(
                object : ChannelOutboundHandlerAdapter() {
                    override fun write(
                        ctx: ChannelHandlerContext,
                        msg: Any,
                        promise: ChannelPromise,
                    ) {
                        ReferenceCountUtil.release(msg)
                        promise.setSuccess()
                    }
                },
            )
        val bot = Client(channel, world)
        bot.loginUsername = name
        bot.username = name
        bot.passwordHash = ""
        bot.uid = gg.rsmod.game.model.PlayerUID(name)
        bot.tile = tile
        bot.gameSystem = GameSystem(channel, world, bot, world.getService(GameService::class.java)!!)
        for (skill in 0..Skills.DUNGEONEERING) bot.skills.setBaseLevel(skill, 99)
        check(world.register(bot)) { "sweep player not registered" }
        bot.login()
        // Never saved: the autosave timer would write a save file for the test player.
        bot.timers.remove(gg.rsmod.game.model.timer.SAVE_TIMER)
        gg.rsmod.plugins.content.mechanics.pvp.BeginnerProtection.forfeit(bot)
        bot.setCurrentLifepoints(BOT_LIFE)
        return bot
    }
}
