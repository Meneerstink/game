package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.interpolate
import gg.rsmod.plugins.content.areas.kourend.lizardmen.LizardmenDrops
import gg.rsmod.plugins.content.drops.DropEntry
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** Restlijst 24-12 punt 8: the minecarts, Boaty and the stone chests next to the OSRS Wiki of 25-12-2026. */
class KourendObjectsTests {
    @Test
    fun `each of the twelve minecarts knows its own station`() {
        assertEquals(12, MinecartNetwork.STATIONS.map { it.label }.toSet().size)
        MinecartNetwork.STATIONS.forEach { assertSame(it, MinecartNetwork.at(it.cart), it.label) }
        assertNull(MinecartNetwork.at(MinecartNetwork.STATIONS[0].cart.transform(40, 0)))
    }

    @Test
    fun `each of the four boats knows its own dock`() {
        assertEquals(4, Boaty.DOCKS.size)
        Boaty.DOCKS.forEach { assertSame(it, Boaty.at(it.boat), it.label) }
    }

    @Test
    fun `a stone chest opens 31,25 percent of the time at level 64 and 60,55 percent at 99`() {
        assertEquals(80, interpolate(StoneChest.LOW, StoneChest.HIGH, 64))
        assertEquals(155, interpolate(StoneChest.LOW, StoneChest.HIGH, 99))
        assertEquals(180, interpolate(StoneChest.LOW_LOCKPICK, StoneChest.HIGH_LOCKPICK, 99))
    }

    @Test
    fun `the loot of a stone chest has the rates of the Wiki`() {
        DropTableFactory.register(StoneChest.table, StoneChest.CHEST, type = DropTableType.CHEST)
        val table = DropTableFactory.tables(mockk<Player>(relaxed = true), StoneChest.CHEST, DropTableType.CHEST)!!.first { it.name == "main" }
        assertEquals(300, table.totalSlots)
        assertEquals(300, table.entries.last().index)
        val chances = DropTableFactory.lineChances(table, 1.0)
        val talisman = table.entries.indexOfFirst { (it.drop as? DropEntry.ItemDrop)?.item?.id == LizardmenDrops.XERICS_TALISMAN_INERT }
        assertEquals(1.0 / 300, chances[talisman], 1e-9)
        // Xerician fabric (66/300) is not in this world: those slots give nothing.
        assertEquals(234.0 / 300, chances.sum(), 1e-9)
    }
}
