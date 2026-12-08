package gg.rsmod.plugins.content.inter.ge

import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** INTERFACES-OSRS-GROOTTE/07: the OSRS Item Sets window (451 port) - every GE set has a slot, [proc,script8024] layout. */
class GeItemSetsOsrsTests {
    @Test
    fun `every set has a static slot and maps back`() {
        assertTrue(GeItemSet.values().size <= OsrsUiWindowsPort.ITEMSET_SLOTS, "${GeItemSet.values().size} sets > ${OsrsUiWindowsPort.ITEMSET_SLOTS} slots")
        GeItemSet.values().forEachIndexed { i, set -> assertEquals(set, GeItemSetsOsrs.setAt(GeItemSetsOsrs.component(i))) }
        assertNull(GeItemSetsOsrs.setAt(20))
        assertNull(GeItemSetsOsrs.setAt(GeItemSetsOsrs.component(GeItemSet.values().size)))
        assertEquals(150, GeItemSetsOsrs.FILTER_TEXT)
    }

    @Test
    fun `shown sets are laid out eight per row`() {
        assertEquals(0 to 0, GeItemSetsOsrs.position(0))
        assertEquals(46 * 7 to 0, GeItemSetsOsrs.position(7))
        assertEquals(0 to 48, GeItemSetsOsrs.position(8))
        assertEquals(46 * 2 to 48 * 3, GeItemSetsOsrs.position(26))
    }

    /** Test cache: an id below [NOTED] is unnoted with its noted form at id + [NOTED] (note template 799). */
    private val NOTED = 200_000

    private fun player(vararg items: Pair<Int, Int>): gg.rsmod.game.model.entity.Player {
        val defs = io.mockk.mockk<gg.rsmod.game.fs.DefinitionSet>(relaxed = true)
        val def = { id: Int ->
            gg.rsmod.game.fs.def.ItemDef(id).apply {
                if (id < NOTED) noteLinkId = id + NOTED else { noteLinkId = id - NOTED; noteTemplateId = 799 }
            }
        }
        io.mockk.every { defs.get(gg.rsmod.game.fs.def.ItemDef::class.java, any()) } answers { def(secondArg()) }
        io.mockk.every { defs.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, any()) } answers { def(secondArg()) }
        val world = io.mockk.mockk<gg.rsmod.game.model.World>(relaxed = true)
        io.mockk.every { world.definitions } returns defs
        val inv = gg.rsmod.game.model.container.ItemContainer(defs, 28, gg.rsmod.game.model.container.ContainerStackType.NORMAL)
        items.forEach { (id, n) -> inv.add(id, n) }
        val p = io.mockk.mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        io.mockk.every { p.world } returns world
        io.mockk.every { p.inventory } returns inv
        return p
    }

    /** INTERFACES-OSRS-GROOTTE/38: [proc,itemsets_draw] also counts noted parts (OSRS Wiki: noted items give a noted set). */
    @Test
    fun `noted parts make a set craftable`() {
        val set = GeItemSet.values().first()
        val notedAll = player(*set.items.map { (it + NOTED) to 3 }.toTypedArray())
        assertEquals(set.items.map { it + NOTED }, GeItemSetsOsrs.notedParts(notedAll, set))
        assertTrue(GeItemSetsOsrs.craftable(notedAll, set))
        assertEquals(set.id + NOTED, GeItemSetsOsrs.noted(notedAll, set.id))
        val mixed = player(*set.items.mapIndexed { i, it -> (if (i == 0) it else it + NOTED) to 1 }.toTypedArray())
        assertNull(GeItemSetsOsrs.notedParts(mixed, set))
        assertTrue(!GeItemSetsOsrs.craftable(mixed, set), "half noted, half unnoted = Contents (OSRS)")
        assertTrue(GeItemSetsOsrs.craftable(player(*set.items.map { it to 1 }.toTypedArray()), set))
    }
}
