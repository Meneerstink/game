package gg.rsmod.plugins.content.items.drop

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getWildernessLevel
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** OSRS Wiki "Drop" and "Wilderness": what a player drops by hand in the Wilderness. */
class WildernessDropsTests {
    private val wilderness = Tile(3040, 3620)
    private val lumbridge = Tile(3222, 3218)

    private fun dropped(
        id: Int,
        tile: Tile,
    ) = GroundItem(id, 1, tile, null).also { WildernessDrops.configure(DEFINITIONS, it) }

    @Test
    fun `an item dropped in the Wilderness is there for everyone at once`() {
        assertTrue(wilderness.getWildernessLevel() > 0)
        listOf(Items.RUNE_LONGSWORD, Items.ABYSSAL_WHIP, Items.COINS_995).forEach {
            val floor = dropped(it, wilderness)
            assertEquals(0, floor.publicCycles, "item $it")
            assertFalse(floor.staysPrivate, "item $it")
            assertNull(floor.despawnCycles, "item $it lies as long as any other drop")
        }
    }

    @Test
    fun `cooked food and potions stay private and are gone after 15 seconds`() {
        listOf(Items.SHARK, Items.LOBSTER, Items.PRAYER_POTION_4).forEach {
            val floor = dropped(it, wilderness)
            assertTrue(floor.staysPrivate, "item $it")
            assertEquals(25, floor.despawnCycles, "item $it")
        }
    }

    @Test
    fun `raw food stays private and keeps its normal time`() {
        val floor = dropped(Items.RAW_SHARK, wilderness)
        assertTrue(floor.staysPrivate)
        assertNull(floor.despawnCycles)
    }

    @Test
    fun `noted food is there for everyone at once`() {
        val note = DEFINITIONS.get(gg.rsmod.game.fs.def.ItemDef::class.java, Items.SHARK).noteLinkId
        val floor = dropped(note, wilderness)
        assertEquals(0, floor.publicCycles)
        assertFalse(floor.staysPrivate)
    }

    @Test
    fun `outside the Wilderness nothing changes`() {
        listOf(Items.RUNE_LONGSWORD, Items.SHARK, Items.RAW_SHARK).forEach {
            val floor = dropped(it, lumbridge)
            assertNull(floor.publicCycles, "item $it")
            assertNull(floor.despawnCycles, "item $it")
            assertFalse(floor.staysPrivate, "item $it")
        }
    }

    @Test
    fun `every drop by hand goes through it`() {
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/scrolls/clue_containers.plugin.kts").readText()
        assertTrue("WildernessDrops.configure(world.definitions, floor)" in plugin)
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun load() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
        }
    }
}
