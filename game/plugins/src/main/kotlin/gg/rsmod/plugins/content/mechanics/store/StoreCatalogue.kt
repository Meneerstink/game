package gg.rsmod.plugins.content.mechanics.store

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.LOYALTY_POINTS
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.osrs.OsrsOrnamentKits
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems
import gg.rsmod.plugins.content.mechanics.deadman.items.Sacks
import gg.rsmod.plugins.content.mechanics.death.UntradeableDeathProtection.SALVE_AMULET_EI
import gg.rsmod.plugins.content.mechanics.death.UntradeableDeathProtection.SALVE_AMULET_I

/**
 * The single catalogue of the three monetization shops (owner night run 2026-09-19, batches 4 and 5). Every shop screen, purchase,
 * preview and validation reads this table; nothing is listed per shop anywhere else.
 *
 * Owner rules encoded here:
 *  - three separate, account-bound currencies that are attributes on the account, never items (so they cannot be traded, dropped,
 *    lost on death, noted or duplicated through bank/trade/relog): Donator Points (webshop only), Deadman Points (Deadman/PvP only)
 *    and Loyalty Points (play time, daily reward, events);
 *  - no item in more than one exclusive shop; Elder chaos, Dagon'hai and Heavy ballista kits only in the Deadman Shop;
 *  - Donator sells kits, gear and prestige items (owner 2026-09-29, the "Vier stores" layout page, replacing the 2026-09-19
 *    kits-only rule) but never a complete ornamented item without its base, and no noted / broken / loaded variants; weapons
 *    that hold charges are sold empty/uncharged ("geen gratis onbeperkte charges bij gear");
 *  - kit entries are derived from [OsrsOrnamentKits] (the same table that drives attach, dismantle/revert and PvP death), so a kit's
 *    preview results, base requirement and dismantle policy can never drift away from the item routes;
 *  - imbues are upgrades (base ring + points), never a ring created from nothing; upgrade results (Divine rune pouch, Voidwaker,
 *    ornamented items, (t) defenders) are made by the player from the sold parts.
 *
 * Stock per store follows the owner's layout page of 2026-09-29 ("Vier stores, met ruimte voor de Grand Exchange": every imported
 * OSRS item id assigned to Donator / Loyalty / Deadman / Breach / GE / no sale). Items native to revision 667 that the page did not
 * cover (defenders (t), rune scimitar kits, costumes, pets, the three original halos) keep their earlier owner placement; Void left
 * the stores on 2026-10-10 (owner: Pest Control only).
 * Global stock and purchase limits are deliberately not built yet (page: "limieten pas afstellen op echte verkrijging").
 *
 * Prices are owner-approved ADAPTED values (2026-09-19 tiers, 2026-09-29 table) and live only in [TIER_PRICE] / the explicit
 * entries below.
 */
object StoreCatalogue {
    enum class Currency(
        val singular: String,
        val plural: String,
        val attr: AttributeKey<Int>,
    ) {
        DONATOR("78 Token", "78 Tokens", AttributeKey(persistenceKey = "donator_points")),
        DEADMAN("Deadman Point", "Deadman Points", AttributeKey(persistenceKey = "deadman_points")),
        LOYALTY("Loyalty Point", "Loyalty Points", LOYALTY_POINTS),
    }

    enum class Shop(
        val title: String,
        val currency: Currency,
    ) {
        DONATOR("78 Store", Currency.DONATOR),
        DEADMAN("Deadman Shop", Currency.DEADMAN),
        LOYALTY("78 Store", Currency.LOYALTY),
    }

    /**
     * The tabs of the window. STORE-SAMEN-2712 (owner 2026-12-27: "Donator store loyalty store in 1 store zetten. noem het de 78 store"):
     * the Donator and the Loyalty stock stand together in the 78 Store and every item keeps its own currency; the Deadman tab stays apart.
     */
    enum class Store(val title: String, val shops: List<Shop>) {
        SEVENTY_EIGHT("78 Store", listOf(Shop.DONATOR, Shop.LOYALTY)),
        DEADMAN("Deadman Store", listOf(Shop.DEADMAN)),
        ;

        companion object {
            fun of(shop: Shop): Store = values().first { shop in it.shops }
        }
    }

    enum class Tier(val label: String) {
        BASIC("Basic"),
        PREMIUM("Premium"),
        ELITE("Elite"),
        PRESTIGE("Prestige"),
        NONE(""),
    }

    /**
     * The category buttons of the store window (owner 2026-10-10: "per categorie" - kits, pets, capes / max cape looks, cosmetics;
     * the gear the shops also sell gets its own button). Derived from [Entry.kind] and [Entry.category], so a new entry never needs
     * a second list; the website shop reads the same mapping.
     */
    enum class Section(val label: String) {
        ALL("All"),
        // Owner 2026-10-25 (N325): All starts with gear, then ornaments, pets, capes and cosmetics.
        GEAR("Gear"),
        // Owner 2026-10-24 (N326): upgrade kits (orbs, shards, upgrade kits) are under Gear.
        ORNAMENTS("Ornaments"),
        PETS("Pets"),
        CAPES("Capes"),
        COSMETICS("Cosmetics"),
    }

    /** The Loyalty kits that make a different item (orbs, shards, upgrade kits) rather than a look. */
    const val UPGRADE_KITS = "High-end rewards"

    private val CAPE_CATEGORIES = setOf("Imbued capes", "Max cape looks")
    /** N423: the Donator store's Beast of burden trinkets - under Pets (they upgrade a pet). */
    const val BURDEN_TRINKETS = "Burden trinkets"

    private val PET_CATEGORIES = setOf("Pets", StorePets.CATEGORY, BURDEN_TRINKETS)
    private val COSMETIC_CATEGORIES = setOf("Prestige cosmetics", "Costumes", "Masks", "Holiday cosmetics", "Clue cosmetics")

