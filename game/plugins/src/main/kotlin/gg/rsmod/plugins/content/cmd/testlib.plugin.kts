package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.CommandServerCommands
import gg.rsmod.game.model.Probe
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.content.combat.getCombatTarget
import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers
import gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers

/*
 * N620 TESTBIBLIOTHEEK - command-port commands every test script uses (bash: work\claude-scripts\lib\testlib.sh).
 *
 *   teststate <name>             everything a script needs to know about the player in ONE line (tile + standable, wildy, multi,
 *                                hp/prayer/run, book + active prayers, lock, queues, path, modal, target, inventory, worn, npcs near,
 *                                newest event number)
 *   testevents <name> [since]    the numbered events after <since> (messages, interfaces, sounds, own anim/gfx/hits, denies);
 *                                the first call starts watching the player
 *   testunwatch <name>           stop watching
 *   tally <name>                 everything the player owns, in one line of JSON (HoldingsTally; compare with tools/testlijst/tel.py)
 *   tp <name> <x> <z> [h] [force] safe teleport (testserver only): refuses tiles outside the world (15-11 'tele 4 1' crashed the
 *                                client) and tiles you cannot stand on (14-11 teamtest1 in a rock at 3108,3958) - it names the
 *                                nearest standable tile instead; 'force' skips the stand check
 */

fun who(t: Pawn?): String =
    when (t) {
        null -> "-"
        is Player -> t.username
        is Npc -> "${t.id}#${t.index}"
        else -> "?"
    }

fun findPlayer(a: List<String>): Player? = world.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")

fun stateLine(p: Player): String {
    val w = p.world
    val t = p.tile
    val s = p.skills
    val book = AncientCurses.getBook(p).name.lowercase()
    val active =
        if (RuinousPowers.isBook(p)) {
            RuinousPowers.active(p).joinToString(",") { it.named }
        } else {
            runCatching { Prayer.values().filter { Prayers.isActive(p, it) }.joinToString(",") { it.name } }.getOrDefault("?")
        }
    val internals = Probe.internals(p)
    val inv = p.inventory.rawItems.filterNotNull()
    val invText = inv.groupBy { it.id }.entries.take(30).joinToString(",") { (id, items) -> "$id x${items.sumOf { it.amount }}" }
    val worn = p.equipment.rawItems.mapIndexedNotNull { i, it -> it?.let { "$i:${it.id}" } }.joinToString(",")
    val near =
        ArrayList<Npc>().also { l -> w.npcs.forEach { l += it } }
            .filter { n -> n.tile.height == t.height && n.tile.isWithinRadius(t, 6) && !n.isDead() }
            .sortedBy { it.tile.getDistance(t) }
            .take(6)
            .joinToString(",") { n -> "${n.id}#${n.index}@${n.tile.x},${n.tile.z} hp=${n.getCurrentLifepoints()} t=${who(n.getCombatTarget())}" }
    val seq = if (TestLib.watched(p)) TestLib.events(p, Long.MAX_VALUE).first else -1
    return "tick=${w.currentCycle} ${p.username}@${t.x},${t.z},${t.height} stand=${TestLib.standable(w, t)} wild=${t.getWildernessLevel()} multi=${t.isMulti(w)}" +
        " hp=${p.getCurrentLifepoints()}/${p.getMaximumLifepoints()} pray=${p.getCurrentPrayerPoints()}/${p.getMaximumPrayerPoints()} run=${p.runEnergy.toInt()}" +
        " book=$book prayers=[$active] lock=${internals["lock"]} queues=[${internals["queues"]}] path=[${internals["path"]?.take(80)}]" +
        // N559 D15 (07-12): the skull state, so a scenario can prove the skull is recalculated at respawn.
        " skull=${gg.rsmod.plugins.content.mechanics.pvp.PvpSkull.isSkulled(p)}" +
        " modal=${p.interfaces.getModal()} target=${who(p.getCombatTarget())} familiar=${p.attr[gg.rsmod.plugins.content.skills.summoning.FAMILIAR_ATTR]?.get()?.let { "${it.id}#${it.index}" } ?: "-"} inv=${inv.size}/28 [$invText] worn=[$worn] npcs=[$near] events=$seq"
}

CommandServerCommands.handlers["teststate"] = { _, a ->
    findPlayer(a)?.let { stateLine(it) } ?: "usage: teststate <name> (player not online)"
}

