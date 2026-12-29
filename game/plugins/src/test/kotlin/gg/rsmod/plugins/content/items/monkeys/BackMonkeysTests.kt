package gg.rsmod.plugins.content.items.monkeys

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.content.mechanics.moderation.AdminItemSorting
import gg.rsmod.plugins.content.mechanics.moderation.AdminItems
import gg.rsmod.plugins.content.mechanics.moderation.AdminItemsTests
import gg.rsmod.plugins.content.skills.agility.LapCounter
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** AAPJES-2912 (owner 2026-12-29: "alle 6 de osrs aapjes", "aapjes ook onder item tool backpacks"). */
class BackMonkeysTests {
    /** With the equipment of items.yml: the Item Tool makes its list once, a bare cache would leave the gear out for every test after this one. */
    private val definitions = AdminItemsTests.definitions
    private val monkeys = BackMonkeys.parse(File("../../" + BackMonkeys.TABLE).readLines())

    @Test
    fun `the six are in the cache under their own names, worn on the back`() {
        assertEquals(listOf("Karamjan monkey", "Zombie monkey", "Maniacal monkey", "Skeleton monkey", "Kruk jr", "Princely monkey"), monkeys.map { it.name })
        for (monkey in monkeys) {
            val def = assertNotNull(definitions.getNullable(ItemDef::class.java, monkey.item), monkey.name)
            assertEquals(monkey.name, def.name)
            assertEquals(EquipmentType.CAPE.id, def.equipSlot, monkey.name)
            val options = def.inventoryMenu.filterNotNull().map { it.lowercase() }
            assertTrue(options.containsAll(listOf("wear", "transform", "lap-count", "release")), "${monkey.name}: $options")
        }
    }

    @Test
    fun `the item tool shows them and the other backpacks under Backpacks`() {
        val shown = AdminItems.entries(definitions).filter { it.category == AdminItemSorting.Category.COSMETIC_BACKPACK && !it.searchOnly }.map { it.id }
        assertTrue(shown.containsAll(monkeys.map { it.item }), "$shown")
        println("BACKPACKS " + shown.map { "$it ${definitions.get(ItemDef::class.java, it).name}" })
        assertTrue(shown.size > monkeys.size, "the backpacks that were there: $shown")
    }

    @Test
    fun `Lap-count reads a course that is counted`() = assertTrue("lap:ape atoll" in LapCounter.COURSES)
}