    fun section(entry: Entry): Section =
        when {
            entry.kind == Kind.KIT && entry.category == UPGRADE_KITS -> Section.GEAR
            entry.kind == Kind.KIT -> Section.ORNAMENTS
            entry.kind == Kind.UNLOCK || entry.category in CAPE_CATEGORIES -> Section.CAPES
            entry.category in PET_CATEGORIES -> Section.PETS
            entry.category in COSMETIC_CATEGORIES -> Section.COSMETICS
            else -> Section.GEAR
        }

    /** The buttons a shop shows: All, then every category it has stock in, in [Section] order. */
    fun sections(store: Store): List<Section> = listOf(Section.ALL) + Section.values().filter { s -> s != Section.ALL && entries(store).any { section(it) == s } }

    /**
     * A tab's entries in one category; [Section.ALL] runs through the categories in [Section] order. Within a category the 78 Token items
     * come first, then the Loyalty Point items, each from expensive to cheap (prices in two currencies cannot be compared).
     */
    fun entries(
        store: Store,
        section: Section = Section.ALL,
    ): List<Entry> = BY_STORE.getValue(store).let { all -> if (section == Section.ALL) all else all.filter { section(it) == section } }

    private val BY_STORE: Map<Store, List<Entry>> by lazy {
        Store.values().associateWith { store ->
            store.shops.flatMap { entries(it) }
                // A max cape look for both currencies is one card in the 78 Store; its other price is [otherPrice].
                .filterNot { it.shop == Shop.LOYALTY && tokenOffer(it) != null }
                .sortedWith(compareBy<Entry>({ section(it).ordinal }, { store.shops.indexOf(it.shop) }).thenByDescending { it.price }.thenBy { it.category })
        }
    }

    private fun tokenOffer(entry: Entry): Entry? =
        ENTRIES.firstOrNull { it.kind == Kind.UNLOCK && entry.kind == Kind.UNLOCK && it.shop == Shop.DONATOR && it.purchaseItem == entry.purchaseItem }

    /** The same look for Loyalty Points, when [entry] is a max cape look for 78 Tokens; null = [entry] has one price. */
    fun otherPrice(entry: Entry): Entry? =
        if (entry.kind != Kind.UNLOCK || entry.shop != Shop.DONATOR) null
        else ENTRIES.firstOrNull { it.kind == Kind.UNLOCK && it.shop == Shop.LOYALTY && it.purchaseItem == entry.purchaseItem }

    enum class Kind {
        /** An ornament / colour kit, paint, mix or upgrade kit: bought alone, attached by the player to the base item. */
        KIT,

        /** A complete item sold as-is (cosmetics, pets, Deadman rewards). */
        ITEM,

        /** Exchanges the required base item for the result in one step (Deadman defender (t)). */
        UPGRADE,

        /**
         * A look-only account unlock (max cape "Customise", [gg.rsmod.plugins.content.items.osrs.MaxCapeLooks]); no item is given.
         * Owner 2026-09-19: sold for Loyalty Points and for Donator Points, so the same unlock may appear in both shops.
         */
        UNLOCK,
    }

    enum class TradeablePolicy(val label: String) {
        /**
         * The bought item keeps its own item-definition tradeability (items.yml). Owner 2026-10-25 (K01 deel 5, replaces the
         * 2026-09-19 choice): every ornament kit and every item with a kit on it is untradeable ([OrnamentKitRules]).
         */
        ITEM_DEFINITION("tradeable as in OSRS"),
        UNTRADEABLE("untradeable"),
    }

    enum class DeathPolicy(val label: String) {
        /** Normal death rules of the item (Items Kept on Death, PvP ornament conversion in OsrsOrnamentKits). */
        ITEM_DEFINITION("normal death rules"),
    }

    enum class DismantlePolicy(val label: String) {
        RETURNS_KIT("dismantle returns the kit"),
        KIT_CONSUMED("the kit is used up"),
        NONE("-"),
    }

    data class Entry(
        val shop: Shop,
        val purchaseItem: Int,
        /** Items shown in the big preview, in carousel order (the ornamented results for a kit, the item itself otherwise). */
        val previewItems: List<Int>,
        /** Base item per preview item (same order); empty when nothing is required. */
        val requiredBaseItems: List<Int>,
        /** What the player ends up with per preview item (same order as [previewItems]). */
        val resultItems: List<Int>,
        val price: Int,
        val stock: Int = UNLIMITED,
        val category: String,
        val tier: Tier = Tier.NONE,
        val kind: Kind,
        val tradeablePolicy: TradeablePolicy = TradeablePolicy.ITEM_DEFINITION,
        val deathPolicy: DeathPolicy = DeathPolicy.ITEM_DEFINITION,
        val dismantlePolicy: DismantlePolicy = DismantlePolicy.NONE,
    ) {
        val currency: Currency get() = shop.currency
        val cosmeticOnly: Boolean get() = kind == Kind.KIT
        /**
         * N323 (owner 2026-10-24): a set kit gives one kit per piece of the set, counted from its attach routes as the distinct
         * equipment slots of the items it fits (Infinity hat / top / bottoms = 3; Dragon platelegs or plateskirt = 1, a steam
         * staff or the mystic one = 1). [slotOf] is the item's equipment slot, -1 when it has none.
         */
        fun kitsPerPurchase(slotOf: (Int) -> Int): Int =
            if (kind != Kind.KIT) 1 else requiredBaseItems.map { base -> slotOf(base).takeIf { it >= 0 } ?: (-1 - base) }.distinct().size
    }

    const val UNLIMITED = Int.MAX_VALUE

    /** Charged weapons the Donator shop sells in their empty/uncharged form on purpose (owner page 2026-09-29: no free charges). */
    val SOLD_UNCHARGED: Set<Int> = setOf(Items.DIZANAS_QUIVER_UNCHARGED)

    /** PROVISIONAL prices per Donator tier (owner gave the tiers only). */
    val TIER_PRICE = mapOf(Tier.BASIC to 100, Tier.PREMIUM to 250, Tier.ELITE to 500, Tier.PRESTIGE to 1_000)

