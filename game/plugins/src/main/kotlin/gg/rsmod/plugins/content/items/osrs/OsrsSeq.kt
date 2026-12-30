package gg.rsmod.plugins.content.items.osrs

/**
 * OSRS player sequences imported into both rev-667 caches by `OsrsFxImportTool` batch "weaponseq1" (tx-20260917-182310, owner
 * 2026-09-17c: every imported weapon animates exactly like OSRS). Local id = the rev-667 sequence id; the OSRS id and Jagex name
 * come from RuneLite `gameval/AnimationID.java`. The frames animate the human rig merged with the 667 rig
 * (`OsrsFxImportTool.mergePlayerBase`). `_PVN` is the variant the OSRS server plays against npcs.
 */
object OsrsSeq {
    const val ABYSSAL_DAGGER_HACK = 15409 // OSRS 3294
    const val ABYSSAL_DAGGER_BLOCK = 15410 // OSRS 3295
    const val ABYSSAL_DAGGER_IDLE = 15411 // OSRS 3296
    const val ABYSSAL_DAGGER_LUNGE = 15412 // OSRS 3297
    const val ABYSSAL_DAGGER_SPECIAL = 15413 // OSRS 3300
    const val BALLISTA_ATTACK = 15414 // OSRS 7218
    const val BALLISTA_DEFEND = 15415 // OSRS 7219
    const val BALLISTA_READY = 15416 // OSRS 7220
    const val BALLISTA_RUN = 15417 // OSRS 7221
    const val BALLISTA_SPECIAL_ATTACK = 15418 // OSRS 7222
    const val BALLISTA_WALK = 15419 // OSRS 7223
    const val BALLISTA_ATTACK_PVN = 15420 // OSRS 7555
    const val BALLISTA_SPECIAL_ATTACK_PVN = 15421 // OSRS 7556
    const val SNAKEBOSS_BLOWPIPE_ATTACK = 15422 // OSRS 5061 (Toxic blowpipe)
    const val SNAKEBOSS_BLOWPIPE_ATTACK_ORNAMENT = 15423 // OSRS 10656 (Blazing blowpipe)
    const val CAMPHOR_BLOWPIPE_ATTACK = 15424 // OSRS 13142
    const val IRONWOOD_BLOWPIPE_ATTACK = 15425 // OSRS 13143
    const val ROSEWOOD_BLOWPIPE_ATTACK = 15426 // OSRS 13144
    const val ROSEWOOD_BLOWPIPE_SPECIAL_ATTACK = 15427 // OSRS 13145
    const val HUMAN_OSMUMTENS_FANG = 15428 // OSRS 9471
    const val WEAPON_SWORD_OSMUMTEN03_SPECIAL = 15429 // OSRS 11222
    const val HUMAN_DHUNTER_LANCE_ATTACK = 15430 // OSRS 8288
    const val HUMAN_DHUNTER_LANCE_SLASH = 15431 // OSRS 8289
    const val HUMAN_DHUNTER_LANCE_CRUSH = 15432 // OSRS 8290
    const val DRAGON_WARHAMMER_SA_PLAYER = 15433 // OSRS 1378
    const val HUMAN_SPECIAL02_VOIDWAKER = 15434 // OSRS 11275
    const val HUMAN_WEAPON_BURNING_CLAWS_02_SPEC = 15435 // OSRS 11140
    const val HUMAN_WEAPON_EMBERLIGHT_01_SPEC = 15436 // OSRS 11138
    const val DARK_SPEC_PLAYER = 15437 // OSRS 2890 (Arclight / Darklight)
    const val NGS_SPECIAL_PLAYER = 15438 // OSRS 9171 (Ancient godsword)
    const val PMOON_MACUAHUITL_CRUSH = 15439 // OSRS 10989
    const val HUMAN_DRAGON_KNIFE = 15440 // OSRS 8194
    const val HUMAN_DRAGON_KNIFE_P = 15441 // OSRS 8195
    const val HUMAN_DRAGON_TKNIVES_SPEC = 15442 // OSRS 8291
    const val HUMAN_DRAGON_TKNIVES_SPEC_POISON = 15443 // OSRS 8292
    const val HUMAN_SPECIAL01_WEBWEAVER = 15444 // OSRS 9964
    const val ZCB_ATTACK = 15445 // OSRS 9166
    const val ZCB_ATTACK_PVN = 15446 // OSRS 9168
    const val XBOWS_HUMAN_FIRE_AND_RELOAD_PVN = 15447 // OSRS 7552
    const val VENATOR_BOW_READY = 15448 // OSRS 9857
    const val VENATOR_BOW_SHOOT = 15449 // OSRS 9858
    const val VENATOR_BOW_WALK = 15450 // OSRS 9859
    const val VENATOR_BOW_RUN = 15451 // OSRS 9860
    const val VENATOR_BOW_STEPLEFT = 15452 // OSRS 9861
    const val VENATOR_BOW_STEPRIGHT = 15453 // OSRS 9862
    const val VENATOR_BOW_TURN = 15454 // OSRS 9863
    const val HUMAN_ATLATL_ATTACK_RANGED_01 = 15455 // OSRS 11057
    const val HUMAN_SPECIAL_ATLATL_01 = 15456 // OSRS 11060
    const val HUMAN_GLAIVE_RALOS01_CHARGED_SPECIAL = 15457 // OSRS 10914
    const val HUMAN_GLAIVE_RALOS01_UNCHARGED_SPECIAL = 15458 // OSRS 10916
    const val HUMAN_GLAIVE_RALOS01_UNCHARGED_THROW = 15459 // OSRS 10922
    const val HUMAN_GLAIVE_RALOS01_CHARGED_THROW = 15460 // OSRS 10923
    const val NIGHTMARE_STAFF_SPECIAL = 15461 // OSRS 8532
    const val HUMAN_HALBERD_VIRULENCE_01 = 15462 // OSRS 11513 (Noxious halberd)
    const val HUMAN_HALBERD_VIRULENCE_02 = 15463 // OSRS 11514 - the special: its frames play noxious_halberd_special_attack_build/impact
    const val HUMAN_HALBERD_VIRULENCE_03 = 15464 // OSRS 11515
    const val HUMAN_HALBERD_VIRULENCE_04 = 15465 // OSRS 11517

