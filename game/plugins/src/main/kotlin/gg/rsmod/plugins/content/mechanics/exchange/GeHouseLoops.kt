package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear
import gg.rsmod.plugins.content.items.combine.CombinationData
import gg.rsmod.plugins.content.items.combine.HandRecipes
import gg.rsmod.plugins.content.items.osrs.Blowpipe
import gg.rsmod.plugins.content.items.osrs.CrystalEquipment
import gg.rsmod.plugins.content.items.osrs.Demonbane
import gg.rsmod.plugins.content.items.osrs.OsrsBootsCapes
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons
import gg.rsmod.plugins.content.items.osrs.OsrsOrnamentKits
import gg.rsmod.plugins.content.items.osrs.PoweredStaves
import gg.rsmod.plugins.content.items.osrs.RevenantBows
import gg.rsmod.plugins.content.items.osrs.VenatorBow
import gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear
import kotlin.math.ceil
import kotlin.math.floor

/**
 * TRIDENT-FULL-ARBITRAGE (found 2026-11-25, N537 step 3b): the house deals every item at its own fixed OSRS price, so an
 * instant item conversion turns any OSRS price gap into an endless gold loop. Trident of the Seas (full) was bought from
 * the house for 812,384 gp, uncharged and the runes + uncharged trident sold back for 848,615 gp (+36k per round).
 *
 * The house therefore holds two rules for every conversion a player can do on the spot, without a skill:
 *  - **break** (uncharge, dismantle, split, revert): its ask for the whole is at least what it pays for the parts;
 *  - **make** (charge, attach a kit, assemble): its bid for the whole is at most what it asks for the parts (coins at 1 gp).
 * HUIS-SKILL-WINST (owner 2026-11-26): skill products get the make rule too - the house never pays more for a product than
 * its ingredients cost in the house ([GeSkillRecipes], and every use-item-on-item recipe of [CombinationData]).
 * Parts the house does not buy count 0 in a break; a make that needs a part the house does not sell is no house loop.
 * The convenience fee ([GeTax]) comes on top of these bounds, so a round trip always loses.
 */
object GeHouseLoops {
    val accursedSceptreBases = mapOf(
        Items.ACCURSED_SCEPTRE_U to Items.THAMMARONS_SCEPTRE_U,
        Items.ACCURSED_SCEPTRE_AU to Items.THAMMARONS_SCEPTRE_AU,
    )

    /**
     * One conversion between [amount] x [whole] and [parts] (item id to amount); [makes] = the parts can be turned into the
     * whole, [breaks] = the whole can be turned back into the parts. [kind] names the source of the route (reports, tests).
     */
    data class Route(
        val whole: Int,
        val parts: Map<Int, Int>,
        val breaks: Boolean,
        val makes: Boolean,
        val amount: Int = 1,
        val kind: String = "",
    )

    private val fixedRoutes: List<Route> by lazy { buildRoutes() }

    @Volatile
    private var repacks: List<Route> = emptyList()

    @Volatile
    private var byWhole: Map<Int, List<Route>>? = null

    /** Every conversion; the repackings of [GeRepackRoutes] only after [useDefinitions]. */
    val ROUTES: List<Route> get() = fixedRoutes + repacks

    /** Dose families and note links come from the item definitions; [GrandExchangeService] calls this before its first quote. */
    fun useDefinitions(definitions: DefinitionSet) {
        val known = fixedRoutes.mapTo(HashSet()) { it.copy(kind = "") }
        repacks = (GeRepackRoutes.routes(definitions) + GeLootRoutes.routes(definitions) + GeStationRoutes.poisons(definitions)).filter { known.add(it.copy(kind = "")) }
        byWhole = null
    }

    fun routesOf(itemId: Int): List<Route> = (byWhole ?: ROUTES.groupBy { it.whole }.also { byWhole = it })[itemId] ?: emptyList()

