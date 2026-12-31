package gg.rsmod.plugins.content.items

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.books.ReadableDocuments
import gg.rsmod.plugins.content.items.food.InedibleFoods
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.skills.prayer.burying.BoneData
import gg.rsmod.plugins.content.skills.recipes.GnomeCooking
import io.mockk.verify
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** SNELPLAN 31-12: options of list 267 that answered nothing. Sources are named in bag_options.plugin.kts and TeaFlask.kt. */
class BagOptionsTests {
    @Test
    fun `a tea flask takes five cups, gives them back and says how much is left`() {
        N11Fixture().use { f ->
            f.inventory[0] = Item(Items.TEA_FLASK)
            assertEquals("There is no tea in this flask.", TeaFlask.lookIn(f.inventory[0]!!))
            repeat(TeaFlask.SERVINGS) {
                f.inventory[1] = Item(Items.CUP_OF_TEA)
                assertTrue(TeaFlask.add(f.player, 0, 1))
                assertEquals(Items.EMPTY_CUP, f.inventory[1]?.id)
            }
            assertEquals("There are 5 servings of tea in this flask.", TeaFlask.lookIn(f.inventory[0]!!))
            f.inventory[1] = Item(Items.CUP_OF_TEA)
            assertFalse(TeaFlask.add(f.player, 0, 1), "The flask is full!")
            assertEquals(Items.CUP_OF_TEA, f.inventory[1]?.id, "the sixth cup stays")
            f.inventory[1] = Item(Items.EMPTY_CUP)
            assertTrue(TeaFlask.pour(f.player, 0, 1))
            assertEquals(Items.CUP_OF_TEA, f.inventory[1]?.id)
            assertEquals(4, TeaFlask.servings(f.inventory[0]!!))
        }
    }

    @Test
    fun `a drink from the tea flask heals 3 of the 99 hitpoints`() {
        N11Fixture().use { f ->
            f.inventory[0] = Item(Items.TEA_FLASK)
            f.inventory[1] = Item(Items.CUP_OF_TEA)
            assertTrue(TeaFlask.add(f.player, 0, 1))
            assertTrue(TeaFlask.drink(f.player, 0))
            verify(exactly = 1) { f.player.alterLifepoints(3, 0) }
            assertEquals(0, TeaFlask.servings(f.inventory[0]!!))
        }
    }

    @Test
    fun `an empty flask pours nothing and nettle tea does not go in`() {
        N11Fixture().use { f ->
            f.inventory[0] = Item(Items.TEA_FLASK)
            f.inventory[1] = Item(Items.EMPTY_CUP)
            assertFalse(TeaFlask.pour(f.player, 0, 1))
            f.inventory[1] = Item(Items.NETTLE_TEA_4240)
            assertFalse(TeaFlask.add(f.player, 0, 1))
        }
    }

    @Test
    fun `burnt gnome food gives the tin back, burnt jogre bones 16 prayer experience`() {
        val rows = File("../../data/cfg/item_empty.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
        val emptied = rows.associate { it[0].toInt() to it[1].toInt() }
        assertEquals(Items.BATTA_TIN, emptied[Items.BURNT_BATTA])
        assertEquals(Items.CRUNCHY_TRAY, emptied[Items.BURNT_CRUNCHIES])
        assertEquals(16.0, BoneData.boneDefinitions[Items.BURNT_JOGRE_BONES]!!.experience)
    }

    @Test
    fun `every half baked gnome dish can be prepared into something and the texts are there`() {
        listOf(Items.HALF_BAKED_BATTA, Items.HALF_BAKED_BOWL, Items.HALF_BAKED_CRUNCHY).forEach { half ->
            assertTrue(GnomeCooking.RECIPES.any { it.parts.keys.first() == half }, "$half")
        }
        assertTrue(Items.CERTIFICATE in ReadableDocuments.entries && Items.KNIGHTS_NOTES_11735 in ReadableDocuments.entries)
        assertTrue(Items.SHRUNK_OGLEROOT in InedibleFoods.refusals && Items.TENTI_PINEAPPLE in InedibleFoods.refusals)
    }
}
