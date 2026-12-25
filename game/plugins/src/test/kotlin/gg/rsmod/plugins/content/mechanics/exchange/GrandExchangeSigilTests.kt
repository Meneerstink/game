package gg.rsmod.plugins.content.mechanics.exchange

import com.google.gson.Gson
import gg.rsmod.plugins.content.mechanics.deadman.SigilStore
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** SIGILS-GE-HUIS (owner 25-12): no sigil on the Grand Exchange; Nigel sells every one of them. */
class GrandExchangeSigilTests {
    private fun file() = File(Files.createTempDirectory("ge-sigil").toFile(), "offers.json")

    @Test
    fun `no sigil can be offered, attuned or not`() {
        val service = GrandExchangeService(file()) { 0L }
        Sigil.values().flatMap { listOf(it.unattunedId, it.attunedId) }.forEach { id ->
            assertNull(service.submit("seller", OfferType.SELL, id, 100, 1), "sell $id")
            assertNull(service.submit("buyer", OfferType.BUY, id, 100, 1), "buy $id")
        }
    }

    @Test
    fun `offers that were open when the sigils left are returned in full, also a half filled one, and only once`() {
        val sigil = Sigil.CONSISTENCY.unattunedId
        val saved = file()
        saved.writeText(
            Gson().toJson(
                listOf(
                    GrandExchangeOffer(1, "seller", OfferType.SELL, sigil, 1_000, 3, slot = 0),
                    GrandExchangeOffer(2, "buyer", OfferType.BUY, sigil, 900, 5, quantityFilled = 2, collectableItems = 2, slot = 0),
                    GrandExchangeOffer(3, "other", OfferType.SELL, 4151, 1_000_000, 1, slot = 0),
                ),
            ),
        )
        repeat(2) {
            val service = GrandExchangeService(saved) { 0L }
            service.load()
            val sell = service.offersFor("seller").single()
            assertEquals(OfferStatus.CANCELLED, sell.status)
            assertEquals(3, sell.collectableItems)
            val buy = service.offersFor("buyer").single()
            assertEquals(OfferStatus.CANCELLED, buy.status)
            assertEquals(2_700L, buy.collectableCoins)
            assertEquals(2, buy.collectableItems)
            assertEquals(OfferStatus.ACTIVE, service.offersFor("other").single().status)
        }
    }

    @Test
    fun `Nigel has a card for every sigil that is in the game`() {
        val cards = SigilStore.catalogue.map { it.itemId }
        assertTrue(cards.containsAll(Sigil.available.map { it.unattunedId }))
        assertEquals(cards.size, cards.distinct().size)
    }
}
