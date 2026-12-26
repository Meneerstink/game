package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.plugins.api.cfg.Items

/**
 * OSRS-ONTBREKEND-2012/01 (owner 20-12: "van punt 1 melee wapens willen we ze allemaal behalve ..."): the 42 OSRS melee weapons of
 * import batch punt-01-melee (cache tx-20261220-071430, local ids 26038-26079; OSRS ids in OSRS_IMPORT_MASTER.yml). Stats,
 * requirements and models are the OSRS ones (items.yml). Looks: [OsrsWeaponLooks]; scythe charges: the shared scythe rules of
 * [gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons]; specials: [gg.rsmod.plugins.content.combat.specialattack].
 */
object OsrsMeleeWeapons {
    const val SARAS_BLESSED_SWORD_FULL = 26038 // OSRS 12808
    const val SARADOMINS_BLESSED_SWORD = 26039 // OSRS 12809
    const val GHRAZI_RAPIER = 26040 // OSRS 22324
    const val HOLY_GHRAZI_RAPIER = 26041 // OSRS 25734
    const val SCYTHE_OF_VITUR = 26042 // OSRS 22325
    const val SCYTHE_OF_VITUR_UNCHARGED = 26043 // OSRS 22486
    const val HOLY_SCYTHE_OF_VITUR = 26044 // OSRS 25736
    const val HOLY_SCYTHE_OF_VITUR_UNCHARGED = 26045 // OSRS 25738
    const val SANGUINE_SCYTHE_OF_VITUR = 26046 // OSRS 25739
    const val SANGUINE_SCYTHE_OF_VITUR_UNCHARGED = 26047 // OSRS 25741
    const val BLADE_OF_SAELDOR = 26048 // OSRS 23995
    const val BLADE_OF_SAELDOR_INACTIVE = 26049 // OSRS 23997

    /** Blade of Saeldor (c) in the eight Elven Clan colours (OSRS 24551, 25870-25882). */
    val BLADE_OF_SAELDOR_C = (26050..26057).toList()
    const val ABYSSAL_BLUDGEON = 26058 // OSRS 13263
    const val ZAMORAKIAN_HASTA = 26059 // OSRS 11889
    const val DRAGON_HASTA = 26060 // OSRS 22731
    const val DRAGON_HASTA_P = 26061 // OSRS 22734
    const val DRAGON_HASTA_P_PLUS = 26062 // OSRS 22737
    const val DRAGON_HASTA_P_PLUS_PLUS = 26063 // OSRS 22740
    const val DRAGON_HASTA_KP = 26064 // OSRS 22743
    const val DRAGON_SWORD = 26065 // OSRS 21009
    const val GRANITE_HAMMER = 26066 // OSRS 21742
    const val GRANITE_LONGSWORD = 26067 // OSRS 21646
    const val CRYSTAL_HALBERD = 26068 // OSRS 23987
    const val CRYSTAL_HALBERD_INACTIVE = 26069 // OSRS 23989
    const val SOULREAPER_AXE = 26070 // OSRS 28338
    const val VESTAS_BLIGHTED_LONGSWORD = 26071 // OSRS 24617
    const val LEAF_BLADED_BATTLEAXE = 26072 // OSRS 20727
    const val ARKAN_BLADE = 26073 // OSRS 30955
    const val EARTHBOUND_TECPATL = 26074 // OSRS 30957
    const val INFERNAL_TECPATL = 26075 // OSRS 33243
    const val GLACIAL_TEMOTLI = 26076 // OSRS 29889
    const val SULPHUR_BLADES = 26077 // OSRS 29084
    const val SUNLIGHT_SPEAR = 26078 // OSRS 30369
    const val SUNSPEAR = 26079 // OSRS 33722

    val ALL: List<Int> = (26038..26079).toList()

    /** OSRS Wiki item pages: "two independently rolled hits per attack", each with half of the max hit (45 is 22 and 23). */
    val TWO_HIT_WEAPONS: Set<Int> =
        setOf(
            EARTHBOUND_TECPATL, INFERNAL_TECPATL, GLACIAL_TEMOTLI, SULPHUR_BLADES,
            Items.TORAGS_HAMMERS, Items.TORAGS_HAMMERS_25, Items.TORAGS_HAMMERS_50, Items.TORAGS_HAMMERS_75, Items.TORAGS_HAMMERS_100,
        )

    val DRAGON_HASTAS = intArrayOf(DRAGON_HASTA, DRAGON_HASTA_P, DRAGON_HASTA_P_PLUS, DRAGON_HASTA_P_PLUS_PLUS, DRAGON_HASTA_KP)

    /** Charged -> uncharged Scythe of Vitur (plain, holy, sanguine); OSRS Wiki: 300 blood runes per 100 charges, max 20,000. */
    val SCYTHE_UNCHARGED_FOR: Map<Int, Int> =
        linkedMapOf(
            SCYTHE_OF_VITUR to SCYTHE_OF_VITUR_UNCHARGED,
            HOLY_SCYTHE_OF_VITUR to HOLY_SCYTHE_OF_VITUR_UNCHARGED,
            SANGUINE_SCYTHE_OF_VITUR to SANGUINE_SCYTHE_OF_VITUR_UNCHARGED,
        )

    /** SCYTHE_OF_VITUR_ATTACK (OSRS 8056), imported with the DMM corrupted scythe (data/cfg/dmm2/ids.tsv: seq 8056 -> 17753). */
    const val SCYTHE_OF_VITUR_ATTACK = 17753
}
