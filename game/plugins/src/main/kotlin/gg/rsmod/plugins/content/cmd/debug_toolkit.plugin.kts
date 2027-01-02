package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.Server.Companion.logger
import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.api.ext.TestOptions
import gg.rsmod.plugins.api.ext.isMulti
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.combat.getCombatTarget
import java.io.File
import java.time.LocalDateTime

/*
 * Debug toolkit, in-game side (owner 2026-09-28; manual for every agent: C:\RSPS\TRACES.md).
 *
 *   traces            on/off for everything (server categories, avtrace, breachtrace, and the client via C:\RSPS\trace.on)
 *   traces on|off     explicit
 *   traces status     which categories are on
 *   traces <cat>      one category on/off (input msg interface interact item combat npcpath var plugin tick)
 *   problems          the last PROBLEM lines in the chatbox
 *   rendertest        render A/B switches in your own client (OpenGL): "rendertest cull off" draws back faces too,
 *                     "rendertest alpha on" lets translucent faces write depth again as the 667 client did (since
 *                     2026-10-01 they do not: they hid parts of pets / translucent gear by camera angle), "rendertest reset"
 *                     (also on every login). If a missing part comes back or goes away with a switch, that mechanism hides it.
 *                     The client's [modeltrace] lines (built npc/player/loc models, hiding frames) need the traces on.
 *   bug <text>        a bug report in C:\RSPS\bugs\ (position, surroundings, inventory, equipment, the last traced lines of
 *                     the server and the client) - the owner types what went wrong, the agent reads the file
 *
 * While the traces are on, every PROBLEM line also appears live in the chat of whoever turned them on (red, rate-limited).
 */

val liveViewers: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
val lastShown = java.util.concurrent.ConcurrentHashMap<String, Long>()
val sending = ThreadLocal.withInitial { false }

fun showLive(line: String) {
    if (liveViewers.isEmpty() || sending.get()) return
    // The same problem at most once per 10 seconds, so a repeating fault does not flood the chat.
    val key = line.replace(Regex("\\d+"), "#").take(120)
    val now = System.currentTimeMillis()
    val last = lastShown[key]
    if (last != null && now - last < 10_000) return
    lastShown[key] = now
    if (lastShown.size > 2000) lastShown.clear()
    val text = "<col=ff3030>[!] " + line.replace("PROBLEM", "").replace(Regex("\\s+"), " ").trim().take(170) + "</col>"
    sending.set(true)
    try {
        liveViewers.forEach { name -> world.getPlayerForName(name)?.message(text) }
    } finally {
        sending.set(false)
    }
}

Trace.onProblem = { line -> showLive(line) }

/*
 * Tick invariants (debug toolkit phase 2), every INVARIANT_EVERY ticks while the traces are on, around online players only:
 * a player or a walking 1x1 npc that cannot step in any of the four directions is stuck (spawned/knocked/teleported into
 * scenery - ROOT_CAUSES #25, #42, #50, #77, #78); an npc alive with hitpoints outside 0..max. Each case is reported once.
 */
val INVARIANT_EVERY = 5
val LOCK_STUCK_TICKS = 50
val lockSince = java.util.concurrent.ConcurrentHashMap<String, Int>()
val reportedInvariants: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
val CARDINALS = listOf(gg.rsmod.game.model.Direction.NORTH, gg.rsmod.game.model.Direction.EAST, gg.rsmod.game.model.Direction.SOUTH, gg.rsmod.game.model.Direction.WEST)

// N636 18-11: a swimmer (npc def walkMask 0x4: the river ducks) moves on water tiles only - checking it as a land walker reported every
// swimming duck as 'stuck' while it swam (bot sample 18-11 03:5x: ducks 46/2693 moved 3-4 tiles in 25 s). [water] = test as a swimmer.
fun stuck(tile: gg.rsmod.game.model.Tile, water: Boolean = false): Boolean = CARDINALS.none { world.collision.canTraverse(tile = tile, direction = it, projectile = false, water = water) }

fun reportOnce(
    key: String,
    cat: Trace.Cat,
    text: () -> String,
) {
    if (reportedInvariants.size > 50_000) reportedInvariants.clear()
    if (reportedInvariants.add(key)) Trace.problem(cat) { text() }
}

/*
 * Phase 5 economy ledger (debug toolkit): every tick while the traces are on, each real player's inventory + equipment + bank
 * is compared with the previous tick. Every change is an `[trace:item] ledger` line with the click that caused it. A net
 * change of the total (all three together) during an action that only moves items (bank deposit/withdraw, wield/remove) is a
 * PROBLEM: something was duplicated or lost (ROOT_CAUSES #6, #52, #56).
 */
val ledger = java.util.concurrent.ConcurrentHashMap<String, Map<Int, Long>>()
val NEUTRAL_INTERFACES = setOf(762, 763, 11, 387, 670, 667) // bank, bank inventory, deposit box, equipment, equipment stats

fun totals(p: Player): Map<Int, Long> {
    val m = HashMap<Int, Long>()
    listOf(p.inventory, p.equipment, p.bank).forEach { c -> c.rawItems.forEach { it?.let { item -> m.merge(item.id, item.amount.toLong(), Long::plus) } } }
    return m
}

on_world_init {
    world.queue {
        while (true) {
            wait(1)
            if (!Trace.enabled(Trace.Cat.ITEM)) {
                if (ledger.isNotEmpty()) ledger.clear()
                continue
            }
            runCatching {
                world.players.forEach { p ->
                    if (p.username.startsWith("Sweep") || p.username.startsWith("Breachsim")) return@forEach
                    val now = totals(p)
                    val before = ledger.put(p.username, now) ?: return@forEach
                    if (before == now) return@forEach
                    val changes = (before.keys + now.keys).mapNotNull { id -> val d = (now[id] ?: 0L) - (before[id] ?: 0L); if (d != 0L) id to d else null }
                    if (changes.isEmpty()) return@forEach
                    val action = (p as? gg.rsmod.game.model.entity.Client)?.gameSystem?.lastAction ?: "-"
                    Trace.log(Trace.Cat.ITEM) { "ledger ${p.username} ${changes.joinToString(" ") { (id, d) -> "${if (d > 0) "+" else ""}$d x$id" }} after $action" }
                    val neutral = Regex("""IfButton\w*\(.*?hash=(\d+)""").find(action)?.groupValues?.get(1)?.toIntOrNull()?.let { (it shr 16) in NEUTRAL_INTERFACES } == true ||
                        action.startsWith("OpHeld") && (action.contains("option=2") || action.contains("Wield") || action.contains("Wear"))
                    if (neutral) {
                        Trace.problem(Trace.Cat.ITEM) { "items appeared or vanished during a move-only action: ${p.username} ${changes.joinToString(" ") { (id, d) -> "${if (d > 0) "+" else ""}$d x$id" }} after $action (dupe or loss?)" }
                    }
                }
            }.onFailure { Trace.crash("economy ledger", it) }
        }
    }
}

on_world_init {
    world.queue {
        while (true) {
            wait(INVARIANT_EVERY)
            if (!Trace.anyOn()) continue
            runCatching {
                val players = mutableListOf<Player>()
                world.players.forEach { players += it }
                players.forEach { p ->
                    // A lock that outlives any real action (cutscenes, agility, deaths take seconds, not half a minute):
                    // the player can no longer click anything - an action that never unlocked (a thrown plugin, a lost queue).
                    val since = lockSince[p.username]
                    if (p.lock == gg.rsmod.game.model.LockState.NONE) {
                        lockSince.remove(p.username)
                    } else if (since == null) {
                        lockSince[p.username] = world.currentCycle
                    } else if (world.currentCycle - since > LOCK_STUCK_TICKS) {
                        reportOnce("lock:${p.username}:$since", Trace.Cat.INPUT) {
                            "${p.username} has been locked (${p.lock}) for ${world.currentCycle - since} ticks - cannot act; last click: ${(p as? gg.rsmod.game.model.entity.Client)?.gameSystem?.lastAction}"
                        }
                    }
                    if (stuck(p.tile)) {
                        reportOnce("p:${p.username}:${p.tile}", Trace.Cat.NPCPATH) { "stuck: ${p.username} at ${p.tile.x},${p.tile.z},${p.tile.height} cannot step north, east, south or west" }
                    }
                }
                if (players.isEmpty()) return@runCatching
                world.npcs.forEach { n ->
                    if (n.isDead() || players.none { it.tile.height == n.tile.height && it.tile.isWithinRadius(n.tile, 20) }) return@forEach
                    if (n.getSize() == 1 && n.walkRadius > 0 && stuck(n.tile, water = (runCatching { n.def.walkMask }.getOrDefault(0) and 0x4) != 0)) {
                        reportOnce("n:${n.index}:${n.tile}", Trace.Cat.NPCPATH) { "stuck: npc ${n.id} '${runCatching { n.def.name }.getOrDefault("?")}' #${n.index} at ${n.tile.x},${n.tile.z},${n.tile.height} cannot step in any direction (spawned or moved into scenery)" }
                    }
                    val hp = n.getCurrentLifepoints()
                    if ((hp < 0 || hp > n.getMaximumLifepoints()) && n.attr[Sweeps.SWEEP_DUMMY_ATTR] != true) {
                        reportOnce("hp:${n.index}:$hp", Trace.Cat.COMBAT) { "npc ${n.id} #${n.index} has hitpoints $hp outside 0..${n.getMaximumLifepoints()}" }
                    }
                }
            }.onFailure { Trace.crash("tick invariants", it) }
        }
    }
}

on_command("traces", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    val first = args.getOrNull(0)?.lowercase()
    when {
        first == "gear" -> player.message(gg.rsmod.plugins.content.cmd.conformance.GearTraceCommand.run(player, args.drop(1)))
        first == "status" -> player.message("Traces: ${Trace.status()}")
        first != null && first != "on" && first != "off" -> {
            val cat = Trace.Cat.values().firstOrNull { it.key == first }
            if (cat == null) {
                player.message("Unknown trace '$first'. Categories: ${Trace.Cat.values().joinToString(" ") { it.key }}, or on / off / status.")
            } else {
                val value = args.getOrNull(1)?.lowercase()?.let { it == "on" } ?: !Trace.enabled(cat)
                Trace.set(cat, value)
                player.message("Trace ${cat.key} is now ${if (value) "on" else "off"}: ${cat.what}.")
            }
        }
        else -> {
            val value = if (first == null) !Trace.anyOn() else first == "on"
            Trace.setAll(value)
            if (value) liveViewers.add(player.username) else liveViewers.remove(player.username)
            player.message(
                if (value) {
                    "<col=178000>All traces are ON</col> (server now; the client picks them up at its next start). Problems show here in red. Type bug <what went wrong> to save a report."
                } else {
                    "All traces are OFF."
                },
            )
        }
    }
}

/*
 * Phase 3: `scan` checks the whole loaded world without playing (WorldScan: census, npc spawns/combat/BAS, attack-table and
 * sound-table ids, worn item models) and writes C:\RSPS\bugs\scan-<stamp>.txt. At boot too when C:\RSPS\scan.on exists (one-shot).
 */
