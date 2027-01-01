package gg.rsmod.plugins.content.inter.ge

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** GE-SETS-3112: the six added sets go together and apart at the clerk without an item more or less. */
class GeSetExchangeTests {
    private val added = listOf(GeItemSet.INITIATE, GeItemSet.PROSELYTE_M, GeItemSet.PROSELYTE_F, GeItemSet.ANCESTRAL, GeItemSet.JUSTICIAR, GeItemSet.MASORI_F)

    private fun player(inventory: ItemContainer): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.inventory } returns inventory
        every { player.world.definitions } returns DEFINITIONS
        return player
    }

    private fun contents(inventory: ItemContainer) = inventory.rawItems.filterNotNull().groupBy { it.id }.mapValues { (_, items) -> items.sumOf { it.amount } }

    @Test
    fun `the parts are the pieces the set is named after`() {
        val words = mapOf(GeItemSet.INITIATE to "Initiate", GeItemSet.PROSELYTE_M to "Proselyte", GeItemSet.PROSELYTE_F to "Proselyte",
            GeItemSet.ANCESTRAL to "Ancestral", GeItemSet.JUSTICIAR to "Justiciar", GeItemSet.MASORI_F to "Masori")
        words.forEach { (set, word) ->
            assertEquals(3, set.items.toSet().size, set.name)
            set.items.forEach { id -> assertTrue(DEFINITIONS.get(ItemDef::class.java, id).name.startsWith(word), "${set.name}: $id") }
        }
        assertTrue(GeItemSet.MASORI_F.items.all { DEFINITIONS.get(ItemDef::class.java, it).name.endsWith("(f)") })
        assertEquals("Ancestral robes set", DEFINITIONS.get(ItemDef::class.java, GeItemSet.ANCESTRAL.id).name)
        assertEquals("Justiciar armour set", DEFINITIONS.get(ItemDef::class.java, GeItemSet.JUSTICIAR.id).name)
        assertEquals("Masori armour set (f)", DEFINITIONS.get(ItemDef::class.java, GeItemSet.MASORI_F.id).name)
    }

    @Test
    fun `together and apart again keeps exactly the same items`() {
        added.forEach { set ->
            val inventory = ItemContainer(DEFINITIONS, INVENTORY_KEY)
            val player = player(inventory)
            set.items.forEach { inventory.add(it, 1) }
            packSet(player, set)
            assertEquals(mapOf(set.id to 1), contents(inventory), set.name)
            unpackSet(player, set)
            assertEquals(set.items.associateWith { 1 }, contents(inventory), set.name)
        }
    }

    @Test
    fun `a missing part or a full inventory changes nothing`() {
        added.forEach { set ->
            val short = ItemContainer(DEFINITIONS, INVENTORY_KEY)
            set.items.drop(1).forEach { short.add(it, 1) }
            packSet(player(short), set)
            assertEquals(set.items.drop(1).associateWith { 1 }, contents(short), set.name)

            val full = ItemContainer(DEFINITIONS, INVENTORY_KEY)
            full.add(set.id, 1)
            repeat(full.capacity - 2) { full.add(HATCHET, 1) } // one free slot, the parts need two
            val before = contents(full)
            unpackSet(player(full), set)
            assertEquals(before, contents(full), set.name)
            full.remove(HATCHET, 1)
            unpackSet(player(full), set)
            assertEquals(set.items.associateWith { 1 } + (HATCHET to full.capacity - 3), contents(full), set.name)
        }
    }

    @Test
    fun `a noted set gives noted parts, and one whose parts have no note keeps its note`() {
        added.forEach { set ->
            val inventory = ItemContainer(DEFINITIONS, INVENTORY_KEY)
            val note = assertNotNull(DEFINITIONS.get(ItemDef::class.java, set.id).noteLinkId.takeIf { it > 0 }, set.name)
            inventory.add(note, 2)
            val parts = set.items.map { DEFINITIONS.get(ItemDef::class.java, it).noteLinkId }
            val traded = set.unpackNoted(player(inventory))
            if (parts.all { it > 0 }) {
                assertTrue(traded, set.name)
                assertEquals(parts.associateWith { 1 } + (note to 1), contents(inventory), set.name)
            } else {
                assertFalse(traded, set.name)
                assertEquals(mapOf(note to 2), contents(inventory), set.name)
            }
        }
    }

    companion object {
        private const val HATCHET = 1351
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
        }
    }
}
