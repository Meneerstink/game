package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.ContainerLoot
import gg.rsmod.plugins.content.skills.hunter.ImplingData
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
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
            assertLiteralRecipesCovered(routes, house)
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

    /** Inspect direct conversions throughout the plugins, including NPC exchanges with literal item IDs. */
    private fun assertLiteralRecipesCovered(routes: List<GeHouseLoops.Route>, house: GrandExchangeService) {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content")
        assertTrue(source.isDirectory, "missing plugin sources: ${source.absolutePath}")
        val interaction = Regex(
            """^([ \t]*)on_(item_on_item|item_on_npc|item_on_obj|item_option|npc_option|obj_option)\(([^{}]+?)\)[ \t\r\n]*\{(.*?)^\1}""",
            setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL),
        )
        val inventoryOperation = Regex("""\b(?:inventory|inv)\.(?:addOrDrop|add|remove)\(""")
        val inventoryCall = Regex("""\b(?:inventory|inv)\.(addOrDrop|add|remove)\(\s*(?:item\s*=\s*)?(?:Item\(\s*)?Items\.(\w+)""")
        val itemConstant = Regex("""\bItems\.(\w+)""")
        val leadingItemId = Regex("""^\s*(?:item\s*=\s*)?(\d+)\s*(?:,|$)""")
        val fileFunction = Regex(
            """^(?:private )?(?:suspend )?fun (\w+)\([^{}]*?\)[ \t]*\{(.*?)^}""",
            setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL),
        )
        val functionCall = Regex("""\b(\w+)\s*\(""")
        val itemIds = Items::class.java.fields.filter { it.type == Int::class.javaPrimitiveType }.associate { it.name to it.getInt(null) }
        val byWhole = routes.groupBy { it.whole }
        val required = mutableListOf<Pair<String, Set<GeHouseLoops.Route>>>()
        val dealt = mutableMapOf<Int, Boolean>()
        // These are gathering routes. The player milks a cow or supplies grain to the mill and waits for collection.
        val gathering = mapOf(
            "dairy_cow.plugin.kts" to (Items.BUCKET to Items.BUCKET_OF_MILK),
            "flour_bin.plugin.kts" to (Items.EMPTY_POT to Items.POT_OF_FLOUR),
        )
        fun isDealt(id: Int) = dealt.getOrPut(id) { id == Items.COINS_995 || house.houseQuote(id) != null }
        for (file in source.walkTopDown().filter { it.name.endsWith(".plugin.kts") }) {
            val text = file.readText()
            val functions = fileFunction.findAll(text).associate { it.groupValues[1] to it.groupValues[2] }
            for (binding in interaction.findAll(text)) {
                val arguments = binding.groupValues[3]
                val boundItems = itemConstant.findAll(arguments).mapNotNull { itemIds[it.groupValues[1]] }.toMutableSet()
                leadingItemId.find(arguments)?.groupValues?.get(1)?.toIntOrNull()?.let { boundItems += it }
                val additionalBodies = mutableListOf<String>()
                val seen = mutableSetOf<String>()
                fun includeHelpers(body: String) {
                    for (call in functionCall.findAll(body)) {
                        val name = call.groupValues[1]
                        val helper = functions[name] ?: continue
                        if (!seen.add(name)) continue
                        additionalBodies += helper
                        includeHelpers(helper)
                    }
                }
                val handler = binding.groupValues[4]
                if (binding.groupValues[2] == "item_on_npc" && !inventoryOperation.containsMatchIn(handler)) includeHelpers(handler)
                val body = (listOf(handler) + additionalBodies).asSequence().flatMap { it.lineSequence() }
                    .filterNot { it.trimStart().startsWith("//") }.joinToString("\n")
                val calls = inventoryCall.findAll(body).toList()
                // A helper or variable item can change the recipe. Those paths are listed in the inventory report.
                if (calls.size != inventoryOperation.findAll(body).count()) continue
                val removed = calls.filter { it.groupValues[1] == "remove" }.mapNotNull { itemIds[it.groupValues[2]] }.toSet()
                val added = calls.filter { it.groupValues[1] != "remove" }.mapNotNull { itemIds[it.groupValues[2]] }.toSet()
                val inputs = removed - added
                val outputs = (added - removed).filter(::isDealt).toSet()
                val directOption = binding.groupValues[2] == "npc_option" || binding.groupValues[2] == "obj_option"
                // Cash-only offers need the shop bounds or an explicit rule based on the NPC's fee.
                if (inputs.isEmpty() || inputs == setOf(Items.COINS_995) || outputs.isEmpty() ||
                    outputs == setOf(Items.COINS_995) || inputs.any { !isDealt(it) } ||
                    (!directOption && inputs.none { it in boundItems })
                ) continue
                if (gathering[file.name] == (inputs.singleOrNull() to outputs.singleOrNull())) continue
                if (file.name == "uncooked_cake_mixing.plugin.kts" && outputs == setOf(Items.EMPTY_POT, Items.BUCKET)) {
                    // Raw cake has no house quote. Mixing returns these containers and baking the cake takes Cooking work.
                    val cost = inputs.sumOf { house.houseQuote(it)!!.ask.toLong() }
                    val returned = outputs.sumOf { house.houseQuote(it)!!.bid.toLong() }
                    assertTrue(returned <= cost, "cake mixing returns more than the four ingredients cost")
                    continue
                }
                fun covering(route: GeHouseLoops.Route): Boolean {
                    if (route.makes && route.whole in outputs) {
                        val consumed = route.parts.filterValues { it > 0 }.keys
                        val returned = route.parts.filterValues { it < 0 }.keys
                        return consumed.isNotEmpty() && inputs.containsAll(consumed) && returned.containsAll(outputs - route.whole)
                    }
                    return route.breaks && inputs.singleOrNull() == route.whole &&
                        route.parts.filterValues { it > 0 }.keys.containsAll(outputs)
                }
                val coveringRoutes = (inputs + outputs).flatMap { byWhole[it].orEmpty().filter(::covering) }.toSet()
                val line = text.take(binding.range.first).count { it == '\n' } + 1
                required += "${file.relativeTo(source)}:$line: ${inputs.sorted()} -> ${outputs.sorted()}" to coveringRoutes
            }
        }
        fun assertCoverage(excludedItem: Int? = null) {
            val missing = required.filter { (_, matches) -> matches.none { it.whole != excludedItem } }.map { it.first }
            assertTrue(missing.isEmpty(), "direct conversions without house rules:\n${missing.sorted().joinToString("\n")}")
        }
        assertTrue(required.size > 10, "only ${required.size} priced direct conversions were discovered")
        assertCoverage()
        for (product in listOf(Items.HOLY_SYMBOL, Items.RING_OF_DEVOTION)) {
            val example = required.firstOrNull { (_, matches) -> matches.isNotEmpty() && matches.all { it.whole == product } }
            assertNotNull(example, "no direct or delegated plugin conversion discovered for item $product")
            val error = assertFailsWith<AssertionError> { assertCoverage(excludedItem = product) }
            assertTrue(error.message.orEmpty().contains(example.first))
        }
        println("GE_HOUSE_LITERAL_RECIPES ${required.size}")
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