    // Batch "weaponseq2" (tx-20260917-195156): OSRS ids that are a different animation in the 667 cache.
    const val DH_SWORD_UPDATE_RUN = 15492 // OSRS 7043
    const val DH_SWORD_UPDATE_TURNONSPOT = 15493 // OSRS 7044
    const val DH_SWORD_UPDATE_SLASH = 15494 // OSRS 7045
    const val DH_SWORD_UPDATE_CHOP = 15495 // OSRS 7046
    const val DH_SWORD_UPDATE_WALK_RIGHT = 15496 // OSRS 7047
    const val DH_SWORD_UPDATE_WALK_LEFT = 15497 // OSRS 7048
    const val DH_SWORD_UPDATE_WALK = 15498 // OSRS 7052
    const val DH_SWORD_UPDATE_READY = 15499 // OSRS 7053
    const val DH_SWORD_UPDATE_SMASH = 15500 // OSRS 7054
    const val DH_SWORD_UPDATE_BLOCK = 15501 // OSRS 7055
    const val DH_SWORD_UPDATE_DEFEND = 15502 // OSRS 7056
    const val ZGS_SPECIAL_PLAYER = 15503 // OSRS 7638
    const val ZGS_SPECIAL_ORNATE_PLAYER = 15504 // OSRS 7639
    const val SGS_SPECIAL_PLAYER = 15505 // OSRS 7640
    const val SGS_SPECIAL_ORNATE_PLAYER = 15506 // OSRS 7641
    const val BGS_SPECIAL_PLAYER = 15507 // OSRS 7642
    const val BGS_SPECIAL_ORNATE_PLAYER = 15508 // OSRS 7643
    const val AGS_SPECIAL_PLAYER = 15509 // OSRS 7644
    const val AGS_SPECIAL_ORNATE_PLAYER = 15510 // OSRS 7645
    const val HUMAN_NIGHTMARE_STAFF_READY = 15511 // OSRS 4504
    const val HUMAN_NIGHTMARE_STAFF_CRUSH = 15512 // OSRS 4505
    const val HUMAN_ZAMORAKSPEAR_BLOCK = 15519 // OSRS 1709
    const val HUMAN_ZAMORAKSPEAR_LUNGE = 15520 // OSRS 1710
    const val HUMAN_ZAMORAKSPEAR_STAB = 15521 // OSRS 1711
    const val HUMAN_ZAMORAKSPEAR_SLASH = 15522 // OSRS 1712
    const val HUMAN_CAST_SURGE = 15524 // OSRS 7855
    const val HUMAN_CASTING_TELE_BLOCK = 15525 // OSRS 1819 (night run 2026-09-19, tx-20260919-022436)
    const val HUMAN_CASTING_TELE_BLOCK_STAFF = 15526 // OSRS 1820

