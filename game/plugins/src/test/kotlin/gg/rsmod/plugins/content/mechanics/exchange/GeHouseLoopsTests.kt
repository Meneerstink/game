package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** TRIDENT-FULL-ARBITRAGE: no instant item conversion gains gold through the house. */
class GeHouseLoopsTests {
    @Test
    fun `neither Accursed sceptre mode pays for making or dismantling around a swap`() {
        val parts =
            mapOf(
                Items.THAMMARONS_SCEPTRE_AU to GeHouseQuote(1_879_886, 1_879_886),
                Items.THAMMARONS_SCEPTRE_U to GeHouseQuote(1_700_000, 1_700_000),
                Items.SKULL_OF_VETION to GeHouseQuote(48_598, 48_598),
            )
        for (id in listOf(Items.ACCURSED_SCEPTRE_U, Items.ACCURSED_SCEPTRE_AU)) {
            val quote = GeHouseLoops.bound(id, GeHouseQuote(1_751_503, 1_751_503)) { parts[it] }
            assertEquals(1_928_484, quote.ask)
            assertEquals(1_748_598, quote.bid)
        }
    }

    @Test
    fun `trident of the seas full uncharges into the uncharged trident and 2500 charges of runes`() {
        val routes = GeHouseLoops.routesOf(Items.TRIDENT_OF_THE_SEAS_FULL)
        val uncharge = routes.single { it.breaks }
        assertEquals(
            mapOf(Items.UNCHARGED_TRIDENT to 1, Items.DEATH_RUNE to 2_500, Items.CHAOS_RUNE to 2_500, Items.FIRE_RUNE to 12_500),
            uncharge.parts,
        )
        val charge = routes.single { it.makes }
        assertEquals(25_000, charge.parts[Items.COINS_995])
    }

    @Test
    fun `the 25-11 trident round trip no longer pays`() {
        // Prices of the find (testserver 25-11 21:0x): the house sold the (full) trident for 812,384 gp and paid 848,615 gp
        // for its parts. Part prices chosen so they add up to that bid.
        val parts =
            mapOf(
                Items.UNCHARGED_TRIDENT to GeHouseQuote(70_000, 61_115),
                Items.DEATH_RUNE to GeHouseQuote(200, 200),
                Items.CHAOS_RUNE to GeHouseQuote(90, 90),
                Items.FIRE_RUNE to GeHouseQuote(5, 5),
            )
        val bounded = GeHouseLoops.bound(Items.TRIDENT_OF_THE_SEAS_FULL, GeHouseQuote(812_384, 812_384)) { parts[it] }
        assertEquals(848_615, bounded.ask)
        assertTrue(bounded.bid <= bounded.ask)
    }

    @Test
    fun `the 26-11 onyx amulet stringing no longer pays`() {
        // HUIS-SKILL-WINST: Onyx amulet (u) + ball of wool cost 1,633,403 gp in the house, the house paid 2,561,074 for the amulet.
        val parts = mapOf(Items.ONYX_AMULET_6579 to GeHouseQuote(1_633_400, 1_600_000), Items.BALL_OF_WOOL to GeHouseQuote(3, 2))
        val bounded = GeHouseLoops.bound(Items.ONYX_AMULET_6581, GeHouseQuote(2_561_074, 2_561_074)) { parts[it] }
        assertEquals(1_633_403, bounded.bid)
        assertEquals(2_561_074, bounded.ask)
    }

    @Test
    fun `a recipe that makes a batch bounds the bid per item`() {
        // One log whittles 15 arrow shafts: 15 shafts may never fetch more than the log costs.
        val route = GeHouseLoops.routesOf(Items.ARROW_SHAFT).single { it.makes && it.parts == mapOf(Items.LOGS to 1) }
        assertEquals(15, route.amount)
        val bounded = GeHouseLoops.bound(Items.ARROW_SHAFT, GeHouseQuote(10, 10)) { if (it == Items.LOGS) GeHouseQuote(100, 90) else null }
        assertEquals(6, bounded.bid)
    }

    @Test
    fun `runes are not bounded by the essence price`() {
        // Owner 2026-11-26: Runecrafting stays out of HUIS-SKILL-WINST.
        assertTrue(GeHouseLoops.routesOf(Items.NATURE_RUNE).none { it.makes })
    }

    @Test
    fun `a make needing a part the house does not sell leaves the bid alone`() {
        val bounded = GeHouseLoops.bound(Items.TRIDENT_OF_THE_SEAS_FULL, GeHouseQuote(800_000, 800_000)) { null }
        assertEquals(800_000, bounded.bid)
        assertEquals(800_000, bounded.ask)
    }

    @Test
    fun `no conversion route gains anything at the real house prices`() {
        val library = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
        try {
            val definitions = DefinitionSet()
            definitions.load(library, ItemDef::class.java)
            val base = HashMap<Int, GeHouseQuote?>()
            fun baseOf(id: Int): GeHouseQuote? =
                base.getOrPut(id) {
                    val def = definitions.getNullable(ItemDef::class.java, id) ?: return@getOrPut null
                    if (def.noted) return@getOrPut null
                    val seed = GePrice.seed(definitions, def)
                    if (seed <= 0) null else GeHousePricing.quote(seed, def.cost)
                }
            fun quoteOf(id: Int): GeHouseQuote? = if (id == Items.COINS_995) GeHouseQuote(1, 1) else baseOf(id)?.let { GeHouseLoops.bound(id, it, ::baseOf) }
            var checked = 0
            val gains = mutableListOf<String>()
            for (route in GeHouseLoops.ROUTES) {
                val whole = quoteOf(route.whole) ?: continue
                assertTrue(whole.bid in 0..whole.ask, "${route.whole}: bid ${whole.bid} ask ${whole.ask}")
                if (route.breaks) {
                    val partsBid = route.parts.entries.sumOf { (id, n) -> (quoteOf(id)?.bid ?: 0).toLong() * n }
                    if (partsBid > whole.ask.toLong() * route.amount) gains += "break ${route.whole}: ask ${whole.ask} x ${route.amount} < parts $partsBid"
                }
                if (route.makes) {
                    val asks = route.parts.entries.map { (id, n) -> quoteOf(id)?.ask?.toLong()?.times(n) }
                    if (asks.all { it != null }) {
                        val partsAsk = asks.sumOf { it!! }
                        if (whole.bid.toLong() * route.amount > partsAsk) gains += "make ${route.kind} ${route.whole}: bid ${whole.bid} x ${route.amount} > parts $partsAsk"
                    }
                }
                checked++
            }
            println("GE_HOUSE_LOOPS routes checked: $checked of ${GeHouseLoops.ROUTES.size}")
            assertTrue(checked > 100, "only $checked routes had a house price")
            assertTrue(gains.isEmpty(), gains.joinToString("\n"))
        } finally {
            library.close()
        }
    }
}
