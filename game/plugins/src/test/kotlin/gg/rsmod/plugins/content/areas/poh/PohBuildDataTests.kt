package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.plugins.api.cfg.Items
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Night run 2026-10-10 (building mode): the buildable pieces carry the OSRS Wiki data, the theme edging covers OSRS's 60 garden
 * tiles with a piece for every space, and the house locations / rooms stay consistent.
 */
class PohBuildDataTests {
    @Test
    fun `room cost line is red without enough coins and plain with them (poh_add_room_costupdate)`() {
        assertTrue(PohBuildUi.costText(999, 1_000).startsWith("<col="), "too few coins: red")
        assertEquals("1,000 coins", PohBuildUi.costText(1_000, 1_000), "exactly enough: plain (yellow) text")
    }

    @Test
    fun `dining tables are the OSRS table space list`() {
        val mahogany = PohBuild.DINING_TABLES.single { it.obj == 13298 }
        assertEquals(52, mahogany.level)
        assertEquals(840.0, mahogany.xp)
        assertEquals(listOf(Items.MAHOGANY_PLANK to 6), mahogany.materials)
        assertEquals(listOf(10, 22, 31, 38, 45, 52, 72), PohBuild.DINING_TABLES.map { it.level })
        assertEquals((13293..13299).toList(), PohBuild.DINING_TABLES.map { it.obj })
    }

    @Test
    fun `the three OSRS garden themes are free at their OSRS level`() {
        // SPELER-20261224-31 (owner 24-12): Zen 65, Otherworldly 75, Volcanic 85 (OSRS Wiki), no materials, no tools, no experience.
        assertEquals(listOf("Zen theme" to 65, "Otherworldly theme" to 75, "Volcanic theme" to 85), PohBuild.THEMES.map { it.name to it.level })
        assertEquals(75, PohBuild.OTHERWORLDLY.level)
        assertTrue(PohBuild.THEMES.all { it.materials.isEmpty() && it.xp == 0.0 && !it.plant && !it.needsTools })
        // Each theme has a piece for every edging space, and the Otherworldly ones are the geometry-matched A23 pieces.
        PlayerHouse.GardenTheme.values().forEach { theme ->
            assertEquals(7, theme.edges.size)
            assertTrue(PlayerHouse.THEME_EDGES.all { theme.edge(it.space) > 0 })
            assertTrue(theme.theme in PlayerHouse.PLACED_OBJECTS && PlayerHouse.PLACED_OBJECTS.containsAll(theme.edges))
        }
        PlayerHouse.OTHERWORLDLY_EDGES.forEach { (space, piece) -> assertEquals(piece, PlayerHouse.GardenTheme.OTHERWORLDLY.edge(space)) }
        // The data rows the built Superior garden uses are the same locs (PohFurnitureData SG_<THEME>_EDGE1..7).
        PlayerHouse.GardenTheme.values().forEach { theme ->
            assertEquals(theme.theme, PohFurniture.DECOS.getValue("SG_${theme.name}_THEME").objs.first())
            (1..7).forEach { i -> assertEquals(theme.edges[i - 1], PohFurniture.DECOS.getValue("SG_${theme.name}_EDGE$i").objs.first()) }
        }
    }

    @Test
    fun `numbered plant spaces are build spots too`() {
        // SPELER-20261224-29/-30: "Small Plant space 1" did not end in " space" and stayed in the fixed garden in every mode.
        listOf("small plant space 1", "big plant space 2", "tree space", "centrepiece space").forEach { assertTrue(PlayerHouse.isSpaceName(it), it) }
        listOf("door hotspot", "spacesuit", "space rock 1b").forEach { assertTrue(!PlayerHouse.isSpaceName(it), it) }
        // The fixed rooms' placeholder "Window" 13830 (the 'witte deuren') becomes the style's window like in the built rooms.
        val source = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh/PlayerHouse.kt").readText()
        val furnish = source.substringAfter("private fun furnishRooms(").substringBefore("private fun furnishChapel(")
        assertTrue("obj.id == PohRooms.WINDOW_SPACE ->" in furnish && "PohRooms.windowOf(style)" in furnish)
    }

    @Test
    fun `theme edging covers the OSRS garden tiles once each`() {
        val tiles = PlayerHouse.THEME_EDGES.map { it.x to it.z }
        assertEquals(60, tiles.size)
        assertEquals(tiles.size, tiles.toSet().size)
        assertTrue(tiles.all { (x, z) -> x in 0..7 && z in 0..7 })
        assertTrue(PlayerHouse.THEME_EDGES.all { it.space in PlayerHouse.OTHERWORLDLY_EDGES })
        // The 2x2 theme itself (6,6)-(7,7) keeps its corner pieces under it, the doorways stay walkable ground decoration.
        assertTrue(PlayerHouse.THEME_EDGES.all { it.rot in 0..3 })
    }

    @Test
    fun `house locations`() {
        val offered = PlayerHouse.Location.values().filter { it.offered }
        assertFalse(PlayerHouse.Location.YANILLE in offered)
        assertEquals(PlayerHouse.Location.values().size, PlayerHouse.Location.values().map { it.portal }.toSet().size)
        assertEquals(PlayerHouse.Location.RIMMINGTON, PlayerHouse.Location.values().first())
    }

    @Test
    fun `room plan has one room per chunk around the garden`() {
        val offsets = PlayerHouse.Room.values().map { it.dx to it.dz }
        assertEquals(offsets.size, offsets.toSet().size)
        assertTrue(PlayerHouse.Room.values().filter { it != PlayerHouse.Room.GARDEN }.all { kotlin.math.abs(it.dx) + kotlin.math.abs(it.dz) == 1 })
        assertEquals(5, PlayerHouse.ROOM_COUNT)
    }

    @Test
    fun `the dungeon offers the OSRS rooms only - no 2009 dungeon pit`() {
        val dungeon = PohRooms.RoomType.values().filter { it.buildableOn(PohRooms.DUNGEON) }
        assertEquals(
            setOf(PohRooms.RoomType.DUNGEON_CORRIDOR, PohRooms.RoomType.DUNGEON_JUNCTION, PohRooms.RoomType.DUNGEON_STAIRS, PohRooms.RoomType.TREASURE_ROOM),
            dungeon.toSet(),
        )
        assertFalse(PohRooms.RoomType.DUNGEON_PIT.buildableOn(PohRooms.DUNGEON))
        // a pit built before 27-11 still loads (bestaand bezit blijft)
        assertEquals(PohRooms.RoomType.DUNGEON_PIT, PohRooms.Built.decode("DUNGEON_PIT,0,0,-1,0")?.type)
    }
}
