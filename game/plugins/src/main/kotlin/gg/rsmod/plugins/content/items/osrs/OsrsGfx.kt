package gg.rsmod.plugins.content.items.osrs

/**
 * OSRS spotanims imported into both rev-667 caches by `OsrsFxImportTool` batch "fxpilot" (tx-20260914-045201, owner decision (e)
 * 2026-09-14). Local id = the rev-667 spotanim id; the OSRS id and Jagex name come from RuneLite `gameval/SpotanimID.java`.
 * Launch heights, delays and curves are not part of the cache: the callers keep their existing 667 values (ADAPTED).
 */
object OsrsGfx {
    // Batch sol-slam (30-12-2026), Sunlight spear: LEAGUE_5_SHIELDSLAM_SPECIAL 3079 and its dust rays 3080-3087 with their direction.
    const val LEAGUE_5_SHIELDSLAM_SPECIAL = 3726
    val SHIELDSLAM_DUST: Map<Int, Pair<Int, Int>> =
        mapOf(
            3727 to (0 to -1), 3728 to (-1 to 0), 3729 to (0 to 1), 3730 to (1 to 0),
            3731 to (1 to -1), 3732 to (-1 to -1), 3733 to (-1 to 1), 3734 to (1 to 1),
        )

    const val SOTD_SPECIAL_START = 2982 // OSRS 1228
    const val SOTD_SPECIAL_EXTRA = 2983 // OSRS 1229
    const val SANGUINESTI_STAFF_TRAVEL = 2984 // OSRS 1539
    const val SANGUINESTI_STAFF_CASTING = 2985 // OSRS 1540
    const val SANGUINESTI_STAFF_IMPACT = 2986 // OSRS 1541
    const val SANGUINESTI_STAFF_HEAL = 2987 // OSRS 1542
    const val TOXIC_TOTS_CASTING = 2988 // OSRS 665 (Trident of the swamp)
    const val TOXIC_TOTS_PROJECTILE = 2989 // OSRS 1040
    const val TOXIC_TOTS_IMPACT = 2990 // OSRS 1042
    const val SLAYER_TOTS_CHARGE = 2991 // OSRS 1250 (Trident of the seas)
    const val SLAYER_TOTS_CASTING = 2992 // OSRS 1251
    const val SLAYER_TOTS_PROJECTILE = 2993 // OSRS 1252
    const val SLAYER_TOTS_IMPACT = 2994 // OSRS 1253
    const val TOXIC_BLOWPIPE_SPECIALATTACK = 2995 // OSRS 1043
    const val ACB_SPECIALATTACK = 2996 // OSRS 301
    const val ZCB_SPECIALATTACK = 2997 // OSRS 1995
    const val ACB_CROSSBOWBOLT_TRAVEL = 2998 // OSRS 1181
    const val DRAGON_CROSSBOWBOLT_TRAVEL = 2999 // OSRS 1468
    const val BALLISTA_SPECIAL = 3000 // OSRS 344
    const val DRAGON_JAVELIN_TRAVEL = 3001 // OSRS 1301
    const val AMETHYST_JAVELIN_TRAVEL = 3002 // OSRS 1386
    const val ABYSSAL_DAGGER_SPECIAL = 3003 // OSRS 1283
    const val DRAGON_WARHAMMER_SPECIAL = 3004 // OSRS 1292
    const val VOIDWAKER_IMPACT = 3005 // OSRS 2363 FX_VOIDWAKER_IMPACT
    const val VOIDWAKER_SPECIAL = 3006 // OSRS 2834 FX_VOIDWAKER02_SPECIAL
    const val NOXIOUS_HALBERD_SPECIAL = 3007 // OSRS 2930
    const val FAERDHINEN_ARROW_TRAVEL = 3008 // OSRS 1887
    const val FAERDHINEN_ARROW_LAUNCH = 3009 // OSRS 1888
    const val AMETHYST_DART_TRAVEL = 3010 // OSRS 1936
    const val AMETHYST_DART_LAUNCH = 3011 // OSRS 1937

