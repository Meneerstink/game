package gg.rsmod.plugins.content.mechanics.exchange

import com.google.gson.Gson
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.osrs.OrnamentKitRules
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * RCV-010 C3 deepening: offers, their slots, escrow and the guide-price history survive a server restart (a new
 * GrandExchangeService loading the same files), and the restored book keeps enforcing the six-slot limit.
 */
class GrandExchangePersistenceTests {
    @Test
    fun `legacy kit offers refund unfilled escrow exactly once and keep proceeds from filled units`() {
        val file = Files.createTempDirectory("ge-kit-refund").resolve("offers.json").toFile()
        val kit = OrnamentKitRules.KITS.first()
        val buy = GrandExchangeOffer(1, "buyer", OfferType.BUY, kit, 100, 3, quantityFilled = 1, collectableItems = 1, collectableCoins = 5)
        val sell = GrandExchangeOffer(2, "seller", OfferType.SELL, kit, 100, 3, quantityFilled = 1, collectableCoins = 95)
        file.writeText(Gson().toJson(listOf(buy, sell)))

        repeat(2) {
            val service = GrandExchangeService(file).apply { load() }
            val cancelledBuy = assertNotNull(service.offerInSlot("buyer", 0))
            val cancelledSell = assertNotNull(service.offerInSlot("seller", 0))
            assertEquals(OfferStatus.CANCELLED, cancelledBuy.status)
            assertEquals(OfferStatus.CANCELLED, cancelledSell.status)
            assertEquals(205L, cancelledBuy.collectableCoins)
            assertEquals(1, cancelledBuy.collectableItems)
            assertEquals(95L, cancelledSell.collectableCoins)
            assertEquals(2, cancelledSell.collectableItems)
        }
    }

    @Test
    fun `offers slots escrow and guide prices survive a restart`() {
        val dir = Files.createTempDirectory("ge-persist").toFile()
        val file = File(dir, "offers.json")
        val first = GrandExchangeService(file)
        repeat(GrandExchangeService.SLOTS) { first.submit("alice", OfferType.BUY, Items.ABYSSAL_WHIP, 100, 2) }
        first.submit("bob", OfferType.SELL, Items.ABYSSAL_WHIP, 90, 3, slot = 4)
        first.cancel("alice", first.offerInSlot("alice", 5)!!.id)
        val before = (0 until GrandExchangeService.SLOTS).map { first.offerInSlot("alice", it) }
        val bobBefore = first.offerInSlot("bob", 4)!!
        val guideBefore = first.guidePrice(Items.ABYSSAL_WHIP, 1)

        val restarted = GrandExchangeService(file)
        restarted.load()
        (0 until GrandExchangeService.SLOTS).forEach { slot ->
            val a = before[slot]!!
            val b = assertNotNull(restarted.offerInSlot("alice", slot), "slot $slot lost on restart")
            assertEquals(listOf(a.id, a.type, a.itemId, a.pricePerItem, a.totalQuantity, a.quantityFilled, a.status, a.collectableCoins, a.collectableItems),
                listOf(b.id, b.type, b.itemId, b.pricePerItem, b.totalQuantity, b.quantityFilled, b.status, b.collectableCoins, b.collectableItems), "slot $slot")
        }
        val bobAfter = assertNotNull(restarted.offerInSlot("bob", 4))
        assertEquals(bobBefore.collectableCoins, bobAfter.collectableCoins)
        assertEquals(guideBefore, restarted.guidePrice(Items.ABYSSAL_WHIP, 1), "guide price history persisted")
        assertNull(restarted.submit("alice", OfferType.BUY, Items.ABYSSAL_WHIP, 100, 1), "slot limit still enforced after restart")
        val next = assertNotNull(restarted.submit("carol", OfferType.BUY, Items.LOBSTER, 5, 1))
        assertEquals(true, next.first.id > before.maxOf { it!!.id } && next.first.id > bobBefore.id, "ids keep increasing after restart")
    }

    @Test
    fun `old slots seven and eight refund both sides without duplicating a refund on restart`() {
        val file = Files.createTempDirectory("ge-eight-to-six").resolve("offers.json").toFile()
        val visible = (0..5).map { slot ->
            GrandExchangeOffer(slot.toLong() + 1, "buyer", OfferType.BUY, Items.ABYSSAL_WHIP, 100, 1, slot = slot)
        }
        val overflowBuy = GrandExchangeOffer(7, "buyer", OfferType.BUY, Items.LOBSTER, 100, 3, quantityFilled = 1,
            collectableItems = 1, collectableCoins = 5, slot = 6)
        val overflowSell = GrandExchangeOffer(8, "seller", OfferType.SELL, Items.LOBSTER, 100, 4, quantityFilled = 2,
            collectableCoins = 196, slot = 7)
        file.writeText(Gson().toJson(visible + overflowBuy + overflowSell))

        repeat(2) {
            val service = GrandExchangeService(file).apply { load() }
            visible.forEach { assertEquals(it, service.offerInSlot("buyer", it.slot)) }
            val buy = assertNotNull(service.offerInSlot("buyer", 6))
            val sell = assertNotNull(service.offerInSlot("seller", 7))
            assertEquals(OfferStatus.CANCELLED, buy.status)
            assertEquals(OfferStatus.CANCELLED, sell.status)
            assertEquals(205L to 1, buy.collectableCoins to buy.collectableItems)
            assertEquals(196L to 2, sell.collectableCoins to sell.collectableItems)
            assertNull(service.freeSlot("buyer"))
            assertNull(service.submit("seller", OfferType.SELL, Items.LOBSTER, 5, 1, slot = 6))
            assertNull(service.submit("seller", OfferType.SELL, Items.LOBSTER, 5, 1, slot = 7))
        }
    }
}
