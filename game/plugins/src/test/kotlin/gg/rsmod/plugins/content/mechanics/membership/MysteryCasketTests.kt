package gg.rsmod.plugins.content.mechanics.membership

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.service.store.PurchaseLedger
import gg.rsmod.game.service.store.StoreProducts
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.membership.MysteryCasket.Casket
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** TIERS-2612 (owner 2026-12-26: "custom mystery packs custom caskets en packs"): what the store sells in a box is what the game gives. */
class MysteryCasketTests {
    private fun player(): Player {
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns SummoningTestCache.definitions
        val inventory = ItemContainer(SummoningTestCache.definitions, INVENTORY_KEY)
        val bank = ItemContainer(SummoningTestCache.definitions, BANK_KEY)
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.attr } returns AttributeMap()
        every { player.varcs } returns MutableList(2000) { 0 }
        every { player.inventory } returns inventory
        every { player.bank } returns bank
        every { player.containers } returns linkedMapOf(INVENTORY_KEY to inventory, BANK_KEY to bank)
        every { player.username } returns "Big Bob"
        return player
    }

    private val kits = StoreCatalogue.entries(StoreCatalogue.Shop.DONATOR).associateBy { it.purchaseItem }

    @Test
    fun `the chances are whole and every price has something in it`() {
        for (casket in Casket.values()) {
            assertEquals(100, casket.prizes.sumOf { it.chance }, casket.title)
            casket.prizes.forEach { assertTrue(MysteryCasket.pool(it.price).size >= 3, "${casket.title} ${it.price}") }
        }
        assertEquals(Casket.values().size, Casket.values().map { it.item }.toSet().size)
    }

    @Test
    fun `the prizes come as often as the website says`() {
        for (casket in Casket.values()) {
            val random = Random(78)
            val counts = (1..20_000).map { MysteryCasket.draw(casket, random) { false }.price }.groupingBy { it }.eachCount()
            casket.prizes.forEach { assertEquals(it.chance / 100.0, (counts[it.price] ?: 0) / 20_000.0, 0.01, "${casket.title} ${it.price}") }
        }
    }

    @Test
    fun `no look comes twice until he has them all, and nothing is lost`() {
        val p = player()
        val all = Casket.MYSTERY.prizes.flatMap { MysteryCasket.pool(it.price) }.map { it.purchaseItem }.toSet()
        val random = Random(1)
        p.inventory[0] = Item(Casket.MYSTERY.item, all.size + 1)
        repeat(all.size) {
            assertTrue(MysteryCasket.open(p, 0, random))
            val got = (1 until p.inventory.capacity).firstNotNullOf { slot -> p.inventory[slot]?.let { slot to it.id } }
            assertEquals(0, p.bank.getItemCount(got.second), "a second ${got.second}")
            p.inventory[got.first] = null
            p.bank.add(got.second, 1)
        }
        assertEquals(all, all.filter { p.bank.getItemCount(it) == 1 }.toSet())
        assertTrue(MysteryCasket.open(p, 0, random), "with everything owned it still gives a look")
        assertEquals(0, p.inventory.getItemCount(Casket.MYSTERY.item))
    }

    @Test
    fun `a full inventory keeps the casket, the last casket makes its own room`() {
        val p = player()
        for (slot in 0 until p.inventory.capacity) p.inventory[slot] = Item(Items.ABYSSAL_WHIP, 1)
        p.inventory[5] = Item(Casket.ROYAL.item, 2)
        assertFalse(MysteryCasket.open(p, 5))
        assertEquals(2, p.inventory.getItemCount(Casket.ROYAL.item))
        p.inventory[5] = Item(Casket.ROYAL.item, 1)
        assertTrue(MysteryCasket.open(p, 5))
        assertEquals(0, p.inventory.getItemCount(Casket.ROYAL.item))
        assertTrue(assertNotNull(kits[p.inventory[5]!!.id]).price >= 500, "never worth less than the casket")
        assertFalse(MysteryCasket.open(p, 6), "a whip is no casket")
    }

    @Test
    fun `every product of the website can be handed out, and a pack holds only looks of the token store`() {
        val products = StoreProducts.load(File("../../data/cfg/store/products.yml"))
        assertTrue(products.size >= 16)
        val caskets = Casket.values().map { it.item }.toSet()
        for (product in products) {
            val ledger = PurchaseLedger(null)
            val p = player().also { every { it.username } returns "Big Bob" }
            ledger.record("cs_${product.id}", "Big Bob", product.id)
            assertEquals(1, StoreDelivery.deliver(p, ledger) { id -> products.firstOrNull { it.id == id } }, product.id)
            product.items.forEach { item ->
                assertEquals(item.amount, p.inventory.getItemCount(item.id), "${product.id} ${item.id}")
                assertTrue(item.id in caskets || kits[item.id]?.kind == StoreCatalogue.Kind.KIT, "${product.id} ${item.id}")
            }
            assertTrue(product.member || product.legendaryMonths > 0 || product.tokens > 0 || product.items.isNotEmpty(), "${product.id} gives nothing")
        }
    }
}