    // Batch osrsweaponseq (2026-09-24, tx-20260924-222959): the classic OSRS melee / thrown sequences on the player rig.
    const val HUMAN_SWORD_STAB = 15783 // OSRS 386
    const val HUMAN_SWORD_DEF = 15784 // OSRS 388
    const val HUMAN_SWORD_SLASH = 15785 // OSRS 390
    const val HUMAN_SWORD_LUNGE = 15786 // OSRS 392
    const val GHRAZI_RAPIER_ATTACK = 15835 // OSRS 8145 (rapierseq, tx-20260929-012048)
    const val WARGUILD_PARRY_DEFEND = 15836 // OSRS 4177, the rapier's block (rapierseq, tx-20260929-012048)

    // N34 (batch n34seq, tx-20261023-135212): the OSRS DEFEND sequences the RuneLite weapon-animation-replacer sets observe, on the
    // player rig (the same-numbered 667 sequences are not OSRS's), and the Colossal blade's observed attack / defend.
    const val OSRS_DEFEND_STAFF = 16076 // OSRS 420 (staves, tridents, sceptres)
    const val OSRS_DEFEND_WAND = 16077 // OSRS 415
    const val OSRS_DEFEND_BLUNT = 16078 // OSRS 403 (warhammers, maces, cane)
    const val OSRS_DEFEND_AXE = 16079 // OSRS 397 (axes, pickaxes)
    const val OSRS_DEFEND_2H = 16080 // OSRS 410
    const val OSRS_DEFEND_SPEAR = 16081 // OSRS 383
    const val OSRS_DEFEND_CHINCHOMPA = 16082 // OSRS 3176
    const val ELDER_MAUL_ATTACK = 16083 // OSRS 7516 (Colossal blade attack)
    const val ELDER_MAUL_DEFEND = 16084 // OSRS 7517 (Colossal blade defend)
    const val OSRS_DEFEND_RANGED = 16085 // OSRS 424 (bows, crossbows, thrown weapons)
    const val HUMAN_AXE_CHOP = 15787 // OSRS 393 (staff bash)
    const val HUMAN_STAFF_PUMMEL = 15788 // OSRS 414 (wand melee)
    const val HUMAN_SPEAR_SPIKE = 15789 // OSRS 428
    const val HUMAN_SCYTHE_SWEEP = 15790 // OSRS 440
    const val II_HUMAN_DART_THROW_PVN = 15791 // OSRS 7554
    const val HUMAN_STAKE2_PVN = 15792 // OSRS 7617

    // Batch osrsweaponseq2 (2026-09-24, tx-20260924-223247).
    const val HUMAN_AXE_HACK = 15793 // OSRS 395
    const val HUMAN_BLUNT_SPIKE = 15794 // OSRS 400
    const val HUMAN_BLUNT_POUND = 15795 // OSRS 401
    const val HUMAN_DHSWORD_CHOP = 15796 // OSRS 406
    const val HUMAN_DHSWORD_SLASH = 15797 // OSRS 407
    const val HUMAN_SPEAR_LUNGE = 15798 // OSRS 429
    const val HUMAN_BOW = 15799 // OSRS 426
    const val XBOWS_HUMAN_FIRE_AND_RELOAD = 15800 // OSRS 4230
    const val II_HUMAN_DART_THROW = 15801 // OSRS 6600
    const val HUMAN_STAKE2 = 15802 // OSRS 929
    const val HUMAN_CHINCHOMPA_ATTACK = 15803 // OSRS 2779
    const val HUMAN_CHINCHOMPA_ATTACK_PVN = 15804 // OSRS 7618
    const val SLAYER_GRANITE_MAUL_ATTACK = 15805 // OSRS 1665

