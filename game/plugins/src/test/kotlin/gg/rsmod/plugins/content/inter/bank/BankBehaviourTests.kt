package gg.rsmod.plugins.content.inter.bank

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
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
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.api.ext.setVarp
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * E7 (owner 2026-10-03, "onze bank moet precies functioneren als osrs bank"): the bank behaviours fixed in this pass, on
 * real 667 item and varbit definitions.
 */
class BankBehaviourTests {
    private val sent = mutableListOf<Message>()

    private fun messages() = sent.filterIsInstance<MessageGameMessage>().map { it.message }

    private fun newPlayer(bank: ItemContainer = ItemContainer(DEFINITIONS, BANK_KEY)): Player {
        val player = mockk<Player>(relaxed = true)
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns DEFINITIONS
        every { player.world } returns world
        every { player.bank } returns bank
        every { player.inventory } returns ItemContainer(DEFINITIONS, INVENTORY_KEY)
        every { player.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        every { player.varps } returns VarpSet((0 until 4000).toSet())
        every { player.varcs } returns MutableList(4000) { 0 }
        every { player.write(*anyVararg<Message>()) } answers { sent.addAll(firstArg<Array<Message>>()) }
        // BankSecurity reads the tile and the last-combat attribute for valuable deposits: out of combat, in Varrock square.
        every { player.tile } returns Tile(3212, 3428)
        every { player.attr } returns AttributeMap()
        return player
    }

    private fun Player.tabSizes() = (1..BankTabs.MAX_BANK_TABS).map { BankTabs.getTabSize(this, it) }

    private fun Player.bankIds() = (0 until bank.capacity).mapNotNull { bank[it]?.id }

    @Test
    fun `Empty takes herb sack and seed box contents into inventory while the bank is open`() {
        val sacks = gg.rsmod.plugins.content.mechanics.deadman.items.Sacks
        val player = newPlayer()
        every { player.interfaces.isVisible(Bank.BANK_INTERFACE_ID) } returns true
        player.attr[sacks.HERB_CONTENTS] = "199:5,201:3"
        player.attr[sacks.SEED_CONTENTS] = "5291:4"
        sacks.emptyHerbs(player)
        sacks.emptySeeds(player)
        assertEquals(5, player.inventory.getItemCount(199))
        assertEquals(3, player.inventory.getItemCount(201))
        assertEquals(4, player.inventory.getItemCount(5291))
        assertTrue(player.bankIds().isEmpty())
        assertNull(player.attr[sacks.HERB_CONTENTS])
        assertNull(player.attr[sacks.SEED_CONTENTS])
    }

    @Test
    fun `plank sack contents that do not fit remain in the sack with the bank open`() {
        val mh = gg.rsmod.plugins.content.skills.construction.mahogany.MahoganyHomes
        val player = newPlayer()
        every { player.interfaces.isVisible(Bank.BANK_INTERFACE_ID) } returns true
        player.inventory.add(mh.PLANK_SACK, 1)
        player.inventory.add(Items.OAK_PLANK, 3)
        mh.fillSack(player)
        player.inventory.add(Items.LOBSTER, 26)
        mh.emptySack(player)
        assertTrue(player.bankIds().isEmpty())
        val slot = player.inventory.getItemIndex(mh.PLANK_SACK, skipAttrItems = false)
        assertEquals(1, player.inventory.getItemCount(Items.OAK_PLANK))
        assertEquals(2, mh.sackContents(player.inventory[slot])[1])
    }

    @Test
    fun `depositing a noted item while a tab is viewed joins the existing stack in its own tab`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 2)
        player.bank[1] = Item(Items.COINS_995, 50)
        BankTabs.setTabSize(player, 1, 1)
        player.setVarbit(BankTabs.SELECTED_TAB_VARBIT, 2) // viewing tab 1
        val noted = Item(Items.ABYSSAL_WHIP).toNoted(DEFINITIONS)
        assertNotEquals(Items.ABYSSAL_WHIP, noted.id)
        player.inventory[0] = Item(noted.id, 3)

        assertTrue(Bank.deposit(player, player.inventory, 0, 3))