    /**
     * [quote] of [itemId] bounded by its routes; [base] gives the unbounded quote of a part (null: not in the house).
     *
     * A part counts for what a player can make of it, not only for its own price (GE-HUIS-KETENS, 2026-12-12): buying an incomplete
     * ballista, a spring and a monkey tail paid 128k a round, because the bid only looked at the price of the unstrung ballista, the
     * step in between. Hence [costOf] (cheapest way to get a part) and [valueOf] (best way to cash it in) walk every further step.
     * Both use unbounded quotes, which is the safe side: a real bid is never above the unbounded one, a real ask never below.
     */
    fun bound(
        itemId: Int,
        quote: GeHouseQuote,
        base: (Int) -> GeHouseQuote?,
    ): GeHouseQuote {
        val routes = routesOf(itemId)
        if (routes.isEmpty() && itemId != Items.LOOP_HALF_OF_A_KEY) return quote
        var ask = quote.ask.toLong()
        var bid = quote.bid.toLong()
        val seen = setOf(itemId)
        for (route in routes) {
            if (route.breaks) ask = maxOf(ask, ceil(partsValue(route, base, seen) / route.amount - ROUNDING).toLong())
            if (route.makes) partsCost(route, base, seen)?.let { bid = minOf(bid, floor(it / route.amount + ROUNDING).toLong()) }
        }
        // The chest can also be opened with a key joined from two halves. Put any shortfall on one half so
        // their combined ask covers the expected chest contents while preserving the other half's price.
        if (itemId == Items.LOOP_HALF_OF_A_KEY) {
            val keyAndHalf = seen + Items.CRYSTAL_KEY
            val loot = routesOf(Items.CRYSTAL_KEY).filter { it.kind == "loot" }
            val toothCost = costOf(Items.TOOTH_HALF_OF_A_KEY, base, keyAndHalf)
            if (loot.isNotEmpty() && toothCost != null) {
                val value = loot.maxOf { partsValue(it, base, keyAndHalf) / it.amount }
                ask = maxOf(ask, ceil(value - toothCost - ROUNDING).toLong())
            }
        }
        val boundedAsk = ask.coerceIn(1L, Int.MAX_VALUE.toLong())
        return GeHouseQuote(boundedAsk.toInt(), bid.coerceIn(1L, boundedAsk).toInt()) // never 0: that order would wait forever
    }

    private fun partsValue(
        route: Route,
        base: (Int) -> GeHouseQuote?,
        seen: Set<Int>,
    ): Double = route.parts.entries.sumOf { (id, amount) -> valueOf(id, base, seen) * amount }

    private fun partsCost(
        route: Route,
        base: (Int) -> GeHouseQuote?,
        seen: Set<Int>,
    ): Double? {
        var sum = 0.0
        // A negative amount is a left-over (an empty vial, a pot): worth what the house pays for it, nothing when it does not buy it.
        for ((id, amount) in route.parts) {
            val each = if (amount < 0) valueOf(id, base, seen) else costOf(id, base, seen) ?: return null
            sum += each * amount
        }
        return sum
    }

    /**
     * The most the house pays for one [itemId], sold as it is or taken apart first. The "combine:" routes are breakable on paper only
     * (most of those items have no Dismantle), so they are not followed any deeper.
     */
    private fun valueOf(
        itemId: Int,
        base: (Int) -> GeHouseQuote?,
        seen: Set<Int>,
    ): Double {
        if (itemId == Items.COINS_995) return 1.0
        var value = base(itemId)?.bid?.toDouble() ?: 0.0
        if (itemId in seen) return value
        for (route in routesOf(itemId)) {
            if (route.breaks && !route.kind.startsWith("combine:")) value = maxOf(value, partsValue(route, base, seen + itemId) / route.amount)
        }
        return value
    }

    /** The least one [itemId] costs with everything bought from the house, as it is or made from its parts; null: not to be had there. */
    private fun costOf(
        itemId: Int,
        base: (Int) -> GeHouseQuote?,
        seen: Set<Int>,
    ): Double? {
        if (itemId == Items.COINS_995) return 1.0
        var cost = base(itemId)?.ask?.toDouble()
        if (itemId in seen) return cost
        for (route in routesOf(itemId)) {
            if (!route.makes) continue
            val made = (partsCost(route, base, seen + itemId) ?: continue) / route.amount
            cost = minOf(cost ?: made, made)
        }
        return cost
    }

    /** Batch recipes give fractions of a coin per item; this keeps a whole number whole. */
    private const val ROUNDING = 1e-6

    private const val HOLY_SANDALS = 25264
    const val BLACK_TOURMALINE_CORE = 26252 // OSRS 21730