on_command("scan", Privilege.ADMIN_POWER) {
    player.message("World scan running in the background... (read-only; the game keeps running)")
    val name = player.username
    // Off the game thread (WorldScan.runInBackground: it stalled a boot tick for 7.7 s); the reply comes back on the game thread.
    WorldScan.runInBackground(world) { result ->
        world.getPlayerForName(name)?.message(
            result.getOrNull()?.let { "<col=178000>World scan done:</col> ${it.readLines().getOrNull(1) ?: ""} - ${it.name}" } ?: "World scan failed - see C:\\RSPS\\bugs\\crashes-*.log",
        )
    }
}

/*
 * Phase 4: `sweep weapons|spells|familiars|npcs [from] [count] [...]` and `sweep stop` (Sweeps.kt). Stand in an empty
 * single-way field: a headless test player runs next to you and writes C:\RSPS\bugs\sweep-<what>-<stamp>.txt.
 */
on_command("sweep", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs().toList()
    val what = args.getOrNull(0)?.lowercase()
    when (what) {
        null -> player.message("sweep weapons [from] [count] [pvp] | spells | familiars [from] [count] | npcs [from] [count] [name] | dialogues [from] [count] | drops | stop")
        "stop" -> {
            Sweeps.stop()
            player.message("The running sweep stops after its current entry.")
        }
        else -> Sweeps.start(world, player, what, args.drop(1))
    }
}

/*
 * P8 conformance suite (conformance\Conformance.kt, catalogue C:\RSPS\docs\conformance_catalogue.md): `conform summoning
 * [name]` and `conform stop`. Measures everything per tick against the donor references; report in C:\RSPS\bugs\conformance\.
 */
on_command("conform", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs().toList()
    when (val domain = args.getOrNull(0)?.lowercase()) {
        null -> player.message("conform summoning|curses|equipment|combat|hud|systems|deadman|traversal|quests [name] | stop")
        "stop" -> {
            gg.rsmod.plugins.content.cmd.conformance.Conformance.stopRequested = true
            player.message("The conformance run stops after its current entry.")
        }
        else -> gg.rsmod.plugins.content.cmd.conformance.Conformance.start(world, player, domain, args.drop(1))
    }
}

// The same from the command port (tools\conformance\Send-GameCommand.ps1 conform summoning), for agents.
gg.rsmod.game.CommandServerCommands.handlers["conform"] = { w, a -> gg.rsmod.plugins.content.cmd.conformance.Conformance.command(w, a) }

// Agent driving its own logged-in client from the command port (tools\conformance\Send-GameCommand.ps1, token required; the
// developer console often will not close again - tools\live\Con3.ps1): `oploc <name> <slot 1-5> <id> <x> <z>` clicks a loc option
// for that player through the real handler path (his client draws the real movement), `as <name> <command...>` runs an in-game
// command as him. Owner priority #1 2026-10-03: obstacles are verified in the agent's own client.
gg.rsmod.game.CommandServerCommands.handlers["oploc"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val slot = a.getOrNull(1)?.toIntOrNull()
    val id = a.getOrNull(2)?.toIntOrNull()
    val x = a.getOrNull(3)?.toIntOrNull()
    val z = a.getOrNull(4)?.toIntOrNull()
    // N620/19 (06-12): only click a loc that is really there - before, a wrong tile still answered "clicked" and a scenario
    // believed it had clicked (Rimmington portal, 20 wrong tiles all "clicked").
    val there =
        if (p == null || id == null || x == null || z == null) {
            false
        } else {
            val tile = gg.rsmod.game.model.Tile(x, z, p.tile.height)
            w.chunks.get(tile, createIfNeeded = false)
                ?.getEntities<GameObject>(tile, gg.rsmod.game.model.EntityType.STATIC_OBJECT, gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT)
                ?.any { it.id == id && it.tile.sameAs(tile) } == true
        }
    if (p == null || slot == null || id == null || x == null || z == null) {
        "usage: oploc <name> <slot> <id> <x> <z>"
    } else if (!there) {
        "no loc $id at $x,$z,${p.tile.height} - nothing clicked"
    } else {
        val msg =
            when (slot) {
                1 -> gg.rsmod.game.message.impl.OpLoc1Message(0, x, id, z)
                2 -> gg.rsmod.game.message.impl.OpLoc2Message(id, x, z, 0)
                3 -> gg.rsmod.game.message.impl.OpLoc3Message(id, x, z, 0)
                4 -> gg.rsmod.game.message.impl.OpLoc4Message(id, x, z, 0)
                else -> gg.rsmod.game.message.impl.OpLoc5Message(id, x, z, 0)
            }
        if (p.gameSystem.inject(msg)) "clicked option $slot of $id at $x,$z for ${p.username} (at ${p.tile.x},${p.tile.z},${p.tile.height})" else "no handler"
    }
}
/** A slot number, or `i<item id>` for the first slot holding that item (quest bots: the slots shift during a route). */
fun slotArg(
    p: gg.rsmod.game.model.entity.Client?,
    text: String?,
): Int? {
    if (text == null || !text.startsWith("i")) return text?.toIntOrNull()
    val item = text.drop(1).toIntOrNull() ?: return null
    return p?.inventory?.rawItems?.indexOfFirst { it?.id == item }?.takeIf { it >= 0 }
}

// `fcjoin <player> <owner>` (test server, bots): into the owner's friends chat, which the owner gets when he has none (Ring of seeking 2-1).
gg.rsmod.game.CommandServerCommands.handlers["fcjoin"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0) ?: "")
    val owner = w.getPlayerForName(a.getOrNull(1) ?: "")
    if (p == null || owner == null) "usage: fcjoin <player online> <owner online>"
    else {
        if (w.friendsChat.channelOwnedBy(owner.username) == null) w.friendsChat.setPrefix(owner, owner.username)
        "fcjoin: ${w.friendsChat.joinWithMessages(p, owner.username)}"
    }
}