    // Batch "crystal-colours" (SPELER-20261210-9/03): the arrow of the corrupted Bow of Faerdhinen per Elven Clan.
    const val FAERDHINEN_HEFIN_TRAVEL = 3560 // OSRS 1922
    const val FAERDHINEN_HEFIN_LAUNCH = 3561 // OSRS 1923
    const val FAERDHINEN_ITHELL_TRAVEL = 3562 // OSRS 1924
    const val FAERDHINEN_ITHELL_LAUNCH = 3563 // OSRS 1925
    const val FAERDHINEN_IORWERTH_TRAVEL = 3564 // OSRS 1926
    const val FAERDHINEN_IORWERTH_LAUNCH = 3565 // OSRS 1927
    const val FAERDHINEN_TRAHAEARN_TRAVEL = 3566 // OSRS 1928
    const val FAERDHINEN_TRAHAEARN_LAUNCH = 3567 // OSRS 1929
    const val FAERDHINEN_CADARN_TRAVEL = 3568 // OSRS 1930
    const val FAERDHINEN_CADARN_LAUNCH = 3569 // OSRS 1931
    const val FAERDHINEN_CRWYS_TRAVEL = 3570 // OSRS 1932
    const val FAERDHINEN_CRWYS_LAUNCH = 3571 // OSRS 1933
    const val FAERDHINEN_AMLODD_TRAVEL = 3572 // OSRS 1934
    const val FAERDHINEN_AMLODD_LAUNCH = 3573 // OSRS 1935

    // Batch "weaponfx2" (tx-20260917-183043, owner 2026-09-17c).
    const val DARK_SPEC_SPOT = 3020 // OSRS 483 (Arclight / Darklight special)
    const val NIGHTMARE_STAFF_VOLATILE_HIT = 3021 // OSRS 1759
    const val NIGHTMARE_STAFF_VOLATILE_CAST = 3022 // OSRS 1760
    const val NIGHTMARE_STAFF_ELDRITCH_HIT = 3023 // OSRS 1761
    const val NIGHTMARE_STAFF_ELDRITCH_CAST = 3024 // OSRS 1762
    const val NGS_SPECIAL = 3025 // OSRS 1996 (Ancient godsword)
    /** DONATOR-WAPENS-CHECK/12: Blood Sacrifice hit on the marked target (batch ags-sacrifice-fx, tx-20261207-200305). */
    const val SPELL_BLOOD_SIPHON_IMPACT = 3531 // OSRS 2003
    const val SP_ATTACK_ABYSSAL_WHIP = 3532 // OSRS 341
    const val VENATOR_ARROW_LAUNCH = 3026 // OSRS 2289
    const val VENATOR_ARROW_TRAVEL = 3027 // OSRS 2291
    const val VENATOR_RICOCHET = 3575 // OSRS 2007 NEX_FINALE_ATTACK_PROJ (VENATOR-RICOCHET-AV, batch venator-ricochet, tx-20261218-012612 in work/claude-n2-cache)
    const val WEBWEAVER_LAUNCH = 3028 // OSRS 2354
    const val WEBWEAVER_IMPACT = 3029 // OSRS 2355
    const val SPECIAL_DUAL_MACUAHUITL = 3030 // OSRS 2792
    const val SPECIAL_ATLATL = 3031 // OSRS 2794
    const val ATLATL_PROJECTILE = 3032 // OSRS 2795
    const val ATLATL_IMPACT = 3033 // OSRS 2796
    const val SPECIAL_ATLATL_CAST = 3034 // OSRS 2797
    const val SPECIAL_ATLATL_IMPACT = 3035 // OSRS 2798
    const val SCORCHING_BOW_SPECIAL_ATTACK = 3036 // OSRS 2806
    const val SCORCHING_BOW_PROJECTILE = 3037 // OSRS 2807
    const val SCORCHING_BOW_SPOTANIM = 3038 // OSRS 2808
    const val SCORCHING_BOW_END_SPOTANIM = 3039 // OSRS 2809
    const val SCORCHING_BOW_IMPACT = 3040 // OSRS 2908
    const val EMBERLIGHT_SPEC = 3041 // OSRS 2810
    const val BURNING_CLAWS_SPEC = 3042 // OSRS 2814
    const val OSMUMTEN_SPECIAL = 3043 // OSRS 2833
    const val ROSEWOOD_BLOWPIPE_SPECIAL_TRAVEL = 3044 // OSRS 3486
    const val DRAGON_TKNIFE_TRAVEL = 3045 // OSRS 28
    const val DRAGON_TKNIFE_TRAVEL_P = 3046 // OSRS 697
    const val DRAGON_TKNIFE_TRAVEL_SPEC = 3047 // OSRS 699
    const val DRAGON_TKNIFE_TRAVEL_SPEC_P = 3048 // OSRS 1629
    const val DRAGON_TKNIFE_LAUNCH = 3049 // OSRS 1630

