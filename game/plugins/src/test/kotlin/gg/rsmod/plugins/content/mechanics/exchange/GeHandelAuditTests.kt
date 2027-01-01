package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import com.google.gson.JsonParser
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.AncientArtifacts
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.skills.agility.SimonTempleton
import gg.rsmod.plugins.content.skills.herblore.Zahur
import java.io.File
import java.util.zip.GZIPInputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeHandelAuditTests {
    private val data = File("../../data")
    private var cache: CacheLibrary? = null
    private val definitions: DefinitionSet by lazy {
        val library = CacheLibrary(File(data, "cache").path).also { cache = it }
        val defs = DefinitionSet().apply { load(library, ItemDef::class.java) }
        var id = -1
        File(data, "cfg/items.yml").forEachLine { line ->
            when {
                line.startsWith("- id: ") -> id = line.removePrefix("- id: ").trim().toInt()
                line.startsWith("  tradeable: ") ->
                    defs.getNullable(ItemDef::class.java, id)?.tradeable = line.removePrefix("  tradeable: ") == "true"
                line.startsWith("    equip_slot: ") ->
                    defs.getNullable(ItemDef::class.java, id)?.equipSlot = line.removePrefix("    equip_slot: ").trim().toInt()
            }
        }
        defs
    }

    @AfterTest
    fun closeCache() {
        cache?.close()
    }

    private fun item(id: Int) = definitions.get(ItemDef::class.java, id)

    private fun service() = GrandExchangeService().apply { useDefinitions(definitions) }

    private fun assertHouseTrade(service: GrandExchangeService, id: Int) {
        assertTrue(item(id).grandExchange && GrandExchangeInterface.exchangeable(item(id)), "$id is on the GE")
        val quote = assertNotNull(service.houseQuote(id), "$id should have a buy and sell quote")
        assertTrue(quote.bid in 1..quote.ask, "$id has a positive, bounded bid")
        val buy = GrandExchangeOffer(1, "buyer", OfferType.BUY, id, quote.ask, 1)
        val sell = GrandExchangeOffer(2, "seller", OfferType.SELL, id, quote.bid, 1)
        val buyFill = GrandExchangeBook.match(emptyList(), buy, houseQuote = service::houseQuote).single()
        val sellFill = GrandExchangeBook.match(emptyList(), sell, houseQuote = service::houseQuote).single()
        assertTrue(buyFill.fromSystem && sellFill.fromSystem, "$id fills both orders against the house")
        assertEquals(1, buy.collectableItems)
        assertEquals(quote.bid.toLong(), sell.collectableCoins)
    }

    @Test
    fun `the house buys and sells the Wilderness crabs tablet around its OSRS price`() {
        val service = service()
        assertHouseTrade(service, Items.WILDERNESS_CRABS_TELEPORT)
        val quote = assertNotNull(service.houseQuote(Items.WILDERNESS_CRABS_TELEPORT))
        assertTrue(quote.bid >= 8_000 && quote.ask <= 20_000, "OSRS trades it near 12,500: $quote")
    }

    @Test
    fun `OSRS GE coverage does not gain gaps or extra entries`() {
        val fixture = checkNotNull(javaClass.getResourceAsStream("/ge/osrs-2686.json.gz"))
        val json = GZIPInputStream(fixture).bufferedReader(Charsets.UTF_8).use { JsonParser().parse(it).asJsonObject }
        val upstream = json.getAsJsonArray("upstream").associate { row ->
            val fields = row.asJsonArray
            fields[0].asInt to Upstream(fields[1].asString, fields[2].asBoolean)
        }
        val upstreamByName = upstream.entries.groupBy { OsrsGuidePrices.key(it.value.name) }
        val roster = json.getAsJsonArray("roster").associate { row ->
            val fields = row.asJsonArray
            fields[0].asInt to (fields[1].asString to fields[2].asInt)
        }
        val mapped = OsrsPriceBook.readIntMap(File(data, "cfg/ge/osrs-item-id-map.json"))
        val present = mutableSetOf<Int>()
        val extra = mutableSetOf<Int>()
        for (id in definitions.getAllKeys(ItemDef::class.java)) {
            val def = item(id)
            if (!def.grandExchange || !GrandExchangeInterface.exchangeable(def) ||
                def.name.isBlank() || def.name.equals("null", ignoreCase = true)
            ) continue
            val name = OsrsGuidePrices.key(def.name)
            val osrsId = roster[id]?.takeIf { OsrsGuidePrices.key(it.first) == name }?.second
                ?: mapped[id]?.takeIf { it in upstream }
                ?: id.takeIf { upstream[it]?.let { ref -> OsrsGuidePrices.key(ref.name) } == name }
                // Nachtrun 06-12: OSRS has several ids per name (Armadyl godsword 11802 + LMS 20593 + 22665): singleOrNull alone made 160
                // of the 1105 'missing' false gaps (AGS, Bandos tassets, Dragon pickaxe were on our GE) -> then the one exchangeable entry.
                ?: upstreamByName[name]?.let { same -> same.singleOrNull() ?: same.filter { it.value.exchangeable }.singleOrNull() }?.key
                ?: continue
            if (upstream.getValue(osrsId).exchangeable) present.add(osrsId) else extra.add(id)
        }
        val missing = upstream.filterValues { it.exchangeable }.keys - present
        // GE-HANDEL audit (C. gereedschap): the real gap list for the afvinklijst, every run (build/ge-handel/).
        File("build/ge-handel").apply { mkdirs() }.resolve("osrs-missing.tsv").writeText(
            missing.sorted().joinToString("\n", "osrs_id\tname\n") { "$it\t${upstream.getValue(it).name}" } + "\n")
        val knownMissing = json.getAsJsonArray("missing").map { it.asInt }.toSet()
        val knownExtra = json.getAsJsonArray("extra").map { it.asInt }.toSet()
        val newMissing = missing - knownMissing
        val newExtra = extra - knownExtra
        assertTrue(newMissing.isEmpty() && newExtra.isEmpty(),
            "OSRS GE: a+b=${missing.size + extra.size} (baseline ${knownMissing.size + knownExtra.size}); " +
                "new missing OSRS IDs: ${newMissing.sorted()}; new extra local IDs: ${newExtra.sorted()}")
    }

    /**
     * SPELER-20261205-4/03 (owner 05-12: 'items staan die niet willen verkopen ... de grand exchange moet compleet nagekeken worden';
     * click 'Later, volle audit GE-HANDEL - meetscript dat elk GE-item koopt/verkoopt + lijst wat blijft hangen'): EVERY item the GE
     * offer screen accepts goes through a real buy and a real sell against the house. An item with a quote must fill both orders; an
     * item without one is listed with the rule that keeps the house out. Report: build/ge-house-roster.tsv.
     */
    @Test
    fun `SPELER-20261205-4-03 every GE item fills against the house or has a named house rule`() {
        val service = service()
        val store = StoreCatalogue.HOUSE_EXCLUDED
        @Suppress("UNCHECKED_CAST")
        val all = (definitions.getAll(ItemDef::class.java) as Map<Int, ItemDef>).values
            .filter { GrandExchangeInterface.exchangeable(it) }.sortedBy { it.id }
        val rows = mutableListOf("id\tnaam\tuitkomst\treden")
        val stuck = mutableListOf<String>()
        val unexplained = mutableListOf<String>()
        val reasons = sortedMapOf<String, Int>()
        for (def in all) {
            val id = def.id
            val quote = service.houseQuote(id)
            val reason = when {
                gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.isSigilItem(id) -> "sigil: niet op de GE (eigenaar 25-12)"
                id in store -> "78 Store-item (N115): niet in het huis"
                id in PlayerTradedOnly -> "kist, Nigel of eigen werk (HANDIG-0101): alleen spelershandel"
                id in GeRepackRoutes.NOT_DEALT -> "gratis inhoud naar keuze (GE-HUIS-OVERGIETEN): alleen spelershandel"
                GePrice.seed(definitions, def) <= 0 -> "geen prijs (N161): OSRS kent hem niet, cachewaarde 0"
                else -> null
            }
            if (quote != null) {
                if (reason != null) unexplained += "$id ${def.name}: huisquote ondanks $reason"
                val buy = GrandExchangeOffer(1, "buyer", OfferType.BUY, id, quote.ask, 1)
                val sell = GrandExchangeOffer(2, "seller", OfferType.SELL, id, quote.bid, 1)
                val ok = quote.bid in 1..quote.ask &&
                    GrandExchangeBook.match(emptyList(), buy, houseQuote = service::houseQuote).singleOrNull()?.fromSystem == true &&
                    GrandExchangeBook.match(emptyList(), sell, houseQuote = service::houseQuote).singleOrNull()?.fromSystem == true &&
                    buy.collectableItems == 1 && sell.collectableCoins == quote.bid.toLong()
                if (!ok) stuck += "$id ${def.name} bid=${quote.bid} ask=${quote.ask}"
                rows += "$id\t${def.name}\t${if (ok) "huis koopt+verkoopt (${quote.bid}-${quote.ask})" else "HANGT"}\t-"
                continue
            }
            if (reason == null) unexplained += "$id ${def.name}"
            val r = reason ?: "ONVERKLAARD"
            reasons[r] = (reasons[r] ?: 0) + 1
            rows += "$id\t${def.name}\talleen spelershandel\t$r"
        }
        File("build").mkdirs()
        File("build/ge-house-roster.tsv").writeText(rows.joinToString(System.lineSeparator()))
        println("GE_HOUSE_ROSTER items=${all.size} house=${all.size - reasons.values.sum()} playerOnly=$reasons stuck=${stuck.size}")
        assertTrue(all.size > 10_000, "the whole GE roster: ${all.size}")
        assertTrue(stuck.isEmpty(), "a house quote that does not fill both orders: ${stuck.take(20)}")
        assertTrue(unexplained.isEmpty(), "no house quote and no house rule: ${unexplained.take(20)}")
    }

    @Test
    fun `newly mapped imports use their OSRS identity and have a price`() {
        val mapped = OsrsPriceBook.readIntMap(File(data, "cfg/ge/osrs-item-id-map.json"))
        for ((local, osrs) in mapOf(24127 to 21034, 24128 to 21079, 24628 to 21817, 24630 to 22557, 24738 to 26390)) {
            assertEquals(osrs, mapped[local], "OSRS identity for $local")
            assertTrue(service().seedPrice(item(local)) > 0, "positive price for $local")
        }
    }

    @Test
    fun `Elder chaos base robes are bought and sold by the house and ornamented robes are refused`() {
        val service = service()
        for (id in listOf(Items.ELDER_CHAOS_TOP, Items.ELDER_CHAOS_ROBE, Items.ELDER_CHAOS_HOOD)) {
            assertHouseTrade(service, id)
        }
        for (id in listOf(22869, 22870, 22871)) {
            assertFalse(GrandExchangeInterface.exchangeable(item(id)), "$id is ornamented")
        }
    }

    @Test
    fun `Morrigan gear is bought and sold by the house without admitting degraded armour`() {
        val service = service()
        for (id in listOf(Items.MORRIGANS_COIF, Items.MORRIGANS_LEATHER_BODY, Items.MORRIGANS_LEATHER_CHAPS,
            Items.MORRIGANS_JAVELIN, Items.MORRIGANS_THROWING_AXE)) {
            assertHouseTrade(service, id)
        }
        assertFalse(GrandExchangeInterface.exchangeable(item(Items.MORRIGANS_COIF_DEG)))
    }

    @Test
    fun `Eclipse Moon can trade between players and the Loyalty Shop excludes pristine armour from the house`() {
        val service = service()
        val pristine = listOf(23092, 23093, 23094)
        val broken = listOf(23110, 23112, 23114)
        val used = listOf(23101, 23102, 23103)
        for (id in pristine + broken) {
            val def = item(id)
            assertTrue(def.grandExchange && GrandExchangeInterface.exchangeable(def), "$id is on the GE")
        }
        for (id in pristine) {
            assertTrue(StoreCatalogue.entries(StoreCatalogue.Shop.LOYALTY).any { it.purchaseItem == id })
            assertNull(service.houseQuote(id), "$id is sold for Loyalty Points")
            val price = service.seedPrice(item(id))
            val buy = GrandExchangeOffer(1, "buyer", OfferType.BUY, id, price, 1)
            val sell = GrandExchangeOffer(2, "seller", OfferType.SELL, id, price, 1)
            assertTrue(GrandExchangeBook.match(emptyList(), buy, houseQuote = service::houseQuote).isEmpty())
            val fill = GrandExchangeBook.match(listOf(buy), sell, houseQuote = service::houseQuote).single()
            assertFalse(fill.fromSystem)
            assertEquals(1, buy.collectableItems)
            assertEquals(price.toLong(), sell.collectableCoins)
        }
        used.forEach { assertFalse(GrandExchangeInterface.exchangeable(item(it)), "$it is used") }
    }

    @Test
    fun `partial cakes pizzas and pies are refused while whole dishes remain tradable`() {
        val pieces = listOf(
            1893, 1895, 1899, 1901, 2291, 2295, 2299, 2331, 2333, 2335,
            7164, 7166, 7172, 7174, 7180, 7182, 7184, 7190, 7192, 7194, 7200,
            7202, 7204, 7210, 7212, 7214, 7220,
        )
        assertEquals(emptyList(), StoreCatalogue.ENTRIES.filter { it.purchaseItem in pieces || it.resultItems.any(pieces::contains) })
        assertEquals(emptyList(), pieces.filter { GrandExchangeInterface.exchangeable(item(it)) })
        val service = service()
        assertEquals(emptyList(), pieces.filter { service.houseQuote(it) != null })
        for (id in listOf(1891, 1897, 2289, 2293, 2297, 2325, 2327, 2323, 7170, 7178, 7188, 7198, 7208, 7218)) {
            assertTrue(GrandExchangeInterface.exchangeable(item(id)), "$id is a whole dish")
        }
    }

    @Test
    fun `only four-dose kegs can be sold on the exchange`() {
        val starts = 5771..5923 step 8
        val partial = starts.flatMap { listOf(it, it + 2, it + 4) }.toSet()
        val full = starts.map { it + 6 }
        assertEquals(emptyList(), StoreCatalogue.ENTRIES.filter { it.purchaseItem in partial || it.resultItems.any(partial::contains) })
        assertEquals(emptyList(), partial.filter { GrandExchangeInterface.exchangeable(item(it)) })
        assertEquals(emptyList(), full.filterNot { GrandExchangeInterface.exchangeable(item(it)) })
    }

    @Test
    fun `uncooked cooking intermediates cannot be sold on the exchange`() {
        val intermediates = setOf(1863, 1889, 1997, 2001, 2009, 2202, 2285, 2287, 7224, 7230, 9984, 9992)
        assertEquals(emptyList(), StoreCatalogue.ENTRIES.filter {
            it.purchaseItem in intermediates || it.resultItems.any(intermediates::contains)
        })
        assertEquals(emptyList(), intermediates.filter { GrandExchangeInterface.exchangeable(item(it)) })
        for (id in listOf(Items.PITTA_BREAD, Items.CAKE, Items.STEW, Items.CURRY, Items.PLAIN_PIZZA)) {
            assertTrue(GrandExchangeInterface.exchangeable(item(id)), "$id is a finished dish")
        }
    }

    @Test
    fun `renamed herbs weapon seed and teleport tablets use the OSRS hourly price`() {
        val book = OsrsPriceBook.checkedIn()
        for (id in listOf(199, 207, 209, 4207, 8007, 8010, 8012)) {
            val expected = assertNotNull(book.hourly[id], "$id should have OSRS price data")
            assertTrue(expected > 1, "$id should have a useful guide price")
            assertEquals(expected, OsrsGuidePrices.seed(item(id), book), "$id guide price")
        }
    }

    @Test
    fun `partly charged dueling rings games necklaces and wealth rings are refused`() {
        val partial = (2554..2566 step 2).toSet() + (3855..3867 step 2) + (20653..20659 step 2)
        assertEquals(emptyList(), StoreCatalogue.ENTRIES.filter {
            it.purchaseItem in partial || it.resultItems.any(partial::contains)
        })
        assertEquals(emptyList(), partial.filter { GrandExchangeInterface.exchangeable(item(it)) })
        for (id in listOf(Items.RING_OF_DUELLING_8, Items.GAMES_NECKLACE_8, Items.RING_OF_WEALTH)) {
            assertTrue(GrandExchangeInterface.exchangeable(item(id)), "$id is on the GE")
        }
    }

    @Test
    fun `unfinished Guthix rest and Sanfew mixtures are refused`() {
        val unfinished = (4464..4482 step 2).toSet() + (10909..10923 step 2)
        assertEquals(emptyList(), StoreCatalogue.ENTRIES.filter {
            it.purchaseItem in unfinished || it.resultItems.any(unfinished::contains)
        })
        assertEquals(emptyList(), unfinished.filter { GrandExchangeInterface.exchangeable(item(it)) })
        for (id in listOf(Items.GUTHIX_REST_4, Items.SANFEW_SERUM_4)) {
            val def = item(id)
            assertTrue(def.grandExchange && GrandExchangeInterface.exchangeable(def), "$id is on the GE")
        }
    }

    @Test
    fun `quest supplies and unfinished crafting products are not on the exchange`() {
        val excluded = setOf(195, 550, 600, 1940, 2391, 3377, 5978, 6041, 6293, 6295, 6683, 11262, 11264, 11266, 11656)
        assertEquals(emptyList(), StoreCatalogue.ENTRIES.filter {
            it.purchaseItem in excluded || it.resultItems.any(excluded::contains)
        })
        assertEquals(emptyList(), excluded.filter { GrandExchangeInterface.exchangeable(item(it)) })
        for (id in listOf(Items.SWAMP_PASTE, Items.COCONUT, Items.ANCHOVIES)) {
            val def = item(id)
            assertTrue(def.grandExchange && GrandExchangeInterface.exchangeable(def), "$id is on the GE")
        }
    }

    @Test
    fun `house never sells ancient artefacts below a fixed NPC redemption`() {
        for (artefact in AncientArtifacts.values()) {
            val quote = GeHousePricing.quote(item(artefact.itemId), world = null, seed = 1)
            assertEquals(artefact.value, quote.ask, artefact.name)
            assertEquals(1, quote.bid, artefact.name)
        }
        val statuette = AncientArtifacts.ANCIENT_STATUETTE
        val quote = assertNotNull(service().houseQuote(statuette.itemId))
        assertTrue(quote.ask >= statuette.value)
    }

    @Test
    fun `house never sells pyramid artefacts below Templetons payout`() {
        val service = service()
        for (id in SimonTempleton.usableArtefacts) {
            val payout = assertNotNull(SimonTempleton.redemptionPrice(id))
            assertEquals(payout, GeHousePricing.quote(item(id), world = null, seed = 1).ask, "${item(id).name}")
            if (id == Items.PYRAMID_TOP) {
                assertNull(service.houseQuote(id))
            } else {
                assertTrue(assertNotNull(service.houseQuote(id)).ask >= payout, "${item(id).name}")
            }
        }
    }

    @Test
    fun `cleaning herbs with Zahur cannot profit from the GE house even with notes`() {
        val service = service()
        val unnoted = Zahur.recipes(definitions, noted = false)
        val all = Zahur.recipes(definitions, noted = true)
        assertEquals(unnoted.size * 2, all.size)
        for ((grimy, clean) in all) {
            val input = item(grimy)
            val output = item(clean)
            if (input.noted) {
                assertNull(service.houseQuote(grimy))
                assertNull(service.houseQuote(clean))
                assertEquals(output.noteLinkId, unnoted[input.noteLinkId])
            }
            // GE offers settle at the unnoted quote, including herbs noted or unnoted around the cleaning.
            val inputId = if (input.noted) input.noteLinkId else grimy
            val outputId = if (output.noted) output.noteLinkId else clean
            val ask = assertNotNull(service.houseQuote(inputId)).ask
            val bid = assertNotNull(service.houseQuote(outputId)).bid
            assertTrue(bid.toLong() <= ask.toLong() + Zahur.PRICE, "${input.name}: $ask + ${Zahur.PRICE} < $bid")
        }
    }

    @Test
    fun `duplicate foods and unlisted activity rewards are refused`() {
        val excluded = setOf(1883, 4287, 4289, 4291, 4293, 7934, 11159)
        assertEquals(emptyList(), StoreCatalogue.ENTRIES.filter {
            it.purchaseItem in excluded || it.resultItems.any(excluded::contains)
        })
        assertEquals(emptyList(), excluded.filter { GrandExchangeInterface.exchangeable(item(it)) })
        for (id in listOf(Items.UGTHANKI_KEBAB_1885, Items.RAW_BEEF, Items.RAW_CHICKEN, Items.COOKED_CHICKEN, Items.COOKED_MEAT)) {
            val def = item(id)
            assertTrue(def.grandExchange && GrandExchangeInterface.exchangeable(def), "$id is on the GE")
        }
    }

    private data class Upstream(val name: String, val exchangeable: Boolean)
}