    // Batch osrsweaponseq3 (2026-09-24, tx-20260924-223452).
    const val D_CLAWS_PUNCH = 15806 // OSRS 1067
    const val SLAYER_ABYSSAL_WHIP_ATTACK = 15807 // OSRS 1658
    const val SLAYER_ABYSSAL_WHIP_DEFEND = 15808 // OSRS 1659
    // Revenant weapons (batch revseq, tx-20260929-015203; gameval AnimationID).
    const val WILD_CAVE_CHAINMACE_CRUSH = 15841 // OSRS 245
    const val WILD_CAVE_CHAINMACE_STAB = 15842 // OSRS 246
    const val WILD_CAVE_CHAINMACE_DEFEND = 15843 // OSRS 7200
    const val HUMAN_SPECIAL_ACCURSED = 15844 // OSRS 9961
    const val HUMAN_SPECIAL_URSINE = 15845 // OSRS 9962
    const val HUMAN_SPECIAL02_URSINE = 15846 // OSRS 9963
    // OSRS-WEAPONLOOKS-31 (batch weaponlooks31-seq, tx-20261205-005810; gameval AnimationID).
    const val HUMAN_STAFFORB_PUMMEL = 17948 // OSRS 419
    const val HUMAN_BANNER_SPIKE = 17949 // OSRS 1428
    const val HUMAN_BANNER_BLOCK = 17950 // OSRS 1429
    const val ATTACKING_CASKET = 17951 // OSRS 7275
    const val BLOCKING_CASKET = 17952 // OSRS 7276
    // OSRS-ONTBREKEND-2012/03 Eye of Ayak (batch ayak-fx, tx-20261220-064043; RuneLite AnimationID names).
    const val HUMAN_EYE_OF_AYAK_SPECIAL = 17983 // OSRS 12394
    const val HUMAN_EYE_OF_AYAK_NORMAL = 17984 // OSRS 12397

    // OSRS-ONTBREKEND-2012/01 melee weapons (OsrsFxImportTool batch punt01-fx; RuneLite gameval AnimationID names).
    const val ABYSSAL_BLUDGEON_READY = 17990 // OSRS 1652
    const val ABYSSAL_BLUDGEON_WALK = 17991 // OSRS 3293
    const val ABYSSAL_BLUDGEON_RUN = 17992 // OSRS 2847
    const val ABYSSAL_BLUDGEON_CRUSH = 17993 // OSRS 3298
    const val ABYSSAL_BLUDGEON_SPECIAL_ATTACK = 17994 // OSRS 3299
    const val SLAYER_GRANITE_MAUL_DEFEND = 17995 // OSRS 1666
    // batch granite-maul-special (UITERLIJK-667, 28-12-2026)
    const val SLAYER_GRANITE_MAUL_SPECIAL_ATTACK = 18548 // OSRS 1667
    const val HUMAN_SPEAR_BLOCK = 18549 // OSRS 430
    const val BLESSED_SARADOMIN_SWORD_SPECIAL_PLAYER = 17996 // OSRS 1133
    const val HUMAN_DRAGON_SWORD_SPEC = 17997 // OSRS 7515
    const val HUMAN_2H_AXE_READY = 17998 // OSRS 10598
    const val HUMAN_2H_AXE_WALK = 17999 // OSRS 10599
    const val HUMAN_2H_AXE_RUN = 18000 // OSRS 10600
    const val HUMAN_2H_AXE_SPECIAL = 18001 // OSRS 10601
    const val HUMAN_2H_AXE_ATTACK = 18002 // OSRS 10602
    const val HUMAN_2H_AXE_DEFEND = 18003 // OSRS 10603
    const val GODWARS_GODSWORD_ZAMORAK_PLAYER = 18004 // OSRS 7004 (leaf-bladed battleaxe chop)
    const val BATTLEAXE_CRUSH = 18005 // OSRS 3852
    const val VMQ4_ARKAN_BLADE_SPECIAL = 18006 // OSRS 12297
    const val TECPATL_STAB = 18007 // OSRS 12342
    const val HUMAN_INFERNAL_TECPATL_SPEC = 18008 // OSRS 13762
    const val HUMAN_INFERNAL_TECPATL_ATTACK = 18009 // OSRS 13763
    const val SULPHUR_BLADE_SLASH = 18010 // OSRS 10990
    const val HUMAN_WEAPONS_SUNSPEAR_SPEC = 18011 // OSRS 14259
    const val LEAGUE_5_SPEAR_SHIELD_SPECIAL = 18579 // OSRS 11933, Sol Slam (batch sol-slam, 30-12-2026)

