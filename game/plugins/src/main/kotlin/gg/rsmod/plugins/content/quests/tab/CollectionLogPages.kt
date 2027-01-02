package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.kandarin.castlewars.CastleWarsRewards
import gg.rsmod.plugins.content.scrolls.ClueLogPages
import gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachIds
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachLoot
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestLoot
import gg.rsmod.plugins.content.npcs.definitions.barrows.Barrows
import gg.rsmod.plugins.content.skills.summoning.Pets

/**
 * The Collection Log's pages (N104, owner "net als OSRS", GOEDGEKEURD 04): categories Bosses, Raids, Clues, Minigames, Other (the OSRS tabs) and Deadman;
 * per page the OSRS log items that really drop HERE - a list item that no reward on this server gives is left out, so every
 * page lists only what can be obtained (owner: "alleen onderdelen die op onze server bestaan").
 *
 *  - Bosses: per boss of the Drop Viewer's Bosses group, the OSRS Collection log list ([OSRS]) matched by name against what that
 *    boss can drop (Drop Viewer lines, pets included); a boss OSRS has no page for gets its pet and its rare lines (1/100 or rarer,
 *    not from a shared table). Dagannoth Kings are one page like OSRS. Barrows: [Barrows.COLLECTION_LOG_ITEMS].
 *  - Deadman: the Deadman's chest list and the breach uniques + Archaic emblem, weapons and armour first and the pets they can
 *    give at the bottom (N268, owner 2026-10-24; a breach monster's chest-list roll gives the chest's pets too).
 *  - Clues: five complete OSRS cache-enum pages plus shared rewards ([ClueLogPages]).
 *  - Minigames (N276): Pest Control, the Void Knight reward items as OSRS lists them (+ the 2011 deflector this server sells).
 *  - Other: the five Beast of burden trinkets (N423), every pet in OSRS' order.
 */
object CollectionLogPages {
    enum class Category(val title: String) { BOSSES("Bosses"), RAIDS("Raids"), CLUES("Clues"), MINIGAMES("Minigames"), OTHER("Other"), DEADMAN("Deadman") }

    class Page(
        val key: String,
        val category: Category,
        val name: String,
        /** Drop Viewer entries whose kills this page counts ("<name> kills: N"); empty = no kill line. */
        val sources: List<String>,
        val items: List<Int>,
        /** The count line's label ("King Black Dragon kills"); null = "<name> kills". */
        val countLabel: String? = null,
        /** Drop Viewer entries that can fill this page without counting on it (CollectionLogOsrsPages). */
        val logSources: List<String> = emptyList(),
    )