CommandServerCommands.handlers["tally"] = { _, a ->
    findPlayer(a)?.let { HoldingsTally.live(it).json() } ?: "usage: tally <name> (player not online)"
}

fun routeWatch(p: Player, a: List<String>): String {
    val playerTile = p.tile
    val range: Int
    val plan: Probe.RoutePlan
    val liveTarget: () -> Tile?
    when (a.getOrNull(1)) {
        "stop" -> {
            TestLib.stopRoute(p)
            return "ok"
        }
        "npc" -> {
            val index = a.getOrNull(2)?.toIntOrNull() ?: return "err npc index required"
            val npc = if (index in 0 until world.npcs.capacity) world.npcs[index] else null
            if (npc == null || npc.isDead() || npc.tile.height != playerTile.height) return "err npc unavailable"
            range = if (a.getOrNull(3) == "attack") CombatConfigs.getCombatStrategy(p).getAttackRange(p) else 1
            plan = Probe.routePlan(p, npc, range)
            liveTarget = { npc.takeIf { world.npcs[index] === it && !it.isDead() }?.tile }
        }
        "object" -> {
            val x = a.getOrNull(2)?.toIntOrNull() ?: return "err object x required"
            val z = a.getOrNull(3)?.toIntOrNull() ?: return "err object z required"
            val type = a.getOrNull(4)?.toIntOrNull()
            val id = a.getOrNull(5)?.toIntOrNull()
            if (kotlin.math.abs(x - playerTile.x) > 40 || kotlin.math.abs(z - playerTile.z) > 40) return "err object too far"
            val objectType = ObjectType.values.firstOrNull { it.value == type } ?: return "err unknown object shape"
            val obj = world.getObject(Tile(x, z, playerTile.height), objectType)?.takeIf { it.id == id }
                ?: return "err object unavailable"
            range = 1
            plan = Probe.routePlan(p, obj)
            liveTarget = { plan.target }
        }
        else -> return "err expected npc, object or stop"
    }
    val seq = TestLib.events(p, Long.MAX_VALUE).first
    TestLib.watchRoute(p, liveTarget)
    val target = plan.target
    return "route $seq ${world.currentCycle} ${playerTile.x},${playerTile.z},${playerTile.height} " +
        "${target.x},${target.z},${target.height} ${plan.width} ${plan.length} $range ${plan.distance ?: -1}"
}

CommandServerCommands.handlers["testroute"] = { _, a ->
    if (System.getProperty("rsps.testServer") != "true") "err testserver only"
    else findPlayer(a)?.let { routeWatch(it, a) } ?: "err player not online"
}

// `lootkeys <name>` (SALVE-EI-DOOD 07 / DUPE-ECONOMIE-GEREEDSCHAP, 01-12): what each loot key slot of a player holds, read-only, as
// 'lootkeys <name> k<i>[held|-]=id xN,...' - a Deadman PvP death puts the killer's loot in a key, so a dupe/loss count needs it.
CommandServerCommands.handlers["lootkeys"] = { _, a ->
    findPlayer(a)?.let { p ->
        val keys = gg.rsmod.plugins.content.mechanics.pvp.LootKeys
        "lootkeys ${p.username} " + keys.KEY_IDS.indices.joinToString(" ") { i ->
            val held = if (p.inventory.contains(keys.KEY_IDS[i])) "held" else "-"
            "k$i[$held]=" + keys.slotItems(p, i).joinToString(",") { "${it.id} x${it.amount}" }
        }
    } ?: "usage: lootkeys <name> (player not online)"
}

// `skillxp <name>` (OPERATIE FINAL STAP 3, skill-bots 29-11): every skill as index:level/xp - the skillroute runner measures the xp a
// method gives (before/after) without a client.
CommandServerCommands.handlers["skillxp"] = { _, a ->
    findPlayer(a)?.let { p ->
        val s = p.skills
        "skillxp ${p.username} " + (0 until s.maxSkills).joinToString(" ") { i -> "$i:${s.getCurrentLevel(i)}/${s.getMaxLevel(i)}/${s.getCurrentXp(i).toLong()}" }
    } ?: "usage: skillxp <name> (player not online)"
}

