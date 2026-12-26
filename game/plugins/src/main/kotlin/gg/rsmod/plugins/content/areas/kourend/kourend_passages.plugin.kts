package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.plugins.content.skills.agility.exactMove
import gg.rsmod.plugins.content.skills.agility.hasAgility
import gg.rsmod.plugins.content.skills.agility.obstacle
import gg.rsmod.plugins.content.skills.agility.shortcut
import gg.rsmod.plugins.content.skills.agility.walkToTile

/*
 * KOUREND-RESTEN-2512: the Agility shortcuts of Great Kourend that answered nothing. Tiles and levels: Skretzo shortest-path
 * agility_shortcuts.tsv; ids are the local ones of the Kourend map import. Gangplanks, caves and lifts are data:
 * data/cfg/object-teleports/batch-kourend.json.
 */
val STEP_ON_STONE = 741
val CLIMB_OVER = 839
val CLIMB_ALONG = 740

/** Crosses from the end he is nearest to over [via] to the other one. */
fun crossing(id: Int, option: String, level: Int, a: Tile, b: Tile, via: List<Tile>, anim: Int, cycles: Int) {
    // The stones lie in the water: the click acts from the bank.
    if (anim == STEP_ON_STONE) world.plugins.setObjApproachDistance(id, 4)
    shortcut(id, option) {
        if (!player.hasAgility(level)) return@shortcut
        val there = player.tile.getDistance(a) <= player.tile.getDistance(b)
        obstacle {
            walkToTile(player, if (there) a else b)
            val path = (if (there) via else via.reversed()) + (if (there) b else a)
            path.forEach { next ->
                player.faceTile(next)
                player.animate(anim)
                exactMove(player, next, delay = cycles)
                if (path.size > 1) wait(1)
            }
            player.animate(-1)
        }
    }
}

// The gangplank of the west quay of Port Piscarilius: from the dock tile next to it the server said "I can't reach that!" (bot, 25-12).
world.plugins.setObjApproachDistance(71296, 2)

// The river west of Shayzien (level 40) and the pond of the Hosidius farms (level 45).
crossing(62736, "cross", 40, Tile(1614, 3570), Tile(1610, 3570), listOf(Tile(1612, 3570)), STEP_ON_STONE, 35)
crossing(62737, "cross", 40, Tile(1607, 3571), Tile(1603, 3571), listOf(Tile(1605, 3571)), STEP_ON_STONE, 35)
crossing(70120, "cross", 45, Tile(1724, 3551), Tile(1720, 3551), listOf(Tile(1722, 3551)), STEP_ON_STONE, 35)

// Arceuus: the rocks to the dense runestone (level 73, 52, 69) and the boulder on the way to the Dark Altar (level 49).
listOf(69617, 69618).forEach { crossing(it, "climb", 73, Tile(1742, 3854), Tile(1752, 3854), emptyList(), CLIMB_ALONG, 270) }
// Five tiles wide: a click on the rock of the far side climbs too, instead of a walk around the mountain.
listOf(69620, 69621).forEach { world.plugins.setObjApproachDistance(it, 6) }
listOf(69620, 69621).forEach { crossing(it, "climb", 52, Tile(1769, 3849), Tile(1774, 3849), emptyList(), CLIMB_ALONG, 150) }
crossing(70530, "climb", 69, Tile(1761, 3874), Tile(1761, 3872), emptyList(), CLIMB_OVER, 60)
crossing(69623, "jump", 49, Tile(1776, 3884), Tile(1776, 3880), listOf(Tile(1776, 3882)), STEP_ON_STONE, 35)

// AUDIT-2612: the Crabclaw Caves (level 18, Skretzo agility_shortcuts.tsv: crevice 31695/31696, rocks 31679, stepping stones 31699).
listOf(74202, 74203).forEach { crossing(it, "enter", 18, Tile(1711, 9824), Tile(1711, 9820), emptyList(), 844, 90) }
crossing(74204, "climb", 18, Tile(1689, 9801), Tile(1687, 9801), emptyList(), CLIMB_OVER, 60)
crossing(74205, "cross", 18, Tile(1708, 9800), Tile(1702, 9800), listOf(Tile(1706, 9800), Tile(1704, 9800)), STEP_ON_STONE, 35)

// The roots in the dungeon of the Woodcutting Guild: one step over them from either side.
listOf(74140, 74141).forEach { id ->
    shortcut(id, "step-over") {
        val root = player.getInteractingGameObj()
        val alongZ = kotlin.math.abs(player.tile.z - root.tile.z) >= kotlin.math.abs(player.tile.x - root.tile.x)
        val from = player.tile
        val to =
            if (alongZ) Tile(from.x, root.tile.z * 2 - from.z, from.height) else Tile(root.tile.x * 2 - from.x, from.z, from.height)
        if (from.getDistance(to) != 2) return@shortcut
        obstacle {
            player.faceTile(to)
            player.animate(CLIMB_OVER)
            exactMove(player, to, delay = 60)
        }
    }
}

// Places OSRS closes behind content this world does not have (owner 23-12: no Wintertodt, no Hespori): a line instead of a dead click.
fun closed(id: Int, option: String, line: String) = shortcut(id, option) { player.message(line) }
closed(70072, "enter", "The Doors of Dinh are sealed.")
closed(70072, "peek", "The Doors of Dinh are sealed.")
closed(70460, "enter", "The cave has been blocked off.")
closed(74201, "climb-down", "The tunnel has collapsed further down.") // AUDIT-2612, ADAPTED: the quest cave behind it is not on this map
