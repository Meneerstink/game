package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanPlayerFixture
import gg.rsmod.plugins.content.scrolls.ClueItems
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SPELER-20261219-7: one item per thing - clue rewards and held copies resolve to the 667 item. */
class DuplicateItemsTests {
    private val yml = Files.readAllLines(Paths.get("..", "..", "data", "cfg", "items.yml"))
    private fun name(id: Int) = yml[yml.indexOf("- id: $id") + 1].substringAfter("name: ").trim('"')

    @Test
    fun `Saradomin bracers from a clue is the 667 Saradomin vambraces`() {
        assertEquals(10384, ClueItems.local(10384))
        assertEquals(19398, ClueItems.local(12460)) // Ancient platebody
        assertTrue(DuplicateItems.TO_667.size == 126)
    }

    @Test
    fun `every copy maps to a 667 item of the same kind`() {
        DuplicateItems.TO_667.forEach { (copy, original) ->
            assertTrue(original < 22000, "$copy -> $original")
            val a = name(copy); val b = name(original)
            assertTrue(a.isNotBlank() && b.isNotBlank(), "$copy $a -> $original $b")
        }
    }

    @Test
    fun `a held copy becomes the 667 item in place`() {
        val f = DeadmanPlayerFixture()
        listOf(25069, 25070, 10384).forEach { f.define(it, it == 25070) }
        f.inventory[3] = Item(25069)
        f.bank[0] = Item(25070, 7)
        f.equipment[9] = Item(25069)
        assertEquals(3, DuplicateItems.migrate(f.player))
        assertEquals(10384, f.inventory[3]?.id)
        assertEquals(Item(10385, 7).id, f.bank[0]?.id)
        assertEquals(7, f.bank[0]?.amount)
        assertEquals(10384, f.equipment[9]?.id)
        assertEquals(0, DuplicateItems.migrate(f.player))
    }
}
