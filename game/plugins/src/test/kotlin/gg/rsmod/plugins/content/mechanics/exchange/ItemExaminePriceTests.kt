package gg.rsmod.plugins.content.mechanics.exchange

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ItemExaminePriceTests {
    @Test
    fun `a stack shows total and unit prices in OSRS order`() {
        assertEquals(
            "Price of 2 x Rune arrow: GE <col=ef1020>2,400</col> (<col=ef1020>1,200</col>ea)  HA <col=ef1020>12</col> (<col=ef1020>6</col>ea)  LA <col=ef1020>8</col> (<col=ef1020>4</col>ea)",
            ItemExaminePrice.format("Rune arrow", 2, listOf("GE" to 1200, "HA" to 6, "LA" to 4)),
        )
    }

    @Test
    fun `large stacks use a short prefix and totals above an integer`() {
        assertEquals(
            "Price: GE <col=ef1020>214,748,364,700,000</col> (<col=ef1020>2,147,483,647</col>ea)",
            ItemExaminePrice.format("Rune arrow", 100_000, listOf("GE" to Int.MAX_VALUE)),
        )
        assertNull(ItemExaminePrice.format("Rune arrow", 1, emptyList()))
    }
}
