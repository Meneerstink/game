package gg.rsmod.plugins.content.mechanics.store

import gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool
import gg.rsmod.plugins.api.cfg.Items

/**
 * HANDIG-0101 (owner 2027-01-01): the useful items that had no route, and where he put each of them. He chose the places and the kind of
 * payment; EVERY price, chance and amount below is a PROPOSAL of ours he has not approved yet. They are all here, so one edit changes one.
 */
object UsefulItems {
    // ---- Slayer masters, Slayer points. The Herb sack costs 750 (his choice, as in OSRS); both are in the Buy tab's own list.
    const val HERB_SACK_POINTS = SlayerRewardsInterfaceImportTool.HERB_SACK_POINTS
    const val ASH_SANCTIFIER_POINTS = SlayerRewardsInterfaceImportTool.ASH_SANCTIFIER_POINTS

    /** OSRS Wiki "Herb sack": "requires 58 Herblore" to buy. */
    const val HERB_SACK_HERBLORE = 58

    // ---- 78 Store, Loyalty Points (beside it there: imbued rings 20,000, Dragon pickaxe upgrade kit 30,000, clue cosmetics 5,000).
    const val SEED_BOX = 15_000
    const val SALVE_AMULET_I = 20_000

    /** On top of the Salve amulet(i) it is made from. */
    const val SALVE_AMULET_EI = 20_000
    const val ETERNAL_TELEPORT_CRYSTAL = 15_000
    const val BOOK_OF_THE_DEAD = 25_000
    val GILDED_PICKAXES: List<Pair<Int, Int>> =
        listOf(
            Items.GILDED_BRONZE_PICKAXE to 5_000,
            Items.GILDED_IRON_PICKAXE to 5_000,
            Items.GILDED_STEEL_PICKAXE to 5_000,
            Items.GILDED_MITHRIL_PICKAXE to 7_500,
            Items.GILDED_ADAMANT_PICKAXE to 7_500,
            Items.GILDED_RUNE_PICKAXE to 10_000,
            Items.GILDED_DRAGON_PICKAXE to 30_000,
        )

    // ---- 78 Store, 78 Tokens (the store's tiers: 100 / 250 / 500 / 1,000).
    const val INFERNO_ADZE = 250
    const val DICE_BAG = 100

    // ---- Nigel, Deadman Points.
    const val RING_OF_WEALTH_I = 1_500
    const val ESCAPE_CRYSTAL = 100

    // ---- Shops, coins. Ava's price is the 667 one (RuneScape Wiki "Ava's alerter"), the gloves' fee the OSRS one.
    const val MAGIC_BUTTERFLY_NET = 1_000_000
    const val AVAS_ALERTER = 999
    const val AVAS_ALERTER_STEEL_ARROWS = 75
    const val GLOVES_OF_SILENCE = 600
    const val GLOVES_OF_SILENCE_FURS = 2

    // ---- By playing: one in so many, only while a piece is missing.
    const val ROGUE_PIECE_ONE_IN = 1_500
    const val GOLDEN_MINING_PIECE_ONE_IN = 1_000

    /** RuneScape Wiki "Golden mining suit": 1% Mining experience a piece, 6% for the full set. */
    const val GOLDEN_MINING_PIECE_XP = 0.01
    const val GOLDEN_MINING_SET_XP = 0.06

    /** A piece in so many essence, so crafting one at a time is no faster (a full trip of 28 is about 1 in 214). */
    const val RUNECRAFTER_PIECE_ONE_IN = 6_000

    // ---- Part 2 of the same day.
    const val HEXCREST_POINTS = SlayerRewardsInterfaceImportTool.HEXCREST_POINTS
    const val FOCUS_SIGHT_POINTS = SlayerRewardsInterfaceImportTool.FOCUS_SIGHT_POINTS

    // 78 Tokens.
    const val GOD_BIRD = 250
    const val RUNE_GUARDIAN = 250
    const val GAUNTLETS = 100
    const val BARRELCHEST_ANCHOR = 250
    const val COLOSSAL_BLADE = 500
    const val SUNLIGHT_SPEAR = 1_000

    // Loyalty Points, as the other 667 birds and beasts there.
    const val RAVEN = 7_500
    const val VULTURE = 7_500

    // Deadman Points.
    const val FIGHTER_TORSO = 3_000
    const val PENANCE_HAT = 250
    const val RUNNER_BOOTS = 250

    /** OSRS Wiki "Gertrude": a new kitten costs 100 coins. */
    const val PET_KITTEN = 100

    // Slots of 100,000: in `data/cfg/npcs/drop-tables.json` (change it there too, a test compares them); the Abyssal demon and the Crawling hand
    // have a table of their own in their script, which reads this one.
    const val SLAYER_PET_SLOTS = 50 // 1 in 2,000
    const val ANCIENT_WYVERN_SHIELD_SLOTS = 10 // 1 in 10,000, like the visage beside it

    // ---- Every clue casket: one in so many holds this.
    const val MEERKATS_CASKET_ONE_IN = 10
    const val MEERKATS_POUCHES = 5
    const val FETCH_CASKET_SCROLLS = 10
}
