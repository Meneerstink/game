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
 * GrandExchangeService loading the same files), and the restored book keeps enforcing the eight-slot limit.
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
    fun `a six-slot save leaves two free slots for trade and collection`() {
        val file = Files.createTempDirectory("ge-six-to-eight").resolve("offers.json").toFile()
        val oldOffers = (0..5).map { slot ->
            GrandExchangeOffer(slot.toLong() + 1, "buyer", OfferType.BUY, Items.ABYSSAL_WHIP, 100, 1, slot = slot)
        }
        file.writeText(Gson().toJson(oldOffers))
        val service = GrandExchangeService(file).apply { load() }
        oldOffers.forEach { assertEquals(it, service.offerInSlot("buyer", it.slot)) }
        assertNull(service.offerInSlot("buyer", 6))
        assertNull(service.offerInSlot("buyer", 7))
        assertNull(service.freeSlot("buyer", GrandExchangeInterface.LEGACY_SLOTS))
        assertEquals(6, service.freeSlot("buyer"))
        val seventh = assertNotNull(service.submit("buyer", OfferType.BUY, Items.LOBSTER, 2, 1)).first
        assertEquals(6, seventh.slot)
        val buy = assertNotNull(service.submit("buyer", OfferType.BUY, Items.LOBSTER, 5, 2, slot = 7)).first
        val sell = assertNotNull(service.submit("seller", OfferType.SELL, Items.LOBSTER, 5, 3, slot = 7)).first
        assertNull(service.submit("buyer", OfferType.BUY, Items.LOBSTER, 5, 1))
        assertNull(service.submit("seller", OfferType.SELL, Items.LOBSTER, 5, 1, slot = 8))

        val restarted = GrandExchangeService(file).apply { load() }
        assertEquals(buy.id, restarted.offerInSlot("buyer", 7)?.id)
        assertEquals(sell.id, restarted.offerInSlot("seller", 7)?.id)
        assertEquals(OfferStatus.CANCELLED, restarted.cancel("seller", sell.id)?.status)
        assertNull(restarted.cancel("seller", sell.id))
        assertEquals(0L to 2, restarted.takeCollectable("buyer", buy.id))
        assertEquals(10L to 1, restarted.takeCollectable("seller", sell.id))
        assertEquals(true, restarted.releaseIfDrained("buyer", buy.id))
        assertEquals(true, restarted.releaseIfDrained("seller", sell.id))
        assertEquals(7, restarted.freeSlot("buyer"))
    }
}