    /** OSRS Wiki "Collection log" boss pages (item names as the OSRS log lists them). */
    val OSRS: Map<String, List<String>> =
        mapOf(
            "king black dragon" to listOf("Prince black dragon", "Kbd heads", "Dragon pickaxe", "Draconic visage"),
            "kalphite queen" to listOf("Kalphite princess", "Kq head", "Jar of sand", "Dragon 2h sword", "Dragon chainbody", "Dragon pickaxe"),
            "chaos elemental" to listOf("Pet chaos elemental", "Dragon pickaxe", "Dragon 2h sword"),
            // N522: OSRS Wiki Collection log "Chaos Fanatic" / "Crazy Archaeologist" (3 items each).
            "chaos fanatic" to listOf("Pet chaos elemental", "Odium shard 1", "Malediction shard 1"),
            "crazy archaeologist" to listOf("Odium shard 2", "Malediction shard 2", "Fedora"),
            // N522: OSRS Collection log "Scorpia" (cache 2686).
            "scorpia" to listOf("Scorpia's offspring", "Odium shard 3", "Malediction shard 3", "Dragon 2h sword"),
            // N522 bundle 5: OSRS Wiki Collection log "Callisto and Artio" / "Vet'ion and Calvar'ion" (6 items each; Artio and Calvar'ion
            // share the page, [PAIRS]).
            "callisto" to listOf("Callisto cub", "Tyrannical ring", "Dragon pickaxe", "Dragon 2h sword", "Claws of Callisto", "Voidwaker hilt"),
            "vet'ion" to listOf("Vet'ion Jr.", "Ring of the gods", "Dragon pickaxe", "Dragon 2h sword", "Skull of Vet'ion", "Voidwaker blade"),
            // N522: OSRS Wiki Collection log "Venenatis and Spindel" (6 items).
            "venenatis" to listOf("Venenatis spiderling", "Treasonous ring", "Dragon pickaxe", "Dragon 2h sword", "Fangs of Venenatis", "Voidwaker gem"),
            "corporeal beast" to listOf("Pet dark core", "Elysian sigil", "Spectral sigil", "Arcane sigil", "Holy elixir", "Spirit shield", "Jar of spirits"),
            "giant mole" to listOf("Baby mole", "Mole skin", "Mole claw", "Immaculate mole skin"),
            "general graardor" to listOf("Pet general graardor", "Bandos chestplate", "Bandos tassets", "Bandos boots", "Bandos hilt", "Godsword shard 1", "Godsword shard 2", "Godsword shard 3"),
            "commander zilyana" to listOf("Pet zilyana", "Armadyl crossbow", "Saradomin hilt", "Saradomin sword", "Saradomin's light", "Godsword shard 1", "Godsword shard 2", "Godsword shard 3"),
            "kree'arra" to listOf("Pet kree'arra", "Armadyl helmet", "Armadyl chestplate", "Armadyl chainskirt", "Armadyl hilt", "Godsword shard 1", "Godsword shard 2", "Godsword shard 3"),
            "k'ril tsutsaroth" to listOf("Pet k'ril tsutsaroth", "Staff of the dead", "Zamorakian spear", "Steam battlestaff", "Zamorak hilt", "Godsword shard 1", "Godsword shard 2", "Godsword shard 3"),
            "nex" to listOf("Nexling", "Ancient hilt", "Zaryte vambraces", "Zaryte crossbow", "Torva full helm", "Torva platebody", "Torva platelegs", "Virtus mask", "Virtus robe top", "Virtus robe bottom", "Nihil shard"),
            "dagannoth kings" to listOf("Pet dagannoth prime", "Pet dagannoth supreme", "Pet dagannoth rex", "Berserker ring", "Archers' ring", "Seers' ring", "Warrior ring", "Dragon hatchet", "Seercull", "Mud battlestaff"),
            // OSRS Wiki 'Collection log' 23-12-2026 (Hydra leather is the item the gloves are made of).
            "alchemical hydra" to listOf("Ikkle Hydra", "Hydra's claw", "Hydra tail", "Hydra leather", "Hydra's fang", "Hydra's eye", "Hydra's heart", "Dragon knife", "Dragon thrownaxe", "Jar of chemicals", "Alchemical hydra heads"),
            "sarachnis" to listOf("Sraracha", "Jar of eyes", "Giant egg sac(full)", "Sarachnis cudgel", "Pristine spider silk"),
            "skotizo" to listOf("Skotos", "Jar of darkness", "Dark claw", "Dark totem", "Uncut onyx", "Ancient shard"),
            "tztok-jad" to listOf("Tzrek-jad", "Fire cape"),
            // DONOR-2312-BAZEN-KLEIN: OSRS Wiki Collection log "Zulrah" (10 items).
            "zulrah" to listOf("Pet snakeling", "Tanzanite mutagen", "Magma mutagen", "Jar of swamp", "Magic fang", "Serpentine visage", "Tanzanite fang", "Zul-andra teleport", "Uncut onyx", "Zulrah's scales"),
            "vorkath" to listOf("Vorki", "Vorkath's head", "Draconic visage", "Skeletal visage", "Jar of decay", "Dragonbone necklace"),
            "abyssal sire" to listOf("Abyssal orphan", "Unsired", "Abyssal head", "Bludgeon spine", "Bludgeon claw", "Bludgeon axon", "Jar of miasma", "Abyssal dagger", "Abyssal whip"),
            "cerberus" to listOf("Hellpuppy", "Eternal crystal", "Pegasian crystal", "Primordial crystal", "Jar of souls", "Smouldering stone", "Key master teleport"),
            "kraken" to listOf("Pet kraken", "Kraken tentacle", "Trident of the seas (full)", "Jar of dirt"),
            "thermonuclear smoke devil" to listOf("Pet smoke devil", "Occult necklace", "Smoke battlestaff", "Dragon chainbody", "Jar of smoke"),
            // The Grotesque Guardians: the kill is Dusk's.
            "dusk" to listOf("Noon", "Black tourmaline core", "Granite gloves", "Granite ring", "Granite hammer", "Jar of stone", "Granite dust"),
            "obor" to listOf("Hill giant club"),
            "bryophyta" to listOf("Bryophyta's essence"),
        )

