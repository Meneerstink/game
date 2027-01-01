package gg.rsmod.game.tools.importer

import kotlin.test.Test
import kotlin.test.assertEquals

/** STORE-INHOUD-2912: the chests of the two keys in the colours of the plate he picked. */
class StoreKeyChestToolTests {
    private fun hsl(h: Int, s: Int, l: Int) = h shl 10 or (s shl 7) or l

    @Test
    fun `black and red with a white skull, gold and black with a golden skull`() {
        val wood = hsl(7, 4, 45)
        val bands = hsl(6, 5, 28)
        val skull = hsl(14, 1, 90)
        val eyes = 0
        assertEquals(listOf(hsl(0, 0, 20), hsl(0, 7, 30), hsl(10, 0, 90), hsl(0, 7, 48)), listOf(wood, bands, skull, eyes).map { StoreKeyChestTool.recolour(it, false) })
        assertEquals(listOf(hsl(7, 6, 61), hsl(0, 0, 17), hsl(7, 6, 55), hsl(0, 7, 48)), listOf(wood, bands, skull, eyes).map { StoreKeyChestTool.recolour(it, true) })
    }
}
