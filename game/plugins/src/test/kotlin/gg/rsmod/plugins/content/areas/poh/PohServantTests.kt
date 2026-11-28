package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/**
 * CONSTRUCTION-99 C11 27-11 (DUPE, regel 6c-3): a butler errand that never comes back to the house (owner logged out or left)
 * settles exactly once - un-noted planks and sawmill planks go to the bank once, a fetch or a deposit adds nothing, and a second
 * settle (logout after leaving the house) never pays out again.
 */
class PohServantTests {
    private val definitions = mockk<DefinitionSet>()
    private val world = mockk<World>()
    private val attr = AttributeMap()
    private val timers = TimerMap()
    private val bank = ItemContainer(definitions, BANK_KEY)
    private val player = mockk<Player>().also { p ->
        every { p.world } returns world
        every { p.attr } returns attr
        every { p.timers } returns timers
        every { p.bank } returns bank
        every { world.definitions } returns definitions
        every { definitions.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
    }

    private fun trip(kind: PohServant.Kind, item: Int, amount: Int) {
        attr[PohServant.TRIP_ATTR] = PohServant.Trip(kind, item, amount)
        timers[PohServant.TRIP_TIMER] = PohServant.TRIP_TICKS
    }

    @Test
    fun `un-noted planks of an errand cut short reach the bank exactly once`() {
        trip(PohServant.Kind.UNNOTE, Items.OAK_PLANK, 20)
        PohServant.settleAway(player)
        PohServant.settleAway(player)
        assertEquals(20, bank.getItemCount(Items.OAK_PLANK))
        assertNull(attr[PohServant.TRIP_ATTR])
        assertFalse(timers.has(PohServant.TRIP_TIMER))
    }

    @Test
    fun `sawmill planks of an errand cut short reach the bank exactly once`() {
        trip(PohServant.Kind.SAWMILL, Items.MAHOGANY_PLANK, 5)
        PohServant.settleAway(player)
        PohServant.settleAway(player)
        assertEquals(5, bank.getItemCount(Items.MAHOGANY_PLANK))
    }

    @Test
    fun `an errand a server shutdown saved is settled once at the next login`() {
        attr[PohServant.TRIP_SAVED] = "UNNOTE,${Items.OAK_PLANK},12"
        PohServant.settleSaved(player)
        PohServant.settleSaved(player)
        assertEquals(12, bank.getItemCount(Items.OAK_PLANK))
        assertNull(attr[PohServant.TRIP_SAVED])
    }

    @Test
    fun `the saved errand is cleared by a normal settle, so a login after a logout pays nothing`() {
        trip(PohServant.Kind.UNNOTE, Items.OAK_PLANK, 7)
        attr[PohServant.TRIP_SAVED] = "UNNOTE,${Items.OAK_PLANK},7"
        PohServant.settleAway(player) // on_logout, before the save
        PohServant.settleSaved(player) // next login
        assertEquals(7, bank.getItemCount(Items.OAK_PLANK))
    }

    @Test
    fun `a broken or oversized saved errand pays nothing`() {
        attr[PohServant.TRIP_SAVED] = "UNNOTE,${Items.OAK_PLANK},999"
        PohServant.settleSaved(player)
        attr[PohServant.TRIP_SAVED] = "NONSENSE"
        PohServant.settleSaved(player)
        assertEquals(0, bank.getItemCount(Items.OAK_PLANK))
        assertNull(attr[PohServant.TRIP_SAVED])
    }

    @Test
    fun `a fetch or a deposit cut short adds nothing to the bank`() {
        trip(PohServant.Kind.FETCH, Items.TEAK_PLANK, 26)
        PohServant.settleAway(player)
        trip(PohServant.Kind.DEPOSIT, Items.TEAK_PLANK, 26)
        PohServant.settleAway(player)
        assertEquals(0, bank.getItemCount(Items.TEAK_PLANK))
        assertNull(attr[PohServant.TRIP_ATTR])
    }

    /** CON99-BUTLER-ALLES-BANK (owner 28-11, Deadman): the butler banks building materials and logs only, never loot. */
    @Test
    fun `butler banks only building materials`() {
        listOf(Items.PLANK, Items.TEAK_PLANK, Items.BOLT_OF_CLOTH, Items.GOLD_LEAF, Items.MARBLE_BLOCK, Items.OAK_LOGS).forEach {
            kotlin.test.assertTrue(PohServant.bankable(it), "item $it")
        }
        listOf(Items.ABYSSAL_WHIP, Items.COINS_995, Items.SHARK, Items.DRAGON_BONES).forEach { assertFalse(PohServant.bankable(it), "item $it") }
    }
}
