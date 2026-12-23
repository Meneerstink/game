package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.mechanics.death.PvpDeathBreakables
import gg.rsmod.plugins.content.mechanics.deadman.NigelWares
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** OSRS-ONTBREKEND-2012/09: the 14 recoloured Slayer helmets (import slayer-colours 25969-25996). */
class SlayerHelmColoursTests {
    @Test
    fun `all 28 imported ids are covered, helmet then (i)`() {
        assertEquals((25969..25996).toList(), SlayerHelmColours.ALL.toList())
        assertEquals(14, SlayerHelmColours.Colour.values().size)
    }

    @Test
    fun `heads recolour plain and imbued helmets and come back on disassemble`() {
        val black = SlayerHelmColours.byHead(Items.KBD_HEADS)!!
        assertEquals(25969, SlayerHelmColours.coloured(Items.SLAYER_HELMET, black))
        assertEquals(25970, SlayerHelmColours.coloured(SlayerHelmColours.SLAYER_HELMET_I, black))
        assertNull(SlayerHelmColours.coloured(Items.FULL_SLAYER_HELMET, black))
        assertEquals(Items.SLAYER_HELMET, SlayerHelmColours.base(25969))
        assertEquals(SlayerHelmColours.SLAYER_HELMET_I, SlayerHelmColours.base(25970))
        assertTrue(SlayerHelmColours.isImbued(25970))
        assertEquals(Items.KBD_HEADS, SlayerHelmColours.returnedHead(25970))
        assertNull(SlayerHelmColours.returnedHead(25975))
        assertEquals(setOf(Items.KBD_HEADS, Items.KQ_HEAD, Items.ABYSSAL_HEAD, Items.VORKATHS_HEAD, KourendItems.DARK_CLAW, KourendItems.ALCHEMICAL_HYDRA_HEADS), SlayerHelmColours.Colour.values().mapNotNull { it.head }.toSet())
    }

    @Test
    fun `colours without a source here are sold at Nigel, and every colour drops as a black mask in PvP`() {
        assertEquals(10, NigelWares.HELM_COLOURS.size)
        assertTrue(NigelWares.HELM_COLOURS.all { it.head == null && it.nigelPrice > 0 })
        SlayerHelmColours.ALL.forEach { assertEquals(listOf(Items.BLACK_MASK), PvpDeathBreakables.PVP_BASE[it]) }
    }
}