// `npcstats <npc index>`: the npc's CURRENT combat levels (attack/strength/defence/magic/ranged) + hp - to prove stat drains (CoX 16-11:
// Elder maul Pulverize -35% Defence, Dinh's bulwark Shield Bash -5%).
// `kill <name>` (CoX breaktest 16-11): a hit of all the player's lifepoints + 10 with no source, as `toabot kill` does - a death that no
// PvP rule blocks (a player's ::damage on a player is refused in guarded areas such as the raids).
// BUGMELDINGEN-OKT-NOV/69 (05-12): put an item in a player's Collection Log as if it dropped (any log page), to photograph how an
// obtained item looks. Testserver only.
CommandServerCommands.handlers["clogadd"] = { _, a ->
    val p = findPlayer(a)
    val item = a.getOrNull(1)?.toIntOrNull()
    when {
        System.getProperty("rsps.testServer") != "true" -> "clogadd: testserver only"
        p == null || item == null -> "usage: clogadd <name> <item id>"
        else -> {
            val fresh = gg.rsmod.plugins.content.quests.tab.CollectionLog.record(p, null, listOf(item to 1))
            "clogadd ${p.username} $item: new=$fresh logged=${gg.rsmod.plugins.content.quests.tab.CollectionLog.entries(p).containsKey(item)}"
        }
    }
}
CommandServerCommands.handlers["kill"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null) "usage: kill <name>" else { p.hit(p.getCurrentLifepoints() + 10); "kill ${p.username}: hit ${p.getCurrentLifepoints() + 10}" }
}
CommandServerCommands.handlers["npcstats"] = { w, a ->
    val n = a.getOrNull(0)?.toIntOrNull()?.let { i -> w.npcs.entries.filterNotNull().firstOrNull { it.index == i } }
    if (n == null) "usage: npcstats <npc index>" else {
        val s = n.stats
        "npc ${n.id}#${n.index} att=${s.getCurrentLevel(0)} str=${s.getCurrentLevel(1)} def=${s.getCurrentLevel(2)} mag=${s.getCurrentLevel(3)} rng=${s.getCurrentLevel(4)} hp=${n.getCurrentLifepoints()}"
    }
}

// `npchp <npc index> <hp>` (DMM-ARMAGEDDON 20-11, owner 'testcommando maken'): sets one npc's CURRENT lifepoints (at most its maximum,
// at least 1) so a fight that matters only at the kill - a 3000-hp breach monster's MvP/loot/DP - can be tested by bots in seconds.
// The npc keeps everything else (breach ledger, attrs); only the test server (rsps.testServer) accepts it.
CommandServerCommands.handlers["npchp"] = { w, a ->
    val n = a.getOrNull(0)?.toIntOrNull()?.let { i -> w.npcs.entries.filterNotNull().firstOrNull { it.index == i } }
    val hp = a.getOrNull(1)?.toIntOrNull()
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "npchp: only on the test server"
    } else if (n == null || hp == null) {
        "usage: npchp <npc index> <hp>"
    } else {
        n.setCurrentLifepoints(hp.coerceIn(1, n.getMaximumLifepoints()))
        "npchp ${n.id}#${n.index}: hp=${n.getCurrentLifepoints()}/${n.getMaximumLifepoints()}"
    }
}

// `petspec <name>` (2-1-2027): the special bar of his pet is full at once (photos for the Store, pet rounds). Only on the test server.
CommandServerCommands.handlers["petspec"] = { w, a ->
    val p = a.getOrNull(0)?.let { w.getPlayerForName(it) }
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "petspec: only on the test server"
    } else if (p == null) {
        "usage: petspec <name>"
    } else {
        gg.rsmod.plugins.content.skills.summoning.BarrowsPets.fillSpecial(p)
        "petspec ${p.username}: full"
    }
}

// `krystask <name> <ASSIGNMENT> <amount>` (N522-10, 01-12): gives a player a Krystilia (wilderness) task through Krystilia.assign, so a
// bot can prove Larran's key / Slayer's enchantment on task kills without rolling her random task list. Only on the test server.
CommandServerCommands.handlers["krystask"] = { w, a ->
    val p = findPlayer(a)
    val name = a.getOrNull(1)?.uppercase()
    val amount = a.getOrNull(2)?.toIntOrNull()
    val ks = gg.rsmod.plugins.content.skills.slayer.Krystilia
    val task = (ks.TASKS + ks.BOSS_TASKS).firstOrNull { it.assignment.name == name }
    val npcId = ks.npcId(w)
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "krystask: only on the test server"
    } else if (p == null || task == null || amount == null || npcId == null) {
        "usage: krystask <name> <SlayerAssignment name, e.g. HELLHOUNDS> <amount>"
    } else {
        // N522-16 (02-12): a boss task needs the 'Like a Boss' unlock (task.available) - the test bot gets it here, like a player who bought it.
        if (task in ks.BOSS_TASKS) p.attr[ks.BOSSES] = true
        val ok = ks.assign(p, task, amount, npcId)
        "krystask ${p.username}: ok=$ok task=${p.attr[gg.rsmod.game.model.attr.SLAYER_ASSIGNMENT]} amount=${p.attr[gg.rsmod.game.model.attr.SLAYER_AMOUNT]} wild=${p.attr[ks.TASK]}"
    }
}