        assertEquals(5, player.bank.getItemCount(Items.ABYSSAL_WHIP))
        assertEquals(listOf(Items.ABYSSAL_WHIP, Items.COINS_995), player.bankIds(), "no second stack, nothing moved")
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0, 0), player.tabSizes())
        assertNull(player.inventory[0])
    }

    @Test
    fun `a new item deposited while a tab is viewed goes into that tab`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 1)
        player.bank[1] = Item(Items.COINS_995, 50)
        BankTabs.setTabSize(player, 1, 1)
        player.setVarbit(BankTabs.SELECTED_TAB_VARBIT, 2)
        player.inventory[0] = Item(Items.DRAGON_DAGGER)

        assertTrue(Bank.deposit(player, player.inventory, 0, 1))

        assertEquals(listOf(Items.ABYSSAL_WHIP, Items.DRAGON_DAGGER, Items.COINS_995), player.bankIds())
        assertEquals(2, BankTabs.getTabSize(player, 1))
    }

    @Test
    fun `a full stack in the bank refuses more with the OSRS message`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.COINS_995, Int.MAX_VALUE)
        player.inventory[0] = Item(Items.COINS_995, 100)

        assertFalse(Bank.deposit(player, player.inventory, 0, 100))

        assertEquals(100, player.inventory.getItemCount(Items.COINS_995))
        assertEquals(Int.MAX_VALUE, player.bank.getItemCount(Items.COINS_995))
        assertEquals(1, player.bankIds().size, "no second coin stack")
        assertTrue(Bank.FULL_STACK_MESSAGE in messages())
    }

    @Test
    fun `deposit inventory stops at a full bank and says so once`() {
        val bank = ItemContainer(DEFINITIONS, ContainerKey("bank", capacity = 2, stackType = ContainerStackType.STACK))
        val player = newPlayer(bank)
        player.inventory[0] = Item(Items.ABYSSAL_WHIP)
        player.inventory[1] = Item(Items.DRAGON_DAGGER)
        player.inventory[2] = Item(Items.DRAGON_SCIMITAR)
        player.inventory[3] = Item(Items.DRAGON_LONGSWORD)

        Bank.depositInventory(player)

        assertEquals(2, player.bankIds().size)
        assertEquals(2, player.inventory.occupiedSlotCount)
        assertEquals(1, messages().count { it == Bank.BANK_FULL_MESSAGE })
    }

    @Test
    fun `deposit buttons with nothing to deposit say so`() {
        val player = newPlayer()
        Bank.depositInventory(player)
        Bank.depositEquipment(player)
        assertEquals(listOf(Bank.EMPTY_INVENTORY_MESSAGE, Bank.EMPTY_EQUIPMENT_MESSAGE), messages())
    }

    @Test
    fun `withdraw as note refuses an unnotable item with a message and withdraws it as itself`() {
        val unnotable =
            (1 until 20000).first {
                val def = DEFINITIONS.get(ItemDef::class.java, it)
                def.name.isNotBlank() && def.name != "null" && !def.stackable && def.noteLinkId <= 0 && !def.isPlaceholder
            }
        val player = newPlayer()
        player.bank[0] = Item(unnotable, 2)
        player.setVarp(Bank.WITHDRAW_AS_VARB, 1)

        Bank.withdraw(player, unnotable, 2, 0)

        assertEquals(2, player.inventory.getItemCount(unnotable))
        assertTrue(Bank.CANNOT_NOTE_MESSAGE in messages())
    }

    @Test
    fun `withdraw as note gives notes for a notable item without a message`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 3)
        player.setVarp(Bank.WITHDRAW_AS_VARB, 1)

        Bank.withdraw(player, Items.ABYSSAL_WHIP, 3, 0)

        val noted = Item(Items.ABYSSAL_WHIP).toNoted(DEFINITIONS).id
        assertEquals(3, player.inventory.getItemCount(noted))
        assertNull(player.bank[0])
        assertFalse(Bank.CANNOT_NOTE_MESSAGE in messages())
    }

    @Test
    fun `withdrawing the last item of the viewed tab removes the tab and shows the whole bank`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 1)
        player.bank[1] = Item(Items.DRAGON_DAGGER, 1)
        player.bank[2] = Item(Items.COINS_995, 5)
        BankTabs.setTabSize(player, 1, 1)
        BankTabs.setTabSize(player, 2, 1)
        player.setVarbit(BankTabs.SELECTED_TAB_VARBIT, 3) // viewing tab 2

        Bank.withdraw(player, Items.ABYSSAL_WHIP, 1, 0) // empties tab 1: tab 2 becomes tab 1

        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0, 0), player.tabSizes())
        assertEquals(1, BankTabs.selectedTab(player), "the viewed tab followed its items")
    }

    @Test
    fun `667 deposit and withdraw transfer 1 5 10 last-X typed X and All`() {
        val amounts = listOf(1, 5, 10, 13, 17, 40)
        val ops = listOf(61, 64, 4, 52, 81, 91)
        for ((op, amount) in ops.zip(amounts)) {
            val player = newPlayer()
            player.setVarp(Bank.LAST_X_INPUT, 13)
            player.inventory.add(Items.COINS_995, 40)
            val deposit = Bank.bankInventoryDepositAmount(player, op, 40)
            assertEquals(if (op == 81) -1 else amount, deposit, "deposit opcode $op")
            Bank.deposit(player, player.inventory, 0, if (deposit == -1) 17 else deposit!!)
            assertEquals(amount, player.bank.getItemCount(Items.COINS_995))
            assertEquals(40 - amount, player.inventory.getItemCount(Items.COINS_995))

            player.bank[0] = Item(Items.COINS_995, 40)
            player.inventory[0] = null
            val withdraw = Bank.withdrawAmount(player, op, 40)
            assertEquals(if (op == 81) -1 else amount, withdraw, "withdraw opcode $op")
            Bank.withdraw(player, Items.COINS_995, if (withdraw == -1) 17 else withdraw!!, 0)
            assertEquals(amount, player.inventory.getItemCount(Items.COINS_995))
            assertEquals(40 - amount, player.bank.getItemCount(Items.COINS_995))
        }
        assertEquals(39, Bank.withdrawAmount(newPlayer(), 18, 40))
        assertNull(Bank.withdrawAmount(newPlayer(), 19, 40))
        assertEquals(listOf(1, 5, 10, 40, -1, 40), ops.map { Bank.depositBoxAmount(it, 40) })
    }

    @Test
    fun `old zero-quantity bank entries are cleared without losing items or tab order`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 0)
        player.bank[1] = Item(Items.COINS_995, 123)
        player.bank[2] = Item(Items.LOBSTER, 0)
        player.bank[4] = Item(Items.OAK_PLANK, 2)
        player.bank[5] = Item(Items.MAHOGANY_PLANK, 0)
        player.bank[6] = Item(Items.SHARK, 4)
        BankTabs.updateTabSize(player, 1, 1)
        BankTabs.updateTabSize(player, 2, 3)
        BankTabs.updateTabSize(player, 3, 2)
        BankTabs.viewTab(player, 3)

        repeat(2) {
            Bank.migratePlaceholders(player)
            assertEquals(listOf(Items.COINS_995, Items.OAK_PLANK, Items.SHARK), player.bankIds())
            assertEquals(listOf(123, 2, 4), (0..2).map { player.bank[it]?.amount })
            assertEquals(listOf(1, 1) + List(BankTabs.MAX_BANK_TABS - 2) { 0 }, player.tabSizes())
            assertEquals(0, BankTabs.selectedTab(player))
        }
    }

    @Test
    fun `collapsing the last tab with an empty main tab moves its items to the main tab`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 1)
        player.bank[1] = Item(Items.DRAGON_DAGGER, 1)
        player.bank[2] = Item(Items.DRAGON_SCIMITAR, 1)
        BankTabs.setTabSize(player, 1, 2)
        BankTabs.setTabSize(player, 2, 1)

        BankTabs.collapseTab(player, 2)

        assertEquals(listOf(2, 0, 0, 0, 0, 0, 0, 0), player.tabSizes())
        assertEquals(listOf(Items.ABYSSAL_WHIP, Items.DRAGON_DAGGER, Items.DRAGON_SCIMITAR), player.bankIds())
        assertEquals(0, BankTabs.getCurrentTab(player, 2))
    }

    @Test
    fun `collapsing a middle tab keeps the other tabs and puts its items at the end of the main tab`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 1) // tab 1
        player.bank[1] = Item(Items.DRAGON_DAGGER, 1) // tab 1
        player.bank[2] = Item(Items.DRAGON_SCIMITAR, 1) // tab 2
        player.bank[3] = Item(Items.COINS_995, 10) // main
        BankTabs.setTabSize(player, 1, 2)
        BankTabs.setTabSize(player, 2, 1)

        BankTabs.collapseTab(player, 1)

        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0, 0), player.tabSizes())
        assertEquals(listOf(Items.DRAGON_SCIMITAR, Items.COINS_995, Items.ABYSSAL_WHIP, Items.DRAGON_DAGGER), player.bankIds())
        assertEquals(0, BankTabs.selectedTab(player))
    }

    @Test
    fun `dropping onto a tab past the new-tab slot changes nothing`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 1)
        player.bank[1] = Item(Items.COINS_995, 10)
        BankTabs.setTabSize(player, 1, 1)

        BankTabs.dropToTab(player, 4, 1)
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 0, 0), player.tabSizes())

        BankTabs.dropToTab(player, 2, 1) // the '+' tab
        assertEquals(listOf(1, 1, 0, 0, 0, 0, 0, 0), player.tabSizes())
        assertEquals(listOf(Items.ABYSSAL_WHIP, Items.COINS_995), player.bankIds())
    }

    private fun charged(charges: Int) = Item(Items.ABYSSAL_WHIP, 1).putAttr(ItemAttribute.CHARGES, charges)

    private fun ItemContainer.charges() = filterNotNull().flatMap { item -> List(item.amount) { item.getAttr(ItemAttribute.CHARGES) } }

    @Test
    fun `Deposit-All and Withdraw keep the charges of every item its own`() {
        val player = newPlayer()
        player.inventory[0] = charged(16_383)
        player.inventory[1] = charged(1)
        player.inventory[2] = Item(Items.ABYSSAL_WHIP, 1)

        assertTrue(Bank.deposit(player, player.inventory, 0, 3))
        assertTrue(player.inventory.isEmpty)
        assertEquals(listOf(16_383, 1, null), player.bank.charges())

        assertEquals(1, Bank.withdraw(player, Items.ABYSSAL_WHIP, 5, 1), "only the clicked slot")
        assertEquals(listOf<Int?>(1), player.inventory.charges())
        assertEquals(1, Bank.withdraw(player, Items.ABYSSAL_WHIP, 5, 0))
        assertEquals(listOf<Int?>(1, 16_383), player.inventory.charges())
        assertEquals(listOf<Int?>(null), player.bank.charges())
    }

    @Test
    fun `a charged item never joins an uncharged stack and a full bank refuses it`() {
        val player = newPlayer()
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 3)
        player.inventory[0] = charged(99)
        assertTrue(Bank.deposit(player, player.inventory, 0, 1))
        assertEquals(listOf(null, null, null, 99), player.bank.charges())

        player.inventory[0] = Item(Items.ABYSSAL_WHIP, 1)
        assertTrue(Bank.deposit(player, player.inventory, 0, 1))
        assertEquals(4, player.bank[0]!!.amount, "an uncharged one still stacks")

        for (slot in 0 until player.bank.capacity) if (player.bank[slot] == null) player.bank[slot] = Item(Items.COINS_995, 1)
        player.inventory[0] = charged(7)
        assertFalse(Bank.deposit(player, player.inventory, 0, 1))
        assertEquals(listOf<Int?>(7), player.inventory.charges())
        assertTrue(Bank.BANK_FULL_MESSAGE in messages())
    }

    @Test
    fun `dragging out of a tab in a completely full bank loses nothing`() {
        fun full(tab1: Int, tab2: Int) =
            newPlayer().also { player ->
                for (slot in 0 until player.bank.capacity) player.bank[slot] = Item(1000 + slot, 1)
                BankTabs.setTabSize(player, 1, tab1)
                BankTabs.setTabSize(player, 2, tab2)
            }
        val capacity = newPlayer().bank.capacity
        val all = (1000 until 1000 + capacity).toSet()

        val toMain = full(10, 0)
        BankTabs.dropToTab(toMain, 0, 5)
        assertEquals(all, toMain.bankIds().toSet())
        assertEquals(1005, toMain.bank[capacity - 1]!!.id)
        assertEquals(9, BankTabs.getTabSize(toMain, 1))

        val newTab = full(capacity, 0) // the main tab is empty
        BankTabs.dropToTab(newTab, 2, 5)
        assertEquals(all, newTab.bankIds().toSet())
        assertEquals(1005, newTab.bank[capacity - 1]!!.id)
        assertEquals(listOf(capacity - 1, 1), newTab.tabSizes().take(2))

        val onlyItem = full(1, 3) // the only item of tab 1 to a new tab: tab 2 moves up, no empty tab in between
        BankTabs.dropToTab(onlyItem, 3, 0)
        assertEquals(all, onlyItem.bankIds().toSet())
        assertEquals(listOf(3, 1, 0), onlyItem.tabSizes().take(3))
        assertEquals(1000, onlyItem.bank[3]!!.id)
    }

    @Test
    fun `bank space counters split free and members slots`() {
        val player = newPlayer()
        assertTrue(DEFINITIONS.get(ItemDef::class.java, Items.ABYSSAL_WHIP).members)
        assertFalse(DEFINITIONS.get(ItemDef::class.java, Items.COINS_995).members)
        player.bank[0] = Item(Items.ABYSSAL_WHIP, 1)
        player.bank[1] = Item(Items.COINS_995, 10)
        player.bank[2] = Item(Items.DRAGON_DAGGER, 1)

        assertEquals(1 to 3, Bank.spaceCounts(player))
        Bank.refreshSpaceCounts(player, force = true)
        assertEquals(1, player.varcs[Bank.SPACE_USED_FREE_VARC])
        assertEquals(3, player.varcs[Bank.SPACE_USED_TOTAL_VARC])
    }

    @Test
    fun `equipment view varbit is 8348 and the bank route keeps it in step`() {
        val player = newPlayer()
        assertEquals(0, player.getVarbit(Bank.EQUIPMENT_VIEW_VARBIT))
        // 667:49 without having come from the bank (varbit 4894 = 0): no bank opens and 8348 = 1 keeps 667:0 shown (CS2 2319).
        Bank.showBank(player)
        assertEquals(1, player.getVarbit(Bank.EQUIPMENT_VIEW_VARBIT))
    }

    @Test
    fun `open no longer resets the note toggle, arms search on varc 190 and sends the deposit box ops with six ints`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/inter/bank/Bank.kt").readText()
        assertFalse("setVarp(WITHDRAW_AS_VARB, 0)" in source, "withdraw-as-note persists like OSRS")
        assertFalse("sendTempVarbit(190" in source, "varbit 190 is not the search arm")
        assertFalse("component = 117, hidden = true" in source, "Show Equipment Stats is no longer hidden")
        val box = source.substringAfter("fun openDepositBox").substringBefore("setEvents")
        assertTrue(Regex("""5,\s*0,\s*-1,\s*"Deposit-1"""").containsMatchIn(box), "CS2 150 has six int args")
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/inter/bank/bank.plugin.kts").readText()
        listOf(
            "component = Bank.DEPOSIT_BOB_COMPONENT",
            "component = Bank.DEPOSIT_BOX_BOB_COMPONENT",
            "component = Bank.EQUIPMENT_STATS_COMPONENT",
            "interfaceId = Bank.EQUIPMENT_BONUS_INTERFACE_ID, component = Bank.SHOW_BANK_COMPONENT",
            "Bank.armSearch(player)",
        ).forEach { assertTrue(it in plugin, it) }
        assertFalse("Varps.VARP_190" in plugin)
    }

    companion object {
        private val DEFINITIONS = DefinitionSet()
        private lateinit var store: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            store = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            DEFINITIONS.loadAll(store)
            assertNotEquals(DEFINITIONS.getCount(ItemDef::class.java), 0)
        }
    }
}
