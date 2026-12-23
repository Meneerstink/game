package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.plugins.content.quests.foundation.bracket.GLARIAL_TOMB
import gg.rsmod.plugins.content.quests.foundation.bracket.GUARD_TILE
import gg.rsmod.plugins.content.quests.foundation.bracket.HINING_POST
import gg.rsmod.plugins.content.quests.foundation.bracket.IORWERTH_POST
import gg.rsmod.plugins.content.quests.foundation.bracket.RegicideWorld
import gg.rsmod.plugins.content.quests.foundation.bracket.ELF_TRACKER_POST
import gg.rsmod.plugins.content.quests.foundation.bracket.TRACKS_POST
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassCaves
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassIban
import gg.rsmod.plugins.content.quests.foundation.bracket.UndergroundPassOrbs
import gg.rsmod.plugins.content.quests.foundation.bracket.WaterfallDungeon
import gg.rsmod.plugins.testutil.RealMapWorld
import kotlin.test.Test
import kotlin.test.assertTrue

/** Underground Pass and Regicide on the real map: nobody lands inside a wall or in a closed pocket. */
class BracketRouteMapTests {
    private val collision get() = RealMapWorld.world.collision

    /** Walls along the edge are fine; somebody has to be able to step onto the tile and walk on from there. */
    private fun enterable(tile: Tile) = Direction.NESW.any { collision.canStep(tile.step(it), it.getOpposite()) }

    private fun check(tiles: Map<String, Tile>, room: Int) {
        val bad = tiles.filter { (_, tile) -> !enterable(tile) || Landing.pocket(collision, tile, room).size < room }
        bad.forEach { (name, tile) -> println("BAD $name $tile enterable=${enterable(tile)} pocket=${Landing.pocket(collision, tile, room).size} near=${Landing.resolve(collision, tile)}") }
        assertTrue(bad.isEmpty(), "blocked or enclosed: $bad")
    }

    @Test
    fun `every landing of the Underground Pass is open ground`() =
        check(
            with(UndergroundPassCaves) {
                mapOf("SURFACE" to SURFACE, "ENTRANCE" to ENTRANCE, "SWAMP_FALL" to SWAMP_FALL, "BRIDGE_WEST" to BRIDGE_WEST, "BRIDGE_EAST" to BRIDGE_EAST,
                    "LEDGE_NORTH" to LEDGE_NORTH, "LEDGE_SOUTH" to LEDGE_SOUTH, "PEG_WEST" to PEG_WEST, "PEG_EAST" to PEG_EAST, "GRID_RETURN" to GRID_RETURN, "GRID_EXIT" to GRID_EXIT,
                    "TUNNEL_NORTH" to Tile(2370, 9666), "TUNNEL_UNICORN" to Tile(2401, 9610), "TUNNEL_SOUTH" to Tile(2376, 9610))
            } + with(UndergroundPassOrbs) {
                mapOf("FIRST_WELL" to FIRST_WELL, "BELOW_FIRST_WELL" to BELOW_FIRST_WELL, "LAIR_ENTRY" to LAIR_ENTRY, "LAIR_RETURN" to LAIR_RETURN,
                    "LAIR_NORTH_STAIRS" to LAIR_NORTH_STAIRS, "LAIR_SOUTH_STAIRS" to LAIR_SOUTH_STAIRS, "DWARF_CAVERN" to DWARF_CAVERN,
                    "KALRAG_CAVERN" to KALRAG_CAVERN, "LAST_CAVE_EXIT" to LAST_CAVE_EXIT)
            } + mapOf("TEMPLE_ENTRANCE" to UndergroundPassIban.TEMPLE_ENTRANCE, "DEFEAT_EXIT" to UndergroundPassIban.DEFEAT_EXIT),
            room = 12,
        )

    @Test
    fun `both sides of Iban's temple doors are free`() {
        for (door in listOf(Tile(2143, 4648, 1), Tile(2143, 4647, 1))) {
            val (inside, outside) = UndergroundPassIban.templeDoorSides(door)
            assertTrue(enterable(inside) && enterable(outside), "$door $inside $outside")
        }
    }

    @Test
    fun `every landing and meeting place of Regicide is open ground`() =
        check(
            with(RegicideWorld) {
                mapOf("WELL_EAST" to WELL_EAST, "WELL_WEST" to WELL_WEST, "CAVE_INSIDE" to CAVE_INSIDE, "ISAFDAR_ENTRY" to ISAFDAR_ENTRY, "CATAPULT_VIEW" to CATAPULT_VIEW)
            } + mapOf("guard" to GUARD_TILE, "tracker" to ELF_TRACKER_POST, "Iorwerth" to IORWERTH_POST, "camp" to HINING_POST, "tracks" to TRACKS_POST),
            room = 12,
        )