// `oplocitem <name> <inventory slot> <loc id> <x> <z>`: uses the item in that inventory slot on a loc through the real
// OpLocT handler path (2026-10-29: the Warriors' Guild animator checked in the agent's own client).
gg.rsmod.game.CommandServerCommands.handlers["oplocitem"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val slot = slotArg(p, a.getOrNull(1))
    val id = a.getOrNull(2)?.toIntOrNull()
    val x = a.getOrNull(3)?.toIntOrNull()
    val z = a.getOrNull(4)?.toIntOrNull()
    val item = slot?.let { p?.inventory?.get(it)?.id }
    if (p == null || slot == null || id == null || x == null || z == null || item == null) {
        "usage: oplocitem <name> <inventory slot with an item> <loc id> <x> <z>"
    } else {
        // The 667 inventory is interface 679 (component 0), as the client sends it.
        val msg = gg.rsmod.game.message.impl.OpLocTMessage((679 shl 16), slot, item, x, z, id, 0)
        if (p.gameSystem.inject(msg)) "used item $item (slot $slot) on $id at $x,$z for ${p.username}" else "no handler"
    }
}
// `opspellloc <name> <spell interface> <spell component> <loc id> <x> <z>` (AUDIT-2612): cast a spell on an object, e.g. the Charge Orb
// spells on an obelisk, through the real OpLocT route.
gg.rsmod.game.CommandServerCommands.handlers["opspellloc"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val n = a.drop(1).map { it.toIntOrNull() }
    if (p == null || n.size != 5 || n.any { it == null }) "usage: opspellloc <name> <spell interface> <spell component> <loc id> <x> <z>"
    else {
        val msg = gg.rsmod.game.message.impl.OpLocTMessage((n[0]!! shl 16) or n[1]!!, -1, -1, n[3]!!, n[4]!!, n[2]!!, 0)
        if (p.gameSystem.inject(msg)) "cast ${n[0]}:${n[1]} on ${n[2]} at ${n[3]},${n[4]} for ${p.username}" else "no handler"
    }
}
// `findloc <name> <loc id> [radius]`: where the locs with that id stand around the player (agent client checks).
// `clipmap <x> <z> <height> [radius]` (N462 vault-chest route): one row per z (north first); per tile a hex digit of the open
// cardinal steps (N=1 E=2 S=4 W=8; 'F' = free, '0' = shut in).
gg.rsmod.game.CommandServerCommands.handlers["clipmap"] = { w, a ->
    val x = a.getOrNull(0)?.toIntOrNull()
    val z = a.getOrNull(1)?.toIntOrNull()
    val h = a.getOrNull(2)?.toIntOrNull() ?: 0
    val r = (a.getOrNull(3)?.toIntOrNull() ?: 6).coerceIn(1, 20)
    if (x == null || z == null) "usage: clipmap <x> <z> <height> [radius] [proj]" else {
        val dirs = listOf(gg.rsmod.game.model.Direction.NORTH, gg.rsmod.game.model.Direction.EAST, gg.rsmod.game.model.Direction.SOUTH, gg.rsmod.game.model.Direction.WEST)
        val rows = (z + r downTo z - r).map { tz ->
            "$tz " + (x - r..x + r).joinToString("") { tx ->
                val t = gg.rsmod.game.model.Tile(tx, tz, h)
                var m = 0
                dirs.forEachIndexed { i, d -> if (w.collision.canTraverse(tile = t, direction = d, projectile = a.getOrNull(4) == "proj", water = false)) m = m or (1 shl i) }
                Integer.toHexString(m).uppercase()
            }
        }
        "clipmap x=${x - r}..${x + r}: " + rows.joinToString(" | ")
    }
}
gg.rsmod.game.CommandServerCommands.handlers["findloc"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val id = a.getOrNull(1)?.toIntOrNull()
    val r = a.getOrNull(2)?.toIntOrNull() ?: 15
    if (p == null || id == null) {
        "usage: findloc <name> <loc id> [radius]"
    } else {
        val found = ArrayList<String>()
        for (dx in -r..r) for (dz in -r..r) {
            val t = p.tile.transform(dx, dz)
            w.chunks.get(t, createIfNeeded = false)
                ?.getEntities<gg.rsmod.game.model.entity.GameObject>(t, gg.rsmod.game.model.EntityType.STATIC_OBJECT, gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT)
                ?.filter { it.id == id }?.forEach { found += "${it.tile.x},${it.tile.z},${it.tile.height} type=${it.type} rot=${it.rot}" }
        }
        "loc $id near ${p.tile.x},${p.tile.z}: ${found.joinToString("; ").ifEmpty { "none" }}"
    }
}
// `locsat x z h [x2 z2]` (nachtrun 27-11, Mahogany Homes): every object on a tile (or box) - id, name, type, rot, static/dynamic.
gg.rsmod.game.CommandServerCommands.handlers["locsat"] = { w, a ->
    val n = a.mapNotNull { it.toIntOrNull() }
    if (n.size < 3) {
        "usage: locsat <x> <z> <h> [x2 z2]"
    } else {
        val found = ArrayList<String>()
        for (x in n[0]..(n.getOrNull(3) ?: n[0])) for (z in n[1]..(n.getOrNull(4) ?: n[1])) {
            val t = gg.rsmod.game.model.Tile(x, z, n[2])
            w.chunks.get(t, createIfNeeded = false)
                ?.getEntities<gg.rsmod.game.model.entity.GameObject>(t, gg.rsmod.game.model.EntityType.STATIC_OBJECT, gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT)
                ?.forEach { found += "$x,$z ${it.id}'${it.getDef(w.definitions).name}' t${it.type} r${it.rot}${if (it.entityType == gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT) " dyn" else ""}" }
        }
        found.joinToString("; ").ifEmpty { "none" }
    }
}
// `specbars` (N443, owner 2026-10-30: Craw's bow shows a special attack bar and "de spec werkt niet"): the client draws the bar for
// every weapon whose cache param 687 is set; lists the weapons that show a bar without a special the server knows, and the reverse.
gg.rsmod.game.CommandServerCommands.handlers["specbars"] = { w, _ ->
    val barNoSpecial = ArrayList<String>()
    val specialNoBar = ArrayList<String>()
    for (id in 0 until w.definitions.getCount(gg.rsmod.game.fs.def.ItemDef::class.java)) {
        val def = runCatching { w.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, id) }.getOrNull() ?: continue
        if (def.equipSlot != 3 || def.noted || def.isPlaceholder || def.name.isBlank() || def.name == "null") continue
        val bar = (def.params.get(687) as? Int ?: 0) != 0
        val special = gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks.hasSpecialAttack(id)
        if (bar && !special) barNoSpecial += "$id ${def.name}"
        if (special && !bar) specialNoBar += "$id ${def.name}"
    }
    "bar without special (${barNoSpecial.size}): ${barNoSpecial.joinToString("; ")} || special without bar (${specialNoBar.size}): ${specialNoBar.joinToString("; ")}"
}
// `nearnpcs <name> [radius]` (N448 pathing loops): the player's tile and combat target, then every npc within the radius - id#index,
// tile, hitpoints, combat target - one line, so a tick-by-tick poll shows who steps where.
gg.rsmod.game.CommandServerCommands.handlers["nearnpcs"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val r = a.getOrNull(1)?.toIntOrNull() ?: 8
    if (p == null) {
        "usage: nearnpcs <name> [radius]"
    } else {
        fun who(t: gg.rsmod.game.model.entity.Pawn?) = when (t) {
            null -> "-"
            is gg.rsmod.game.model.entity.Player -> t.username
            is gg.rsmod.game.model.entity.Npc -> "${t.id}#${t.index}"
            else -> "?"
        }
        val near = ArrayList<String>()
        w.npcs.forEach { n ->
            if (n.tile.height == p.tile.height && n.tile.isWithinRadius(p.tile, r) && !n.isDead()) {
                // NPC-SOORT-DRAKEN (24-11): the species tags too (fiery, dragon, demon ...) - what the Pearl bolts (e) / Fire cape rules read.
                val sp = n.combatDef.species.joinToString("+") { it.toString().lowercase() }
                near += "${n.id}#${n.index}@${n.tile.x},${n.tile.z} hp=${n.getCurrentLifepoints()} t=${who(n.getCombatTarget())} s=${n.getSize()}${if (n.invisible) " weg" else ""}" +
                    if (sp.isEmpty()) "" else " sp=$sp"
            }
        }
        "tick=${w.currentCycle} ${p.username}@${p.tile.x},${p.tile.z} t=${who(p.getCombatTarget())} | ${near.joinToString(" | ")}"
    }
}
// `cwplay <name> <sara|zam>`: puts the agent's test character straight into a Castle Wars round on that team (K07: a real round needs
// two players a team; one test account cannot start one). Team cape/hood and the play flag as joinPortal + startMatch set them.
gg.rsmod.game.CommandServerCommands.handlers["cwplay"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val team =
        when (a.getOrNull(1)) {
            "sara" -> gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsTeam.SARADOMIN
            "zam" -> gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsTeam.ZAMORAK
            else -> null
        }
    if (p == null || team == null) {
        "usage: cwplay <name> <sara|zam>"
    } else {
        w.queue {
            p.equipment[EquipmentType.CAPE.id] = gg.rsmod.game.model.item.Item(team.capeId)
            p.equipment[EquipmentType.HEAD.id] = gg.rsmod.game.model.item.Item(team.hoodId)
            p.attr[gg.rsmod.plugins.content.areas.kandarin.castlewars.CW_TEAM] = team
            p.attr[gg.rsmod.plugins.content.areas.kandarin.castlewars.CW_PLAYING] = true
            gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsRound.playing[team]!!.add(p)
            gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsHandler.chargeBrace(p)
            p.moveTo(team.baseTile)
        }
        "${p.username} plays Castle Wars for $team at ${team.baseTile}"
    }
}
// `petops`: every pet follower npc option (cache) with no handler bound - a dead option says "Nothing interesting happens" (N407).
gg.rsmod.game.CommandServerCommands.handlers["petops"] = { w, _ ->
    val dead = sortedMapOf<String, MutableList<Int>>()
    gg.rsmod.plugins.content.skills.summoning.Pets.variants.forEach { v ->
        // N423: the Upgraded copy of every form too (its Store and the pet's own ops).
        listOfNotNull(v.npc, gg.rsmod.plugins.content.skills.summoning.Pets.upgradedNpc(v.npc)).forEach { npc ->
            val def = w.definitions.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, npc) ?: return@forEach
            val bound = w.plugins.boundNpcOptions(npc)
            def.options.forEachIndexed { i, o ->
                if (o != null && o.isNotBlank() && (i + 1) !in bound) dead.getOrPut("$o (${def.name})") { mutableListOf() } += npc
            }
        }
    }
    if (dead.isEmpty()) "petops: every pet option is bound" else "petops: " + dead.entries.joinToString("; ") { "${it.key} ${it.value.take(4)}" }
}
// `petvoices <file>`: every pet form with the voice it makes on appearing, Talk-to and now and then (PetVoices.idleVoiceOf) and its
// step sound, as a TSV for the N405 sound audit (synth id -1 = silent).
gg.rsmod.game.CommandServerCommands.handlers["petvoices"] = { _, a ->
    val file = java.io.File(a.getOrNull(0) ?: "petvoices.tsv")
    val v = gg.rsmod.plugins.content.skills.summoning.PetVoices
    file.writeText(
        "pet\tvariant\tnpc\tclassic\tvoice\tstep\n" +
            gg.rsmod.plugins.content.skills.summoning.Pets.variants.joinToString("") {
                "${it.pet}\t${it.name}\t${it.npc}\t${it.classic}\t${v.idleVoiceOf(it.npc) ?: -1}\t${v.stepSound(it) ?: -1}\n"
            },
    )
    "petvoices: ${gg.rsmod.plugins.content.skills.summoning.Pets.variants.size} forms -> ${file.absolutePath}"
}
// `cwend <sara score> <zam score>`: ends the running Castle Wars round now with that score (K07: tickets per result), through the
// round's own last-minute tick.
gg.rsmod.game.CommandServerCommands.handlers["cwend"] = { w, a ->
    val sara = a.getOrNull(0)?.toIntOrNull()
    val zam = a.getOrNull(1)?.toIntOrNull()
    if (sara == null || zam == null) {
        "usage: cwend <sara score> <zam score>"
    } else {
        w.queue {
            val round = gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsRound
            round.score[gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsTeam.SARADOMIN] = sara
            round.score[gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsTeam.ZAMORAK] = zam
            round.active = true
            round.matchRunning = true
            round.minutesLeft = 1
            gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsHandler.tickMinute(w)
        }
        "Castle Wars round ended at $sara-$zam"
    }
}
// `cwtick [n]`: n Castle Wars round minutes pass now (K07 N442: the lobby countdown and the game timer without waiting).
gg.rsmod.game.CommandServerCommands.handlers["cwtick"] = { w, a ->
    val n = a.getOrNull(0)?.toIntOrNull() ?: 1
    w.queue { repeat(n) { gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsHandler.tickMinute(w) } }
    val round = gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsRound
    "cwtick $n: before - active=${round.active} match=${round.matchRunning} minutesLeft=${round.minutesLeft}"
}
// `opnpc <name> <slot 1-5> <npc id>`: an npc option (Attack, Talk-to...) on the nearest npc with that id, through the real handler
// path (Barrows facing E21 checked in the agent's own client).
// `walk <name> <x> <z>` (N462 werklijst f): a real map click (MoveGameClickMessage) through ClickMapHandler, so test runs walk/run with
// server pathing instead of teleporting.
gg.rsmod.game.CommandServerCommands.handlers["walk"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val x = a.getOrNull(1)?.toIntOrNull()
    val z = a.getOrNull(2)?.toIntOrNull()
    if (p == null || x == null || z == null) "usage: walk <name> <x> <z>"
    else if (p.gameSystem.inject(gg.rsmod.game.message.impl.MoveGameClickMessage(x, z, 0))) "walk ${p.username} ${p.tile.x},${p.tile.z} -> $x,$z"
    else "no handler"
}
// `opobj <name> <op 1-4> <item id> <x> <z>` (N462 werklijst f): a ground-item option through the real OpObj handler. Take = op 1
// (OpObj1; N620/09: op 3 has no packet handler in this 667 server and answers 'no handler (op 3 has no handler - Take is op 1)').
gg.rsmod.game.CommandServerCommands.handlers["opobj"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val n = a.drop(1).map { it.toIntOrNull() }
    if (p == null || n.size < 4 || n.any { it == null }) "usage: opobj <name> <op 1-4> <item id> <x> <z>"
    else {
        val (op, item, x, z) = n.map { it!! }
        val msg = when (op) {
            1 -> gg.rsmod.game.message.impl.OpObj1Message(item, x, z, 0)
            2 -> gg.rsmod.game.message.impl.OpObj2Message(item, x, z, 0)
            3 -> gg.rsmod.game.message.impl.OpObj3Message(item, x, z, 0)
            else -> gg.rsmod.game.message.impl.OpObj4Message(item, x, z, 0)
        }
        if (p.gameSystem.inject(msg)) "ground op $op of $item at $x,$z for ${p.username}" else "no handler (op $op has no handler - Take is op 1)"
    }
}
// `dropclick <name> <item id>` (AUDIT-2612): the Drop option of the inventory itself (IfButton1Handler), so an item that refuses the floor
// (a pet that starts to follow) or asks first does what it does for a player. `dropheld` below is the bare floor drop.
// The button a player clicks for Drop: the fifth option, unless the item names one of its first four "Drop" (Bloated toad: the first).
fun dropOpcode(w: World, item: Int): Int =
    listOf(61, 64, 4, 18).getOrNull(w.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, item)?.inventoryMenu?.take(4)?.indexOfFirst { it.equals("drop", ignoreCase = true) } ?: -1) ?: 10
