package gg.rsmod.plugins.content.inter.bank

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.ContainerKey
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.cmd.HoldingsTally
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.nio.file.Paths
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** TESTPLAN-3012, part 123 Bank: whatever is clicked in whatever order, bank + inventory + worn hold exactly the same items as before. */
class BankCountingTests {
    private fun newPlayer(bankSize: Int = BANK_KEY.capacity): Player {
        val player = mockk<Player>(relaxed = true)
        val world = mockk<World>(relaxed = true)
        val bank = ItemContainer(DEFINITIONS, if (bankSize == BANK_KEY.capacity) BANK_KEY else ContainerKey("bank", bankSize, ContainerStackType.STACK))
        val inventory = ItemContainer(DEFINITIONS, INVENTORY_KEY)
        val equipment = ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        val varps = VarpSet((0 until 4000).toSet())
        val attr = AttributeMap()
        every { world.definitions } returns DEFINITIONS
        every { player.world } returns world
        every { player.bank } returns bank
        every { player.inventory } returns inventory
        every { player.equipment } returns equipment
        every { player.varps } returns varps
        every { player.varcs } returns MutableList(4000) { 0 }
        every { player.tile } returns Tile(3212, 3428)
        every { player.attr } returns attr
        return player
    }

    private fun Player.tally() = HoldingsTally.saved(world, mapOf("bank" to bank, "inventory" to inventory, "equipment" to equipment), emptyMap())

    /** Items and charges, apart from the place they lie in. */
    private fun Player.owned() = tally().let { it.totals().toMap() to it.numbers.toMap() }

    private fun Player.checkTabs(step: String) {
        val bank = bank // one mocked call instead of one per slot
        val sizes = (1..BankTabs.MAX_BANK_TABS).map { BankTabs.getTabSize(this, it) }
        assertTrue(sizes.all { it >= 0 } && sizes.sum() <= bank.occupiedSlotCount, "$step: tabs $sizes with ${bank.occupiedSlotCount} items")
        assertTrue(sizes.dropWhile { it > 0 }.all { it == 0 }, "$step: an empty tab in between $sizes")
        val last = (bank.capacity - 1 downTo 0).firstOrNull { bank[it] != null } ?: -1
        assertEquals(bank.occupiedSlotCount, last + 1, "$step: a hole in the bank")
    }

    @Test
    fun `random clicks in a normal and in a nearly full bank never lose or make an item`() {
        val whip = Items.ABYSSAL_WHIP
        val stock = listOf(Items.COINS_995, whip, Items.DRAGON_DAGGER, Items.LOBSTER, Items.SHARK, Items.OAK_PLANK, Items.DRAGON_SCIMITAR, Items.COAL, 560, 4587, 1127, 1079)
        for (seed in 1L..20L) {
            val random = Random(seed)
            val player = newPlayer(if (seed % 2 == 0L) 9 else BANK_KEY.capacity)
            stock.take(if (seed % 2 == 0L) 7 else 12).forEachIndexed { i, id -> player.bank[i] = Item(id, 1 + random.nextInt(200)) }
            if (seed % 5 == 0L) player.bank[0] = Item(Items.COINS_995, Int.MAX_VALUE - 3)
            player.inventory[0] = Item(whip, 1).putAttr(ItemAttribute.CHARGES, 77)
            player.inventory[1] = Item(whip, 1).putAttr(ItemAttribute.CHARGES, 5)
            player.inventory[2] = Item(Items.LOBSTER).toNoted(DEFINITIONS).let { Item(it.id, 30) }
            player.inventory[3] = Item(Items.COINS_995, 20)
            player.equipment[3] = Item(Items.DRAGON_DAGGER, 1)
            val before = player.owned()
            repeat(400) { n ->
                // mockk keeps every call; without this the test fills the heap.
                if (n % 25 == 0) clearMocks(player, player.world, answers = false, childMocks = false, exclusionRules = false)
                val slots = player.bank.occupiedSlotCount
                val from = if (slots > 0) random.nextInt(slots) else 0
                val to = if (slots > 0) random.nextInt(slots) else 0
                val amount = listOf(1, 5, 10, 13, 1000, Int.MAX_VALUE)[random.nextInt(6)]
                val step = "seed $seed click $n"
                when (random.nextInt(11)) {
                    0, 1, 2 -> player.bank[from]?.let { Bank.withdraw(player, it.id, if (amount == 13) it.amount - 1 else amount, from) }
                    3, 4 -> Bank.deposit(player, player.inventory, random.nextInt(28), amount)
                    5 -> if (random.nextInt(4) == 0) Bank.depositInventory(player) else player.setVarp(Bank.WITHDRAW_AS_VARB, random.nextInt(2))
                    6 -> if (slots > 0) Bank.swap(player, from, to)
                    7 -> if (slots > 0) Bank.tabSafeInsert(player, from, to)
                    8 -> if (slots > 0) BankTabs.dropToTab(player, random.nextInt(BankTabs.MAX_BANK_TABS + 1), from)
                    9 -> if (random.nextInt(3) == 0) BankTabs.collapseTab(player, 1 + random.nextInt(BankTabs.MAX_BANK_TABS)) else BankTabs.viewTab(player, random.nextInt(BankTabs.MAX_BANK_TABS + 1))
                    10 -> Bank.cleanEmptySlots(player)
                }
                assertEquals(before, player.owned(), step)
                player.checkTabs(step)
            }
        }
    }

