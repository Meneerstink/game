package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.every
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals

class CoxHerbloreTests {
    @Test
    fun `selected cicely makes twisted in both click orders even when elder is possible`() {
        for ((first, second) in listOf(20905 to 20912, 20912 to 20905)) {
            N11Fixture().use { f ->
                f.prepare(99, 20905, 20910, 20912, 20801)
                f.mix(first, second)
                f.assertInventory(20910, 20936)
                verify(exactly = 1) { f.player.addXp(Skills.HERBLORE, 13.0, any(), any()) }
            }
        }
    }

    @Test
    fun `gourd with cicely can still make prayer enhance from buchu`() {
        N11Fixture().use { f ->
            f.prepare(99, 20908, 20911, 20912, 20801)
            f.mix(20801, 20912)
            f.assertInventory(20911, 20972)
        }
    }

    @Test
    fun `an unrelated pair does not spend ingredients or award experience`() {
        N11Fixture().use { f ->
            f.prepare(99, 20905, 20910, 20912, 20801)
            f.mix(20910, 20912)
            f.assertInventory(20905, 20910, 20912, 20801)
            verify(exactly = 0) { f.player.addXp(any(), any(), any(), any()) }
        }
    }

    @Test
    fun `noxifer with cicely makes antipoison even when overload is possible`() {
        N11Fixture().use { f ->
            f.prepare(99, 20902, 20924, 20936, 20948, 20912, 20801)
            f.mix(20902, 20912)
            f.assertInventory(20924, 20936, 20948, 25765)
        }
    }

    @Test
    fun `overload uses the selected potion tier and respects the herblore level cap`() {
        N11Fixture().use { f ->
            f.prepare(75, 20902, 20924, 20936, 20948, 20916, 20928, 20940)
            f.mix(20936, 20902)
            f.assertInventory(20916, 20928, 20940, 20992)
        }
    }

    private fun N11Fixture.prepare(level: Int, vararg items: Int) {
        every { skills.getCurrentLevel(Skills.HERBLORE) } returns level
        items.forEachIndexed { index, id -> inventory[index] = Item(local(id)) }
    }

    private fun N11Fixture.mix(first: Int, second: Int) {
        CoxHerblore.mix(player, first, second)
    }

    private fun N11Fixture.assertInventory(vararg expected: Int) {
        val actual = (0 until 28).mapNotNull { inventory[it]?.id }.sorted()
        assertEquals(expected.map(::local).sorted(), actual)
    }

    private fun local(osrs: Int) = requireNotNull(CoxIds.item(osrs)) { "Missing CoX item $osrs" }
}