gg.rsmod.game.CommandServerCommands.handlers["dropclick"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val item = a.getOrNull(1)?.toIntOrNull()
    val slot = if (p != null && item != null) p.inventory.rawItems.indexOfFirst { it?.id == item } else -1
    if (p == null || item == null || slot < 0) "usage: dropclick <name> <item id> (item in the inventory)"
    else if (p.gameSystem.inject(gg.rsmod.game.message.impl.IfButtonMessage(679 shl 16, 4, slot, item, dropOpcode(w, item)))) "drop click on $item (slot $slot) for ${p.username}"
    else "no handler"
}
// `dropheld <name> <item id>` (DUPE-GROND-HARDSTOP, 06-12): the real floor drop (OpHeld5Handler.drop, what the 667 Drop button runs:
// ground item owned by the dropper), without the drop warning; 'opheld <name> 5' only runs the item plugins.
gg.rsmod.game.CommandServerCommands.handlers["dropheld"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val item = a.getOrNull(1)?.toIntOrNull()
    val slot = if (p != null && item != null) p.inventory.rawItems.indexOfFirst { it?.id == item } else -1
    if (p == null || item == null || slot < 0) "usage: dropheld <name> <item id> (item in the inventory)"
    else {
        // The 667 inventory drops through IfButton1Handler -> OpHeld5Handler.drop (the packet OpHeld5 has no handler here).
        w.queue {
            val held = p.inventory[slot]
            if (held != null && held.id == item) gg.rsmod.game.message.handler.OpHeld5Handler.drop(p, w, held, slot)
        }
        "drop of $item (slot $slot) for ${p.username}"
    }
}
// `ifbutton <name> <interface> <component> [option 1-10]` (N462 werklijst f): a button click through the real IfButton1Handler
// (visibility/lock gates included), e.g. the ToA reward chest Bank-all (1188:4) after every test run.
gg.rsmod.game.CommandServerCommands.handlers["ifbutton"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val iface = a.getOrNull(1)?.toIntOrNull()
    val comp = a.getOrNull(2)?.toIntOrNull()
    val option = a.getOrNull(3)?.toIntOrNull() ?: 1
    val slot = a.getOrNull(4)?.toIntOrNull() ?: -1 // fixronde 26-11: a slot of a grid (CoX storage side panel 1125)
    if (p == null || iface == null || comp == null || option !in 1..10) "usage: ifbutton <name> <interface> <component> [option 1-10] [slot] [opcode, default 61] [item id]"
    else if (p.gameSystem.inject(gg.rsmod.game.message.impl.IfButtonMessage((iface shl 16) or comp, option - 1, slot, a.getOrNull(6)?.toIntOrNull() ?: -1, a.getOrNull(5)?.toIntOrNull() ?: 61)))
        "button $iface:$comp op$option for ${p.username} (visible=${p.interfaces.isVisible(iface)})"
    else "no handler"
}
gg.rsmod.game.CommandServerCommands.handlers["opnpc"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val slot = a.getOrNull(1)?.toIntOrNull()
    val id = a.getOrNull(2)?.toIntOrNull()
    val index = a.getOrNull(3)?.toIntOrNull() // optional npc index (nearnpcs 'id#index'): one specific npc, e.g. the cracked boulder in front (N606 13-11)
    var npc: gg.rsmod.game.model.entity.Npc? = null
    if (p != null && id != null) {
        // PROJECT48: an npc spawned FOR this player (a quest foe, owner == player) wins over a same-id ambient npc nearby; else the nearest.
        val candidates = ArrayList<gg.rsmod.game.model.entity.Npc>()
        w.npcs.forEach { n -> if (n.id == id && (index == null || n.index == index) && n.tile.height == p.tile.height) candidates += n }
        npc = candidates.firstOrNull { it.owner == p } ?: candidates.minByOrNull { it.tile.getDistance(p.tile) }
    }
    val target = npc
    if (p == null || slot == null || target == null) {
        "usage: opnpc <name> <slot> <npc id> [npc index] (an npc with that id on his plane)"
    } else {
        val msg =
            when (slot) {
                1 -> gg.rsmod.game.message.impl.OpNpc1Message(target.index, 0)
                2 -> gg.rsmod.game.message.impl.OpNpc2Message(target.index, 0)
                3 -> gg.rsmod.game.message.impl.OpNpc3Message(target.index, 0)
                4 -> gg.rsmod.game.message.impl.OpNpc4Message(target.index, 0)
                else -> gg.rsmod.game.message.impl.OpNpc5Message(target.index, 0)
            }
        if (p.gameSystem.inject(msg)) "clicked option $slot of npc $id#${target.index} at ${target.tile.x},${target.tile.z} for ${p.username}" else "no handler"
    }
}
// `opplayer <name> <option text> <other>` (N245 pathing loop): a player option (Trade with, Attack, Follow, ...) on another player through
// the real handler path, found by its menu text; `pairpos <a> <b>`: the tick and both tiles in one line, for a tick-by-tick poll.
gg.rsmod.game.CommandServerCommands.handlers["opplayer"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val text = a.getOrNull(1)?.replace("_", " ")
    val other = w.getPlayerForName(a.getOrNull(2)?.replace("_", " ") ?: "")
    val slot = if (p != null && text != null) p.options.indexOfFirst { it != null && it.equals(text, ignoreCase = true) } + 1 else 0
    if (p == null || other == null || slot <= 0) {
        "usage: opplayer <name> <option text> <other> (options: ${p?.options?.filterNotNull()?.joinToString(",")})"
    } else {
        val msg =
            // DMM-OSRS-GELIJK 03 (10-12): slots 1/5/6/7/8/10 come from the client as OpPlayerExtraMessage (packets.yml, ClientProt
            // OPPLAYER1/5-8/10); OpPlayer1/5-8Message have no handler ('no handler' for "Lookup" in slot 6).
            when (slot) {
                2 -> gg.rsmod.game.message.impl.OpPlayer2Message(other.index)
                3 -> gg.rsmod.game.message.impl.OpPlayer3Message(other.index)
                4 -> gg.rsmod.game.message.impl.OpPlayer4Message(other.index)
                9 -> gg.rsmod.game.message.impl.OpPlayer9Message(other.index)
                else -> gg.rsmod.game.message.impl.OpPlayerExtraMessage(slot, other.index)
            }
        if (p.gameSystem.inject(msg)) "clicked '$text' (option $slot) on ${other.username} for ${p.username}" else "no handler"
    }
}
// DMM-OSRS-GELIJK 46 (10-12): kills of one npc id for a test account (hiscores Bosses / Collection Log kill counts), command port only.
gg.rsmod.game.CommandServerCommands.handlers["setnpckc"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val npc = a.getOrNull(1)?.toIntOrNull()
    val count = a.getOrNull(2)?.toIntOrNull()
    if (p == null || npc == null || count == null || count < 0) {
        "usage: setnpckc <name> <npc id> <count>"
    } else {
        p.incrementNpcKillCount(npc, count - p.getNpcKillCount(npc))
        gg.rsmod.plugins.content.inter.hiscores.HiscoresData.invalidate()
        "npc $npc kills of ${p.username} = ${p.getNpcKillCount(npc)}"
    }
}
gg.rsmod.game.CommandServerCommands.handlers["pairpos"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val o = w.getPlayerForName(a.getOrNull(1)?.replace("_", " ") ?: "")
    if (p == null || o == null) "usage: pairpos <a> <b>" else "tick=${w.currentCycle} ${p.username}@${p.tile.x},${p.tile.z} ${o.username}@${o.tile.x},${o.tile.z}"
}
// `opnpcitem <name> <inventory slot> <npc id>`: use an inventory item on the nearest npc with that id (OpNpcT, the real handler path).
// `multiat <name>` (N603 15-11): whether the player's tile is multi-combat (Tile.isMulti, the same check combat uses) and whether it
// is an instance tile - proves an instance's zone without needing two attackers.
gg.rsmod.game.CommandServerCommands.handlers["multiat"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null) "usage: multiat <name>"
    else {
        val t = p.tile
        val map = w.instanceAllocator.getMap(t)
        "${p.username} at ${t.x},${t.z},${t.height} region ${t.regionId}: multi=${t.isMulti(w)} instance=${map != null}"
    }
}
// `menutest <name> <n>` (N605 15-11): opens a plain options() menu with n entries ('Option 1'..'Option n') and reports the pick in the
// chat - the paged 6+ menus can be checked in the client without walking to a content NPC.
gg.rsmod.game.CommandServerCommands.handlers["menutest"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val n = a.getOrNull(1)?.toIntOrNull()
    // INTERFACES-OSRS-GROOTTE 60: optional title (rest of the words) - a long one gets the smaller title font.
    val title = a.drop(2).joinToString(" ").ifBlank { "Menu test ($n)" }
    if (p == null || n == null || n !in 1..20) "usage: menutest <name> <1-20> [title]"
    else {
        p.queue {
            val pick = options(*(1..n).map { "Option $it" }.toTypedArray(), title = title)
            p.message("menutest picked $pick")
        }
        "menutest $n for ${p.username}"
    }
}
// `opheldu <name> <from item id> <to item id>` (N415 15-11): use one inventory item on another through the real OpHeldU route (the
// client's 'Use X -> Y'), e.g. Ancient fabric on an imbued god cape - the first inventory slot holding each id is used.
gg.rsmod.game.CommandServerCommands.handlers["opheldu"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val from = a.getOrNull(1)?.toIntOrNull()
    val to = a.getOrNull(2)?.toIntOrNull()
    val fromSlot = if (p != null && from != null) p.inventory.rawItems.indexOfFirst { it?.id == from } else -1
    val toSlot = if (p != null && to != null) p.inventory.rawItems.indexOfFirst { it?.id == to } else -1
    if (p == null || fromSlot < 0 || toSlot < 0) "usage: opheldu <name> <from item id> <to item id> (both in the inventory)"
    else {
        val msg = gg.rsmod.game.message.impl.OpHeldUMessage(679 shl 16, fromSlot, from!!, 679 shl 16, toSlot, to!!)
        if (p.gameSystem.inject(msg)) "used $from (slot $fromSlot) on $to (slot $toSlot) for ${p.username}" else "no handler"
    }
}
// `opspellitem <name> <spell interface> <spell component> <item id>` (PROJECT48 22-11): cast a spell on an inventory item through the real
// OpHeldU route, e.g. High Level Alchemy = 192 59 (alchemy.plugin.kts) - the first inventory slot holding the id is used.
gg.rsmod.game.CommandServerCommands.handlers["opspellitem"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val inter = a.getOrNull(1)?.toIntOrNull()
    val comp = a.getOrNull(2)?.toIntOrNull()
    val id = a.getOrNull(3)?.toIntOrNull()
    val slot = if (p != null && id != null) p.inventory.rawItems.indexOfFirst { it?.id == id } else -1
    if (p == null || inter == null || comp == null || slot < 0) "usage: opspellitem <name> <spell interface> <spell component> <item id in the inventory>"
    else {
        // the 667 client sends a spell on an item as OpHeldU without a source item (OpHeldUHandler spell branch; OpHeldT is not decoded)
        val msg = gg.rsmod.game.message.impl.OpHeldUMessage((inter shl 16) or comp, -1, -1, 679 shl 16, slot, id!!)
        if (p.gameSystem.inject(msg)) "cast $inter:$comp on $id (slot $slot) for ${p.username}" else "no handler"
    }
}
// `opspellnpc <name> <spell interface> <spell component> <npc id>` (PROJECT48 22-11): cast a spell on the nearest npc with that id through
// the real OpNpcT route (OpNpcTHandler -> executeSpellOnNpc), e.g. Bind = 192 36, Wind Strike = 192 25.
gg.rsmod.game.CommandServerCommands.handlers["opspellnpc"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val inter = a.getOrNull(1)?.toIntOrNull()
    val comp = a.getOrNull(2)?.toIntOrNull()
    val id = a.getOrNull(3)?.toIntOrNull()
    var npc: gg.rsmod.game.model.entity.Npc? = null
    if (p != null && id != null) {
        w.npcs.forEach { n -> if (n.id == id && n.tile.height == p.tile.height && (npc == null || n.tile.getDistance(p.tile) < npc!!.tile.getDistance(p.tile))) npc = n }
    }
    val target = npc
    if (p == null || inter == null || comp == null || target == null) "usage: opspellnpc <name> <spell interface> <spell component> <npc id on his plane>"
    else {
        val msg = gg.rsmod.game.message.impl.OpNpcTMessage(target.index, (inter shl 16) or comp, -1, 0)
        if (p.gameSystem.inject(msg)) "cast $inter:$comp on npc $id#${target.index} for ${p.username}" else "no handler"
    }
}
// `opspellplayer <name> <spell interface> <spell component> <target name>` (DMM-OSRS-GELIJK 19, 09-12): cast a spell on another
// online player through the real OpPlayerT route, like cmd/conformance/AidScenarios (e.g. Teleother Lumbridge, Energy Transfer 430).
gg.rsmod.game.CommandServerCommands.handlers["opspellplayer"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val inter = a.getOrNull(1)?.toIntOrNull()
    val comp = a.getOrNull(2)?.toIntOrNull()
    val target = w.getPlayerForName(a.getOrNull(3)?.replace("_", " ") ?: "")
    if (p == null || inter == null || comp == null || target == null || target === p) "usage: opspellplayer <name> <spell interface> <spell component> <target name>"
    else {
        val msg = gg.rsmod.game.message.impl.OpPlayerTMessage(target.index, (inter shl 16) or comp, -1, 0)
        if (p.gameSystem.inject(msg)) "cast $inter:$comp on player ${target.username} for ${p.username}" else "no handler"
    }
}
gg.rsmod.game.CommandServerCommands.handlers["opnpcitem"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val slot = slotArg(p, a.getOrNull(1))
    val id = a.getOrNull(2)?.toIntOrNull()
    val index = a.getOrNull(3)?.toIntOrNull() // optional npc index (nearnpcs 'id#index'): one specific npc, e.g. the cracked boulder in front (N606 13-11)
    var npc: gg.rsmod.game.model.entity.Npc? = null
    if (p != null && id != null) {
        w.npcs.forEach { n -> if (n.id == id && (index == null || n.index == index) && n.tile.height == p.tile.height && (npc == null || n.tile.getDistance(p.tile) < npc!!.tile.getDistance(p.tile))) npc = n }
    }
    val target = npc
    if (p == null || slot == null || target == null || p.inventory[slot] == null) {
        "usage: opnpcitem <name> <inventory slot with an item> <npc id> (an npc with that id on his plane)"
    } else {
        val msg = gg.rsmod.game.message.impl.OpNpcTMessage(target.index, (679 shl 16), slot, 0)
        if (p.gameSystem.inject(msg)) "used slot $slot (${p.inventory[slot]?.id}) on npc $id#${target.index} for ${p.username}" else "no handler"
    }
}
// `opheld <name> <option 1-5> <item id>`: an inventory item option (Dig with a spade, Rub, Eat...) through the real handler path.
// `itemops <item id>` (PROJECT48): the inventory options of an item as the cache has them (option number = index + 1), for opheld scenarios.
// `closemodal <name>`: closes the open main window as the client does (Esc); the running conversation goes on (`closeall` stops it).
gg.rsmod.game.CommandServerCommands.handlers["closemodal"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    if (p == null) "usage: closemodal <name>" else if (p.gameSystem.inject(gg.rsmod.game.message.impl.CloseModalMessage())) "closed" else "no handler"
}
// `itemonitem <name> <item id A> <item id B>`: uses item A on item B in the inventory through the real OpHeldU handler (PROJECT48 21-11).
gg.rsmod.game.CommandServerCommands.handlers["itemonitem"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val ia = a.getOrNull(1)?.toIntOrNull()
    val ib = a.getOrNull(2)?.toIntOrNull()
    val sa = if (p != null && ia != null) p.inventory.rawItems.indexOfFirst { it?.id == ia } else -1
    val sb = if (p != null && ib != null) p.inventory.rawItems.indexOfFirst { it?.id == ib && !(ia == ib && p.inventory.rawItems.indexOf(it) == sa) } else -1
    if (p == null || ia == null || ib == null || sa < 0 || sb < 0) {
        "usage: itemonitem <name> <item id A> <item id B> (both in the inventory)"
    } else {
        val msg = gg.rsmod.game.message.impl.OpHeldUMessage((679 shl 16), sa, ia, (679 shl 16), sb, ib)
        if (p.gameSystem.inject(msg)) "used item $ia on $ib for ${p.username}" else "no handler"
    }
}
gg.rsmod.game.CommandServerCommands.handlers["itemops"] = { w, a ->
    val id = a.getOrNull(0)?.toIntOrNull()
    if (id == null) {
        "usage: itemops <item id>"
    } else {
        val def = w.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, id)
        if (def == null) "no item $id" else "item $id '${def.name}' options: " + def.inventoryMenu.mapIndexed { i, o -> "${i + 1}=${o ?: "-"}" }.joinToString(" ")
    }
}
gg.rsmod.game.CommandServerCommands.handlers["opheld"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    val option = a.getOrNull(1)?.toIntOrNull()
    val item = a.getOrNull(2)?.toIntOrNull()
    val slot = if (p != null && item != null) p.inventory.rawItems.indexOfFirst { it?.id == item } else -1
    if (p == null || option == null || item == null || slot < 0) {
        "usage: opheld <name> <option> <item id> (item in the inventory)"
    } else {
        // 667 sends inventory options as IF_BUTTON (IfButton1Handler); this runs the same item path on the game thread.
        val inv = p.inventory[slot]!!
        w.queue {
            p.attr[gg.rsmod.game.model.attr.INTERACTING_ITEM] = java.lang.ref.WeakReference(inv)
            p.attr[gg.rsmod.game.model.attr.INTERACTING_ITEM_ID] = inv.id
            p.attr[gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT] = slot
            p.attr[gg.rsmod.game.model.attr.INTERACTING_SLOT_ATTR] = slot // IfButton1Handler sets both; some plugins read this one
            p.fullInterruption(movement = false, interactions = true, animations = false, queue = true)
            if (!w.plugins.executeItem(p, inv.id, option)) gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "opheld: no handler for item ${inv.id} option $option" }
        }
        "item option $option of $item (slot $slot) for ${p.username} at ${p.tile.x},${p.tile.z},${p.tile.height}"
    }
}
// `equip <name> <item id>...`: wears inventory items through the real equip path (EquipAction, as the client's Wear click) - the
// agent's own client checks gear around obstacles with 667 and OSRS-ported items (AGENTS.md 3, OSRS GEAR IS PORTED).
gg.rsmod.game.CommandServerCommands.handlers["equip"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val ids = a.drop(1).mapNotNull { it.toIntOrNull() }
    if (p == null || ids.isEmpty()) {
        "usage: equip <name> <item id>..."
    } else {
        val results =
            ids.map { id ->
                val slot = p.inventory.rawItems.indexOfFirst { it?.id == id }
                if (slot < 0) "$id not in inventory" else "$id ${gg.rsmod.game.action.EquipAction.equip(p, p.inventory[slot]!!, slot)}"
            }
        results.joinToString("; ")
    }
}
// `slide <name> <anim> <x> <z> <startDelay> <delay> [anim2 x2 z2 startDelay2 delay2]`: plays an animation with one exact move (and an
// optional second step) on the agent's own test character, so an obstacle's motion can be compared by eye before it is coded
// (owner priority #1, noclip: the Trollheim Cliffsides had no donor motion to port).
gg.rsmod.game.CommandServerCommands.handlers["slide"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val n = a.drop(1).map { it.toIntOrNull() }
    if (p == null || n.size < 5 || n.any { it == null }) {
        "usage: slide <name> <anim> <x> <z> <startDelay> <delay> [anim2 x2 z2 startDelay2 delay2]"
    } else {
        val v = n.map { it!! }
        p.queue {
            for (step in v.chunked(5)) {
                if (step.size < 5) break
                val target = gg.rsmod.game.model.Tile(step[1], step[2], p.tile.height)
                if (step[0] >= 0) p.animate(step[0])
                gg.rsmod.plugins.content.skills.agility.exactMoveFrom(this, p, target, delay = step[4], startDelay = step[3])
            }
        }
        "slide ${p.username} from ${p.tile.x},${p.tile.z} steps=${v.chunked(5).size}"
    }
}
// `gwdkc <name> <god> <amount>`: a God Wars kill count, so the agent can walk through the chamber doors in its own client.
gg.rsmod.game.CommandServerCommands.handlers["gwdkc"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val god = gg.rsmod.plugins.content.areas.godwars.GodWars.God.values().firstOrNull { it.name.equals(a.getOrNull(1), ignoreCase = true) }
    val amount = a.getOrNull(2)?.toIntOrNull()
    if (p == null || god == null || amount == null) {
        "usage: gwdkc <name> <bandos|armadyl|saradomin|zamorak|zaros> <amount>"
    } else {
        gg.rsmod.plugins.content.areas.godwars.GodWars.setKillCount(p, god, amount)
        "${p.username} $god kc=$amount"
    }
}
// `magearena <name>`: marks the Mage Arena completed (the sparkling pools need it), for own-client checks.
gg.rsmod.game.CommandServerCommands.handlers["magearena"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null) {
        "usage: magearena <name>"
    } else {
        p.attr[gg.rsmod.game.model.attr.COMPLETED_MAGE_ARENA] = true
        "${p.username} Mage Arena completed"
    }
}
// `pouchfill <name> <rune> <amount> [<rune> <amount>...]`: sets the carried rune pouch's contents (spellbook checks in the agent's
// own client; the real deposit asks "How many?" in a dialogue).
gg.rsmod.game.CommandServerCommands.handlers["pouchfill"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val slot = if (p != null) gg.rsmod.plugins.content.magic.RunePouch.pouchSlot(p.inventory) else -1
    val runes = a.drop(1).chunked(2).mapNotNull { c -> if (c.size == 2) gg.rsmod.game.model.item.Item(c[0].toInt(), c[1].toInt()) else null }
    if (p == null || slot < 0) {
        "usage: pouchfill <name> <rune> <amount>... (a pouch in the inventory)"
    } else {
        p.inventory[slot] = gg.rsmod.plugins.content.magic.RunePouch.withContents(p.inventory[slot]!!, runes)
        "${p.username} pouch: $runes"
    }
}
// `bankpin <name>`: opens the bank PIN settings (Bank "Set a Bank PIN"), for own-client checks of the keypad.
gg.rsmod.game.CommandServerCommands.handlers["bankpin"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null) "usage: bankpin <name>" else { w.queue { gg.rsmod.plugins.content.inter.bank.BankPin.manage(p) }; "${p.username} bank PIN settings" }
}
// `pricecheck <name>`: opens the Price Checker as "Show Price-checker" on the worn-equipment tab (INTERFACES-OSRS-GROOTTE/33 scenarios).
gg.rsmod.game.CommandServerCommands.handlers["pricecheck"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null) "usage: pricecheck <name>" else { w.queue { gg.rsmod.plugins.content.inter.pricecheck.PriceChecker.open(p) }; "${p.username} price checker" }
}
// `hud <name> <payload>`: one HUD side-channel payload to that player's client (client-side checks, e.g. "grave|x|z|plane|seconds").
gg.rsmod.game.CommandServerCommands.handlers["hud"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null || a.size < 2) "usage: hud <name> <payload>" else { gg.rsmod.game.model.hud.ClientHud.send(p, a.drop(1).joinToString(" ")); "sent to ${p.username}" }
}
// `chatplayer <name> <text>`: the player's own chathead line (chathead checks with worn gear in the agent's client).
gg.rsmod.game.CommandServerCommands.handlers["chatplayer"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null || a.size < 2) "usage: chatplayer <name> <text>" else { p.queue { chatPlayer(a.drop(1).joinToString(" ")) }; "chathead for ${p.username}" }
}
// `chatnpc <name> <npc id> <anim|auto> <text>`: an npc dialogue head with a chosen head animation (chathead rig checks).
gg.rsmod.game.CommandServerCommands.handlers["chatnpc"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val npc = a.getOrNull(1)?.toIntOrNull()
    if (p == null || npc == null || a.size < 4) {
        "usage: chatnpc <name> <npc id> <anim|auto> <text>"
    } else {
        p.queue { chatNpc(a.drop(3).joinToString(" "), npc = npc, animationOverride = a[2].toIntOrNull()) }
        "npc $npc head for ${p.username}"
    }
}
// T1 `replay <team account> <bug-*.txt>`: puts a bugs\ report's position, gear, inventory, skills, books, run/spec and traces on
// a team test account (test server only; BugReplay). `replaycheck <team account> <bug-*.txt>`: what still differs.
gg.rsmod.game.CommandServerCommands.handlers["replay"] = { w, a -> bugReplayCommand(w, a, check = false) }
gg.rsmod.game.CommandServerCommands.handlers["replaycheck"] = { w, a -> bugReplayCommand(w, a, check = true) }