    private fun buildRoutes(): List<Route> {
        val routes = mutableListOf<Route>()
        // Powered staves with a "(full)" id: Uncharge gives the uncharged staff + the refunded runes of every charge; charging
        // to the cap costs the uncharged staff + the full charge cost (coins included).
        for (staff in PoweredStaves.Staff.values()) {
            if (!staff.available) continue
            // The (o) tridents are untradeable (OSRS-ONTBREKEND-2012/11): no Grand Exchange loop.
            if (staff.charged in gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.BASE_OF) continue
            val full = staff.full ?: continue
            val refund = mutableMapOf(staff.uncharged to 1)
            PoweredStaves.refund(staff, staff.maxCharges).forEach { refund.merge(it.id, it.amount, Int::plus) }
            routes += Route(full, refund, breaks = true, makes = false)
            val charge = mutableMapOf(staff.uncharged to 1)
            staff.chargeCost.forEach { charge.merge(it.id, it.amount * staff.maxCharges, Int::plus) }
            routes += Route(full, charge, breaks = false, makes = true)
        }
        // Magic fang + uncharged trident <-> uncharged toxic trident (Dismantle).
        for ((trident, toxic) in PoweredStaves.TOXIC_UPGRADE) {
            routes += Route(toxic, mapOf(trident to 1, Items.MAGIC_FANG to 1), breaks = true, makes = true)
        }
        // Either uncharged mode can be swapped for free on both sides of the Skull of Vet'ion upgrade.
        for (accursed in accursedSceptreBases.keys) {
            for (thammaron in accursedSceptreBases.values) {
                routes += Route(accursed, partsOf(thammaron, Items.SKULL_OF_VETION), breaks = true, makes = true)
            }
        }
        for ((regular, autocast) in listOf(
            Items.THAMMARONS_SCEPTRE_U to Items.THAMMARONS_SCEPTRE_AU,
            Items.ACCURSED_SCEPTRE_U to Items.ACCURSED_SCEPTRE_AU,
        )) {
            routes += Route(regular, partsOf(autocast), breaks = true, makes = true)
            routes += Route(autocast, partsOf(regular), breaks = true, makes = true)
        }
        // NACHT-SCEPTRE-DISMANTLE/04: the other wilderness weapon upgrades and the toxic staff had no bound, so making them for the house paid.
        routes += Route(Items.URSINE_CHAINMACE_U, partsOf(Items.VIGGORAS_CHAINMACE_U, Items.CLAWS_OF_CALLISTO), breaks = true, makes = true)
        routes += Route(Items.WEBWEAVER_BOW_U, partsOf(Items.CRAWS_BOW_U, Items.FANGS_OF_VENENATIS), breaks = true, makes = true)
        routes += Route(Items.TOXIC_STAFF_UNCHARGED, partsOf(Items.STAFF_OF_THE_DEAD, Items.MAGIC_FANG), breaks = true, makes = true)
        // Dismantling the original revenant weapons and bracelet destroys the item and returns a fixed quantity of ether.
        for (weapon in listOf(Items.CRAWS_BOW_U, Items.VIGGORAS_CHAINMACE_U, Items.THAMMARONS_SCEPTRE_U, Items.THAMMARONS_SCEPTRE_AU)) {
            routes += Route(weapon, mapOf(Items.REVENANT_ETHER to RevenantBows.CRAWS_DISMANTLE_ETHER), breaks = true, makes = false)
        }
        routes += Route(Items.BRACELET_OF_ETHEREUM_UNCHARGED, mapOf(Items.REVENANT_ETHER to RevenantGear.DISMANTLE_ETHER), breaks = true, makes = false)
        // Zulrah drops and their empty equipment can be broken down into scales. A chisel is reused when carving.
        for (item in listOf(Items.MAGIC_FANG, Items.TANZANITE_FANG, Items.TOXIC_BLOWPIPE_EMPTY, Items.SERPENTINE_VISAGE, Items.SERPENTINE_HELM_UNCHARGED)) {
            routes += Route(item, mapOf(Items.ZULRAHS_SCALES to Blowpipe.DISMANTLE_SCALES), breaks = true, makes = false)
        }
        routes += Route(Items.TOXIC_BLOWPIPE_EMPTY, mapOf(Items.TANZANITE_FANG to 1), breaks = false, makes = true)
        routes += Route(Items.SERPENTINE_HELM_UNCHARGED, mapOf(Items.SERPENTINE_VISAGE to 1), breaks = false, makes = true)
        routes += Route(Items.NEITIZNOT_FACEGUARD, partsOf(Items.HELM_OF_NEITIZNOT, Items.BASILISK_JAW), breaks = true, makes = true)
        routes += Route(Items.VENATOR_BOW_UNCHARGED, mapOf(Items.VENATOR_SHARD to VenatorBow.SHARDS_PER_BOW), breaks = false, makes = true)
        routes += Route(
            Items.VOIDWAKER,
            mapOf(Items.VOIDWAKER_HILT to 1, Items.VOIDWAKER_BLADE to 1, Items.VOIDWAKER_GEM to 1, Items.COINS_995 to 500_000),
            breaks = false,
            makes = true,
        )
        for (weapon in Demonbane.SYNAPSE_PRODUCTS.keys) {
            routes += Route(weapon, mapOf(Items.TORMENTED_SYNAPSE to 1), breaks = true, makes = false)
        }
        routes += Route(Items.SCORCHING_BOW, partsOf(Items.TORMENTED_SYNAPSE, Items.MAGIC_LONGBOW_U), breaks = false, makes = true)
        routes += Route(Items.PURGING_STAFF, partsOf(Items.TORMENTED_SYNAPSE, Items.IRON_BAR, Items.BATTLESTAFF), breaks = false, makes = true)
        routes += Route(Items.EMBERLIGHT, partsOf(Items.TORMENTED_SYNAPSE, Items.ARCLIGHT), breaks = false, makes = true)
        for (helm in EnchantedHeadgear.rows) {
            // Pikkupstix enchants and disenchants for free. A charged helm bought at the house carries no scrolls:
            // they are kept on its previous owner and can be recovered independently.
            if (helm.enchanted != helm.base) {
                routes += Route(helm.enchanted, partsOf(helm.base), breaks = true, makes = true)
                routes += Route(helm.charged, partsOf(helm.base), breaks = true, makes = true)
            }
            routes += Route(helm.charged, partsOf(helm.enchanted), breaks = true, makes = true)
        }
        // AUDIT-2612: what the drops of Kourend and the Grotesque Guardians are made into (kourend_recipes); two of them come apart again.
        routes += Route(OsrsBootsCapes.DEVOUT_BOOTS, partsOf(KourendItems.DRAKES_TOOTH, HOLY_SANDALS), breaks = true, makes = true)
        routes += Route(Items.FEROCIOUS_GLOVES, partsOf(Items.HYDRA_LEATHER), breaks = true, makes = true)
        routes += Route(OsrsBootsCapes.BOOTS_OF_BRIMSTONE, partsOf(KourendItems.DRAKES_CLAW, OsrsBootsCapes.BOOTS_OF_STONE), breaks = false, makes = true)
        routes += Route(OsrsBootsCapes.GUARDIAN_BOOTS, partsOf(BLACK_TOURMALINE_CORE, Items.BANDOS_BOOTS), breaks = false, makes = true)
        routes += Route(Items.DRAGON_HUNTER_LANCE, partsOf(KourendItems.HYDRAS_CLAW, OsrsMeleeWeapons.ZAMORAKIAN_HASTA), breaks = false, makes = true)
        routes += Route(Items.BRIMSTONE_RING, partsOf(KourendItems.HYDRAS_EYE, KourendItems.HYDRAS_FANG, KourendItems.HYDRAS_HEART), breaks = false, makes = true)
        // Ornament kits: attach and Dismantle/Split both ways; consumed kits (paint, mixes) only give the base back.
        for (kit in OsrsOrnamentKits.ALL) {
            routes += Route(kit.ornamented, partsOf(kit.base, kit.kit), breaks = true, makes = true)
        }
        for (kit in OsrsOrnamentKits.CONSUMED) {
            routes += Route(kit.ornamented, partsOf(kit.base, kit.kit), breaks = kit.returnsKit, makes = true)
            if (!kit.returnsKit) routes += Route(kit.ornamented, mapOf(kit.base to 1), breaks = true, makes = false)
        }
        // Use-item-on-item combinations, both ways: free attachments (godswords, Kodai wand, wards, (or) kits) and, since
        // HUIS-SKILL-WINST, skill products (amulet stringing, chiselling, leather work) as well.
        for (data in CombinationData.values) {
            val parts = mutableMapOf<Int, Int>()
            data.items.forEach { id -> parts.merge(id, data.quantities[id] ?: 1) { a, _ -> a } }
            routes += Route(data.resultItem, parts, breaks = true, makes = true, kind = "combine:" + data.name)
        }
        // SPELER-20270102-12: the recipes made by hand. What comes back (a bowl, a lens) is left out: that only lowers the bid.
        for (recipe in HandRecipes.ALL.filter { it.back == -1 }) {
            routes += Route(recipe.product, partsOf(*recipe.uses.toIntArray()), breaks = false, makes = true, amount = recipe.amount, kind = "hand")
        }
        // Chiselling limestone (chisel_jobs) has no recipe table of its own; without this rule a brick sold for twice what the stone cost.
        routes += Route(Items.LIMESTONE_BRICK, partsOf(Items.LIMESTONE), breaks = false, makes = true)
        // Crystal armour Revert gives the crystal armour seed back.
        for ((armour, seed) in CrystalEquipment.REVERT_SEED) {
            routes += Route(armour, mapOf(seed to CrystalEquipment.revertSeedCount(armour)), breaks = true, makes = false)
        }
        // HUIS-SKILL-WINST: the recipes of every production skill (make rule only).
        routes += GeSkillRecipes.routes()
        // GE-HUIS-OPLADEN: charged, forged, filled or ground outside those skills.
        routes += GeStationRoutes.routes()
        routes += Route(
            Items.CRYSTAL_KEY, partsOf(Items.TOOTH_HALF_OF_A_KEY, Items.LOOP_HALF_OF_A_KEY),
            breaks = false, makes = true, kind = "crystal key",
        )
        return routes
    }

    private fun partsOf(vararg ids: Int): Map<Int, Int> = mutableMapOf<Int, Int>().also { map -> ids.forEach { map.merge(it, 1, Int::plus) } }
}
