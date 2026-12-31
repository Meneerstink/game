package gg.rsmod.plugins.content.mechanics.shops

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.shop.PurchasePolicy
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.game.model.shop.ShopItem
import gg.rsmod.game.model.shop.StockType
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** TESTPLAN-3012 part 126: the stock of a shop fills up and drains at the times of the OSRS Wiki, and the last piece is sold once. */
class ShopStockCycleTests {
    private val definitions: DefinitionSet =
        mockk<DefinitionSet>(relaxed = true).also { defs ->
            every { defs.get(ItemDef::class.java, COINS) } returns ItemDef(COINS).apply { name = "Coins"; stacks = true; cost = 1 }
            val hammer = ItemDef(HAMMER).apply { name = "Hammer"; cost = 1 }
            every { defs.get(ItemDef::class.java, HAMMER) } returns hammer
            every { defs.getNullable(ItemDef::class.java, HAMMER) } returns hammer
        }
    private val world: World = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
    private val coins = ItemCurrency(COINS, "coin", "coins")

    private fun shop(item: ShopItem) =
        Shop("Test shop", StockType.NORMAL, PurchasePolicy.BUY_STOCK, coins, arrayOf(item, null), arrayOfNulls(4), containsSamples = false)

    @Test
    fun `an empty shelf gets one piece back per restock time and stops at its own stock`() {
        val row = ShopItem(HAMMER, amount = 5, sellPrice = 10, resupplyCycles = 100)
        val shop = shop(row)
        row.currentAmount = 0
        val seen = (1..600).map { shop.cycle(world); row.currentAmount }
        assertEquals(1, seen[99], "one after the first minute")
        assertEquals(2, seen[199])
        assertEquals(5, seen[499], "full after five minutes")
        assertEquals(5, seen[599], "and never more")
    }

    @Test
    fun `what players sold goes away again, an item the shop does not stock leaves the shelf`() {
        val row = ShopItem(HAMMER, amount = 5, sellPrice = 10, resupplyCycles = 10)
        val shop = shop(row)
        row.currentAmount = 8
        shop.items[1] = ShopItem(1511, amount = 0, temporary = true, resupplyCycles = 10).also { it.currentAmount = 2 }
        repeat(100) { shop.cycle(world) }
        assertEquals(5, row.currentAmount)
        assertNull(shop.items[1])
    }

    @Test
    fun `two buyers and one piece - the second gets nothing and keeps his coins`() {
        val shop = shop(ShopItem(HAMMER, amount = 1, sellPrice = 10))
        val first = player()
        val second = player()
        coins.sellToPlayer(first, shop, slot = 0, amt = 1)
        coins.sellToPlayer(second, shop, slot = 0, amt = 1)
        assertEquals(listOf(1, 90), listOf(HAMMER, COINS).map { first.inventory.getItemCount(it) })
        assertEquals(listOf(0, 100), listOf(HAMMER, COINS).map { second.inventory.getItemCount(it) })
        assertEquals(0, shop.items[0]!!.currentAmount)
    }

    @Test
    fun `buying 1, 5, 10 and 50 takes exactly that many and their price`() {
        for (amount in listOf(1, 5, 10, 20)) {
            val shop = shop(ShopItem(HAMMER, amount = 500, sellPrice = 3))
            val player = player()
            coins.sellToPlayer(player, shop, slot = 0, amt = amount)
            assertEquals(amount, player.inventory.getItemCount(HAMMER))
            assertEquals(100 - 3 * amount, player.inventory.getItemCount(COINS))
            assertEquals(500 - amount, shop.items[0]!!.currentAmount)
        }
        val poor = player()
        coins.sellToPlayer(poor, shop(ShopItem(HAMMER, amount = 500, sellPrice = 5)), slot = 0, amt = 50)
        assertEquals(20, poor.inventory.getItemCount(HAMMER), "50 asked, coins for 20")
        assertEquals(0, poor.inventory.getItemCount(COINS))
    }

    @Test
    fun `the restock table names our items and puts the wiki times on the shop rows`() {
        val table = ShopRestock.load(File("../../data/cfg/shops/restock.tsv"))
        assertTrue(table.size > 200, "${table.size} shops")
        val defs = SummoningTestCache.definitions
        val wrong = File("../../data/cfg/shops/restock.tsv").readLines().filter { !it.startsWith("#") && it.isNotBlank() }.map { it.split('\t') }
            .filter { defs.getNullable(ItemDef::class.java, it[1].toInt())?.name != it[3] || it[2].toInt() < 1 }
        assertTrue(wrong.isEmpty(), "${wrong.take(5)}")
        assertEquals(10, table.getValue("Aubury's Rune Shop")[554], "OSRS Wiki: a fire rune every 10 ticks")

        val row = ShopItem(HAMMER, amount = 5)
        val other = ShopItem(COINS, amount = 5)
        val shop = Shop("Test shop", StockType.NORMAL, PurchasePolicy.BUY_STOCK, coins, arrayOf(row, other), arrayOfNulls(4), containsSamples = false)
        assertEquals(1, ShopRestock.apply(mapOf("Test shop" to mapOf(HAMMER to 100), "Unknown shop" to mapOf(HAMMER to 5))) { shop.takeIf { s -> s.name == it } })
        assertEquals(100, row.resupplyCycles)
        assertEquals(Shop.DEFAULT_RESUPPLY_CYCLES, other.resupplyCycles, "no time on the wiki: unchanged")
    }

    private fun player(): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.attr } returns AttributeMap()
        every { player.inventory } returns ItemContainer(definitions, 28, ContainerStackType.NORMAL).also { it[0] = Item(COINS, 100) }
        every { player.bank } returns ItemContainer(definitions, 800, ContainerStackType.STACK)
        return player
    }

    private companion object {
        const val COINS = 995
        const val HAMMER = 2347
    }
}