fun bugReplayCommand(
    w: gg.rsmod.game.model.World,
    a: List<String>,
    check: Boolean,
): String {
    val replay = gg.rsmod.plugins.content.cmd.BugReplay
    val verb = if (check) "replaycheck" else "replay"
    if (a.size < 2) return "usage: $verb <teamtest1-4> <bug-*.txt in bugs\\>"
    val p = w.getPlayerForName(a[0].replace("_", " "))
    replay.refusal(a[0], p, gg.rsmod.util.io.SharedDataFiles.testServer())?.let {
        Trace.log(Trace.Cat.INPUT) { "$verb ${a[0]} ${a[1]}: $it" }
        return it
    }
    val file = replay.reportFile(a[1], File(Trace.BUGS_DIR))
    if (file == null || !file.isFile) return "refused: no bug report '${a[1]}' in ${Trace.BUGS_DIR}"
    val report = replay.parse(file.readLines())
    val player = p!!
    if (check) {
        val diff = replay.diff(player, report)
        return if (diff.isEmpty()) {
            val instance = (report.position?.x ?: 0) >= replay.INSTANCE_X
            "replaycheck ${file.name} on ${player.username}: IDENTICAL (${if (instance) "position NOT checked (instance)" else "position"}, ${report.inventory.size} inventory + ${report.equipment.size} equipment slots" +
                "${if (report.replay.isEmpty()) ", old report without a Replay line" else ", skills/books/run/spec/style"})"
        } else {
            "replaycheck ${file.name} on ${player.username}: DIFF ${diff.joinToString(" | ")}"
        }
    }
    val result = replay.apply(player, report)
    result.filter { it.startsWith("PROBLEM") }.forEach { line -> Trace.problem(Trace.Cat.INPUT) { "replay ${file.name} -> ${player.username}: ${line.removePrefix("PROBLEM ")}" } }
    Trace.log(Trace.Cat.INPUT) { "replay ${file.name} -> ${player.username}: ${result.joinToString(" | ")}" }
    return "replay ${file.name} onto ${player.username}: ${result.joinToString(" | ")}"
}

