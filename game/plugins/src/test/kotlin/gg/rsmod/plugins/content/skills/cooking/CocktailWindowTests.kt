package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** INTERFACES-OSRS-GROOTTE/63: what the server draws in the OSRS window aluft_cooking 49 (enum_2323, gnome_cuisine scripts). */
class CocktailWindowTests {
    private val mixes = CocktailMaking.MIXES.values.toList()

    @Test fun `the seven cocktails are in the OSRS order with the OSRS levels and ingredient order`() {
        assertEquals(OsrsUiWindowsPort.GNOME_COCKTAILS.size, mixes.size)
        assertEquals(CocktailMaking.ICONS.size, mixes.size)
        assertEquals(listOf(6, 8, 18, 20, 32, 33, 37), mixes.map { it.level })
        assertEquals(listOf(Items.MIXED_BLAST, Items.MIXED_PUNCH, Items.MIXED_BLIZZARD, Items.MIXED_SGG, Items.MIXED_DRAGON,
            Items.MIXED_SATURDAY, Items.MIXED_BLURBERRY_SPECIAL), mixes.map { it.output })
        // struct_596 wizard_blizzard: vodka 2, gin 1, lime 1, lemon 1, orange 1
        assertEquals(listOf(Items.VODKA to 2, Items.GIN to 1, Items.LIME to 1, Items.LEMON to 1, Items.ORANGE to 1),
            mixes[2].ingredients.toList())
        // struct_599 chocolate_saturday: whisky, chocolate bar, equa leaves, bucket of milk
        assertEquals(listOf(Items.WHISKY, Items.CHOCOLATE_BAR, Items.EQUA_LEAVES, Items.BUCKET_OF_MILK), mixes[5].ingredients.keys.toList())
        assertEquals(listOf(2084, 2048, 2054, 2080, 2092, 2074, 2064), CocktailMaking.ICONS)
    }

    @Test fun `a cocktail is green only with the level and every ingredient`() {
        val sgg = mixes[3] // vodka 1, lime 3
        val full = mapOf(Items.VODKA to 1, Items.LIME to 3)
        assertTrue(CocktailMaking.canMake(20, sgg) { full[it] ?: 0 })
        assertFalse(CocktailMaking.canMake(19, sgg) { full[it] ?: 0 })
        assertFalse(CocktailMaking.canMake(99, sgg) { if (it == Items.LIME) 2 else 1 })
    }

    @Test fun `ingredient slots are centred, grey with a dummy when short and green when enough`() {
        val sgg = mixes[3]
        val slots = CocktailMaking.slots(sgg, { if (it == Items.VODKA) 4 else 2 }) { "item$it" }
        assertEquals(listOf(93, 156), slots.map { it.x })
        assertEquals(CocktailMaking.Slot(93, Items.VODKA, "<col=00ff00>4/1", "item${Items.VODKA}"), slots[0])
        assertEquals(CocktailMaking.Slot(156, 9555, "<col=9f9f9f>2/3", "item${Items.LIME}"), slots[1])
        // gin and whisky have no own dummy: aluft_bottle_dummy
        val dragon = CocktailMaking.slots(mixes[4], { 0 }) { "" }
        assertEquals(listOf(9557, 9491, 9496), dragon.map { it.item })
        assertEquals(listOf(62, 125, 188), dragon.map { it.x }) // 63 i + 63 / 2 * 2 (integer division, as the script)
        assertEquals(listOf(0, 63, 126, 189, 252), CocktailMaking.slots(mixes[6], { 0 }) { "" }.map { it.x })
    }
}
