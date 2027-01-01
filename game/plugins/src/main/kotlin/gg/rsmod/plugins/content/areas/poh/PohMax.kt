package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.areas.poh.PohRooms.Built
import gg.rsmod.plugins.content.areas.poh.PohRooms.RoomType

/**
 * MAX-HUIS (owner 1-1-2027 "een maxed poh geven alle rooms max van de max met de itemtool"): the Item Tool's button "Max my house" (staff only)
 * puts every room in the player's own house, on all three floors, each hotspot with its highest piece. The rooms are laid out so that every
 * one can be walked to: a room only goes where a doorway of it meets a doorway of a room that already stands.
 *
 * What stood there is kept under [BACKUP_ROOMS] / [BACKUP_FURNITURE]; stored costumes and pets are not part of a room and stay stored.
 */
object PohMax {
    val BACKUP_ROOMS = AttributeKey<MutableList<String>>(persistenceKey = "poh_rooms_before_max")
    val BACKUP_FURNITURE = AttributeKey<MutableList<String>>(persistenceKey = "poh_furniture_before_max")

    /** Two bedrooms: a servant needs them. */
    private val GROUND =
        RoomType.values().filter { it.buildableOn(PohRooms.GROUND_FLOOR) } + RoomType.BEDROOM
    private val DUNGEON = listOf(RoomType.DUNGEON_JUNCTION, RoomType.DUNGEON_CORRIDOR, RoomType.TREASURE_ROOM)

    /** The whole house: [doors] = the sides (0 west, 1 north, 2 east, 3 south) a room has a doorway on for a rotation, [garden] = the fixed garden's cell. */
    fun plan(
        garden: Pair<Int, Int>,
        gardenDoors: Set<Int>,
        doors: (RoomType, Int) -> Set<Int>,
    ): List<Built> {
        val out = mutableListOf<Built>()
        val ground = layOut(mapOf(garden to gardenDoors), GROUND, emptySet(), PohRooms.GROUND_FLOOR, doors)
        out += ground
        // The halls upstairs stand on their stairs, turned the same way; below a hall the dungeon stairs, below the throne room the oubliette.
        fun over(below: RoomType, type: RoomType, plane: Int) = ground.first { it.type == below }.let { Built(type, it.x, it.z, plane, it.rot) }
        out += over(RoomType.SKILL_HALL, RoomType.SKILL_HALL_UP, PohRooms.UPSTAIRS)
        out += over(RoomType.QUEST_HALL, RoomType.QUEST_HALL_UP, PohRooms.UPSTAIRS)
        val oubliette = over(RoomType.THRONE_ROOM, RoomType.OUBLIETTE, PohRooms.DUNGEON)
        val stairs = over(RoomType.SKILL_HALL, RoomType.DUNGEON_STAIRS, PohRooms.DUNGEON)
        out += oubliette
        out += stairs
        out += layOut(mapOf((stairs.x to stairs.z) to doors(stairs.type, stairs.rot)), DUNGEON, setOf(oubliette.x to oubliette.z), PohRooms.DUNGEON, doors,
            within = ground.map { it.x to it.z } + garden)
        return out
    }

    private fun step(side: Int) = when (side) { 0 -> -1 to 0; 1 -> 0 to 1; 2 -> 1 to 0; else -> 0 to -1 }

    /** The rooms with the most doorways first, each where most doorways meet and the fewest end at a wall. */
    private fun layOut(
        standing: Map<Pair<Int, Int>, Set<Int>>,
        types: List<RoomType>,
        taken: Set<Pair<Int, Int>>,
        plane: Int,
        doors: (RoomType, Int) -> Set<Int>,
        within: List<Pair<Int, Int>> = emptyList(),
    ): List<Built> {
        val open = standing.toMutableMap()
        val out = mutableListOf<Built>()
        for (type in types.sortedByDescending { doors(it, 0).size }) {
            var best: Built? = null
            var bestScore = Int.MIN_VALUE
            for (x in 0 until PlayerHouse.HOUSE_CHUNKS) for (z in 0 until PlayerHouse.HOUSE_CHUNKS) {
                if (x to z in open || x to z in taken) continue
                val cells = open.keys + within + (x to z)
                val max = PohRooms.maxDimension(99)
                if (cells.maxOf { it.first } - cells.minOf { it.first } >= max || cells.maxOf { it.second } - cells.minOf { it.second } >= max) continue
                for (rot in 0..3) {
                    val mine = doors(type, rot)
                    var meet = 0
                    var wall = 0
                    for (side in 0..3) {
                        val (dx, dz) = step(side)
                        val theirs = open[x + dx to z + dz] ?: continue
                        val there = (side + 2) and 3 in theirs
                        if (side in mine && there) meet++ else if (side in mine || there) wall++
                    }
                    if (meet == 0) continue
                    // Doorways that still lead somewhere stay free for the rooms after it.
                    val free = mine.count { side -> step(side).let { (dx, dz) -> x + dx to z + dz !in open && x + dx in 0..7 && z + dz in 0..7 } }
                    val score = meet * 4 - wall * 5 + free * 2
                    if (score > bestScore) {
                        bestScore = score
                        best = Built(type, x, z, plane, rot)
                    }
                }
            }
            val room = best ?: continue
            open[room.x to room.z] = doors(type, room.rot)
            out += room
        }
        return out
    }

    /** The place of the highest piece in a hotspot's list: a linked group (rug, combat ring) has the same levels, so it stays one set. */
    fun highest(hotspot: PohFurniture.Hotspot): PohFurniture.Deco? {
        val decos = hotspot.decos.filterNotNull()
        val top = decos.maxOfOrNull { it.level } ?: return null
        return decos.last { it.level == top }
    }

    /** True when the player stood in his house and sees it now; else it is there the next time he goes in. */
    fun build(player: Player): Boolean {
        val rooms = plan(PlayerHouse.fixedCells(player).getValue(PlayerHouse.Room.GARDEN), PohConstruct.doorSides(player, RoomType.GARDEN, 0)) { type, rot ->
            PohConstruct.doorSides(player, type, rot)
        }
        if (player.attr[BACKUP_ROOMS] == null) {
            player.attr[BACKUP_ROOMS] = (player.attr[PohRooms.ROOMS_ATTR] ?: mutableListOf()).toMutableList()
            player.attr[BACKUP_FURNITURE] = (player.attr[PohRooms.FURNITURE_ATTR] ?: mutableListOf()).toMutableList()
        }
        val style = PlayerHouse.styleOf(player)
        player.attr[PohRooms.ROOMS_ATTR] = rooms.map { it.encode() }.toMutableList()
        player.attr[PohRooms.FURNITURE_ATTR] = mutableListOf()
        for (room in rooms) {
            // Only the keys of the spots are used, and those do not depend on where the house lies.
            PohRooms.spots(player.world, style, room, Tile(3200, 3200)).forEach { spot ->
                val deco = highest(spot.hotspot) ?: return@forEach
                PohRooms.setFurniture(player, spot.key(room), if (spot.hotspot.type == "HABITAT") "${deco.key}#${spot.hotspot.ids.indexOf(spot.loc)}" else deco.key)
            }
        }
        PohRooms.sendRoomCount(player)
        return PlayerHouse.ownsHouseAt(player) && PlayerHouse.rebuild(player)
    }
}