gg.rsmod.game.CommandServerCommands.handlers["as"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null || a.size < 2) {
        "usage: as <name> <command> [args]"
    } else {
        val handled = w.plugins.executeCommand(p, a[1].lowercase(), a.drop(2).toTypedArray().ifEmpty { null })
        "${a[1]} as ${p.username}: handled=$handled (at ${p.tile.x},${p.tile.z},${p.tile.height})"
    }
}

// Headless agent run only (-Drsps.conformance=<domain>, tools\conformance\Run-Conformance.ps1): never active in a normal start.
on_world_init { gg.rsmod.plugins.content.cmd.conformance.Conformance.startHeadless(world) }

on_world_init {
    if (File(gg.rsmod.game.RspsPaths.root("scan.on")).exists()) {
        world.queue {
            wait(10)
            // One-shot: the switch file is removed, so only the next start pays the few seconds again when it is recreated.
            File(gg.rsmod.game.RspsPaths.root("scan.on")).delete()
            WorldScan.runInBackground(world) { result -> result.getOrNull()?.let { logger.info("World scan written to {}", it) } }
        }
    }
}

/*
 * Render A/B switches for the owner's own client (client RspsRenderTest, sent on the HUD side channel). Owner 2026-09-30:
 * parts of npcs / pets / the player / the mansion vanish, some by camera angle; each switch removes one mechanism.
 */
on_command("rendertest", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs().map { it.lowercase() }
    val payload =
        when {
            args.isEmpty() -> null
            args[0] == "reset" -> "reset"
            args.size >= 2 && args[0] == "cull" && args[1] in setOf("on", "off") -> "cull=${if (args[1] == "on") 1 else 0}"
            args.size >= 2 && args[0] == "alpha" && args[1] in setOf("on", "off") -> "alphadepth=${if (args[1] == "on") 1 else 0}"
            else -> null
        }
    if (payload == null) {
        player.message("rendertest cull off|on (draw back faces) - rendertest alpha on|off (translucent faces write depth as in 667 / not, default off) - rendertest reset")
        return@on_command
    }
    gg.rsmod.game.model.hud.ClientHud.send(player, "render|$payload")
    Trace.log(Trace.Cat.INPUT) { "rendertest ${player.username}: $payload" }
    player.message("Render test: $payload (look at the missing part now; 'rendertest reset' to undo).")
}

on_command("problems", Privilege.ADMIN_POWER) {
    val problems = Trace.recent().filter { it.contains("PROBLEM") }.takeLast(12)
    if (problems.isEmpty()) {
        player.message("No PROBLEM lines ${if (Trace.anyOn()) "yet" else "- the traces are off (type traces)"}.")
    } else {
        problems.forEach { player.message("<col=ff3030>" + it.replace("PROBLEM", "").replace(Regex("\\s+"), " ").take(170) + "</col>") }
    }
}

on_command("bug") {
    val text = player.getCommandArgs().joinToString(" ").trim()
    if (text.isEmpty()) {
        player.message("Type bug followed by what went wrong, e.g.: bug durial does not barrage when I run")
        return@on_command
    }
    val file = writeBugReport(player, text)
    player.message("<col=178000>Bug report saved</col> (${file.name}).${if (!Trace.anyOn()) " Tip: type traces first, then repeat the action, for a full trace." else ""}")
    // T2: the reporter's client saves its next frame as <report>.png (RspsBugShot; RuneLite ScreenshotPlugin route).
    BugShot.request(player, file)
}

// T2 round 4 (AUDIT T2-93): a session that ends closes the player's open screenshot uploads (the 78 client drops them on a new
// connection as well, so nothing of an old session is ever sent over a new login).
on_logout {
    BugShot.sessionEnded(player)
}

