package gg.rsmod.plugins.content.quests.tab

import com.displee.cache.CacheLibrary
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.plugins.content.areas.wilderness.bosses.ArtioCombat
import gg.rsmod.plugins.content.areas.wilderness.bosses.OldWildernessBosses
import gg.rsmod.plugins.content.areas.wilderness.bosses.VenenatisCombat
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WorldMapAreasTests {
    private val world =
        mockk<World>(relaxed = true) {
            every { filestore } returns CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "..", "data", "cache").toString(), false, null)
        }

    private fun shown(tile: Tile) = WorldMapAreas.visible(world, DropViewerPlaces.mapTile(tile))

    @Test
    fun `a boss lair shows its entrance and an unmapped place shows nothing`() {
        assertEquals(Tile(3115, 3676), shown(ArtioCombat.SPAWN))
        assertEquals(Tile(3291, 3849), shown(OldWildernessBosses.CALLISTO_SPAWN))
        assertEquals(Tile(3221, 3787), shown(OldWildernessBosses.VETION_SPAWN))
        assertEquals(Tile(3321, 3794), shown(VenenatisCombat.SPAWN))
        assertEquals(Tile(3565, 3289), shown(Tile(3565, 3289)))
        assertEquals(Tile(3405, 3502), shown(Tile(3405, 9902)))
        assertNull(shown(Tile(2986, 4383, 2)))
    }

    @Test
    fun `a boss whose lair is on no map shows the way in`() {
        fun map(name: String, tile: Tile): Tile? {
            val source = mockk<DropSources.Source> { every { this@mockk.name } returns name }
            return WorldMapAreas.visible(world, DropViewerPlaces.mapTile(world, source, DropViewerPlaces.Place(tile, 0, multi = false, safe = false)))
        }
        // Taverley Dungeon has a world map of its own, so the hole to the lair is shown there.
        assertEquals(Tile(2873, 9847), map("Cerberus", Tile(1302, 1314)))
        assertEquals(Tile(3214, 3782), map("Corporeal Beast", Tile(2986, 4383, 2)))
        assertEquals(Tile(3565, 3289), map("Cerberus", Tile(3565, 3289)))
    }
}
