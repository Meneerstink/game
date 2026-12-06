package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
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
    private val inventory = ItemContainer(definitions, INVENTORY_KEY)
    private val player = mockk<Player>(relaxed = true).also { p ->
        every { p.world } returns world
        every { p.attr } returns attr
        every { p.timers } returns timers
        every { p.bank } returns bank
        every { p.inventory } returns inventory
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

    /** Fills every bank slot with other items (the planks are not in it), so a plank add finds no slot. */
    private fun fillBank() {
        var id = 20_000
        while (bank.freeSlotCount > 0) bank.add(id++, 1)
    }

    /** Fills every inventory slot with one-per-slot items. */
    private fun fillInventory() {
        var id = 30_000
        while (inventory.freeSlotCount > 0) inventory.add(id++, 1)
    }

    private fun held(item: Int): Int =
        attr[PohServant.TRIP_SAVED]?.split(',')?.takeIf { it.getOrNull(1)?.toIntOrNull() == item }?.getOrNull(2)?.toIntOrNull() ?: 0

    /** CON99-BUTLER-VERLIES 02 (P0 itemverlies): bank full AND inventory full - the planks stay with the butler, never vanish. */
    @Test
    fun `planks of an errand cut short are kept when bank and inventory are full`() {
        fillBank()
        fillInventory()
        trip(PohServant.Kind.UNNOTE, Items.OAK_PLANK, 20)
        PohServant.settleAway(player)
        assertEquals(20, bank.getItemCount(Items.OAK_PLANK) + inventory.getItemCount(Items.OAK_PLANK) + held(Items.OAK_PLANK))
        assertEquals(20, held(Items.OAK_PLANK))
        // Next login with room in the bank: delivered exactly once.
        bank.remove(20_000, 1)
        PohServant.settleSaved(player)
        PohServant.settleSaved(player)
        assertEquals(20, bank.getItemCount(Items.OAK_PLANK))
        assertNull(attr[PohServant.TRIP_SAVED])
    }

    @Test
    fun `a full bank sends the planks to the inventory, the rest stays with the butler`() {
        fillBank()
        fillInventory()
        repeat(5) { inventory.remove(30_000 + it, 1) }
        trip(PohServant.Kind.SAWMILL, Items.TEAK_PLANK, 12)
        PohServant.settleAway(player)
        assertEquals(5, inventory.getItemCount(Items.TEAK_PLANK))
        assertEquals(7, held(Items.TEAK_PLANK))
        assertEquals(0, bank.getItemCount(Items.TEAK_PLANK))
    }

    /** The return in the house: inventory first, then the bank, then the butler keeps the rest (was: all-or-nothing add + lost). */
    @Test
    fun `delivery in the house fills the inventory, banks the rest and keeps what fits nowhere`() {
        fillBank()
        fillInventory()
        repeat(3) { inventory.remove(30_000 + it, 1) }
        assertEquals(9, PohServant.deliver(player, Items.PLANK, 12, inventoryFirst = true))
        assertEquals(3, inventory.getItemCount(Items.PLANK))
        assertEquals(9, held(Items.PLANK))
        bank.remove(20_000, 1)
        assertEquals(0, PohServant.deliver(player, Items.PLANK, 9, inventoryFirst = true))
        assertEquals(9, bank.getItemCount(Items.PLANK))
        assertNull(attr[PohServant.TRIP_SAVED])
    }

    /** CON99-BUTLER-ALLES-BANK (owner 28-11, Deadman): the butler banks building materials and logs only, never loot. */
    @Test
    fun `butler banks only building materials`() {
        listOf(Items.PLANK, Items.TEAK_PLANK, Items.BOLT_OF_CLOTH, Items.GOLD_LEAF, Items.MARBLE_BLOCK, Items.OAK_LOGS).forEach {
            kotlin.test.assertTrue(PohServant.bankable(it), "item $it")
        }
        listOf(Items.ABYSSAL_WHIP, Items.COINS_995, Items.SHARK, Items.DRAGON_BONES).forEach { assertFalse(PohServant.bankable(it), "item $it") }
    }

    @Test
    fun `BUTLER-DMM-CHECK - loot keys never go with the butler`() {
        gg.rsmod.plugins.content.mechanics.pvp.LootKeys.KEY_IDS.forEach { assertFalse(PohServant.bankable(it), "loot key $it") }
    }

    @Test
    fun `BUTLER-DMM-CHECK - a butler deposit keeps the Deadman 20k-after-combat bank rule`() {
        val source = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh/PohServant.kt").readText()
        val request = source.substringAfter("private suspend fun request(").substringBefore("when (kind)")
        kotlin.test.assertTrue("BankSecurity.denyBank(player)" in request, "skulled in a guarded area: no butler bank")
        kotlin.test.assertTrue("BankSecurity.blocksDeposit(player, value)" in request, "20k+ within 24 s of combat: no butler deposit")
    }

    /**
     * BUTLER-DMM-CHECK/08 (06-12): the other house routes that keep items safe follow the bank rules - the costume room's boxes refuse a
     * skulled player in a guarded area and 20k+ within 24 s of combat; the menagerie's pet house takes pets only.
     */
    @Test
    fun `costume room boxes follow the bank rules and the pet house takes only pets`() {
        val dir = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh")
        val costume = java.io.File(dir, "PohStorageUi.kt").readText()
        kotlin.test.assertTrue("BankSecurity.denyBank(player)" in costume, "costume box: skulled in a guarded area")
        kotlin.test.assertTrue("BankSecurity.blocksDeposit(player, value)" in costume, "costume box: 20k+ after combat")
        val store = java.io.File(dir, "PohMenagerie.kt").readText().substringAfter("fun store(").substringBefore("fun withdraw(")
        kotlin.test.assertTrue("if (!Pets.isPetItem(item.id))" in store, "pet house: pets only")
    }
}