    /** The Pest Control page's key: the source key [PestControlRewards] records its rewards with. */
    const val PEST_CONTROL = "pest_control"
    const val CASTLE_WARS = "castle_wars"

    /** Nachtrun 27-11 (C7): Mahogany Homes - OSRS log order Amy's saw, plank sack, (blueprints), carpenter's helmet/shirt/trousers/boots. */
    const val MAHOGANY_HOMES = "mahogany_homes"
    val MAHOGANY_HOMES_ITEMS = listOf(25702, 25703, 25698, 25699, 25700, 25701)

    /** N462: cache 2686 enum 4805 (ToA collection log): guardian, shadow (u), ward, Masori x3, lightbearer, fang, thread, 4 jewels, 3 kits,
     *  cache of runes, Icthlarin's shroud 1-5, 5 remnants. */
    const val TOA = "toa"
    const val COX = "cox"

    /** Bosses that are in the Drop Viewer but get no Collection Log page (Mage Arena II guardians: owner 14-11, OSRS has no page). */
    val DropViewerOnly = setOf("porazdir", "derwen", "justiciar zachariah")
    val TOA_ITEMS = listOf(27352, 27277, 25985, 27226, 27229, 27232, 25975, 26219, 27279, 27283, 27285, 27289, 30893, 27255, 27248, 27372,
        27293, 27257, 27259, 27261, 27263, 27265, 27377, 27378, 27379, 27380, 27381)

    /** OSRS Collection log "Pest Control" order (enum 2152): mace, top, robe, gloves, mage / melee / ranger helm, seal, elite top, elite robe; then our deflector. */
    val PEST_CONTROL_ITEMS =
        listOf(
            // N297/06: OSRS enum 2152 (osrs-dumps): mace, top, robe, gloves, mage / melee / ranger helm, seal, elite top, elite robe.
            Items.VOID_KNIGHT_MACE, Items.VOID_KNIGHT_TOP, Items.VOID_KNIGHT_ROBE, Items.VOID_KNIGHT_GLOVES, Items.VOID_MAGE_HELM,
            Items.VOID_MELEE_HELM, Items.VOID_RANGER_HELM, Items.VOID_SEAL_8, Items.ELITE_VOID_KNIGHT_TOP, Items.ELITE_VOID_KNIGHT_ROBE,
            // N471: the wearable deflector the Void Knights sell (VoidDeflectorMigration moves old 19711 entries here).
            Items.VOID_KNIGHT_DEFLECTOR_19712,
        )

    private val DK = setOf("dagannoth rex", "dagannoth prime", "dagannoth supreme")
    /**
     * OSRS shares one Collection log page between a Wilderness boss and its singles variant ("Venenatis and Spindel", N522 bundle 4b;
     * "Callisto and Artio", "Vet'ion and Calvar'ion", N522 nachtrun deel 2): main boss -> (singles boss, page title).
     */
    private val PAIRS =
        mapOf(
            "venenatis" to ("spindel" to "Venenatis and Spindel"),
            "callisto" to ("artio" to "Callisto and Artio"),
            "vet'ion" to ("calvar'ion" to "Vet'ion and Calvar'ion"),
        )