    private data class KitRoute(val result: Int, val base: Int, val dismantle: DismantlePolicy)

    /** Every attach route of every kit (returned and consumed kits), from the shared ornament table. */
    private val kitRoutes: Map<Int, List<KitRoute>> by lazy {
        val routes = LinkedHashMap<Int, MutableList<KitRoute>>()
        OsrsOrnamentKits.ALL.forEach { routes.getOrPut(it.kit) { mutableListOf() } += KitRoute(it.ornamented, it.base, DismantlePolicy.RETURNS_KIT) }
        OsrsOrnamentKits.CONSUMED.forEach {
            routes.getOrPut(it.kit) { mutableListOf() } +=
                KitRoute(it.ornamented, it.base, if (it.returnsKit) DismantlePolicy.RETURNS_KIT else DismantlePolicy.KIT_CONSUMED)
        }
        // Masori crafting kit (osrs_max_capes.plugin.kts): Ava's assembler -> Masori assembler, Assembler max cape -> Masori assembler max cape.
        routes.getOrPut(Items.MASORI_CRAFTING_KIT) { mutableListOf() } += listOf(
            KitRoute(Items.MASORI_ASSEMBLER, Items.AVAS_ASSEMBLER, DismantlePolicy.KIT_CONSUMED),
            KitRoute(Items.MASORI_ASSEMBLER_MAX_CAPE, Items.ASSEMBLER_MAX_CAPE, DismantlePolicy.KIT_CONSUMED),
        )
        // Ward upgrade kit (CombinationData + Revert in osrs_magegear.plugin.kts): "It can be reverted, but the kit will not be returned".
        routes.getOrPut(Items.WARD_UPGRADE_KIT) { mutableListOf() } += listOf(
            KitRoute(Items.MALEDICTION_WARD_OR, Items.MALEDICTION_WARD, DismantlePolicy.KIT_CONSUMED),
            KitRoute(Items.ODIUM_WARD_OR, Items.ODIUM_WARD, DismantlePolicy.KIT_CONSUMED),
        )
        routes
    }

    fun kitEntry(
        shop: Shop,
        kit: Int,
        category: String,
        tier: Tier = Tier.NONE,
        price: Int = TIER_PRICE[tier] ?: error("kit $kit needs a price"),
        tradeable: TradeablePolicy = TradeablePolicy.ITEM_DEFINITION,
    ): Entry {
        val routes = kitRoutes[kit] ?: error("kit $kit has no attach route in OsrsOrnamentKits / the Masori routes")
        return Entry(
            shop = shop,
            purchaseItem = kit,
            previewItems = routes.map { it.result },
            requiredBaseItems = routes.map { it.base },
            resultItems = routes.map { it.result },
            price = price,
            category = category,
            tier = tier,
            kind = Kind.KIT,
            tradeablePolicy = tradeable,
            dismantlePolicy = routes.first().dismantle,
        )
    }

    fun itemEntry(
        shop: Shop,
        item: Int,
        price: Int,
        category: String,
        tradeable: TradeablePolicy = TradeablePolicy.ITEM_DEFINITION,
        tier: Tier = Tier.NONE,
    ) = Entry(shop, item, listOf(item), emptyList(), listOf(item), price, category = category, tier = tier, kind = Kind.ITEM, tradeablePolicy = tradeable)

    fun upgradeEntry(
        shop: Shop,
        base: Int,
        result: Int,
        price: Int,
        category: String,
    ) = Entry(shop, result, listOf(result), listOf(base), listOf(result), price, category = category, kind = Kind.UPGRADE)

    /** Max cape look unlock: preview = the variant cape, requirement = its real component (MaxCapes.VARIANTS). */
    fun lookUnlockEntry(
        shop: Shop,
        variant: gg.rsmod.plugins.content.items.osrs.MaxCapes.Variant,
        price: Int,
    ) = Entry(
        shop, variant.cape, listOf(variant.cape), listOf(variant.component), listOf(variant.cape), price,
        category = "Max cape looks", tier = if (shop == Shop.DONATOR) Tier.PREMIUM else Tier.NONE, kind = Kind.UNLOCK,
    )

    val ENTRIES: List<Entry> by lazy { build() }

    /**
     * Owner besluit 8a (15-11 14:1x, like ToA E1): the Chambers of Xeric drops that were sold here leave the store once the raid's drop
     * is live (CoxRelease.OPEN); whoever bought one keeps it: Ancestral hat/top/bottom and the Dragon hunter crossbow. The Twisted
     * ancestral colour kit STAYS: OSRS gives it only for a Challenge Mode raid (Wiki: 'obtained upon completing a Chambers of Xeric
     * raid in Challenge Mode', 1/75) and Challenge Mode comes later (besluit 2a) - it leaves with the CM release. No other CoX unique
     * was ever sold (dossier COX.txt 02:2x).
     */
    val COX_DROPS = setOf(Items.ANCESTRAL_HAT, Items.ANCESTRAL_ROBE_TOP, Items.ANCESTRAL_ROBE_BOTTOM, Items.DRAGON_HUNTER_CROSSBOW)

    /**
     * Owner besluit E1 (06-11 19:1x; N622, carried out 16-11 with owner answer 2A): Osmumten's fang, the three Masori pieces and the
     * Thread of Elidinis left the stores - the Tombs of Amascut drop them (live since 14-11); whoever bought one keeps it. The ToA kits
     * (Masori crafting kit, Menaphite ornament kit) stay: besluit E4 gives them as raid rewards AND they stay store items.
     */
    val TOA_DROPS = setOf(Items.OSMUMTENS_FANG, Items.MASORI_MASK, Items.MASORI_BODY, Items.MASORI_CHAPS, Items.THREAD_OF_ELIDINIS)

    private fun coxDropsOut(): Set<Int> = if (gg.rsmod.plugins.content.activity.cox.CoxRelease.OPEN) COX_DROPS else emptySet()