    @Test
    fun `the Well of Voyage leads on foot to the cave mouth`() {
        assertTrue(RegicideWorld.CAVE_INSIDE in Landing.pocket(collision, RegicideWorld.WELL_WEST, 6000))
        assertTrue(RegicideWorld.CATAPULT_VIEW in Landing.pocket(collision, Tile(2183, 3180), 2000))
    }

    @Test
    fun `the way through the waterfall and Glarial's tomb is open ground`() {
        with(WaterfallDungeon) {
            check(mapOf("DOWNSTREAM" to DOWNSTREAM, "DUNGEON_ENTRY" to DUNGEON_ENTRY, "TOMB_ENTRY" to TOMB_ENTRY, "TOMB_SURFACE" to TOMB_SURFACE, "DRY_HALL" to DRY_HALL, "guardian" to GLARIAL_TOMB), room = 12)
            check(mapOf("RIVER_BANK" to RIVER_BANK, "ISLAND" to ISLAND, "CHALICE_CORRIDOR" to CHALICE_CORRIDOR), room = 2)
            // LEDGE is not checked: a ledge of one tile between the barrel and the waterfall door, both used from that tile.
            // The double doors of the dungeon open for everybody: the route is checked up to them and on from behind them.
            val entry = Landing.pocket(collision, DUNGEON_ENTRY, 4000)
            val cave = Landing.pocket(collision, Tile(2533, 9556), 4000)
            val closed =
                mapOf(
                    "raft to the rope spot" to (ROPE_SPOT in Landing.pocket(collision, RIVER_BANK, 400)),
                    "island to the tree" to (Tile(2511, 3466) in Landing.pocket(collision, ISLAND, 100)),
                    "entry to the west double door" to (Tile(2564, 9881) in entry),
                    "west double door to the first door" to (Tile(2568, 9893) in Landing.pocket(collision, Tile(2564, 9882), 4000)),
                    "entry to the east double door" to (Tile(2581, 9875) in entry),
                    "east double door to the crates" to (Tile(2592, 9881) in Landing.pocket(collision, Tile(2582, 9875), 4000)),
                    "first door to the second" to (CHALICE_CORRIDOR in Landing.pocket(collision, Tile(2568, 9894), 400)),
                    "hall to the chalice" to (CHALICE_ROOM in Landing.pocket(collision, DRY_HALL, 400)),
                    "tomb to the guardian" to (GLARIAL_TOMB in Landing.pocket(collision, TOMB_ENTRY, 400)),
                    "Tree Gnome Village cave to Golrie" to (Tile(2515, 9575) in cave),
                    "Tree Gnome Village cave to the key" to (Tile(2548, 9566) in cave),
                ).filterValues { !it }.keys
            assertTrue(closed.isEmpty(), "no way on foot: $closed")
        }
    }

    @Test
    fun `the Tyras guard can be reached from the west side of the dense forest only`() {
        assertTrue(GUARD_TILE in Landing.pocket(collision, Tile(2231, 3148), 40), "the guard is out of reach after the last trees")
        assertTrue(GUARD_TILE !in Landing.pocket(collision, Tile(2240, 3148), 600), "the forest does not hold the player back")
    }

    /** The pit under the first swamp: over its rockslides (climbed to the opposite side) to the pile of rocks that leads out. */
    @Test
    fun `the pit under the swamp leads over the rockslides to the way out`() {
        val slides = listOf(Tile(2448, 9650), Tile(2455, 9647), Tile(2456, 9633), Tile(2467, 9646), Tile(2479, 9629))
        val reached = Landing.pocket(collision, UndergroundPassCaves.SWAMP_FALL, 6000).toMutableSet()
        // The pile of rocks is two by two, with its south-west corner on 2442,9651.
        val exit = listOf(Tile(2442, 9651), Tile(2443, 9651), Tile(2442, 9652), Tile(2443, 9652))
        val besideExit = exit.flatMap { rock -> Direction.NESW.map { rock.step(it) } }.filter { it !in exit }
        println("PIT start=${reached.size}")
        var grown = true
        while (grown) {
            grown = false
            for (slide in slides) for (dir in Direction.NESW) {
                val far = slide.step(dir)
                if (slide.step(dir.getOpposite()) !in reached || far in reached) continue
                val pocket = Landing.pocket(collision, far, 6000)
                println("PIT over $slide $dir -> $far pocket=${pocket.size}")
                reached += pocket
                grown = true
            }
        }
        println("PIT end=${reached.size} exit sides=${besideExit.filter { it in reached }}")
        assertTrue(besideExit.any { it in reached }, "nobody gets out of the pit")
    }
}