    /**
     * SPELER-20261226-19 (owner: "collection log volledig checken op sorteren van items zeker bij deadman kopje"): one order for both Deadman
     * pages, so a set always stands in the same place - per warrior the head, body, legs and then the weapons, the robes, the other
     * weapons and the trinkets. OSRS has no page for either; its own pages keep a set together the same way.
     */
    val DEADMAN_ORDER: List<Int> by lazy {
        val trinkets = gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.values().mapNotNull { it.local }
        listOf(
            Items.VESTAS_CHAINBODY, Items.VESTAS_PLATESKIRT, Items.VESTAS_LONGSWORD, Items.VESTAS_SPEAR,
            Items.STATIUSS_FULL_HELM, Items.STATIUSS_PLATEBODY, Items.STATIUSS_PLATELEGS, Items.STATIUSS_WARHAMMER,
            Items.MORRIGANS_COIF, Items.MORRIGANS_LEATHER_BODY, Items.MORRIGANS_LEATHER_CHAPS, Items.MORRIGANS_THROWING_AXE, Items.MORRIGANS_JAVELIN,
            Items.ZURIELS_HOOD, Items.ZURIELS_ROBE_TOP, Items.ZURIELS_ROBE_BOTTOM, Items.ZURIELS_STAFF,
            Items.ELDER_CHAOS_HOOD, Items.ELDER_CHAOS_TOP, Items.ELDER_CHAOS_ROBE,
            Items.MYSTIC_ROBE_TOP, Items.MYSTIC_ROBE_BOTTOM,
            Items.SARADOMIN_BODY, Items.SARADOMIN_CHAPS, Items.ZAMORAK_BODY, Items.ZAMORAK_CHAPS, Items.ARMADYL_BODY, Items.ARMADYL_CHAPS,
            Items.ANCIENT_STAFF, Items.MASTER_WAND, Items.MAGES_BOOK, Items.HEAVY_BALLISTA,
            Items.VOIDWAKER_BLADE, Items.VOIDWAKER_GEM, Items.VOIDWAKER_HILT,
            Items.TRINKET_OF_FAIRIES, Items.TRINKET_OF_UNDEAD,
        ) + trinkets
    }

    /** OSRS Collection log "All Pets" in the cache's order (cache 2686); our other pets follow by name. */
    val PET_ORDER: List<String> =
        listOf(
            "Abyssal orphan", "Ikkle Hydra", "Callisto cub", "Hellpuppy", "Pet Chaos Elemental", "Pet Zilyana", "Pet dark core",
            "Pet Dagannoth Prime", "Pet Dagannoth Supreme", "Pet Dagannoth Rex", "TzRek-Jad", "Pet General Graardor", "Baby Mole", "Noon",
            "Jal-Nib-Rek", "Kalphite Princess", "Prince Black Dragon", "Pet Kraken", "Pet Kree'arra", "Pet K'ril Tsutsaroth", "Scorpia's offspring",
            "Skotos", "Pet Smoke Devil", "Venenatis spiderling", "Vet'ion jr.", "Vorki", "Phoenix", "Pet Snakeling", "Olmlet", "Lil' Zik",
            "Bloodhound", "Pet Penance Queen", "Heron", "Rock golem", "Beaver", "Baby chinchompa", "Giant Squirrel", "Tangleroot", "Rocky",
            "Rift guardian", "Herbi", "Chompy chick", "Sraracha", "Smolcano", "Youngllef", "Little Nightmare", "Lil' Creator", "Tiny tempor",
            "Nexling", "Abyssal protector", "Tumeken's guardian", "Muphin", "Wisp", "Baron", "Butch", "Lil'viathan", "Scurry", "Smol Heredit",
            "Quetzin", "Nid", "Huberte", "Moxi", "Bran", "Yami", "Dom", "Soup", "Gull", "Beef", "Maggot marquess", "Mr McGroot", "Aggy",
        ).map { it.lowercase() }