    /** Batch heart-fx (SPELER-20261226-17): HUMAN_CAST_SELFIMBUE, invigorating a heart. */
    const val HUMAN_CAST_SELFIMBUE = 18494 // OSRS 8970
}

/** OSRS synth sounds of the same batch; names from the OSRS Wiki "List of sound IDs" (Jagex config names). */
object OsrsSfx {
    const val ZARYTE_CROSSBOW_SPECIAL = 10270 // OSRS 5306 zaryte_crossbow_special (tx-20260918-221303)
    const val GODWARS_GODSWORD_SPECIAL_ATTACK = 10271 // OSRS 3869 godwars_godsword_special_attack (tx-20260918-221303)
    const val NEX2021_SACRIFICE_ATTACK_IMPACT = 10345 // OSRS 5239 nex2021_sacrifice_attack_impact (agssfx, tx-20260929-000022)
    const val SOL_SLAM = 11307 // OSRS 10043 (batch sol-slam, 30-12-2026)
    const val SOUL_REAPER_SPECIAL_ATTACK = 11299 // OSRS 7019 weapon_soul_reaper_special_attack (batch soulreaper-synth, 27-12-2026)
    // VENATOR-RICOCHET-AV: scimgg coreAudioRules.ts:69-74 (batch venator-ricochet, tx-20261218-012612 in work/claude-n2-cache).
    const val VENATOR_RICOCHET_1 = 11124 // OSRS 6672, first ricochet
    const val VENATOR_RICOCHET_2 = 11125 // OSRS 6735, second ricochet
    // VENATOR-SCHOT-GELUID: scimgg coreAudioRules.ts:73 + 812-813 (batch venator-shot-sfx, tx-20261218-031641 in work/claude-n2-cache).
    const val VENATOR_BOW_ATTACK = 11126 // OSRS 6797 sotn_muspah_venator_bow_fire_07, every shot
    const val NOXIOUS_HALBERD_SPECIAL_BUILD = 10242 // OSRS 9403 noxious_halberd_special_attack_build_01
    const val NOXIOUS_HALBERD_SPECIAL_IMPACT = 10243 // OSRS 9404 noxious_halberd_special_attack_impact_01
    const val MACUAHUITL_SPECIAL = 10244 // OSRS 7917 varlamore_pm_macuahuitl_special_01
    const val MACUAHUITL_CRUSH = 10245 // OSRS 7930 varlamore_pm_macuahuitl_crush_01
    const val BURNING_CLAWS_SWIPE = 10246 // OSRS 9316 burning_claws_swipe_01
    const val SUPERIOR_DEMONBANE_CAST = 10268 // OSRS 5027 superior_demonbane_cast (weaponsfx3, tx-20260918-042312)
    const val TOA_WARDENS_SQUARE_THUNDER1 = 10269 // OSRS 6182 toa_wardens_square_thunder1_01 (weaponsfx4, tx-20260918-135134)
    const val OSMUMTENS_FANG_METALLIC_WOOSH = 10247 // OSRS 9365 a_r_osmumtens_fang_sword_metallic_woosh_01
    const val OSMUMTENS_FANG_STAB = 10248 // OSRS 9366 a_r_osmumtens_fang_sword_stab_01
    const val OSMUMTENS_FANG_WOOSH_02 = 10249 // OSRS 9367
    const val OSMUMTENS_FANG_WOOSH_01 = 10250 // OSRS 9368

