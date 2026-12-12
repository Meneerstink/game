package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.ContainerLoot
import gg.rsmod.plugins.content.skills.hunter.ImplingData
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * GE-HUIS-RECEPTEN-COMPLEET (tester 2026-12-12): GeHouseLoopsTests looks one conversion deep, a player can chain them. Every item gets
 * its cheapest price (bought, or made from bought parts) and its best proceeds after the fee (sold, or taken apart and sold).
 */
class GeHouseChainTests {
    private val takeApart = listOf("dismantle", "split", "revert", "uncharge", "disassemble", "swap")

    @Test
    fun `no chain of makes and breaks gains anything at the real house prices`() {
        val library = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
        try {
            val definitions = DefinitionSet()
            definitions.load(library, ItemDef::class.java)

            fun def(id: Int): ItemDef? = definitions.getNullable(ItemDef::class.java, id)
            // ItemDef.tradeable comes from data/cfg/items.yml at boot; without it the house deals in nothing and this test proves nothing.
            var current = -1
            Paths.get("..", "..", "data", "cfg", "items.yml").toFile().forEachLine { line ->
                when {
                    line.startsWith("- id: ") -> current = line.removePrefix("- id: ").trim().toInt()
                    line.startsWith("  tradeable: ") && current >= 0 -> def(current)?.tradeable = line.removePrefix("  tradeable: ").trim() == "true"
                }
            }
            val house = GrandExchangeService().apply { useDefinitions(definitions) }

            // A combine route is marked breakable for safety; a player can only take the item apart when it has an option for it.
            fun breaksInGame(route: GeHouseLoops.Route): Boolean =
                route.breaks &&
                    (!route.kind.startsWith("combine:") || def(route.whole)?.inventoryMenu.orEmpty().any { o -> takeApart.any { o?.lowercase()?.startsWith(it) == true } })

            val routes = GeHouseLoops.ROUTES
            assertLootRulesPresent(routes, house)
            val ids = routes.flatMap { it.parts.keys + it.whole }.toSet()
            val sell = HashMap<Int, Double>()
            val cost = HashMap<Int, Double>()
            for (id in ids) {
                if (id == Items.COINS_995) {
                    sell[id] = 1.0
                    cost[id] = 1.0
                    continue
                }
                val quote = house.houseQuote(id)
                sell[id] = quote?.let { (it.bid - house.taxPerItem(id, it.bid)).toDouble() } ?: 0.0
                if (quote != null) cost[id] = quote.ask.toDouble()
            }
            val priced = cost.size
            val skilled = HashSet<Int>()
            val breakable = routes.filter(::breaksInGame).toSet()
            // A longer chain can require several passes if its recipes are registered in reverse order.
            for (pass in ids.indices) {
                var changed = false
                for (route in routes) {
                    if (route in breakable) {
                        val value = route.parts.entries.sumOf { (id, n) -> sell.getValue(id) * n } / route.amount
                        if (value > sell.getValue(route.whole) + 1e-6) {
                            sell[route.whole] = value
                            changed = true
                        }
                    }
                    if (route.makes && route.parts.all { (id, n) -> n < 0 || id in cost }) {
                        // A negative amount is a left-over container: it brings in what the house pays for it.
                        val price = route.parts.entries.sumOf { (id, n) -> (if (n < 0) sell.getValue(id) else cost.getValue(id)) * n } / route.amount
                        if (price < (cost[route.whole] ?: Double.MAX_VALUE) - 1e-6) {
                            cost[route.whole] = price
                            changed = true
                            if (route.kind.isNotEmpty() || route.parts.keys.any { it in skilled }) skilled += route.whole
                        }
                    }
                }
                if (!changed) break
            }
            val gains = cost.filter { (id, price) -> sell.getValue(id) > price + 0.5 }
            gains.toSortedMap().forEach { (id, price) ->
                val how = if (id in skilled) "SKILL" else "INSTANT"
                println("CHAIN $id ${def(id)?.name} [$how]: costs ${price.toLong()}, fetches ${sell.getValue(id).toLong()}")
            }
            println("GE_HOUSE_CHAINS items ${ids.size}, priced $priced, gains ${gains.size}")
            assertTrue(priced > 500, "only $priced items of the routes have a house price")
            assertTrue(gains.isEmpty(), "chains that pay: " + gains.keys.sorted().joinToString { "$it ${def(it)?.name}" })
        } finally {
            library.close()
        }
    }

    private fun assertLootRulesPresent(routes: List<GeHouseLoops.Route>, house: GrandExchangeService) {
        // Impling opening handlers share the tier registry. The remaining handlers are separate
        // scripts and depend on object interactions, individual item options, or an avatar branch.
        val expectedInputs = ImplingData.JAR_TIERS.map { it.jarItem } + ContainerLoot.nestEggs.keys + listOf(
            Items.CASKET, Items.CRYSTAL_KEY, Items.OYSTER,
            Items.BIRDS_NEST_5073, Items.BIRDS_NEST_5074,
        )
        val pricedInputs = expectedInputs.filter { house.houseQuote(it) != null }
        assertTrue(pricedInputs.isNotEmpty(), "no priced container was tested")
        assertLootCoverage(routes, pricedInputs)

        val removed = pricedInputs.first()
        val remaining = routes.filterNot { it.whole == removed && it.kind == "loot" }
        val error = assertFailsWith<AssertionError> { assertLootCoverage(remaining, pricedInputs) }
        assertTrue(error.message.orEmpty().contains("missing house loot rule for item $removed"))
    }

    private fun assertLootCoverage(routes: List<GeHouseLoops.Route>, pricedInputs: List<Int>) {
        val byInput = routes.filter { it.breaks && it.kind == "loot" }.groupBy { it.whole }
        for (input in pricedInputs) {
            assertTrue(byInput[input].orEmpty().any { it.amount > 0 && it.parts.isNotEmpty() }, "missing house loot rule for item $input")
        }
    }

    @Test
    fun `finishing a half-made ballista no longer pays`() {
        // Testserver 12-12: incomplete + spring + monkey tail cost 656,996 in the house, the finished ballista fetched 785,135 after the fee.
        val prices =
            mapOf(
                Items.INCOMPLETE_HEAVY_BALLISTA to 600_000,
                Items.BALLISTA_SPRING to 20_000,
                Items.UNSTRUNG_HEAVY_BALLISTA to 764_000,
                Items.MONKEY_TAIL to 36_996,
            )
        val quote = GeHouseLoops.bound(Items.HEAVY_BALLISTA, GeHouseQuote(801_158, 801_158)) { id -> prices[id]?.let { GeHouseQuote(it, it) } }
        assertEquals(656_996, quote.bid)
        assertEquals(801_158, quote.ask, "only what the house pays changes")
    }

    @Test
    fun `a toxic trident costs at least its fang in scales`() {
        val prices = mapOf(Items.UNCHARGED_TRIDENT to 60_000, Items.MAGIC_FANG to 2_000_000, Items.ZULRAHS_SCALES to 120)
        val quote = GeHouseLoops.bound(Items.UNCHARGED_TOXIC_TRIDENT, GeHouseQuote(2_060_000, 2_060_000)) { id -> prices[id]?.let { GeHouseQuote(it, it) } }
        assertEquals(60_000 + 20_000 * 120, quote.ask)
    }
}