// `npcdel <x> <z> <radius>` (PROJECT48 run 3, 22-11): removes every npc within the radius - leftover aggressive npcs from an
// earlier bot measurement ('I'm already under attack!') spoiled the next one. Only on the test server.
CommandServerCommands.handlers["npcdel"] = { w, a ->
    val x = a.getOrNull(0)?.toIntOrNull()
    val z = a.getOrNull(1)?.toIntOrNull()
    val r = a.getOrNull(2)?.toIntOrNull() ?: 8
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "npcdel: only on the test server"
    } else if (x == null || z == null) {
        "usage: npcdel <x> <z> [radius]"
    } else {
        val gone = w.npcs.entries.filterNotNull().filter { Math.abs(it.tile.x - x) <= r && Math.abs(it.tile.z - z) <= r }
        gone.forEach { w.remove(it) }
        "npcdel: removed ${gone.size} npc(s) ${gone.joinToString(" ") { "${it.id}#${it.index}" }}"
    }
}

CommandServerCommands.handlers["testevents"] = { _, a ->
    val p = findPlayer(a)
    if (p == null) {
        "usage: testevents <name> [since] (player not online)"
    } else {
        val (seq, lines) = TestLib.events(p, a.getOrNull(1)?.toLongOrNull() ?: 0L)
        "events=$seq" + lines.joinToString("") { " || $it" }
    }
}

CommandServerCommands.handlers["testunwatch"] = { _, a ->
    val p = findPlayer(a)
    if (p == null) "usage: testunwatch <name>" else { TestLib.unwatch(p); "not watching ${p.username}" }
}

// `droproll <name> <npc id> [n=1000]` (N620/N614): rolls the npc's REAL registered kill table n times for that player (rate 1.0, nothing
// spawned) and lists per item: count of drops, total amount and 1/x - to check a table against the wiki in seconds instead of killing.
CommandServerCommands.handlers["droproll"] = { _, a ->
    val p = findPlayer(a)
    val npcId = a.getOrNull(1)?.toIntOrNull()
    val n = (a.getOrNull(2)?.toIntOrNull() ?: 1000).coerceIn(1, 200_000)
    if (p == null || npcId == null) {
        "usage: droproll <name> <npc id> [n]"
    } else if (!gg.rsmod.plugins.content.drops.DropTableFactory.hasTable(npcId)) {
        "droproll: no kill table registered for npc $npcId"
    } else {
        val hits = HashMap<Int, Int>()
        val amounts = HashMap<Int, Long>()
        // 4th arg 'kill' (DMM-ARMAGEDDON 02 bot-test): roll at the player's real kill rate (Armageddon bracket + trinkets), not the bare table.
        val rate = if (a.getOrNull(3) == "kill") gg.rsmod.plugins.content.drops.DropTableFactory.killRate(p, npcId = npcId) else 1.0
        repeat(n) {
            gg.rsmod.plugins.content.drops.DropTableFactory.getDrop(p, npcId, rate = rate)?.forEach { item ->
                hits.merge(item.id, 1, Int::plus)
                amounts.merge(item.id, item.amount.toLong(), Long::plus)
            }
        }
        val defs = p.world.definitions
        "droproll npc $npcId x$n rate=$rate: " + hits.entries.sortedByDescending { it.value }.joinToString(" | ") { (id, c) ->
            val name = runCatching { defs.get(gg.rsmod.game.fs.def.ItemDef::class.java, id).name }.getOrDefault("?")
            "$id $name ${c}x (1/${"%.1f".format(n.toDouble() / c)}) amt=${amounts[id]}"
        }
    }
}