fun writeBugReport(
    player: Player,
    text: String,
): File {
    val dir = File(Trace.BUGS_DIR)
    dir.mkdirs()
    // T2: a second report in the same second gets its own stem, so neither report nor screenshot is overwritten.
    val file = BugShot.reportFile(dir, LocalDateTime.now(), player.username)
    val t = player.tile
    val out = StringBuilder()
    out.appendLine("BUG REPORT ${LocalDateTime.now()}  by ${player.username}")
    out.appendLine("What went wrong: $text")
    out.appendLine()
    out.appendLine(gg.rsmod.plugins.content.cmd.BugReplay.positionLine(player))
    out.appendLine("Traces: ${Trace.status()}")
    out.appendLine("Combat level=${player.combatLevel}  hp=${player.getCurrentLifepoints()}/${player.getMaximumLifepoints()}  lock=${player.lock}")
    // T1: the open interfaces as parent:child=interface ids (was the InterfaceSet object's toString) and the display mode.
    out.appendLine("Interfaces open: ${runCatching { player.interfaces.describeVisible() + "  mode=" + player.interfaces.displayMode }.getOrDefault("?")}")
    out.appendLine(BugShot.reportLine(file))
    out.appendLine()
    out.appendLine("Inventory: " + player.inventory.rawItems.mapIndexedNotNull { i, it -> it?.let { "$i:${it.id}x${it.amount}" } }.joinToString(" "))
    out.appendLine("Equipment: " + player.equipment.rawItems.mapIndexedNotNull { i, it -> it?.let { "$i:${it.id}x${it.amount}" } }.joinToString(" "))
    // T1 bug replay (tools\team\Replay-Bug.ps1): skills, prayer book, spellbook, run, spec, style, familiar ... in one line.
    // Never let it cost the report itself (every player's `bug` command on the live server).
    out.appendLine(runCatching { gg.rsmod.plugins.content.cmd.BugReplay.stateLines(player).last() }.getOrElse { "Replay: unavailable (${it.javaClass.simpleName})" })
    out.appendLine()
    out.appendLine("Npcs within 10 tiles:")
    world.npcs.forEach { n ->
        if (n.tile.height == t.height && n.tile.isWithinRadius(t, 10)) {
            out.appendLine("  ${n.id} '${runCatching { n.def.name }.getOrDefault("?")}' #${n.index} at ${n.tile.x},${n.tile.z} size=${n.getSize()} hp=${n.getCurrentLifepoints()} target=${runCatching { n.attr[gg.rsmod.game.model.attr.COMBAT_TARGET_FOCUS_ATTR]?.get() }.getOrNull()}")
        }
    }
    out.appendLine("Objects within 5 tiles:")
    for (dx in -5..5) for (dz in -5..5) {
        val tile = t.transform(dx, dz)
        world.chunks.getOrCreate(tile).getEntities<GameObject>(tile, gg.rsmod.game.model.EntityType.STATIC_OBJECT, gg.rsmod.game.model.EntityType.DYNAMIC_OBJECT).forEach { o ->
            out.appendLine("  ${o.id} '${runCatching { o.getDef(world.definitions).name }.getOrDefault("?")}' at ${o.tile.x},${o.tile.z} type=${o.type} rot=${o.rot}")
        }
    }
    out.appendLine()
    out.appendLine("---- last server trace lines (oldest first) ----")
    Trace.recent().forEach { out.appendLine(it) }
    out.appendLine()
    out.appendLine("---- client log tail (the reporter's client log in launcher-logs, T1) ----")
    runCatching {
        val address = ((player as? gg.rsmod.game.model.entity.Client)?.channel?.remoteAddress() as? java.net.InetSocketAddress)?.address
        val local = address != null && (address.isLoopbackAddress || java.net.NetworkInterface.getByInetAddress(address) != null)
        val logs = File(gg.rsmod.game.RspsPaths.root("launcher-logs")).listFiles()?.toList().orEmpty()
        val log = gg.rsmod.plugins.content.cmd.BugReplay.pickClientLog(logs, gg.rsmod.util.io.SharedDataFiles.testServer(), local)
        if (log == null) {
            out.appendLine("(not available: ${if (local) "no matching client log" else "the reporter's client does not run on the server PC"})")
        } else {
            out.appendLine("(${log.name})")
            log.readLines().takeLast(200).forEach { out.appendLine(it) }
        }
    }
    file.writeText(out.toString())
    Trace.log(Trace.Cat.INPUT) { "bug report ${file.name} by ${player.username}: $text" }
    return file
}
// N415 test: `ma2state <name> <ma1|trained|started|remains|completed>` sets a Mage Arena stage for own-client checks (testserver saves nothing).
// ma1 = MA1 done + statue + first staff; trained = + 100 casts of all three god spells; started = + MA2 started (talk to Kolodion for
// the symbol); remains = + Saradomin and Guthix remains handed in (one follower left to track).
gg.rsmod.game.CommandServerCommands.handlers["ma2state"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val stage = a.getOrNull(1) ?: "trained"
    if (p == null) {
        "usage: ma2state <name> <fresh|ma1|trained|started|remains|completed>"
    } else if (stage == "fresh") {
        // 29-11 OPERATIE FINAL STAP 5: a bot is in the legacy cohort (no NEW_ACCOUNT_ATTR) and so has MA2 'completed'. 'fresh' = a new
        // player: Mage Arena I not done, no statue/staff, no god-spell casts, MA2 not started - so MA1 + MA2 can be played from Kolodion.
        val ma2 = gg.rsmod.plugins.content.areas.wilderness.MageArenaII
        p.attr[gg.rsmod.game.model.attr.COMPLETED_MAGE_ARENA] = false
        p.attr[gg.rsmod.game.model.attr.prayedAtStatue] = false
        p.attr[gg.rsmod.game.model.attr.receivedStaff] = false
        p.attr[ma2.MIGRATED] = true
        p.attr[ma2.LEGACY_COMPLETED] = false; p.attr[ma2.STARTED] = false; p.attr[ma2.DELIVERED] = 0; p.attr[ma2.CREDITS] = 0
        p.attr[ma2.FIRST_IMBUE] = false
        gg.rsmod.plugins.content.areas.wilderness.GodSpellTraining.SPELLS.forEach { p.attr[it.key] = 0 }
        "${p.username} Mage Arena state fresh"
    } else {
        val ma2 = gg.rsmod.plugins.content.areas.wilderness.MageArenaII
        p.attr[gg.rsmod.game.model.attr.COMPLETED_MAGE_ARENA] = true
        p.attr[gg.rsmod.game.model.attr.prayedAtStatue] = true
        p.attr[gg.rsmod.game.model.attr.receivedStaff] = true
        p.attr[ma2.MIGRATED] = true
        // A test account counts as a legacy account (owner 2B: legacy = MA2 completed): start from a clean miniquest state.
        p.attr[ma2.LEGACY_COMPLETED] = false; p.attr[ma2.STARTED] = false; p.attr[ma2.DELIVERED] = 0; p.attr[ma2.CREDITS] = 0
        p.attr[ma2.FIRST_IMBUE] = false
        if (stage != "ma1") gg.rsmod.plugins.content.areas.wilderness.GodSpellTraining.SPELLS.forEach { p.attr[it.key] = 100 }
        if (stage == "started" || stage == "remains") p.attr[ma2.STARTED] = true
        if (stage == "completed") {
            // 15-11: all three remains handed in and the first free imbue used (as after a real run: ma2_full.sh + ma2_finish.sh).
            p.attr[ma2.STARTED] = true
            p.attr[ma2.DELIVERED] = gg.rsmod.plugins.content.areas.wilderness.MageArenaII.ALL_REMAINS
            p.attr[ma2.FIRST_IMBUE] = true
        }
        if (stage == "remains") {
            p.attr[ma2.DELIVERED] = gg.rsmod.plugins.content.areas.wilderness.MageArenaII.God.SARADOMIN.bit or gg.rsmod.plugins.content.areas.wilderness.MageArenaII.God.GUTHIX.bit
            p.attr[ma2.CREDITS] = gg.rsmod.plugins.content.areas.wilderness.MageArenaII.God.SARADOMIN.bit or gg.rsmod.plugins.content.areas.wilderness.MageArenaII.God.GUTHIX.bit
        }
        "${p.username} Mage Arena state $stage"
    }
}
// `dlg <name> [option 1-5]` (15-11 00:1x): answers the player's open dialogue from the server - no option = 'Click here to continue',
// an option = that choice (options() reads button - 1). Same ResumePauseButton message the client sends, so scripts no longer need the
// client to draw (a client hidden behind other windows does not process hook keys; owner watches YouTube).
gg.rsmod.game.CommandServerCommands.handlers["dlg"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "") as? gg.rsmod.game.model.entity.Client
    // PROJECT48 test helper: "dlg <name> auto" = option 1 when an options box is open, else continue (so a scenario need not know the order).
    // "dlg <name> pick:some_text/other_text" = the option that contains one of the texts (a shuffled quiz), else continue.
    val pick = a.getOrNull(1)?.takeIf { it.startsWith("pick:") }?.substringAfter(":")?.replace('_', ' ')?.split('/')
    val option = if (pick != null) (if (p?.interfaces?.optionsOpen == true) ((TestOptions.texts[p] ?: emptyList()).indexOfFirst { text -> pick.any { text.contains(it, ignoreCase = true) } } + 1).coerceAtLeast(1) else null) else if (a.getOrNull(1)?.startsWith("auto") == true) (if (p?.interfaces?.optionsOpen == true) (a[1].substringAfter(":", "1").toIntOrNull() ?: 1) else null) else a.getOrNull(1)?.toIntOrNull()
    // PROJECT48 22-11: "dlg <name> make [n]" = the n-th item (default 1) of the make-x box 905/916 (produceItemBox reads component 14+).
    // "dlg <name> count <n>" = answers an amount box (inputInt), e.g. how many bosses of a boss task.
    if (p != null && a.getOrNull(1) == "count") {
        val n = a.getOrNull(2)?.toIntOrNull()
        if (n == null) "usage: dlg <name> count <n>"
        else if (p.gameSystem.inject(gg.rsmod.game.message.impl.ResumePCountDialogMessage(n))) "dlg count $n for ${p.username}" else "no handler"
    } else if (p != null && a.getOrNull(1) == "make") {
        val n = a.getOrNull(2)?.toIntOrNull() ?: 1
        if (p.gameSystem.inject(gg.rsmod.game.message.impl.ResumePauseButtonMessage(905, 13 + n, 1))) "dlg make $n for ${p.username}" else "no handler"
    } else if (p == null || (option != null && option !in 1..5)) "usage: dlg <name> [option 1-5|auto|make n]"
    else if (p.gameSystem.inject(gg.rsmod.game.message.impl.ResumePauseButtonMessage(0, 0, (option ?: 0) + 1)))
        "dlg ${option ?: "continue"} for ${p.username}"
    else "no handler"
}
// `botlogin <name> <x> <z> [height]` / `botlogout <name>` (15-11 00:2x): a test player WITHOUT a client (conformance bot: real Client
// without a socket, 99 all, never saved) - logic tests no longer depend on a client that has to draw (owner watches YouTube: a hidden
// client times out on hook login/keys/shots). Drive it with the usual `as`/`opnpc`/`opheld`/`dlg` commands.
val cmdBots = mutableMapOf<String, gg.rsmod.game.model.entity.Client>()
gg.rsmod.game.CommandServerCommands.handlers["botlogin"] = { w, a ->
    val name = a.getOrNull(0)
    val n = a.drop(1).filter { it != "admin" }.map { it.toIntOrNull() }
    if (name == null || n.size < 2 || n.take(2).any { it == null }) "usage: botlogin <name> <x> <z> [height] [admin]"
    else if (w.getPlayerForName(name) != null) "$name is already online"
    else {
        // N620 15-11: a bot placed inside an object stands still silently (PvP test 'Attack' did nothing at 3093,3541) -> the nearest
        // standable tile, and the reply says so.
        val asked = gg.rsmod.game.model.Tile(n[0]!!, n[1]!!, n.getOrNull(2) ?: 0)
        val at = TestLib.nearestStandable(w, asked) ?: asked
        val bot = gg.rsmod.plugins.content.cmd.conformance.Bots.create(w, at, name)
        // N620: 'admin' = the team test accounts' privilege, so a bot can run the player test commands (gear_max, god, botstate ...).
        if ("admin" in a && System.getProperty("rsps.testServer") == "true") {
            // The team test accounts' privilege (owner powers: gear_max, god ...) - TeamTestAccounts.PRIVILEGE_ID, as their login gets.
            bot.privilege = w.privileges.get(gg.rsmod.game.service.serializer.TeamTestAccounts.PRIVILEGE_ID) ?: bot.privilege
        }
        cmdBots[name] = bot
        // N620/12 (05-12): a bot never sends MapBuildComplete, so its aggression-tolerance clock stayed 0 and no npc attacked it once the
        // server had run aggressiveTimer ticks. The login counts as the bot's map build (as the client's would).
        bot.attr[gg.rsmod.game.model.attr.LAST_MAP_BUILD_TIME] = w.currentCycle
        "bot $name online at ${bot.tile.x},${bot.tile.z},${bot.tile.height}" + (if (at != asked) " (moved: ${asked.x},${asked.z} is not standable)" else "")
    }
}
// P48 S65 (22-11): `botpriv <bot> <privilege id>` - test server only. A bot set up with 'admin' is staff, and a kill with staff
// involved is an abuse kill (ValidPkKill.abuseKill) = never a PvP death; dropping the bot to player (0) after the setup lets two bots
// prove a real PvP death (Guardian Angel). Bots have no address, so the same-address rule does not fire between them.
gg.rsmod.game.CommandServerCommands.handlers["botpriv"] = { w, a ->
    val name = a.getOrNull(0) ?: ""
    // A team test account too (26-12): the only way to see in a client what a player without a rank sees, e.g. his own crown.
    val bot = cmdBots[name] ?: if (gg.rsmod.game.service.serializer.TeamTestAccounts.isTeamAccount(name)) w.getPlayerForName(name) else null
    val priv = a.getOrNull(1)?.toIntOrNull()?.let { w.privileges.get(it) }
    if (System.getProperty("rsps.testServer") != "true") "Only on the test server."
    else if (bot == null || priv == null) "usage: botpriv <bot> <privilege id> (a bot made with botlogin, or a team test account)"
    else {
        bot.privilege = priv
        "bot ${bot.username} privilege ${priv.id} staff=${gg.rsmod.plugins.content.mechanics.pvp.ValidPkKill.isStaff(bot)}"
    }
}
// RUNELITE-GELIJK-1212/14 (12-12): `botsay <bot> <text>` and `botpm <bot> <to> <text>` - test server only. The bot types in public
// chat ("/", "//" = friends / clan chat) or sends a private message through the real handlers, so chat plugins can be seen in a client.
fun botChat(bot: gg.rsmod.game.model.entity.Client, text: String): Pair<Int, ByteArray> {
    val out = ByteArray(256)
    val length = bot.world.huffman.compress(text, out)
    return text.length to out.copyOf(length)
}
gg.rsmod.game.CommandServerCommands.handlers["botsay"] = { _, a ->
    val bot = cmdBots[a.getOrNull(0) ?: ""]
    if (System.getProperty("rsps.testServer") != "true") "Only on the test server."
    else if (bot == null || a.size < 2) "usage: botsay <bot> <text> (a bot made with botlogin)"
    else {
        val (length, data) = botChat(bot, a.drop(1).joinToString(" "))
        gg.rsmod.plugins.content.cmd.conformance.Bots.inject(bot, gg.rsmod.game.message.impl.MessagePublicMessage(0, 0, 0, length, data))
        "bot ${bot.username} says"
    }
}
gg.rsmod.game.CommandServerCommands.handlers["botpm"] = { _, a ->
    val bot = cmdBots[a.getOrNull(0) ?: ""]
    if (System.getProperty("rsps.testServer") != "true") "Only on the test server."
    else if (bot == null || a.size < 3) "usage: botpm <bot> <to> <text> (a bot made with botlogin)"
    else {
        val (length, data) = botChat(bot, a.drop(2).joinToString(" "))
        gg.rsmod.plugins.content.cmd.conformance.Bots.inject(bot, gg.rsmod.game.message.impl.MessagePrivateMessage(a[1], data, length))
        "bot ${bot.username} pm to ${a[1]}"
    }
}
// DMM-OSRS-GELIJK 33: choose the next reactive guard encounter for a skull test.
gg.rsmod.game.CommandServerCommands.handlers["guardplan"] =
    gg.rsmod.plugins.content.mechanics.pvp.CityGuards::setTestPlan
