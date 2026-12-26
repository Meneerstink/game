package gg.rsmod.plugins.content.areas.kourend.karuulm

import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.content.areas.kourend.karuulm.KaruulmArea.HEAT
import gg.rsmod.plugins.content.skills.agility.exactMove
import gg.rsmod.plugins.content.skills.agility.face
import gg.rsmod.plugins.content.skills.agility.hasAgility
import gg.rsmod.plugins.content.skills.agility.obstacle
import gg.rsmod.plugins.content.skills.agility.shortcut
import gg.rsmod.plugins.content.skills.agility.walkToTile

// DONOR-2312-KOUREND-MONSTERS: the floor of the Karuulm Slayer Dungeon (4 damage every tick without the right boots), its Slayer
// task halls and its passages. Rules: OSRS Wiki 'Karuulm Slayer Dungeon'; areas and stairs: Zenyte.

val STEPS_UP = 71767
val STEPS_DOWN = 71768
val ROCKS = 71781
val LAVA_GAP = 71754
val PIPE = 71826
val CAVE_EXIT = 71753
val TUNNEL = 71755

fun startHeat(player: Player) {
    if (KaruulmArea.inDungeon(player.tile)) player.timers[HEAT] = 1
}

KaruulmArea.REGIONS.forEach { region ->
    on_enter_region(region) { startHeat(player) }
    on_exit_region(region) { if (!KaruulmArea.inDungeon(KaruulmArea.tileOf(player))) player.timers.remove(HEAT) }
}
on_login { startHeat(player) }

on_timer(HEAT) {
    val tile = KaruulmArea.tileOf(player)
    if (!KaruulmArea.inDungeon(tile)) return@on_timer
    if (!player.isDead() && KaruulmArea.isHot(tile) && !KaruulmArea.heatProof(player)) {
        player.hit(KaruulmArea.HEAT_DAMAGE, HitType.REGULAR_HIT)
        if (KaruulmArea.heatLineDue(player, world.currentCycle)) player.message(KaruulmArea.HEAT_LINE)
    }
    player.timers[HEAT] = 1
}

can_attack { attacker, target ->
    val line = if (attacker is Player && target is Npc) KaruulmArea.refusal(attacker, target) else null
    if (line != null) (attacker as Player).message(line)
    line == null
}

// ------------------------------------------------------------------------------------------------------------------ passages

/** Over a loc between two tiles: [low] and [high] are the coordinates on its axis in front of and behind it, [lane] the ones across it. */
fun Plugin.cross(vertical: Boolean, low: Int, high: Int, lane: IntRange, anim: Int, cycles: Int, line: String? = null, warn: Boolean = false) {
    val forward = if (vertical) player.tile.z <= low else player.tile.x <= low
    val at = (if (vertical) player.tile.x else player.tile.z).coerceIn(lane)
    fun tile(on: Int) = if (vertical) Tile(at, on, player.tile.height) else Tile(on, at, player.tile.height)
    val from = tile(if (forward) low else high)
    val to = tile(if (forward) high else low)
    val direction = if (vertical) (if (forward) Direction.NORTH else Direction.SOUTH) else (if (forward) Direction.EAST else Direction.WEST)
    fun go() =
        obstacle {
            walkToTile(player, from)
            face(player, direction)
            wait(1)
            player.animate(anim)
            exactMove(player, to, delay = cycles, direction = direction)
            line?.let { player.filterableMessage(it) }
        }
    if (!warn || !KaruulmArea.inLobby(player.tile) || KaruulmArea.heatProof(player)) {
        go()
        return
    }
    // One question before he leaves the cool chamber without the boots.
    player.queue {
        messageBox("The floor beyond this point is extremely hot. Without boots of stone, boots of brimstone or granite boots you will quickly burn to death.")
        if (options("Climb over the rocks.", "Stay here.", title = "Go on without protection?") == 1) go()
    }
}

val CLIMB = 839
val JUMP = 3067
val OVER_ROCKS = "You climb over the rocks."

shortcut(ROCKS, "climb") {
    when (player.getInteractingGameObj().tile.x) {
        1302 -> cross(false, 1301, 1303, 10205..10206, CLIMB, 60, OVER_ROCKS, warn = true)
        1311 -> cross(true, 10214, 10216, 1311..1312, CLIMB, 60, OVER_ROCKS, warn = true)
        1321 -> cross(false, 1320, 1322, 10205..10206, CLIMB, 60, OVER_ROCKS, warn = true)
    }
}

// Into the wyrm and hydra halls that need a task.
// Night run 26-12: a wall piece and the lava lie between him and the object on both sides ("I can't reach that!" for everyone).
world.plugins.setObjApproachDistance(LAVA_GAP, 4)
shortcut(LAVA_GAP, "jump") {
    val gap = player.getInteractingGameObj().tile
    cross(true, gap.z - 1, gap.z + 4, gap.x..gap.x + 3, JUMP, 45)
}

// Between the drake hall that needs a task and the rest of the middle floor.
shortcut(TUNNEL, "crawl through") { cross(false, 1329, 1336, 10238..10239, 844, 180) }

shortcut(PIPE, "enter") {
    if (!player.hasAgility(88, "You need an Agility level of 88 to squeeze through this pipe.")) return@shortcut
    val west = player.getInteractingGameObj().tile.x == 1316
    obstacle {
        player.animate(749)
        wait(2)
        player.moveTo(if (west) Tile(1346, 10232, 0) else Tile(1316, 10213, 0))
        player.animate(748)
        wait(1)
    }
}

/** The four flights of steps between the three floors; he keeps the lane he stands in (Skretzo shortest-path transports). */
shortcut(STEPS_UP, "climb") {
    val z = player.tile.z
    player.moveTo(if (player.getInteractingGameObj().tile.height == 0) Tile(1334, z.coerceIn(10205, 10206), 1) else Tile(1318, z.coerceIn(10188, 10189), 2))
}
shortcut(STEPS_DOWN, "climb") {
    val z = player.tile.z
    player.moveTo(if (player.getInteractingGameObj().tile.height == 1) Tile(1329, z.coerceIn(10205, 10206), 0) else Tile(1313, z.coerceIn(10188, 10189), 1))
}

// ---------------------------------------------------------------------------------------------------------------------- outside

val ELEVATOR = intArrayOf(70365, 70472)

ELEVATOR.forEach { id -> shortcut(id, "activate") { player.moveTo(Tile(1312, 10188, 0)) } }
shortcut(CAVE_EXIT, "exit") { player.moveTo(Tile(1311, 3806, 0)) }

/** The two rock climbs on the east flank of the mountain (Agility 29 and 62). */
fun Plugin.flank(level: Int, bottom: Tile, top: Tile) {
    if (!player.hasAgility(level, "You need an Agility level of $level to climb these rocks.")) return
    val up = player.tile.z < (bottom.z + top.z) / 2
    obstacle {
        walkToTile(player, if (up) bottom else top)
        face(player, Direction.NORTH)
        wait(1)
        player.animate(740)
        exactMove(player, if (up) top else bottom, delay = 180, direction = Direction.NORTH)
        player.animate(-1)
    }
}
shortcut(70395, "climb") { flank(29, Tile(1324, 3777, 0), Tile(1324, 3785, 0)) }
shortcut(70394, "climb") { flank(62, Tile(1324, 3787, 0), Tile(1324, 3795, 0)) }
