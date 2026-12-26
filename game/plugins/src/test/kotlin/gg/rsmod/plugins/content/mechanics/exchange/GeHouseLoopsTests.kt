package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.items.AncientArtifacts
import gg.rsmod.plugins.content.items.combine.CombinationData
import gg.rsmod.plugins.content.items.osrs.CrystalEquipment
import gg.rsmod.plugins.content.items.osrs.OsrsBootsCapes
import gg.rsmod.plugins.content.items.osrs.OsrsOrnamentKits
import gg.rsmod.plugins.content.items.osrs.PoweredStaves
import gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** TRIDENT-FULL-ARBITRAGE: no instant item conversion gains gold through the house. */
class GeHouseLoopsTests {
    @Test
    fun `every revenant ether dismantle has a house floor`() {
        val weapons = listOf(Items.CRAWS_BOW_U, Items.VIGGORAS_CHAINMACE_U, Items.THAMMARONS_SCEPTRE_U, Items.THAMMARONS_SCEPTRE_AU)
        val refunds = weapons.associateWith { 7_500 } + (Items.BRACELET_OF_ETHEREUM_UNCHARGED to 250)
        for ((item, amount) in refunds) {
            val ether = GeHouseQuote(300, 299)
            val quote = GeHouseLoops.bound(item, GeHouseQuote(1, 1)) { id -> ether.takeIf { id == Items.REVENANT_ETHER } }
            assertEquals(amount * ether.bid, quote.ask, "ether refund for item $item")
            assertEquals(1, quote.bid, "dismantling is one-way")
        }
    }