    /*
     * Batch "surge" (owner 2026-09-20: "we need exact OSRS surge animations").
     *
     * All four elements share one casting model/sequence (OSRS model 34617, seq 7857 SURGE_CASTING), one travel
     * model/sequence (34618, seq 7856 SURGE_TRAVEL) and one impact (model 3116, seq 693). What makes a surge look
     * like wind, water, earth or fire is the spotanim's own opcode-40 recolour, e.g. the casting graphic recolours
     * the same three source colours 0x1bc0 / 0x17c0 / 0x03c0 to 0x0052 / 0x007f / 0x003d for wind but
     * 0xa9de / 0x97c0 / 0xabc0 for water. OsrsFxImportTool copies opcode 40 verbatim, so the four stay distinct.
     */
    const val WIND_SURGE_CASTING = 3066 // OSRS 1455 WINDSURGE_CASTING
    const val WIND_SURGE_TRAVEL = 3067 // OSRS 1456 WINDSURGE_TRAVEL
    const val WIND_SURGE_IMPACT = 3068 // OSRS 1457 WINDSURGE_IMPACT
    const val WATER_SURGE_CASTING = 3069 // OSRS 1458 WATERSURGE_CASTING
    const val WATER_SURGE_TRAVEL = 3070 // OSRS 1459 WATERSURGE_TRAVEL
    const val WATER_SURGE_IMPACT = 3071 // OSRS 1460 WATERSURGE_IMPACT
    const val EARTH_SURGE_CASTING = 3072 // OSRS 1461 EARTHSURGE_CASTING
    const val EARTH_SURGE_TRAVEL = 3073 // OSRS 1462 EARTHSURGE_TRAVEL
    const val EARTH_SURGE_IMPACT = 3074 // OSRS 1463 EARTHSURGE_IMPACT
    const val FIRE_SURGE_CASTING = 3075 // OSRS 1464 FIRESURGE_CASTING
    const val FIRE_SURGE_TRAVEL = 3076 // OSRS 1465 FIRESURGE_TRAVEL
    const val FIRE_SURGE_IMPACT = 3077 // OSRS 1466 FIRESURGE_IMPACT

    /*
     * Batch "teleblock" (owner 2026-09-22: Tele Block "osrs animations exactly"). OSRS has no Tele Block casting
     * spotanim; the projectile is 1300 (model 5800, seq 1821 TELE_BLOCK_TRAVEL) and the impact 345 (model 5799,
     * seq 1822 TELE_BLOCK_IMPACT).
     */
    const val TELE_BLOCK_TRAVEL = 3078 // OSRS 1300 TELE_BLOCK_TRAVEL_FORFAIL
    const val TELE_BLOCK_IMPACT = 3079 // OSRS 345 TELE_BLOCK_IMPACT