    // Batch weaponsfx2 (imported before, wired 2026-09-24): Eclipse atlatl and Tonalztics of Ralos (OSRS Wiki "List of sound IDs").
    const val ATLATL_SPECIAL_IMPACT = 10251 // OSRS 7918 varlamore_pm_atlatl_special_impact_01
    const val ATLATL_SPECIAL_CAST = 10252 // OSRS 7932 varlamore_pm_atlatl_special_cast_01
    const val GLAIVE_REMOVE_CHARGE = 10253 // OSRS 7936 varlamore_glaive_remove_charge_01
    const val GLAIVE_ADD_CHARGE = 10254 // OSRS 7946 varlamore_glaive_add_charge_01
    const val GLAIVE_UNCHARGED_SPECIAL_THROW_SPIN = 10255 // OSRS 7937
    const val GLAIVE_UNCHARGED_SPECIAL_WHOOSH = 10256 // OSRS 7938
    const val GLAIVE_UNCHARGED_SPECIAL_IMPACT = 10257 // OSRS 7945
    const val GLAIVE_CHARGED_SPECIAL_THROW = 10258 // OSRS 7939
    const val GLAIVE_CHARGED_SPECIAL_WHOOSH = 10259 // OSRS 7942
    const val GLAIVE_CHARGED_SPECIAL_SPIN = 10260 // OSRS 7943
    const val GLAIVE_CHARGED_SPECIAL_IMPACT = 10261 // OSRS 7944
    const val GLAIVE_REGULAR_THROW_WHOOSH = 10262 // OSRS 7940 varlamore_glaive_regular_throw_whoosh_01
    const val GLAIVE_PROJECTILE = 10263 // OSRS 7941 varlamore_glaive_projectile_01
    const val VETION_MAGIC_CAST = 10453 // OSRS 6862 wbr_vetion_attack_magic_first_arm_movement_01 (tx-20261023-134208, N3 Accursed sceptre)
}

/** Body-animation sets built by `OsrsBasImportTool` (tx-20260917-184006): the 667 default human set with OSRS stand / walk / run. */
object OsrsBas {
    const val BALLISTA = 2212 // BALLISTA_READY / _WALK / _RUN
    const val VENATOR_BOW = 2213 // HUMAN_WEAPON_BOW_VENATOR01_READY / _WALK / _RUN / _TURN / _STEPLEFT / _STEPRIGHT
    const val ABYSSAL_DAGGER = 2214 // ABYSSAL_DAGGER_IDLE
    const val GODSWORD = 2215 // DH_SWORD_UPDATE_READY / WALK / RUN / TURNONSPOT / WALK_LEFT / WALK_RIGHT
    const val NIGHTMARE_STAFF = 2216 // HUMAN_NIGHTMARE_STAFF_READY on the 667 staff set
    const val ZAMORAK_SPEAR = 2217 // HUMAN_ZAMORAKSPEAR_READY / WALK_F / RUN / TURNONSPOT / WALK_B / WALKLEFT / WALKRIGHT
    const val COLOSSAL_BLADE = 2370 // HUMAN_WEAPON_GIANT01_READY / WALK / RUN / WALKL / WALKR (tx-20261005-141220, seqs tx-20261005-141150)
    const val TUMEKEN_SHADOW = 2575 // TOA_SOT_READY 9494 (local seq 17959) on the 667 staff set (TUMEKEN-HOUDING/02, tx-20261207-165218)
    const val ABYSSAL_BLUDGEON = 2577 // ABYSSAL_BLUDGEON_READY / _WALK / _RUN (OSRS-ONTBREKEND-2012/01, tx-20261220-072203)
    const val SCYTHE_OF_VITUR = 2773 // SCYTHE_OF_VITUR_READY 8057, normal walk and run (SPELER-20261230-5)
    const val CHAINMACE = 2774 // WILD_CAVE_CHAINMACE_READY / _WALK / _RUN (SPELER-20261230-5)
    const val SOULREAPER_AXE = 2578 // HUMAN_2H_AXE_READY / _WALK / _RUN (OSRS-ONTBREKEND-2012/01, tx-20261220-072203)
}