    /** Donator categories that are PvM gear too (owner 2026-09-29 list: Torture, Anguish, Ancestral, Masori, DHCB, Fang, Blowpipe...). */
    val DONATOR_PVM_GEAR = setOf("Jewellery", "Boots", "Armour", "Weapons")

    /**
     * DOGSWORD-DONATOR-2412 / SPELER-20261224-17 (owner 24-12: "betreft de dogsword ... dit wordt een donator item mag nergens
     * verkocht worden"): a Donator "Weapons" entry no monster drops is not PvM gear. The house sold The dogsword for its cache value
     * (1,000,000 coins) next to its 500 Donator Points in the Store.
     */
    val DONATOR_ONLY: Set<Int> =
        setOf(gg.rsmod.plugins.content.items.osrs.Dogsword.ITEM, gg.rsmod.plugins.content.items.osrs.Dogsword.NOTE)

    /**
     * N115 (VRAGEN 53 = A, owner): what the 78 Store sells - and what its kits make - is never sold or bought back by the Grand
     * Exchange house (players still trade it with each other), like the Deadman's chest list; only the Donator gear that also
     * comes from PvM ([DONATOR_PVM_GEAR]) stays in the house. Before, 5,000 Loyalty Points bought an Ankou top the house paid
     * ~14M coins for, and a Berserker ring (i) cost ~10,000 coins there.
     */
    val HOUSE_EXCLUDED: Set<Int> by lazy {
        ENTRIES.filterNot { it.shop == Shop.DONATOR && it.category in DONATOR_PVM_GEAR }
            .flatMap { listOf(it.purchaseItem) + it.resultItems }
            .filter { it > 0 }
            .toSet() -
            ENTRIES.filter { it.shop == Shop.DONATOR && it.category in DONATOR_PVM_GEAR }.map { it.purchaseItem }.toSet() +
            DONATOR_ONLY
    }

    /**
     * A shop's entries in display order (owner 2026-10-24, N325): most expensive first, including within each category tab.
     * The All tab applies its explicit Gear/Ornaments/Pets/Capes/Cosmetics order, then sorts each group by price.
     */
    fun entries(shop: Shop): List<Entry> = ORDERED.getValue(shop)

    private val ORDERED: Map<Shop, List<Entry>> by lazy {
        Shop.values().associateWith { shop ->
            ENTRIES.filter { it.shop == shop }
                .sortedWith(compareByDescending<Entry> { it.price }.thenBy { it.category })
        }
    }