    /** [pets] in OSRS' order, the ones OSRS does not list behind them by name. */
    fun sortPets(pets: List<Int>, name: (Int) -> String): List<Int> =
        pets.sortedWith(compareBy({ PET_ORDER.indexOf(name(it).lowercase()).let { at -> if (at < 0) PET_ORDER.size else at } }, { name(it).lowercase() }))

    /** Weapons and armour first, both parts in [DEADMAN_ORDER]; what that list does not name keeps its place behind it. */
    fun sortDeadman(items: List<Int>, isGear: (Int) -> Boolean): List<Int> =
        items.distinct().sortedWith(compareBy({ !isGear(it) }, { DEADMAN_ORDER.indexOf(it).let { at -> if (at < 0) DEADMAN_ORDER.size else at } }))

    @Volatile private var built: List<Page>? = null

    fun reset() {
        built = null
    }

    /** Test hook: these pages instead of the ones built from the drop tables. */
    fun install(pages: List<Page>) {
        built = pages
    }

    fun all(player: Player): List<Page> = built ?: build(player).also { built = it }

    fun byKey(player: Player, key: String?): Page? = key?.let { k -> all(player).firstOrNull { it.key == k } }

    /** Every item any page lists (an item on two pages counts once for "Obtained N / M"). */
    fun allItems(player: Player): Set<Int> = all(player).flatMap { it.items }.toSet()

    /** The pages a reward from [sourceKey] can fill (the boss page, the Dagannoth Kings page, the breach page ...). */
    fun pagesFor(player: Player, sourceKey: String?): List<Page> = all(player).filter { sourceKey != null && sourceKey in it.sources }

    /** The pages a kill of [sourceKey] can fill: [pagesFor] and the pages it only drops items for. */
    fun logPagesFor(player: Player, sourceKey: String?): List<Page> =
        all(player).filter { sourceKey != null && (sourceKey in it.sources || sourceKey in it.logSources) }

