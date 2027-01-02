package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import kotlin.test.assertEquals

/**
 * DIARIES-OSRS 18-21: the Coal Trucks hold 120 / 140 / 280 / 308 coal (no diary / Kandarin easy / medium / hard claimed), and with
 * the elite diary the first 200 coal removed per day goes to the bank (OSRS Wiki "Coal Trucks"). Coal is never lost or made.
 */
class CoalTrucksTests {
    private val definitions = mockk<DefinitionSet>()
    private val world = mockk<World>(relaxed = true)
    private val attr = AttributeMap()
    private val inv = ItemContainer(definitions, INVENTORY_KEY)
    private val bank = ItemContainer(definitions, BANK_KEY)
    private val player = mockk<Player>(relaxed = true).also { p ->
        every { p.world } returns world
        every { p.attr } returns attr
        every { p.inventory } returns inv
        every { p.bank } returns bank
        every { p.username } returns "coaltest"
        every { p.tile } returns gg.rsmod.game.model.Tile(3165, 3487, 0) // a safe zone: no banking from afar in a Dangerous area
        every { world.definitions } returns definitions
        every { definitions.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
    }

    private fun total() = inv.getItemCount(Items.COAL) + bank.getItemCount(Items.COAL) + CoalTrucks.stored(player)

    /** Puts [amount] coal in the truck through the inventory, 28 at a time. */
    private fun fill(amount: Int) {
        var left = amount
        while (left > 0) {
            val n = left.coerceAtMost(inv.freeSlotCount)
            inv.add(Items.COAL, n)
            assertEquals(n, CoalTrucks.deposit(player))
            left -= n
        }
    }

    @Test
    fun `capacity follows the claimed Kandarin tier`() {
        assertEquals(120, CoalTrucks.capacity(player))
        listOf(1 to 140, 2 to 280, 3 to 308, 4 to 308).forEach { (tiers, cap) ->
            Diaries.setClaimed(player, Diary.KANDARIN, tiers)
            assertEquals(cap, CoalTrucks.capacity(player))
        }
        Diaries.setClaimed(player, Diary.KANDARIN, 0)
        Diaries.setClaimed(player, Diary.WESTERN, 4)
        assertEquals(120, CoalTrucks.capacity(player), "another diary does not count")
    }

    @Test
    fun `a full truck takes no more coal and the rest stays in the inventory`() {
        fill(112)
        inv.add(Items.COAL, 28)
        assertEquals(8, CoalTrucks.deposit(player))
        assertEquals(120, CoalTrucks.stored(player))
        assertEquals(20, inv.getItemCount(Items.COAL))
        assertEquals(0, CoalTrucks.deposit(player))
        assertEquals(20, inv.getItemCount(Items.COAL))
        assertEquals(140, total())
    }

    @Test
    fun `noted coal and other items are not taken`() {
        inv.add(Items.COAL_NOTED, 1)
        inv.add(Items.IRON_ORE, 3)
        assertEquals(0, CoalTrucks.deposit(player))
        assertEquals(0, CoalTrucks.stored(player))
        assertEquals(4, 28 - inv.freeSlotCount)
    }

    @Test
    fun `removing fills the free inventory slots and leaves the rest in the truck`() {
        fill(40)
        inv.add(Items.IRON_ORE, 5)
        assertEquals(0 to 23, CoalTrucks.remove(player))
        assertEquals(17, CoalTrucks.stored(player))
        assertEquals(0 to 0, CoalTrucks.remove(player), "inventory full")
        assertEquals(17, CoalTrucks.stored(player))
        inv.remove(Items.COAL, 23)
        assertEquals(0 to 17, CoalTrucks.remove(player))
        assertEquals(0, CoalTrucks.stored(player))
        assertEquals(0 to 0, CoalTrucks.remove(player), "empty truck")
        assertEquals(0, bank.getItemCount(Items.COAL), "no bank transport without the elite diary")
    }

    @Test
    fun `elite sends the first 200 coal of the day to the bank`() {
        Diaries.setClaimed(player, Diary.KANDARIN, 4)
        fill(308)
        assertEquals(200 to 28, CoalTrucks.remove(player))
        assertEquals(200, bank.getItemCount(Items.COAL))
        assertEquals(80, CoalTrucks.stored(player))
        assertEquals(200, CoalTrucks.bankedToday(player))
        inv.remove(Items.COAL, 28)
        assertEquals(0 to 28, CoalTrucks.remove(player), "the day's 200 are used")
        assertEquals(200, bank.getItemCount(Items.COAL))
        assertEquals(280, total())
    }

    @Test
    fun `the elite allowance counts across removals and comes back the next day`() {
        Diaries.setClaimed(player, Diary.KANDARIN, 4)
        fill(150)
        assertEquals(150 to 0, CoalTrucks.remove(player))
        fill(100)
        assertEquals(50 to 28, CoalTrucks.remove(player))
        assertEquals(22, CoalTrucks.stored(player))
        attr[CoalTrucks.BANK_DAY] = DiaryItems.utcDay() - 1
        assertEquals(0, CoalTrucks.bankedToday(player))
        inv.remove(Items.COAL, 28)
        assertEquals(22 to 0, CoalTrucks.remove(player))
        assertEquals(222, bank.getItemCount(Items.COAL))
        assertEquals(22, CoalTrucks.bankedToday(player))
        assertEquals(222, total())
    }

    @Test
    fun `hard diary does not bank`() {
        Diaries.setClaimed(player, Diary.KANDARIN, 3)
        fill(300)
        assertEquals(0 to 28, CoalTrucks.remove(player))
        assertEquals(0, bank.getItemCount(Items.COAL))
        assertEquals(272, CoalTrucks.stored(player))
    }
}