// `sigilroll <name> [n=100000]` (PROJECT48 S26): rolls the Deadman-only sigil table (SigilDrops.rollGlobalTable, what every kill
// rolls) n times for that player and counts per tier - with and without the Sigil of Prosperity (x1.2) in seconds instead of 600 kills.
CommandServerCommands.handlers["sigilroll"] = { _, a ->
    val p = findPlayer(a)
    val n = (a.getOrNull(1)?.toIntOrNull() ?: 100_000).coerceIn(1, 1_000_000)
    if (p == null) {
        "usage: sigilroll <name> [n]"
    } else {
        val tiers = IntArray(4)
        repeat(n) {
            gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilDrops.rollGlobalTable(p, 0)?.let { item ->
                val s = gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.values().firstOrNull { it.unattunedId == item.id }
                if (s != null) tiers[s.tier]++
            }
        }
        "sigilroll x$n: " + (1..3).joinToString(" | ") { t -> "tier $t ${tiers[t]}x (1/${"%.1f".format(n.toDouble() / maxOf(1, tiers[t]))})" }
    }
}

// `sigilgather <name> [n=100000]` (ONTBREKEND 25): the same count for the gathering roll (SigilDrops.gatherRoll, every log/ore/fish/catch).
CommandServerCommands.handlers["sigilgather"] = { _, a ->
    val p = findPlayer(a)
    val n = (a.getOrNull(1)?.toIntOrNull() ?: 100_000).coerceIn(1, 1_000_000)
    if (p == null) {
        "usage: sigilgather <name> [n]"
    } else {
        val tiers = IntArray(4)
        repeat(n) { gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilDrops.gatherRoll(p)?.let { tiers[it.tier]++ } }
        "sigilgather x$n: " + (1..3).joinToString(" | ") { t -> "tier $t ${tiers[t]}x (1/${"%.1f".format(n.toDouble() / maxOf(1, tiers[t]))})" }
    }
}

// `pcwin <name>` (PROJECT48 S61): ends the Pest Control game this player is in as a WIN with a full activity bar, through the real
// PestControlGame.end -> PestControlHandler.pay (points incl. the Sigil of Hoarding x1.5) - no need to kill 4 portals with a bot.
CommandServerCommands.handlers["pcwin"] = { _, a ->
    val p = findPlayer(a)
    val game = p?.let { gg.rsmod.plugins.content.activity.pest_control.PestControlHandler.gameOf(it) }
    if (p == null || game == null) "usage: pcwin <name> (player must be inside a running Pest Control game: board + pcstart)" else {
        p.attr[gg.rsmod.plugins.content.activity.pest_control.PestControlHandler.ACTIVITY_ATTR] = gg.rsmod.plugins.content.activity.pest_control.PC_ACTIVITY_FULL
        game.end(true, reason = "pcwin test command")
        "pcwin ${p.username}: game ended as a win"
    }
}

// `dropview <name> <source key>` (N620): opens the Drop Viewer straight on one source (key = '<name lowercase>|<level>', spaces as _,
// e.g. nechryael|115) - a screenshot of one table without clicking through the list.
CommandServerCommands.handlers["dropview"] = { _, a ->
    val p = findPlayer(a)
    val key = a.getOrNull(1)?.replace("_", " ")
    if (p == null || key == null) "usage: dropview <name> <source name or key, e.g. nechryael>" else {
        // 15-11: the key's level is OUR npc level (not the wiki's) - match the exact key, else the first key starting with the name.
        val all = gg.rsmod.plugins.content.quests.tab.DropSources.all(p)
        // keys are 'npc:<id>' / 'barrows' / the ToA page; the shown name is Source.name -> exact key, else exact name, else name contains
        val hit = all.firstOrNull { it.key == key } ?: all.firstOrNull { it.name.equals(key, true) }
            ?: all.firstOrNull { it.name.contains(key, true) }
        if (hit == null) "dropview: no source matching '$key'" else {
            gg.rsmod.plugins.content.quests.tab.DropViewer.open(p, hit.key)
            "dropview ${p.username} -> ${hit.key}"
        }
    }
}