    private fun build(player: Player): List<Page> {
        val world = player.world
        val pages = ArrayList<Page>()
        fun name(id: Int) = world.definitions.getNullable(ItemDef::class.java, id)?.name?.lowercase() ?: ""
        val sources = DropSources.all(player)
        // ---- Bosses
        val bosses = sources.filter { it.group == DropSources.Group.BOSSES }
        val dks = bosses.filter { it.name.lowercase() in DK }
        val names = bosses.map { it.name.lowercase() }.toSet()
        val partners = PAIRS.values.map { it.first }.toSet()
        for (boss in bosses.sortedBy { it.name.lowercase() }) {
            // Maledictus' uniques fill the OSRS Revenants page below, rather than inventing a separate boss page.
            if (boss.modelNpc == gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.NPC) continue
            if (boss in dks) continue
            val lower = boss.name.lowercase()
            // The singles variant fills its main boss's page; alone (main boss missing) it keeps a page of its own.
            if (lower in partners && PAIRS.any { (main, pair) -> pair.first == lower && main in names }) continue
            val pair = PAIRS[lower]
            if (pair != null && pair.first in names) {
                val items = bossItems(player, boss, OSRS[lower], ::name)
                val keys = bosses.filter { it.name.lowercase() == lower || it.name.lowercase() == pair.first }.map { it.key }
                if (items.isNotEmpty()) pages += Page(boss.key, Category.BOSSES, pair.second, keys, items)
                continue
            }
            // N462: the ToA page is built below from the OSRS log list (enum 4805), not from the chest's view.
            if (boss.kind == DropSources.Kind.TOA || boss.kind == DropSources.Kind.COX) continue
            if (boss.kind == DropSources.Kind.TEMPOROSS) {
                pages += Page(boss.key, Category.BOSSES, boss.name, listOf(boss.key), gg.rsmod.plugins.content.activity.tempoross.TemporossRewards.LOG_ITEMS)
                continue
            }
            // MA-NIET-GETEST 13 (besluit eigenaar 14-11 21:3x): the Mage Arena II guardians are in the Drop Viewer only - OSRS has no log page.
            if (lower in DropViewerOnly) continue
            if (boss.kind == DropSources.Kind.BARROWS) {
                // N297/04: OSRS enum 2110 (osrs-dumps) = a head row Karil/Ahrim/Dharok/Guthan/Torag/Verac, then the body, legs and
                // weapon rows in that brother order, the bolt rack last; drawn with 6 columns so every set stands in one column.
                val order = listOf(Barrows.Brother.KARIL, Barrows.Brother.AHRIM, Barrows.Brother.DHAROK, Barrows.Brother.GUTHAN, Barrows.Brother.TORAG, Barrows.Brother.VERAC)
                val items = (0 until 4).flatMap { piece -> order.mapNotNull { Barrows.REWARD_ARMOUR[it]?.getOrNull(piece) } } + Barrows.AKRISAE + Items.BOLT_RACK
                // The brothers' battle pets first, as on every boss page with a pet (owner 2027-01-02).
                val pets = order.mapNotNull { gg.rsmod.plugins.content.npcs.definitions.barrows.BarrowsChestPets.PETS[it]?.item }
                pages += Page("barrows", Category.BOSSES, "Barrows Chests", listOf("barrows"), pets + items.filter { it in Barrows.COLLECTION_LOG_ITEMS }, "Barrows Chests opened")
                continue
            }
            val items = bossItems(player, boss, OSRS[boss.name.lowercase()], ::name)
            // Obor's club and Bryophyta's essence come from the chest their death unlocks.
            val chest = listOfNotNull(gg.rsmod.plugins.content.bosses.giants.GiantLairs.byBoss(boss.name)?.chestKey)
            if (items.isNotEmpty()) pages += Page(boss.key, Category.BOSSES, boss.name, listOf(boss.key), items, logSources = chest)
        }
        if (dks.isNotEmpty()) {
            val seen = LinkedHashSet<Int>()
            val wanted = OSRS.getValue("dagannoth kings")
            // OSRS order: the list's order, whichever king drops the item.
            for (want in wanted) {
                for (dk in dks) {
                    val view = DropSources.view(player, dk, 1.0)
                    DropSources.itemChances(view).keys.firstOrNull { name(it) == want.lowercase() }?.let { seen += it }
                }
            }
            pages += Page("dks", Category.BOSSES, "Dagannoth Kings", dks.map { it.key }, seen.toList())
        }
        pages.sortWith(compareBy { it.name.lowercase() })
        // ---- Deadman: N268 (owner 2026-10-24) weapons and armour first, then the rest, the pets at the bottom; N316 the chest has only
        // the pets without a boss here; N306 the breach page has the breach bosses' own pets, no chest pets.
        val chestPets = sortPets(DeadmanChestLoot.pets().map { it.second }.distinct(), ::name)
        fun gearFirst(items: List<Int>) = sortDeadman(items) { DropGroups.category(world, it) == DropGroups.Group.GEAR }
        val chestItems = (gearFirst(DeadmanChestLoot.FIXED.map { it.item } + PrayerScrolls.SCROLLS.toList() + Items.RUINOUS_POWERS) + chestPets).distinct()
        pages += Page("chest", Category.DEADMAN, "Deadman's Chest", listOf("chest"), chestItems, "Deadman's Chests opened")
        val breaches = sources.filter { it.kind == DropSources.Kind.BREACH }
        val breachKeys = breaches.map { it.key }
        val breachPets = breaches.flatMap { it.npcs.toList() }.mapNotNull { Pets.dropFor(it)?.pet }.distinct().mapNotNull { Pets.baseItem(it) }.let { sortPets(it, ::name) }
        val breachItems = (gearFirst(BreachLoot.MEGA_RARE + BreachLoot.RARE.map { it.item } + listOfNotNull(BreachIds.ARCHAIC_EMBLEM_TIER_5.takeIf { it > 0 && !gg.rsmod.plugins.content.mechanics.deadman.BreachRetirement.enabled }) + PrayerScrolls.SCROLLS.toList() + Items.RUINOUS_POWERS) + breachPets).distinct()
        pages += Page("breach", Category.DEADMAN, "Breaches", breachKeys, breachItems, "Breach monster kills")
        // ---- Clues: enum order and every item, including shared rewards and milestone cases.
        pages += ClueLogPages.build()
        // ---- Minigames: Pest Control (the reward items recorded when the Void Knight hands them over, PestControlRewards.confirm).
        pages += Page(CASTLE_WARS, Category.MINIGAMES, "Castle Wars", emptyList(), CastleWarsRewards.COLLECTION_LOG_ITEMS)
        pages += Page(PEST_CONTROL, Category.MINIGAMES, "Pest Control", emptyList(), PEST_CONTROL_ITEMS)
        // ---- Nachtrun 27-11 (CONSTRUCTION-99 C7): OSRS Collection log "Mahogany Homes" (recorded when bought from Amy's shop; the count is
        // the contracts completed). VERVANGING: the Hosidius blueprints are Kourend (parked) and not in the shop, so not on the page.
        pages += Page(MAHOGANY_HOMES, Category.MINIGAMES, "Mahogany Homes", listOf(MAHOGANY_HOMES), MAHOGANY_HOMES_ITEMS, "Contracts completed")
        // ---- N462 Tombs of Amascut: the 27 slots of the OSRS log in cache order (cache 2686 enum 4805; GPT-A 30-enums-structs.tsv), shown under
        // Raids; the count is the account's raid completions (ToaChest.COMPLETIONS, all modes together).
        TOA_ITEMS.mapNotNull(gg.rsmod.plugins.content.activity.toa.core.ToaLootItems::local).takeIf { it.isNotEmpty() }?.let {
            pages += Page(TOA, Category.RAIDS, "Tombs of Amascut", listOf(TOA), it, "Tombs of Amascut completions")
        }
        // ---- CoX: the 23 slots of the OSRS log in cache order (cache 2686 enum 2139 = CoxLootItems.LOG_ITEMS), under Raids like ToA, once
        // the raid is released (CoxRelease.OPEN); the count is the account's completions (CoxRewards.COMPLETIONS).
        if (gg.rsmod.plugins.content.activity.cox.CoxRelease.OPEN) {
            gg.rsmod.plugins.content.activity.cox.CoxLootItems.LOG_ITEMS.mapNotNull(gg.rsmod.plugins.content.activity.cox.CoxLootItems::local)
                .takeIf { it.isNotEmpty() }?.let { pages += Page(COX, Category.RAIDS, "Chambers of Xeric", listOf(COX), it, "Chambers of Xeric completions") }
        }
        // ---- Other: N423 (owner 2026-10-29 23:4x: "alle 5 in de Collection Log") the five burden trinkets - three drop, two are sold.
        val revenants = sources.filter { s -> s.npcs.any { it in gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants.BY_ID || it == gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus.NPC } }
        if (revenants.isNotEmpty()) {
            // OSRS Collection log: Revenants. The six artefacts are OUR Deadman emblems (owner N522 decision).
            val wanted = listOf(Items.CRAWS_BOW_U, Items.THAMMARONS_SCEPTRE_U, Items.VIGGORAS_CHAINMACE_U, Items.AMULET_OF_AVARICE,
                Items.BRACELET_OF_ETHEREUM_UNCHARGED, Items.REVENANT_ETHER, Items.ANCIENT_CRYSTAL, Items.REVENANT_CAVE_TELEPORT) + (1..6).map { gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCaveRevenants.emblem(it) }
            val available = revenants.flatMap { DropSources.itemChances(DropSources.view(player, it, 1.0)).keys }.map { unnoted(world, it) }.toSet()
            pages += Page("revenants", Category.OTHER, "Revenants", revenants.map { it.key }, wanted.filter { it in available })
        }
        pages += Page("burden_trinkets", Category.OTHER, "Burden Trinkets", emptyList(), gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.Tier.values().map { it.item })
        pages += Page("my_notes", Category.OTHER, "My Notes", emptyList(), gg.rsmod.plugins.content.items.books.MyNotes.PAGE_ITEMS)
        // N490: includes Revenants and the chest guardian, which have no regular boss log page.
        pages += Page("ruinous", Category.OTHER, "Ruinous Powers", sources.filter { DropSources.ruinousSource(world, it) != null }.map { it.key }, listOf(Items.RUINOUS_POWERS))
        // OSRS-ONTBREKEND-2012/13 (20-12): OSRS Collection log 'Slayer' - here the four superior uniques; the count is the superior kills.
        val superiors = sources.filter { s -> s.npcs.any { it in gg.rsmod.plugins.content.skills.slayer.SlayerSuperiors.BY_ID } }
        if (superiors.isNotEmpty()) pages += Page("slayer", Category.OTHER, "Slayer", superiors.map { it.key }, gg.rsmod.plugins.content.skills.slayer.SlayerSuperiors.UNIQUES, "Superior Slayer monster kills")
        // Fire ruby is an Infernal Mage tertiary, not a Deadman chest/reward-store item.
        // Source keys come from the existing real drop-table census; no extra kill counter invented.
        gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.FIRE_RUBY.local?.let { ruby ->
            val mages = sources.filter { s -> s.npcs.any { DropSources.npcName(world, it).equals("Infernal Mage", true) } }
            if (mages.isNotEmpty()) pages += Page("fire_ruby", Category.OTHER, "Fire ruby", mages.map { it.key }, listOf(ruby))
        }
        // ---- Other: every pet.
        val pets = sortPets(Pets.infos.keys.mapNotNull { Pets.baseItem(it) }.distinct(), ::name)
        if (pets.isNotEmpty()) pages += Page("pets", Category.OTHER, "All Pets", emptyList(), pets)
        // Never without a log: when these pages cannot be built, the others still are.
        runCatching { CollectionLogOsrsPages.addTo(pages, player) }.onFailure { gg.rsmod.game.model.Trace.crash("collection log OSRS pages", it) }
        // OSRS lists the Fire ruby on the Slayer page.
        val ruby = pages.firstOrNull { it.key == "fire_ruby" }
        if (ruby != null && pages.any { it.key == "slayer" && it.items.containsAll(ruby.items) }) pages -= ruby
        val (other, rest) = pages.partition { it.category == Category.OTHER }
        return rest + other.sortedWith(CollectionLogOsrsPages.ORDER)
    }