    @Test
    fun `reviewed plugin conversions retain their house price bounds`() {
        fun verify(whole: Int, parts: Map<Int, Int>, makes: Boolean = false, breaks: Boolean = false) {
            assertTrue(
                GeHouseLoops.routesOf(whole).any {
                    it.parts == parts && it.amount == 1 && (!makes || it.makes) && (!breaks || it.breaks)
                },
                "Missing house rule for item $whole and parts $parts (make=$makes, break=$breaks)",
            )
        }
        for (recipe in CombinationData.values) {
            verify(recipe.resultItem, recipe.items.associateWith { recipe.quantities[it] ?: 1 }, makes = true)
        }
        for ((trident, toxic) in PoweredStaves.TOXIC_UPGRADE) {
            verify(toxic, mapOf(trident to 1, Items.MAGIC_FANG to 1), makes = true, breaks = true)
        }
        for (kit in OsrsOrnamentKits.ALL) {
            verify(kit.ornamented, mapOf(kit.base to 1, kit.kit to 1), makes = true, breaks = true)
        }
        for (kit in OsrsOrnamentKits.CONSUMED) {
            verify(kit.ornamented, mapOf(kit.base to 1, kit.kit to 1), makes = true, breaks = kit.returnsKit)
            if (!kit.returnsKit) verify(kit.ornamented, mapOf(kit.base to 1), breaks = true)
        }
        for ((armour, seed) in CrystalEquipment.REVERT_SEED) {
            verify(armour, mapOf(seed to CrystalEquipment.revertSeedCount(armour)), breaks = true)
        }
        for (item in listOf(Items.MAGIC_FANG, Items.TANZANITE_FANG, Items.TOXIC_BLOWPIPE_EMPTY, Items.SERPENTINE_VISAGE, Items.SERPENTINE_HELM_UNCHARGED)) {
            verify(item, mapOf(Items.ZULRAHS_SCALES to 20_000), breaks = true)
        }
        verify(Items.TOXIC_BLOWPIPE_EMPTY, mapOf(Items.TANZANITE_FANG to 1), makes = true)
        verify(Items.SERPENTINE_HELM_UNCHARGED, mapOf(Items.SERPENTINE_VISAGE to 1), makes = true)
        verify(Items.NEITIZNOT_FACEGUARD, mapOf(Items.HELM_OF_NEITIZNOT to 1, Items.BASILISK_JAW to 1), makes = true, breaks = true)
        verify(Items.VENATOR_BOW_UNCHARGED, mapOf(Items.VENATOR_SHARD to 5), makes = true)
        verify(Items.VOIDWAKER, mapOf(Items.VOIDWAKER_BLADE to 1, Items.VOIDWAKER_HILT to 1, Items.VOIDWAKER_GEM to 1, Items.COINS_995 to 500_000), makes = true)
        verify(OsrsBootsCapes.DEVOUT_BOOTS, mapOf(25264 to 1, KourendItems.DRAKES_TOOTH to 1), makes = true, breaks = true)
        verify(Items.FEROCIOUS_GLOVES, mapOf(Items.HYDRA_LEATHER to 1), makes = true, breaks = true)
        verify(OsrsBootsCapes.GUARDIAN_BOOTS, mapOf(GeHouseLoops.BLACK_TOURMALINE_CORE to 1, Items.BANDOS_BOOTS to 1), makes = true)
        verify(OsrsBootsCapes.BOOTS_OF_BRIMSTONE, mapOf(KourendItems.DRAKES_CLAW to 1, OsrsBootsCapes.BOOTS_OF_STONE to 1), makes = true)
        verify(Items.SCORCHING_BOW, mapOf(Items.TORMENTED_SYNAPSE to 1, Items.MAGIC_LONGBOW_U to 1), makes = true)
        verify(Items.PURGING_STAFF, mapOf(Items.TORMENTED_SYNAPSE to 1, Items.IRON_BAR to 1, Items.BATTLESTAFF to 1), makes = true)
        verify(Items.EMBERLIGHT, mapOf(Items.TORMENTED_SYNAPSE to 1, Items.ARCLIGHT to 1), makes = true)
        for (item in listOf(Items.SCORCHING_BOW, Items.PURGING_STAFF, Items.EMBERLIGHT)) {
            verify(item, mapOf(Items.TORMENTED_SYNAPSE to 1), breaks = true)
        }
        for (helm in EnchantedHeadgear.rows) {
            verify(helm.charged, mapOf(helm.enchanted to 1), makes = true, breaks = true)
            if (helm.enchanted != helm.base) {
                verify(helm.enchanted, mapOf(helm.base to 1), makes = true, breaks = true)
                verify(helm.charged, mapOf(helm.base to 1), makes = true, breaks = true)
            }
        }
        for ((regular, autocast) in listOf(
            Items.THAMMARONS_SCEPTRE_U to Items.THAMMARONS_SCEPTRE_AU,
            Items.ACCURSED_SCEPTRE_U to Items.ACCURSED_SCEPTRE_AU,
        )) {
            verify(regular, mapOf(autocast to 1), makes = true, breaks = true)
            verify(autocast, mapOf(regular to 1), makes = true, breaks = true)
        }
        for (artefact in AncientArtifacts.values()) {
            assertEquals(artefact.value, GeHousePricing.quote(ItemDef(artefact.itemId), world = null, seed = 1).ask)
        }
    }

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
    fun `buying a cheap Armadyl helm variant cannot pay through Pikkupstix`() {
        val enchanted = GeHouseQuote(20_000, 20_000)
        val base = GeHouseQuote(8_089_883, 8_089_883)
        for (item in listOf(Items.ARMADYL_HELMET_E, Items.ARMADYL_HELMET_CHARGED)) {
            val quote = GeHouseLoops.bound(item, enchanted) { id ->
                when (id) {
                    Items.ARMADYL_HELMET -> base
                    Items.ARMADYL_HELMET_E -> enchanted
                    else -> null
                }
            }
            assertEquals(base.bid, quote.ask)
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
            GeHouseLoops.useDefinitions(definitions)
            val base = HashMap<Int, GeHouseQuote?>()
            fun baseOf(id: Int): GeHouseQuote? =
                base.getOrPut(id) {
                    val def = definitions.getNullable(ItemDef::class.java, id) ?: return@getOrPut null
                    if (def.noted) return@getOrPut null
                    // As GrandExchangeService.baseHouseQuote: the house never deals in these (gift, arrow shafts).
                    if (id in GeRepackRoutes.NOT_DEALT) return@getOrPut null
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