// N559 D10 (07-12): `botmachine <bot> <id>` - test server only. Bots have no address and no machine id, so the alt-kill rule
// (ValidPkKill.sameAddress: same client machine id or same IP) could not be shown in the game. Giving two bots the same id makes them
// one person's two accounts; 'botmachine <bot> -' clears it again.
gg.rsmod.game.CommandServerCommands.handlers["botmachine"] = { _, a ->
    val bot = cmdBots[a.getOrNull(0) ?: ""]
    val id = a.getOrNull(1)
    if (System.getProperty("rsps.testServer") != "true") "Only on the test server."
    else if (bot == null || id == null) "usage: botmachine <bot> <id>|- (a bot made with botlogin)"
    else {
        bot.uuid = if (id == "-") "" else id
        "bot ${bot.username} machine='${bot.uuid}'"
    }
}
// DUPE-ECONOMIE-GEREEDSCHAP/02 (nachtrun 06-12): `botsave <bot> on|off|now` - test server only. A bot is never saved (NEVER_SAVE_ATTR,
// Conformance bots), so a save-moment proof (who is on disk right after a hand-over = what a hard stop leaves) cannot use bots.
// 'on' lets the plugins' persistNow write this bot (a team account's save under -TestSaves only: JsonPlayerSerializer.teamSaves),
// 'now' writes it at once (= its autosave), 'off' restores the default. The bot has an empty password hash: the probe backs the
// team save up first and puts it back (probes/handover_saves.py).
gg.rsmod.game.CommandServerCommands.handlers["botsave"] = { _, a ->
    val bot = cmdBots[a.getOrNull(0) ?: ""]
    if (System.getProperty("rsps.testServer") != "true") "Only on the test server."
    else if (bot == null || a.getOrNull(1) !in listOf("on", "off", "now")) "usage: botsave <bot> on|off|now (a bot made with botlogin)"
    else {
        when (a[1]) {
            "on" -> bot.attr.remove(gg.rsmod.plugins.api.ext.NEVER_SAVE_ATTR)
            "off" -> bot.attr[gg.rsmod.plugins.api.ext.NEVER_SAVE_ATTR] = true
            "now" -> bot.persistNow()
        }
        "bot ${bot.username} save ${a[1]} (neverSave=${bot.attr[gg.rsmod.plugins.api.ext.NEVER_SAVE_ATTR] == true})"
    }
}
// PAD-KEUZE-REST (01-12): `botfresh <bot> [choice|armageddon]` - test server only. A bot logs in without NEW_ACCOUNT_ATTR = legacy
// cohort = the eight choice quests done and the 'Choose your Deadman path' window locked (Yes did nothing in the bot test). This puts
// it where a brand-new account starts (QuestsSuite.freshAccount); 'armageddon' = the cohort a real new account gets on this server.
gg.rsmod.game.CommandServerCommands.handlers["botfresh"] = { w, a ->
    val bot = cmdBots[a.getOrNull(0) ?: ""]
    val cohort = a.getOrNull(1) ?: "choice"
    val qc = gg.rsmod.plugins.content.quests.foundation.QuestChoices
    if (System.getProperty("rsps.testServer") != "true") "Only on the test server."
    else if (bot == null || cohort !in listOf("choice", "armageddon")) "usage: botfresh <bot> [choice|armageddon] (a bot made with botlogin)"
    else {
        gg.rsmod.plugins.content.cmd.conformance.QuestsSuite.freshAccount(bot)
        if (cohort == "armageddon") {
            bot.attr[qc.COHORT] = qc.ARMAGEDDON
            // A bot logs in as level 126, which already recorded the highest bracket and mirrored every quest of the photo as done.
            bot.attr.remove(gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.REACHED)
            val photo = gg.rsmod.plugins.content.quests.foundation.QuestBrackets.PHOTO_SLOTS
            gg.rsmod.plugins.content.quests.QuestList.ENTRIES.filter { it.slot in photo }.forEach { it.progress.reset(bot) }
        }
        gg.rsmod.plugins.content.quests.QuestStatus.sync(bot)
        "bot ${bot.username} fresh account, cohort ${bot.attr[qc.COHORT]}"
    }
}
gg.rsmod.game.CommandServerCommands.handlers["botlogout"] = { w, a ->
    val bot = cmdBots.remove(a.getOrNull(0) ?: "")
    if (bot == null) "usage: botlogout <name> (a bot made with botlogin)"
    else {
        // Player.handleLogout without the save (as toa_bot.logoutBot): the same hooks a real logout runs.
        runCatching { bot.interruptQueues() }
        runCatching { bot.world.plugins.executeLogout(bot) }
        runCatching { bot.world.unregister(bot) }
        "bot ${bot.username} logged out"
    }
}
// N415 test: `ma2where <name>` - the player's current follower locations (point index, south-west tile) and rotation steps left.
gg.rsmod.game.CommandServerCommands.handlers["ma2where"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null) "usage: ma2where <name>" else {
        val t = gg.rsmod.plugins.content.areas.wilderness.MageArenaIITracking
        val ma2 = gg.rsmod.plugins.content.areas.wilderness.MageArenaII
        "${p.username} locations=${t.locations(p)?.mapIndexed { i, l -> "${gg.rsmod.plugins.content.areas.wilderness.MageArenaII.God.values()[i]}@${l.point}:${l.tile.x},${l.tile.z}" }} steps=${p.attr[t.STEPS_LEFT]}" +
            " started=${ma2.started(p)} completed=${ma2.completed(p)} delivered=${p.attr[ma2.DELIVERED]} trackable=${ma2.trackable(p)}" +
            " usable=${t.usableAt(p.tile)} wild=${p.tile.getWildernessLevel()} symbol=${ma2.assets.symbol}" +
            " held=${gg.rsmod.plugins.content.areas.wilderness.MageArenaII.God.values().filter { ma2.holdsRemains(p, it) }}"
    }
}
// N415 test: `ma2cast <name> <saradomin|guthix|zamorak>` - selects that god spell on autocast (wield an autocasting god weapon first:
// staff of light / void knight mace / staff of the dead), so a scripted `opnpc` fight casts the follower's matching spell.
gg.rsmod.game.CommandServerCommands.handlers["ma2cast"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    val spell = when (a.getOrNull(1)) {
        "saradomin" -> gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell.SARADOMIN_STRIKE
        "guthix" -> gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell.CLAWS_OF_GUTHIX
        "zamorak" -> gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell.FLAMES_OF_ZAMORAK
        // Any other combat spell by its enum name (MA1 duel: e.g. fire_wave with a staff of fire).
        else -> a.getOrNull(1)?.let { n -> gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell.values().firstOrNull { it.name.equals(n, true) } }
    }
    if (p == null || spell == null) "usage: ma2cast <name> <saradomin|guthix|zamorak>" else {
        gg.rsmod.plugins.content.combat.magic.Autocast.select(p, spell, gg.rsmod.plugins.content.combat.magic.Autocast.Mode.STANDARD)
        "${p.username} autocast ${spell.name} -> ${gg.rsmod.plugins.content.combat.magic.Autocast.resolve(p)?.name ?: "REFUSED"}"
    }
}
// N415 test: `ma1duel <name>` - starts the Mage Arena I duel as the Kolodion dialogue does (MageArena.start; 60 base Magic needed).
gg.rsmod.game.CommandServerCommands.handlers["ma1duel"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null) "usage: ma1duel <name>" else "${p.username} duel started=${gg.rsmod.plugins.content.areas.wilderness.MageArena.start(p)} form=${p.attr[gg.rsmod.plugins.content.areas.wilderness.MageArena.FORM] ?: 0}"
}