    private fun unnoted(world: gg.rsmod.game.model.World, id: Int): Int {
        val def = world.definitions.getNullable(ItemDef::class.java, id) ?: return id
        return if (def.noted && def.noteLinkId > 0) def.noteLinkId else id
    }

    private fun bossItems(player: Player, boss: DropSources.Source, osrs: List<String>?, name: (Int) -> String): List<Int> {
        val view = DropSources.view(player, boss, 1.0)
        val chest = gg.rsmod.plugins.content.bosses.giants.GiantLairs.byBoss(boss.name)?.let { DropSources.byKey(player, it.chestKey) }
        val chances = DropSources.itemChances(view) + (chest?.let { DropSources.itemChances(DropSources.view(player, it, 1.0)) } ?: emptyMap())
        if (osrs != null) {
            val ruinous = listOfNotNull(Items.RUINOUS_POWERS.takeIf { it in chances })
            return (osrs.mapNotNull { want -> chances.keys.firstOrNull { name(it) == want.lowercase() } } + ruinous).distinct()
        }
        // No OSRS page: the pet and the rare lines of the boss's own table (1/100 or rarer), never a shared table's lines.
        val out = ArrayList<Int>()
        view.lines.filter { it.tag == DropSources.Tag.PET }.forEach { out += it.item }
        // N423: the burden trinkets have their own page (they drop from every boss, not this one's).
        view.lines.filter { it.tag == DropSources.Tag.NONE && it.normal > 0.0 && it.normal <= 1.0 / 100 && !name(it.item).startsWith("clue scroll") &&
            !gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.isTrinket(it.item) }
            .sortedBy { it.normal }.forEach { out += it.item }
        return out.distinct()
    }
}