// `dropplaces <name>` (AUDIT-2612): every Drop Viewer source without a place, or whose place the world map doesn't show ("Show on map" does nothing).
CommandServerCommands.handlers["dropplaces"] = { w, a ->
    val p = findPlayer(a)
    if (p == null) "usage: dropplaces <name>" else {
        val all = gg.rsmod.plugins.content.quests.tab.DropSources.all(p)
        val bad = all.mapNotNull { source ->
            val place = gg.rsmod.plugins.content.quests.tab.DropViewerPlaces.of(w, source)
            val tile = place?.let { gg.rsmod.plugins.content.quests.tab.DropViewerPlaces.mapTile(w, source, it) }
            when {
                tile == null -> "${source.group}:${source.key}:${source.name} NOPLACE"
                gg.rsmod.plugins.content.quests.tab.WorldMapAreas.visible(w, tile) == null -> "${source.group}:${source.key}:${source.name} OFFMAP ${tile.x},${tile.z},${tile.height}"
                else -> null
            }
        }
        "dropplaces: ${bad.size} of ${all.size}: " + bad.joinToString("; ")
    }
}

/**
 * PROJECT48 scenario aid: `opfoe <name>` attacks the quest foe that was spawned FOR this player (QuestFights.active) through the real npc
 * attack handler. Answers "foe done" once no foe has been active for 6 ticks (the next foe of a chain appears at once, a dying one is skipped), so a
 * ZOLANG loop `reply:foe done` kills a whole chain, even when ambient npcs of the same id stand nearby.
 */
val opfoeIdleSince = HashMap<String, Int>()
CommandServerCommands.handlers["opfoe"] = { w, a ->
    val p = findPlayer(a) as? gg.rsmod.game.model.entity.Client
    if (p == null) {
        "usage: opfoe <name> (a bot made with botlogin)"
    } else {
        val foe = gg.rsmod.plugins.content.quests.foundation.QuestFights.active(p)
        if (foe == null) {
            val since = opfoeIdleSince.getOrPut(p.username) { w.currentCycle }
            if (w.currentCycle - since >= 6) {
                opfoeIdleSince.remove(p.username)
                "foe done"
            } else {
                "waiting for the next foe"
            }
        } else {
            opfoeIdleSince.remove(p.username)
            // ::god does not work for bots (not a team account): keep the bot alive in long boss chains by topping up its hitpoints.
            if (p.getCurrentLifepoints() < 60) p.setCurrentLifepoints(p.getMaximumLifepoints())
            if (p.gameSystem.inject(gg.rsmod.game.message.impl.OpNpc2Message(foe.index, 0))) "attacking foe ${foe.id}#${foe.index}" else "no handler"
        }
    }
}

/** PROJECT48 test aid: `tomecharge <name> <tome item id> <charges>` puts a tome with that many charges into the worn shield slot. */
CommandServerCommands.handlers["tomecharge"] = { w, a ->
    val p = findPlayer(a)
    val id = a.getOrNull(1)?.toIntOrNull()
    val charges = a.getOrNull(2)?.toIntOrNull()
    when {
        System.getProperty("rsps.testServer") != "true" -> "tomecharge: testserver only"
        p == null || id == null || charges == null -> "usage: tomecharge <name> <tome id> <charges>"
        gg.rsmod.plugins.content.items.osrs.Tomes.tomeFor(id) == null -> "tomecharge: item $id is not a tome"
        else -> {
            val tome = gg.rsmod.plugins.content.items.osrs.Tomes.withCharges(gg.rsmod.game.model.item.Item(id), charges)
            p.equipment[gg.rsmod.plugins.api.EquipmentType.SHIELD.id] = tome
            "tomecharge ${p.username}: tome ${tome.id} with ${gg.rsmod.plugins.content.items.osrs.Tomes.charges(tome)} charges worn"
        }
    }
}

/**
 * PROJECT48 scenario aid: `tpnpc <name> <npc id> <x> <z> [height]` puts the bot on a free tile NEXT to the npc of that id nearest to
 * (x, z) from which the npc can be walked to (a post inside a building or behind a wall made every "talk to" step fail with
 * "I can't reach that!" when the script's own tile was on the wrong side of a wall).
 */