    private fun build(): List<Entry> {
        val d = Shop.DONATOR
        val m = Shop.DEADMAN
        val l = Shop.LOYALTY
        val list = mutableListOf<Entry>()

        // ---- Donator Shop: kits only, tiers from the owner list ----
        list += kitEntry(d, Items.DRAGON_BOOTS_ORNAMENT_KIT, "Dragon kits", Tier.BASIC)
        listOf(Items.RUNE_SCIMITAR_ORNAMENT_KIT_GUTHIX, Items.RUNE_SCIMITAR_ORNAMENT_KIT_SARADOMIN, Items.RUNE_SCIMITAR_ORNAMENT_KIT_ZAMORAK)
            .forEach { list += kitEntry(d, it, "Weapon kits", Tier.BASIC) }
        listOf(Items.BLUE_DARK_BOW_PAINT, Items.GREEN_DARK_BOW_PAINT, Items.YELLOW_DARK_BOW_PAINT, Items.WHITE_DARK_BOW_PAINT)
            .forEach { list += kitEntry(d, it, "Weapon kits", Tier.BASIC) }
        listOf(
            Items.DRAGON_CHAINBODY_ORNAMENT_KIT, Items.DRAGON_LEGS_SKIRT_ORNAMENT_KIT, Items.DRAGON_FULL_HELM_ORNAMENT_KIT,
            Items.DRAGON_SQ_SHIELD_ORNAMENT_KIT, Items.DRAGON_KITESHIELD_ORNAMENT_KIT, Items.DRAGON_PLATEBODY_ORNAMENT_KIT,
            Items.DRAGON_SCIMITAR_ORNAMENT_KIT, Items.DRAGON_DEFENDER_ORNAMENT_KIT, Items.RUNE_DEFENDER_ORNAMENT_KIT,
            // The revision-667 (or) and (sp) kits, now that their attach/Split routes exist (night run 2026-09-19).
            Items.DRAGON_FULL_HELM_ORNAMENT_KIT_OR, Items.DRAGON_PLATEBODY_ORNAMENT_KIT_OR, Items.DRAGON_PLATELEGSSKIRT_ORNAMENT_KIT_OR,
            Items.DRAGON_SQ_SHIELD_ORNAMENT_KIT_OR, Items.DRAGON_FULL_HELM_ORNAMENT_KIT_SP, Items.DRAGON_PLATEBODY_ORNAMENT_KIT_SP,
            Items.DRAGON_PLATELEGSSKIRT_ORNAMENT_KIT_SP, Items.DRAGON_SQ_SHIELD_ORNAMENT_KIT_SP,
        ).forEach { list += kitEntry(d, it, "Dragon kits", Tier.PREMIUM) }
        listOf(Items.FROZEN_WHIP_MIX, Items.VOLCANIC_WHIP_MIX, Items.LAVA_STAFF_UPGRADE_KIT, Items.STEAM_STAFF_UPGRADE_KIT,
            Items.BERSERKER_NECKLACE_ORNAMENT_KIT, Items.TZHAAR_KET_OM_ORNAMENT_KIT)
            .forEach { list += kitEntry(d, it, "Weapon kits", Tier.PREMIUM) }
        listOf(Items.ARMADYL_GODSWORD_ORNAMENT_KIT, Items.BANDOS_GODSWORD_ORNAMENT_KIT, Items.SARADOMIN_GODSWORD_ORNAMENT_KIT,
            Items.ZAMORAK_GODSWORD_ORNAMENT_KIT)
            .forEach { list += kitEntry(d, it, "Godsword kits", Tier.ELITE) }
        listOf(Items.OCCULT_ORNAMENT_KIT, Items.ANGUISH_ORNAMENT_KIT, Items.TORTURE_ORNAMENT_KIT, Items.TORMENTED_ORNAMENT_KIT,
            Items.LIGHT_INFINITY_COLOUR_KIT, Items.DARK_INFINITY_COLOUR_KIT)
            .forEach { list += kitEntry(d, it, "Jewellery and robe kits", Tier.ELITE) }
        listOf(Items.FURY_ORNAMENT_KIT, Items.TWISTED_ANCESTRAL_COLOUR_KIT, Items.BLOWPIPE_ORNAMENT_KIT)
            .forEach { list += kitEntry(d, it, "Prestige kits", Tier.PRESTIGE) }
        // TIERS-2612 (owner 2026-12-25 'zoiezo'): the PvM gear left the store - torture, anguish, occult, suffering, tormented, primordial,
        // pegasian, eternal, dragon hunter lance, blowpipe and toxic trident come from their monsters and the exchange only.
        listOf(Items.ANCESTRAL_HAT, Items.ANCESTRAL_ROBE_TOP, Items.ANCESTRAL_ROBE_BOTTOM)
            .filterNot { it in coxDropsOut() }
            .forEach { list += itemEntry(d, it, 750, "Armour", tier = Tier.ELITE) }
        listOf(Items.DRAGON_HUNTER_CROSSBOW)
            .filterNot { it in coxDropsOut() }
            .forEach { list += itemEntry(d, it, 1_000, "Weapons", tier = Tier.PRESTIGE) }
        // Deadman Mode donator weapons (owner 2026-12-07 21:5x 'Allebei 500', DONATOR-WAPENS-CHECK/08): Thunder khopesh + The dogsword.
        listOf(Items.DMM2_THUNDER_KHOPESH_OSRS_33041, gg.rsmod.plugins.content.items.osrs.Dogsword.ITEM)
            .forEach { list += itemEntry(d, it, 500, "Weapons", tier = Tier.ELITE) }
        // HANDIG-0101 (owner 2027-01-01): for 78 Tokens; prices are proposals ([UsefulItems]).
        list += itemEntry(d, Items.INFERNO_ADZE, UsefulItems.INFERNO_ADZE, "Utility", tier = Tier.PREMIUM)
        list += itemEntry(d, Items.DICE_BAG, UsefulItems.DICE_BAG, "Utility", tier = Tier.BASIC)
        list += itemEntry(d, Items.COOKING_GAUNTLETS, UsefulItems.GAUNTLETS, "Utility", tier = Tier.BASIC)
        list += itemEntry(d, Items.GOLDSMITH_GAUNTLETS, UsefulItems.GAUNTLETS, "Utility", tier = Tier.BASIC)
        list += itemEntry(d, gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.SUNLIGHT_SPEAR, UsefulItems.SUNLIGHT_SPEAR, "Weapons", tier = Tier.PRESTIGE)
        list += itemEntry(d, Items.COLOSSAL_BLADE, UsefulItems.COLOSSAL_BLADE, "Weapons", tier = Tier.ELITE)
        list += itemEntry(d, Items.BARRELCHEST_ANCHOR, UsefulItems.BARRELCHEST_ANCHOR, "Weapons", tier = Tier.PREMIUM)
        // One of each; Metamorphosis shows its other forms and colours (PetForms667).
        listOf(Items.SARADOMIN_OWL_12505, Items.ZAMORAK_HAWK_12508, Items.GUTHIX_RAPTOR_12511)
            .forEach { list += itemEntry(d, it, UsefulItems.GOD_BIRD, "Pets", tier = Tier.PREMIUM) }
        list += itemEntry(d, Items.RUNE_GUARDIAN_15626, UsefulItems.RUNE_GUARDIAN, "Pets", tier = Tier.PREMIUM)
        // 3rd Age (OsrsItemImportTool; 23422/23426 have no generated constant yet: cloak, plateskirt; 19320 = the druidic robe, DuplicateItems).
        listOf(Items.THIRDAGE_AXE, Items.THIRDAGE_BOW, Items.THIRDAGE_LONGSWORD, Items.THIRDAGE_PICKAXE, Items.THIRDAGE_WAND, 23422, 19320, 23426)
            .forEach { list += itemEntry(d, it, 2_500, "3rd Age", tier = Tier.PRESTIGE) }

        // ---- Deadman Shop: PvP-earned; Elder chaos, Dagon'hai and Heavy ballista kits are exclusive here ----
        listOf(Items.ELDER_CHAOS_ROBES_ORNAMENT_KIT, Items.DAGONHAI_ROBES_ORNAMENT_KIT, Items.HEAVY_BALLISTA_ORNAMENT_KIT)
            .forEach { list += kitEntry(m, it, "Deadman kits", price = 750, tradeable = TradeablePolicy.UNTRADEABLE) }
        // OSRS-ONTBREKEND-2012/11 (owner 20-12 'van punt 11 willen we alles'): the OSRS Leagues / Bounty Hunter kits (variety, void,
        // mystic, dragon claws, dragon warhammer, Armadyl, Bandos, elder maul, Bounty Hunter, demonic staff/trident); no Leagues or
        // Bounty Hunter here, so the Deadman Shop sells them (K01 deel 5), untradeable, at the same price as the other Deadman kits.
        gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.KITS
            .forEach { list += kitEntry(m, it, "OSRS kits", price = 750, tradeable = TradeablePolicy.UNTRADEABLE) }
        // Owner 2026-10-10: Void and elite void are earned only through Pest Control (Void Knights' rewards), never in a mansion store.
        // N415: the three imbued god capes left the Deadman Shop - Mage Arena II earns them (owner question V3, advice chosen).
        // Imbues (owner page 2026-09-29): the existing base ring + Deadman Points; the normal ring stays a PvM/GE product.
        listOf(Items.RING_OF_THE_GODS to Items.RING_OF_THE_GODS_I, Items.TYRANNICAL_RING to Items.TYRANNICAL_RING_I,
            Items.TREASONOUS_RING to Items.TREASONOUS_RING_I, Items.RING_OF_SUFFERING to Items.RING_OF_SUFFERING_I,
            Items.RING_OF_SUFFERING_R to Items.RING_OF_SUFFERING_RI)
            .forEach { (base, imbued) -> list += upgradeEntry(m, base, imbued, 600, "Imbue services") }
        list += itemEntry(m, Items.RUNE_POUCH, 500, "Utility")
        // Owner 2026-10-17 (N101): the Trinket of fairies left the shop too (chest and breach loot only).
        // The Divine rune pouch is made by the player: Rune pouch + Thread of Elidinis + needle (rune_pouch.plugin.kts).
        // N622 (besluit E1): the Thread of Elidinis left the shop - Tombs of Amascut drop (TOA_DROPS).
        list += upgradeEntry(m, Items.DRAGON_DEFENDER, Items.DRAGON_DEFENDER_T, 400, "Defenders")
        list += upgradeEntry(m, Items.RUNE_DEFENDER, Items.RUNE_DEFENDER_T, 250, "Defenders")
        // Owner 2026-10-17 (N101): the 17 Ancient Warriors pieces, Elder chaos, Heavy ballista and the Voidwaker parts left the shop - they
        // come only from the Deadman's chest and breach monsters (pvp/chest/DeadmanChestLoot.kt).

        // ---- Loyalty Shop: high-end rewards, prestige cosmetics, pets (plus the former Xuan "Loyalty Rewards" stock) ----
        listOf(Items.WARD_UPGRADE_KIT to 40_000, Items.MENAPHITE_ORNAMENT_KIT to 40_000, Items.MASORI_CRAFTING_KIT to 60_000,
            Items.ZALCANO_SHARD to 30_000, Items.HARMONISED_ORB to 75_000, Items.VOLATILE_ORB to 75_000, Items.ELDRITCH_ORB to 75_000,
            Items.DRAGON_PICKAXE_UPGRADE_KIT to 30_000)
            .forEach { (kit, price) -> list += kitEntry(l, kit, "High-end rewards", price = price) }
        // Owner 2026-10-11 (bug 031129, prices "All 50,000"): the normal Infernal cape, Dizana's quiver and Ava's assembler. The
        // quiver is sold uncharged, the form OSRS gives; it charges with Sunfire splinters (dizanas_quiver.plugin.kts).
        // Belle's folly (owner 2026-10-11: "where is bellys folly" -> Loyalty Shop, 50,000): it was in the game but obtainable nowhere.
        // Owner 2026-10-24 (N320): Ava's assembler left this shop - it comes from Ava (Dragon Slayer II) and the Masori kit route.
        listOf(Items.INFERNAL_CAPE, Items.DIZANAS_QUIVER_UNCHARGED, Items.BELLES_FOLLY)
            .forEach { list += itemEntry(l, it, 50_000, "High-end rewards") }
        // Owner 2026-09-20: "remove the crown of helious out of the shop" - the Crown of Helios is not sold here.
        // AUDIT-KEUZES-2612/1 (owner 28-12 "Volg alle 8 adviezen"): the five other halos (OSRS: Last Man Standing) next to them, same price.
        listOf(Items.GUTHIX_HALO to 2_500, Items.SARADOMIN_HALO to 2_500, Items.ZAMORAK_HALO to 2_500,
            23858 to 2_500, 23859 to 2_500, 23860 to 2_500, 23861 to 2_500, 23862 to 2_500, // Armadyl, Bandos, Seren, Ancient, Brassica
            // N321: the wearable Herald cape the Herald of Lumbridge gives (21435); 21434 has no options in this cache.
            Items.ROYAL_CROWN to 15_000, Items.HERALD_CAPE_21435 to 7_500, Items.TOP_HAT to 5_000,
            Items.REINDEER_HAT to 500, Items.BUNNY_EARS to 5_000)
            .forEach { (item, price) -> list += itemEntry(l, item, price, "Prestige cosmetics") }
        listOf(Items.SANTA_COSTUME_TOP, Items.SANTA_COSTUME_LEGS, Items.SANTA_COSTUME_GLOVES, Items.SANTA_COSTUME_BOOTS,
            Items.MIME_MASK, Items.MIME_TOP, Items.MIME_LEGS, Items.MIME_GLOVES, Items.MIME_BOOTS,
            Items.GHOSTLY_HOOD, Items.GHOSTLY_ROBE, Items.GHOSTLY_ROBE_6108, Items.GHOSTLY_GLOVES, Items.GHOSTLY_BOOTS, Items.GHOSTLY_CLOAK,
            Items.JESTER_HAT, Items.JESTER_SCARF, Items.LEDERHOSEN_HAT, Items.LEDERHOSEN_TOP, Items.LEDERHOSEN_SHORTS)
            .forEach { list += itemEntry(l, it, 2_000, "Costumes") }
        listOf(Items.ZOMBIE_MASK, Items.SKELETON_MASK, Items.JACK_LANTERN_MASK, Items.FOX_MASK, Items.SHEEP_MASK, Items.PENGUIN_MASK,
            Items.BAT_MASK, Items.CAT_MASK, Items.WOLF_MASK)
            .forEach { list += itemEntry(l, it, 1_500, "Masks") }
        listOf(Items.GREEN_DRAGON_MASK, Items.BLUE_DRAGON_MASK, Items.RED_DRAGON_MASK, Items.BLACK_DRAGON_MASK, Items.FROST_DRAGON_MASK,
            Items.BRONZE_DRAGON_MASK, Items.IRON_DRAGON_MASK, Items.STEEL_DRAGON_MASK, Items.MITHRIL_DRAGON_MASK)
            .forEach { list += itemEntry(l, it, 3_000, "Masks") }
        // Holiday cosmetics = the former Xuan "Loyalty Rewards" stock at its old prices (moved here so there is one loyalty shop).
        listOf(Items.SANTA_HAT to 10_000, Items.RED_HWEEN_MASK to 7_000, Items.GREEN_HWEEN_MASK to 7_000, Items.BLUE_HWEEN_MASK to 7_000,
            Items.CHRISTMAS_CRACKER to 35_000, Items.DISK_OF_RETURNING to 10_000, Items.EASTER_EGG to 3_000, Items.PUMPKIN to 3_000,
            Items.ANGER_SWORD to 500, Items.ANGER_SPEAR to 500, Items.ANGER_MACE to 500, Items.ANGER_BATTLEAXE to 500,
            Items.RUBBER_CHICKEN to 500, Items.CHOCATRICE_CAPE to 500, Items.GRIM_REAPER_HOOD to 500, Items.WEB_CLOAK to 500)
            .forEach { (item, price) -> list += itemEntry(l, item, price, "Holiday cosmetics") }
        // Owner 2026-10-24 (N300): no Pet rock.
        listOf(Items.HELLKITTEN to 10_000, Items.BABY_DRAGON to 15_000, Items.BABY_DRAGON_12472 to 15_000,
            Items.BABY_DRAGON_12474 to 15_000, Items.BABY_DRAGON_12476 to 15_000, Items.BABY_PENGUIN to 7_500, Items.BABY_RACCOON_12486 to 7_500,
            Items.BABY_GECKO to 7_500, Items.BABY_SQUIRREL to 7_500, Items.BABY_CHAMELEON to 7_500, Items.BABY_MONKEY to 7_500,
            Items.BABY_GIANT_CRAB_12500 to 7_500, Items.BABY_ICEFIEND to 10_000, Items.BABY_PLATYPUS to 7_500,
            Items.TERRIER_PUPPY_12512 to 5_000, Items.GREYHOUND_PUPPY_12514 to 5_000, Items.LABRADOR_PUPPY_12516 to 5_000,
            Items.RAVEN to UsefulItems.RAVEN, Items.VULTURE_12499 to UsefulItems.VULTURE,
            Items.DALMATIAN_PUPPY_12518 to 5_000, Items.SHEEPDOG_PUPPY_12520 to 5_000, Items.BULLDOG_PUPPY_12522 to 5_000)
            .forEach { (item, price) -> list += itemEntry(l, item, price, "Pets") }
        // Active progression (owner page 2026-09-29): usable gear as a reward for active play, prices approved 2026-09-29.
        listOf(Items.ABYSSAL_DAGGER to 30_000, Items.BLUE_MOON_SPEAR to 50_000, Items.DUAL_MACUAHUITL to 50_000, Items.ECLIPSE_ATLATL to 50_000,
            Items.ARMADYL_CROSSBOW to 75_000, Items.DRAGON_WARHAMMER to 100_000)
            .forEach { (item, price) -> list += itemEntry(l, item, price, "Active progression") }
        // Imbues: Loyalty Points plus the existing base ring, never a ring from nothing.
        // Seers / Archers ring (i): owner 2026-10-06 ("Yes, 20,000 Loyalty"), so their PvP imbue refund works like the other two.
        listOf(Items.BERSERKER_RING to Items.BERSERKER_RING_I, Items.WARRIOR_RING to Items.WARRIOR_RING_I,
            Items.SEERS_RING to Items.SEERS_RING_I, Items.ARCHERS_RING to Items.ARCHERS_RING_I)
            .forEach { (base, imbued) -> list += upgradeEntry(l, base, imbued, 20_000, "Imbue services") }
        // HANDIG-0101 (owner 2027-01-01): the imbued Salve amulets "net als de imbued rings"; prices are proposals ([UsefulItems]). Nothing here
        // gives a Salve amulet (e), so the (ei) is made from the (i).
        list += upgradeEntry(l, Items.SALVE_AMULET, SALVE_AMULET_I, UsefulItems.SALVE_AMULET_I, "Imbue services")
        list += upgradeEntry(l, SALVE_AMULET_I, SALVE_AMULET_EI, UsefulItems.SALVE_AMULET_EI, "Imbue services")
        listOf(DmmItems.ETERNAL_TELEPORT_CRYSTAL to UsefulItems.ETERNAL_TELEPORT_CRYSTAL, DmmItems.BOOK_OF_THE_DEAD to UsefulItems.BOOK_OF_THE_DEAD,
            Sacks.SEED_BOX to UsefulItems.SEED_BOX)
            .forEach { (item, price) -> list += itemEntry(l, item, price, "Utility") }
        UsefulItems.GILDED_PICKAXES.forEach { (item, price) -> list += itemEntry(l, item, price, "Utility") }
        list += itemEntry(l, Items.BRIMSTONE_RING, 40_000, "Jewellery")
        // Moon sets: the tradeable (full) piece of each set; the same-named untradeable ids are the degraded state (EquipmentDegradation).
        listOf(Items.BLOOD_MOON_HELM, Items.BLOOD_MOON_CHESTPLATE, Items.BLOOD_MOON_TASSETS, Items.BLUE_MOON_HELM, Items.BLUE_MOON_CHESTPLATE,
            Items.BLUE_MOON_TASSETS, Items.ECLIPSE_MOON_HELM, Items.ECLIPSE_MOON_CHESTPLATE, Items.ECLIPSE_MOON_TASSETS)
            .forEach { list += itemEntry(l, it, 40_000, "Moon sets") }
        // Clue cosmetics (OsrsItemImportTool clue batch; no generated constants yet, ids as on the owner's layout page).
        // SPELER-20261219-7: the Left eye patch is the 667 Left eyepatch 13355 (the import copy 23520 is a duplicate, DuplicateItems).
        listOf(23428, 23430, 23432, 23434, 23436, 23438, 23440, 23442, 23444, 23446, 23448, 23458, 23460, 23462, 23464, 23466, 23468, 23470,
            23472, 23474, 23476, 23478, 23480, 23484, 23502, 23504, 23506, 23510, 23512, 23514, 23516, 23518, 13355, 23522, 23524, 23526,
            23528, 23530, 23532, 23534, 23536, 23538, 23540, 23542, 23544, 23546, 23548, 23550, 23552, 23554, 23556, 23558, 23560, 23562,
            23572, 23574, 23576, 23578, 23580, 23582, 23584, 23586, 23588, 23590, 23592, 23594, 23596, 23598, 23636, 23638, 23640, 23690,
            23692, 23694)
            .forEach { list += itemEntry(l, it, 5_000, "Clue cosmetics") }
        list += itemEntry(l, 23570, 25_000, "Clue cosmetics") // Ring of 3rd Age

        // Max cape look unlocks (owner 2026-09-19): earnable with Loyalty Points and buyable with Donator Points.
        // N415 owner 2026-11-14 20:0x (3A): with Mage Arena II live the imbued god capes are earnable, so their max cape looks leave the
        // Donator store; looks already bought stay unlocked (stored per player), the Loyalty offer is unchanged.
        val imbuedGodCapes = setOf(Items.IMBUED_SARADOMIN_CAPE, Items.IMBUED_ZAMORAK_CAPE, Items.IMBUED_GUTHIX_CAPE)
        gg.rsmod.plugins.content.items.osrs.MaxCapes.STORE_LOOK_VARIANTS.forEach { variant ->
            list += lookUnlockEntry(l, variant, 20_000)
            if (variant.component !in imbuedGodCapes) list += lookUnlockEntry(d, variant, TIER_PRICE.getValue(Tier.PREMIUM))
        }
        // OSRS pets (owner 2026-09-30): tier 1 Donator, tier 2 Deadman, tier 3 Loyalty; boss-drop pets are never sold (StorePets).
        list += StorePets.entries()
        // N423 (owner 2026-10-29 23:5x): the two big Beast of burden trinkets come from the Donator store for now (the three small
        // ones drop). Untradeable; PROVISIONAL prices on the tier scale (Elite 500 / Prestige 1,000) - the owner decides later.
        list += itemEntry(d, gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.Tier.TORTOISE.item, TIER_PRICE.getValue(Tier.ELITE), BURDEN_TRINKETS, TradeablePolicy.UNTRADEABLE, Tier.ELITE)
        list += itemEntry(d, gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.Tier.PACK_YAK.item, TIER_PRICE.getValue(Tier.PRESTIGE), BURDEN_TRINKETS, TradeablePolicy.UNTRADEABLE, Tier.PRESTIGE)
        return list
    }

