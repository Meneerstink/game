package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 30-12: a full bank swallowed the load, and beef alched while Bill waited for an answer was banked anyway. */
class BeefyBankTests {
    private val definitions =
        mockk<DefinitionSet>(relaxed = true).also { defs ->
            for (id in listOf(BEEF, OTHER)) every { defs.get(ItemDef::class.java, id) } returns ItemDef(id).apply { name = "item $id" }
        }

    private fun pack(beef: Int) = ItemContainer(definitions, 28, ContainerStackType.NORMAL).apply { if (beef > 0) add(BEEF, beef) }

    private fun bank(slots: Int = 5) = ItemContainer(definitions, slots, ContainerStackType.STACK)

    @Test
    fun `nine of ten go to the bank and Bill keeps one`() {
        val pack = pack(10)
        val bank = bank()
        assertEquals(BeefyBank.Result.DONE, BeefyBank.send(pack, bank, BEEF, 10, 9))
        assertEquals(0, pack.getItemCount(BEEF))
        assertEquals(9, bank.getItemCount(BEEF))
    }

    @Test
    fun `a full bank leaves the load in the backpack`() {
        val pack = pack(10)
        val bank = bank(slots = 1).apply { add(OTHER, 1) }
        assertEquals(BeefyBank.Result.BANK_FULL, BeefyBank.send(pack, bank, BEEF, 10, 9))
        assertEquals(10, pack.getItemCount(BEEF))
        assertEquals(0, bank.getItemCount(BEEF))
    }

    @Test
    fun `a load that shrank after Bill counted it is not paid out`() {
        val pack = pack(9)
        val bank = bank()
        assertEquals(BeefyBank.Result.LOAD_CHANGED, BeefyBank.send(pack, bank, BEEF, 10, 9))
        assertEquals(9, pack.getItemCount(BEEF))
        assertEquals(0, bank.getItemCount(BEEF))
    }

    @Test
    fun `a single piece is Bill's share and leaves no empty slot in the bank`() {
        val pack = pack(1)
        val bank = bank()
        assertEquals(BeefyBank.Result.DONE, BeefyBank.send(pack, bank, BEEF, 1, 0))
        assertEquals(0, pack.getItemCount(BEEF))
        assertEquals(0, bank.occupiedSlotCount)
    }

    private companion object {
        const val BEEF = 2132
        const val OTHER = 995
    }
}
