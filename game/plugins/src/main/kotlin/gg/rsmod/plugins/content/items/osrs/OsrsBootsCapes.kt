package gg.rsmod.plugins.content.items.osrs

/**
 * OSRS-ONTBREKEND-2012/07 + 08 (owner 20-12 'van punt 7 willen we alle boots. van punt 8 willen we alle capes'): import batches
 * boots-capes (tx-20261220-060739, 25997-26016; 26003 is OSRS 21913, the unwearable Mythical cape, unused) and boots-capes-fix
 * (tx-20261220-060957, 26017 = OSRS 22114, the wearable Mythical cape). OSRS stats and requirements (Wiki 20-12).
 *
 * Sources (OSRS Wiki 20-12) and what this server does:
 * - Boots of stone: Slayer Equipment shop, 200 coins - here the same (every Slayer master's shop).
 * - Boots of brimstone (drake's claw on boots of stone), Devout boots (drake's tooth on holy sandals): made from the drops of the
 *   drakes of Karuulm (kourend_recipes.plugin.kts), no longer sold at Nigel.
 * - Guardian boots (black tourmaline core from the Grotesque Guardians on Bandos boots), Granite boots (Fossil Island
 *   wyverns), Aranea boots (araxytes), Mythical cape (Myths' Guild), Soul cape (Soul Wars) and Music cape (all music tracks, Olaf the
 *   Bard): their source is not here either, so owner rule 20-12 (c): sold at Nigel for Deadman Points ([gg.rsmod.plugins.content.mechanics.deadman.NigelWares.Gear]).
 * - Saradomin/Zamorak/Guthix max cape (god cape on a max cape), Ardougne max cape (Ardougne cloak 4), Mythical max cape (Mythical
 *   cape): the max cape variant recipe of [MaxCapes] (the max hood in the inventory turns into the variant hood; a knife splits).
 */
object OsrsBootsCapes {
    const val BOOTS_OF_STONE = 25997
    const val BOOTS_OF_BRIMSTONE = 25998
    const val DEVOUT_BOOTS = 25999
    const val GUARDIAN_BOOTS = 26000
    const val GRANITE_BOOTS = 26001
    const val ARANEA_BOOTS = 26002
    const val SOUL_CAPE = 26004
    const val MUSIC_CAPE = 26005
    const val MUSIC_HOOD = 26006
    const val SARADOMIN_MAX_CAPE = 26007
    const val SARADOMIN_MAX_HOOD = 26008
    const val ZAMORAK_MAX_CAPE = 26009
    const val ZAMORAK_MAX_HOOD = 26010
    const val GUTHIX_MAX_CAPE = 26011
    const val GUTHIX_MAX_HOOD = 26012
    const val ARDOUGNE_MAX_CAPE = 26013
    const val ARDOUGNE_MAX_HOOD = 26014
    const val MYTHICAL_MAX_CAPE = 26015
    const val MYTHICAL_MAX_HOOD = 26016
    const val MYTHICAL_CAPE = 26017

    /** Every id of the two batches that is in use (26003 is not). */
    val ALL: List<Int> = (25997..26017).filter { it != 26003 }
}