    /**
     * Catalogue rules the owner fixed; returns one line per violation (empty = valid). [definitions] lets the rules check names
     * (no noted / broken / loaded / empty variants).
     */
    fun violations(definitions: DefinitionSet? = null): List<String> {
        val problems = mutableListOf<String>()
        // Look unlocks are account unlocks, not items: the same unlock may be sold for Loyalty and Donator Points.
        val shopsByItem = ENTRIES.filter { it.kind != Kind.UNLOCK }.groupBy { it.purchaseItem }.mapValues { (_, e) -> e.map { it.shop }.toSet() }
        shopsByItem.filter { it.value.size > 1 }.forEach { (item, shops) -> problems += "item $item is sold in several shops: $shops" }
        ENTRIES.groupBy { it.shop to it.purchaseItem }.filter { it.value.size > 1 }.forEach { problems += "duplicate entry ${it.key}" }
        val deadmanOnly = setOf(Items.ELDER_CHAOS_ROBES_ORNAMENT_KIT, Items.DAGONHAI_ROBES_ORNAMENT_KIT, Items.HEAVY_BALLISTA_ORNAMENT_KIT)
        ENTRIES.filter { it.purchaseItem in deadmanOnly && it.shop != Shop.DEADMAN }.forEach { problems += "${it.purchaseItem} must be Deadman-only" }
        // Owner 2026-09-29: Donator sells gear too, but never a complete ornamented item (the kit is the product, the base stays GE demand).
        ENTRIES.filter { it.shop == Shop.DONATOR && it.purchaseItem in OsrsOrnamentKits.ORNAMENTED_RESULTS }
            .forEach { problems += "Donator entry ${it.purchaseItem} is a complete ornamented item" }
        ENTRIES.filter { it.price <= 0 }.forEach { problems += "entry ${it.purchaseItem} has no price" }
        // Owner 2026-09-30: a pet whose boss exists on this server only drops from that boss.
        val dropOnlyPets = StorePets.dropOnlyItems()
        ENTRIES.filter { it.purchaseItem in dropOnlyPets }.forEach { problems += "pet ${it.purchaseItem} is boss-drop only and must not be sold" }
        ENTRIES.filter { it.previewItems.isEmpty() || it.previewItems.size != it.resultItems.size }.forEach { problems += "entry ${it.purchaseItem} preview/result mismatch" }
        ENTRIES.filter { it.kind != Kind.ITEM && it.requiredBaseItems.size != it.previewItems.size }.forEach { problems += "entry ${it.purchaseItem} needs a base item per result" }
        val forbidden = setOf(Items.MAX_CAPE, Items.DIZANAS_MAX_CAPE, Items.AVAS_ASSEMBLER, Items.NIGHTMARE_STAFF)
        ENTRIES.filter { it.shop == Shop.DONATOR && it.kind != Kind.UNLOCK && it.purchaseItem in forbidden }.forEach { problems += "Donator must not sell ${it.purchaseItem}" }
        if (definitions != null) {
            ENTRIES.forEach { e ->
                val def = definitions.getNullable(ItemDef::class.java, e.purchaseItem)
                if (def == null) {
                    problems += "entry ${e.purchaseItem} has no item definition"
                    return@forEach
                }
                val name = def.name.lowercase()
                if (def.noted) problems += "entry ${e.purchaseItem} ($name) is noted"
                if (listOf("(broken)", "broken", "(loaded)", "(empty)", "(uncharged)").any { it in name } && e.kind != Kind.KIT &&
                    e.purchaseItem !in SOLD_UNCHARGED
                ) {
                    problems += "entry ${e.purchaseItem} ($name) is a broken/loaded/empty variant"
                }
            }
        }
        return problems
    }
}