CommandServerCommands.handlers["tpnpc"] = { w, a ->
    val p = findPlayer(a)
    val id = a.getOrNull(1)?.toIntOrNull()
    val x = a.getOrNull(2)?.toIntOrNull()
    val z = a.getOrNull(3)?.toIntOrNull()
    val h = a.getOrNull(4)?.toIntOrNull() ?: 0
    when {
        System.getProperty("rsps.testServer") != "true" -> "tpnpc: testserver only"
        p == null || id == null || x == null || z == null -> "usage: tpnpc <name> <npc id> <x> <z> [height]"
        else -> {
            val centre = Tile(x, z, h)
            val npc = w.npcs.entries.filterNotNull().filter { it.id == id && it.tile.height == h && it.tile.getDistance(centre) <= 40 }.minByOrNull { it.tile.getDistance(centre) }
            if (npc == null) {
                "tpnpc: no npc $id within 40 tiles of $x,$z,$h"
            } else {
                val dirs =
                    listOf(
                        Triple(0, 1, gg.rsmod.game.model.Direction.SOUTH),
                        Triple(0, -1, gg.rsmod.game.model.Direction.NORTH),
                        Triple(1, 0, gg.rsmod.game.model.Direction.WEST),
                        Triple(-1, 0, gg.rsmod.game.model.Direction.EAST),
                    )
                val spot =
                    dirs.map { (dx, dz, toward) -> npc.tile.transform(dx, dz) to toward }
                        .firstOrNull { (t, toward) -> TestLib.standable(w, t) && w.collision.canTraverse(tile = t, direction = toward, projectile = false, water = false) }
                if (spot == null) {
                    "tpnpc: no tile next to npc $id at ${npc.tile.x},${npc.tile.z} can walk to it"
                } else {
                    p.moveTo(spot.first)
                    TestLib.add(p, "tpnpc ${spot.first.x},${spot.first.z},${spot.first.height}")
                    "tpnpc ${p.username} -> ${spot.first.x},${spot.first.z},${spot.first.height} (npc $id at ${npc.tile.x},${npc.tile.z})"
                }
            }
        }
    }
}

CommandServerCommands.handlers["tp"] = { w, a ->
    val p = findPlayer(a)
    val n = a.drop(1).filter { it != "force" }.map { it.toIntOrNull() }
    val force = "force" in a
    when {
        System.getProperty("rsps.testServer") != "true" -> "tp: testserver only (live: lc.sh teleport)"
        p == null || n.size < 2 || n.any { it == null } -> "usage: tp <name> <x> <z> [height] [force]"
        !TestLib.inWorld(n[0]!!, n[1]!!, n.getOrNull(2) ?: 0) -> "REFUSED tp ${n.joinToString(",")}: outside the world (check the script's variables)"
        else -> {
            val target = Tile(n[0]!!, n[1]!!, n.getOrNull(2) ?: 0)
            if (!force && !TestLib.mapped(w, target)) {
                "REFUSED tp ${target.x},${target.z},${target.height}: no map loaded there (check the script's variables)"
            } else if (!force && !TestLib.standable(w, target)) {
                val alt = TestLib.nearestStandable(w, target)
                "REFUSED tp ${target.x},${target.z},${target.height}: cannot stand there" + (alt?.let { " - nearest standable ${it.x},${it.z},${it.height}" } ?: " - nothing standable within 6")
            } else {
                p.moveTo(target)
                gg.rsmod.plugins.content.diaries.Diaries.staffMoved(p) // DIARY-MELDING-TELEPORT
                // N620/12: a teleport rebuilds the map; a bot sends no MapBuildComplete, so the tp sets its tolerance clock itself.
                p.attr[gg.rsmod.game.model.attr.LAST_MAP_BUILD_TIME] = w.currentCycle
                TestLib.add(p, "tp ${target.x},${target.z},${target.height}")
                // LESSEN-HULPMIDDELEN (1) TEGELCHECK (30-11, Dharok OP de sarcofaag gespawnd = proeffout 'no route'): met force zegt tp
                // zelf dat de doeltegel geblokkeerd is (clipmap) of geen kaart heeft, met de dichtstbijzijnde staanbare tegel erbij.
                val warn =
                    when {
                        !force -> ""
                        !TestLib.mapped(w, target) -> " WARN tegelcheck: geen kaart geladen op de doeltegel"
                        !TestLib.standable(w, target) ->
                            " WARN tegelcheck: doeltegel GEBLOKKEERD (clipmap) - een ::npc hier staat vast" +
                                (TestLib.nearestStandable(w, target)?.let { " - dichtstbij staanbaar ${it.x},${it.z},${it.height}" } ?: "")
                        else -> ""
                    }
                "tp ${p.username} -> ${target.x},${target.z},${target.height}$warn"
            }
        }
    }
}