    @Test
    fun `everything in one click puts inventory and worn items in the bank`() {
        val player = newPlayer()
        for (slot in 0 until 28) player.inventory[slot] = Item(if (slot % 2 == 0) Items.LOBSTER else Items.SHARK, 1)
        player.equipment[3] = Item(Items.ABYSSAL_WHIP, 1)
        player.equipment[13] = Item(Items.BRONZE_ARROW, 4000)
        val before = player.owned()
        Bank.depositInventory(player)
        assertTrue(player.inventory.isEmpty)
        assertEquals(listOf(14, 14), listOf(Items.LOBSTER, Items.SHARK).map(player.bank::getItemCount))
        Bank.depositEquipment(player)
        assertTrue(player.equipment.isEmpty)
        assertEquals(4000, player.bank.getItemCount(Items.BRONZE_ARROW))
        assertEquals(before, player.owned())
    }

    @Test
    fun `a normal player has 516 places and a member 800, and a full bank refuses only a new stack`() {
        val player = newPlayer()
        assertEquals(516 to 800, Bank.NORMAL_SIZE to Bank.MEMBER_SIZE)
        for (size in listOf(Bank.NORMAL_SIZE, Bank.MEMBER_SIZE)) {
            player.bank.slotLimit = size
            var id = 1
            for (slot in 0 until size) {
                if (player.bank[slot] != null) continue
                while (player.bank.getItemCount(id) > 0 || id == Items.SHARK || Item(id).getDef(DEFINITIONS).noted) id++
                player.bank[slot] = Item(id, 1)
            }
            player.inventory[0] = Item(Items.SHARK, 1)
            val before = player.owned()
            assertEquals(false, Bank.deposit(player, player.inventory, 0, 1), "place ${size + 1}")
            assertEquals(1, player.inventory.getItemCount(Items.SHARK))
            player.inventory[1] = Item(player.bank[size - 1]!!.id, 1)
            val stacked = player.owned()
            Bank.deposit(player, player.inventory, 1, 1)
            assertEquals(2, player.bank[size - 1]!!.amount, "a stack that is already there grows")
            assertEquals(stacked, player.owned())
            assertNotEquals(before, stacked)
            player.inventory[0] = null
        }
    }

    @Test
    fun `a full inventory takes what fits and leaves the rest in the bank`() {
        val player = newPlayer()
        for (slot in 0 until 25) player.inventory[slot] = Item(Items.LOBSTER, 1)
        player.bank[0] = Item(Items.SHARK, 10)
        player.setVarbit(BankTabs.SELECTED_TAB_VARBIT, 1)
        val before = player.owned()
        assertEquals(3, Bank.withdraw(player, Items.SHARK, Int.MAX_VALUE, 0))
        assertEquals(7, player.bank[0]!!.amount)
        assertEquals(0, Bank.withdraw(player, Items.SHARK, 1, 0))
        assertEquals(before, player.owned())
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            DEFINITIONS.loadAll(CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString()))
            assertNotEquals(DEFINITIONS.getCount(ItemDef::class.java), 0)
        }
    }
}