    // Batch "glaive" (2026-09-24, tx-20260924-224431): the Tonalztics of Ralos (gameval SpotanimID). 01 = first glaive, 02 = the second
    // glaive the charged weapon throws.
    const val GLAIVE_CHARGED_SPECIAL = 3162 // OSRS 2725 VFX_GLAIVE_CHARGED_SPECIAL
    const val GLAIVE_UNCHARGED_SPECIAL = 3163 // OSRS 2726 VFX_GLAIVE_UNCHARGED_SPECIAL
    const val GLAIVE_01_SPECIAL_TRAVEL = 3164 // OSRS 2727 PROJANIM_GLAIVE_01_SPECIAL
    const val GLAIVE_02_SPECIAL_TRAVEL = 3165 // OSRS 2728 PROJANIM_GLAIVE_02_SPECIAL
    const val GLAIVE_01_TRAVEL = 3166 // OSRS 2729 PROJANIM_GLAIVE_01_REGULAR
    const val GLAIVE_02_TRAVEL = 3167 // OSRS 2730 PROJANIM_GLAIVE_02_REGULAR
    const val GLAIVE_01_SPECIAL_IMPACT = 3168 // OSRS 2731 VFX_GLAIVE_01_IMPACT_SPECIAL_01
    const val GLAIVE_01_IMPACT = 3169 // OSRS 2732 VFX_GLAIVE_01_IMPACT_REGULAR_01
    const val GLAIVE_02_SPECIAL_IMPACT = 3170 // OSRS 2733 VFX_GLAIVE_02_IMPACT_SPECIAL_01
    const val GLAIVE_CHARGED_REGULAR = 3171 // OSRS 2734 VFX_GLAIVE_CHARGED_REGULAR
    // Revenant weapons (batch revfx, tx-20260929-015123; gameval SpotanimID).
    const val ACCURSED_TRAVEL = 3178 // OSRS 2337 SPELLS_VETION01_TRAVEL
    const val ACCURSED_SPECIAL = 3179 // OSRS 2338 SPELLS_VETION01_SPECIAL
    const val ACCURSED_TRAVEL02 = 3180 // OSRS 2339 SPELLS_VETION01_TRAVEL02
    const val THAMMARON_TRAVEL = 3181 // OSRS 2340 SPELLS_THAMMARON01_TRAVEL01
    const val URSINE_SPECIAL = 3182 // OSRS 2341 FX_URSINE01_SPECIAL
    const val URSINE_SPECIAL02 = 3183 // OSRS 2342 FX_URSINE02_SPECIAL

    // OSRS-ONTBREKEND-2012/03 Eye of Ayak (batch ayak-fx, tx-20261220-064043; RuneLite SpotanimID names).
    const val AYAK_PLAYER_SPECIAL = 3576 // OSRS 3364 VFX_AYAK_PLAYER_SPECIAL_SPOTANIM
    const val AYAK_IMPACT_SPECIAL = 3577 // OSRS 3365 VFX_AYAK_IMPACT_SPECIAL_SPOTANIM
    const val AYAK_PLAYER_NORMAL = 3578 // OSRS 3366 VFX_AYAK_PLAYER_NORMAL_SPOTANIM
    const val AYAK_NORMAL_PROJECTILE = 3579 // OSRS 3367 VFX_AYAK_NORMAL_PROJECTILE
    const val AYAK_NORMAL_IMPACT = 3580 // OSRS 3368 VFX_AYAK_NORMAL_IMPACT

    // OSRS-ONTBREKEND-2012/01 melee weapons (batch punt01-fx; RuneLite SpotanimID names).
    const val ABYSSAL_MIASMA_SPOTANIM_BLUDGEON = 3581 // OSRS 1284
    const val DRAGON_SWORD_SPEC_SPOTANIM = 3582 // OSRS 1369
    const val GRANITE_HAMMER_SA_SPOTANIM = 3583 // OSRS 1450
    const val VMQ4_ARKAN_BLADE_SPECIAL_SPOTANIM = 3584 // OSRS 3336
    const val VMQ4_ARKAN_BLADE_SPECIAL_SPOTANIM_F = 3585 // OSRS 3337
    const val VFX_SUNSPEAR_SPECIAL = 3586 // OSRS 3941

    // Batch heart-fx (SPELER-20261226-17; gameval SpotanimID): invigorating the imbued / saturated heart.
    const val IMBUED_HEART_IMPACT = 3683 // OSRS 1316
    const val SATURATED_HEART_IMPACT = 3684 // OSRS 2288 IMBUED_HEART_IMPACT03
}
