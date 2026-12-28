package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.plugins.api.cfg.Items

/**
 * OSRS attack / block animations of the imported OSRS weapons, read by `CombatConfigs.getAttackAnimation` /
 * `getBlockAnimation` before the 667 weapon-class fallbacks (owner 2026-09-17c: every weapon animates exactly like OSRS).
 *
 * Sources: the sequences are the OSRS ones ([OsrsSeq], Jagex names from RuneLite `gameval/AnimationID.java`). Which weapon
 * and style plays which sequence: the Jagex names, the RuneLite combat-logger plugin's observed table
 * (SuperNerdEric/combat-logger `AnimationIds.java`) and the Zenyte-lineage equipment table (Near-Reality
 * `data/items/ItemDefinitions.json`, accurate / aggressive / controlled / defensive per weapon).
 *
 * [attack] is indexed by the attack-style button (0-3). [attackPvn] is what OSRS plays against npcs where it differs.
 */
object OsrsWeaponLooks {
    class Look(
        val attack: IntArray,
        val attackPvn: IntArray? = null,
        val block: Int? = null,
    )

    private fun all(seq: Int) = intArrayOf(seq, seq, seq, seq)

    /**
     * The classic OSRS sequences, imported with their OSRS frames on the player rig (batch osrsweaponseq) instead of relying on the
     * same-numbered 667 sequence (RuneLite gameval names).
     */
    const val HUMAN_SPEAR_SPIKE = OsrsSeq.HUMAN_SPEAR_SPIKE
    const val HUMAN_SCYTHE_SWEEP = OsrsSeq.HUMAN_SCYTHE_SWEEP
    const val HUMAN_SWORD_STAB = OsrsSeq.HUMAN_SWORD_STAB
    const val HUMAN_SWORD_DEF = OsrsSeq.HUMAN_SWORD_DEF
    const val HUMAN_SWORD_SLASH = OsrsSeq.HUMAN_SWORD_SLASH
    const val HUMAN_SWORD_LUNGE = OsrsSeq.HUMAN_SWORD_LUNGE

    val OSRS_GODSWORDS =
        intArrayOf(
            Items.ANCIENT_GODSWORD, Items.ARMADYL_GODSWORD_OR, Items.BANDOS_GODSWORD_OR, Items.SARADOMIN_GODSWORD_OR, Items.ZAMORAK_GODSWORD_OR,
            // DONATOR-WAPENS-CHECK 09: The dogsword (DMM, OSRS 33038) = Wiki '2h Sword', the godsword styles.
            Dogsword.ITEM,
        )

    /** The four imported Dark bow colours (OSRS 12765-12768). */
    val DARK_BOWS = intArrayOf(23801, 23802, 23803, 23804)
    val NIGHTMARE_STAVES =
        intArrayOf(Items.NIGHTMARE_STAFF, Items.HARMONISED_NIGHTMARE_STAFF, Items.VOLATILE_NIGHTMARE_STAFF, Items.ELDRITCH_NIGHTMARE_STAFF)

    private val looks = mutableMapOf<Int, Look>()

    fun register(
        look: Look,
        vararg items: Int,
    ) = items.forEach { looks[it] = look }

    init {
        // Abyssal dagger: Stab / Lunge / Slash / Block -> lunge, lunge, hack, lunge; own block.
        register(
            Look(
                intArrayOf(OsrsSeq.ABYSSAL_DAGGER_LUNGE, OsrsSeq.ABYSSAL_DAGGER_LUNGE, OsrsSeq.ABYSSAL_DAGGER_HACK, OsrsSeq.ABYSSAL_DAGGER_LUNGE),
                block = OsrsSeq.ABYSSAL_DAGGER_BLOCK,
            ),
            *AbyssalDagger.IDS,
        )
        register(
            Look(all(OsrsSeq.BALLISTA_ATTACK), attackPvn = all(OsrsSeq.BALLISTA_ATTACK_PVN), block = OsrsSeq.BALLISTA_DEFEND),
            Items.HEAVY_BALLISTA,
            Items.HEAVY_BALLISTA_OR,
            Items.LIGHT_BALLISTA,
        )
        register(Look(all(OsrsSeq.SNAKEBOSS_BLOWPIPE_ATTACK)), Items.TOXIC_BLOWPIPE)
        register(Look(all(OsrsSeq.SNAKEBOSS_BLOWPIPE_ATTACK_ORNAMENT)), Items.BLAZING_BLOWPIPE)
        register(Look(all(OsrsSeq.CAMPHOR_BLOWPIPE_ATTACK)), Items.CAMPHOR_BLOWPIPE)
        register(Look(all(OsrsSeq.IRONWOOD_BLOWPIPE_ATTACK)), Items.IRONWOOD_BLOWPIPE)
        register(Look(all(OsrsSeq.ROSEWOOD_BLOWPIPE_ATTACK)), Items.ROSEWOOD_BLOWPIPE)
        // Dragon hunter lance: Lunge / Swipe / Pound / Block.
        register(
            Look(
                intArrayOf(
                    OsrsSeq.HUMAN_DHUNTER_LANCE_ATTACK,
                    OsrsSeq.HUMAN_DHUNTER_LANCE_SLASH,
                    OsrsSeq.HUMAN_DHUNTER_LANCE_CRUSH,
                    OsrsSeq.HUMAN_DHUNTER_LANCE_ATTACK,
                ),
            ),
            Items.DRAGON_HUNTER_LANCE,
        )
        register(Look(all(OsrsSeq.PMOON_MACUAHUITL_CRUSH)), Items.DUAL_MACUAHUITL)
        register(Look(all(OsrsSeq.HUMAN_DRAGON_KNIFE), block = OsrsSeq.OSRS_DEFEND_RANGED), Items.DRAGON_KNIFE)
        register(
            Look(all(OsrsSeq.HUMAN_DRAGON_KNIFE_P), block = OsrsSeq.OSRS_DEFEND_RANGED),
            Items.DRAGON_KNIFE_P, Items.DRAGON_KNIFE_P_PLUS, Items.DRAGON_KNIFE_P_PLUS_PLUS,
        )
        register(Look(all(OsrsSeq.ZCB_ATTACK), attackPvn = all(OsrsSeq.ZCB_ATTACK_PVN), block = OsrsSeq.OSRS_DEFEND_RANGED), Items.ZARYTE_CROSSBOW)
        register(Look(all(OsrsSeq.VENATOR_BOW_SHOOT), block = OsrsSeq.OSRS_DEFEND_RANGED), Items.VENATOR_BOW)
        register(Look(all(OsrsSeq.HUMAN_ATLATL_ATTACK_RANGED_01)), Items.ECLIPSE_ATLATL)
        register(Look(all(OsrsSeq.HUMAN_GLAIVE_RALOS01_CHARGED_THROW)), Items.TONALZTICS_OF_RALOS)
        register(Look(all(OsrsSeq.HUMAN_GLAIVE_RALOS01_UNCHARGED_THROW)), Items.TONALZTICS_OF_RALOS_UNCHARGED)
        // Imported godswords and the gilded 2h sword: Chop / Slash / Smash / Block. The RuneLite combat-logger observes exactly three
        // godsword attack sequences - DH_SWORD_UPDATE_SLASH, _SMASH and _BLOCK (the Block style swings the "block" sequence);
        // _DEFEND is the block animation (Zenyte-lineage table: blockAnimation 7056).
        register(
            Look(
                intArrayOf(OsrsSeq.DH_SWORD_UPDATE_SLASH, OsrsSeq.DH_SWORD_UPDATE_SLASH, OsrsSeq.DH_SWORD_UPDATE_SMASH, OsrsSeq.DH_SWORD_UPDATE_BLOCK),
                block = OsrsSeq.DH_SWORD_UPDATE_DEFEND,
            ),
            *OSRS_GODSWORDS,
        )
        register(Look(all(OsrsSeq.HUMAN_NIGHTMARE_STAFF_CRUSH), block = OsrsSeq.OSRS_DEFEND_STAFF), *NIGHTMARE_STAVES)
        // Blue moon spear (combat-logger: HUMAN_ZAMORAKSPEAR_STAB / _SLASH / _LUNGE; "LUNGE" is the spear class's crush): Lunge / Swipe /
        // Pound / Block.
        register(
            Look(
                intArrayOf(OsrsSeq.HUMAN_ZAMORAKSPEAR_STAB, OsrsSeq.HUMAN_ZAMORAKSPEAR_SLASH, OsrsSeq.HUMAN_ZAMORAKSPEAR_LUNGE, OsrsSeq.HUMAN_ZAMORAKSPEAR_STAB),
                block = OsrsSeq.HUMAN_ZAMORAKSPEAR_BLOCK,
            ),
            Items.BLUE_MOON_SPEAR,
        )
        // Noxious halberd: Jab / Swipe / Fend = the OSRS halberd pair HUMAN_SPEAR_SPIKE 428 / HUMAN_SCYTHE_SWEEP 440 - the RuneLite
        // combat-logger's observed attack table lists exactly those two for ItemID.NOXIOUS_HALBERD, and the Zenyte-lineage table agrees.
        // Both sequences exist under the same id in 667 (the 667 halberd class plays 438 for the jab, which is what looked wrong).
        // "Virulence" is the NAME OF ITS SPECIAL: HUMAN_HALBERD_VIRULENCE_01-04 are special-attack sequences, not normal attacks (the
        // first build of this table misread them); _02 carries the special's sounds and is what the special plays.
        // Block: the OSRS spear block HUMAN_SPEAR_BLOCK 430 (it had the 667 class block).
        register(
            Look(intArrayOf(HUMAN_SPEAR_SPIKE, HUMAN_SCYTHE_SWEEP, HUMAN_SPEAR_SPIKE, HUMAN_SPEAR_SPIKE), block = OsrsSeq.HUMAN_SPEAR_BLOCK),
            Items.NOXIOUS_HALBERD,
        )

        // Owner 2026-09-24: "Toxic Staff en een aantal andere wapens hebben nog bij een whack de 667 attack animatie ... FIX alle OSRS
        // GEPORTE WEAPONS". Root cause: an imported weapon without its own row fell back to the 667 weapon class, and the 667 slash-sword
        // and Staff-of-light classes animate with RS HD sequences (15071 / 15072 / 15074 / 12806) that OSRS never had. OSRS plays the
        // classic sequences, which carry the same ids and frames in the 667 cache (RuneLite gameval names below).
        // Slash swords (OSRS Wiki weapon category "Slash sword": Chop / Slash / Lunge / Block = slash, slash, stab, slash): HUMAN_SWORD_SLASH
        // 390, HUMAN_SWORD_STAB 386, block HUMAN_SWORD_DEF 388 (RuneLite combat-logger: 390 "Slash", 386 "Stab"; xrsps weapon table agrees).
        register(
            Look(intArrayOf(HUMAN_SWORD_SLASH, HUMAN_SWORD_SLASH, HUMAN_SWORD_STAB, HUMAN_SWORD_SLASH), block = HUMAN_SWORD_DEF),
            Items.THIRDAGE_LONGSWORD, Items.GILDED_SCIMITAR, Items.KATANA, Items.DRAGON_SCIMITAR_OR, Items.ARCLIGHT, Items.ARCLIGHT_INACTIVE,
            Items.EMBERLIGHT, Items.VOIDWAKER, Items.RUNE_SCIMITAR_GUTHIX, Items.RUNE_SCIMITAR_SARADOMIN, Items.RUNE_SCIMITAR_ZAMORAK,
            // Claude 18-11 (DMM2 weapon-look round: block fell back to the HD 15074): OSRS Wiki Thunder khopesh 'combatstyle = Slash Sword'.
            Items.DMM2_THUNDER_KHOPESH_OSRS_33041,
        )
        // Stab sword (OSRS Wiki "Belle's folly": Accurate stab / Lunge stab / Slash / Block stab). Owner 2026-09-29 ("a weird lunge
        // attack"): the wiki says "the attack animation for Belle's folly is identical to the Ghrazi rapier" - the rapier set is stab
        // 8145 GHRAZI_RAPIER_ATTACK, slash 390 HUMAN_SWORD_SLASH, defence 4177 (gameval + LostCity port manifest of OSRS obj 22324).
        // Revenant chainmaces (gameval WILD_CAVE_CHAINMACE_*): mace styles Pound / Pummel (crush), Spike (stab), Block (crush) -
        // crush 245, stab 246, defend 7200 (batch revseq).
        register(
            Look(
                intArrayOf(
                    OsrsSeq.WILD_CAVE_CHAINMACE_CRUSH, OsrsSeq.WILD_CAVE_CHAINMACE_CRUSH, OsrsSeq.WILD_CAVE_CHAINMACE_STAB, OsrsSeq.WILD_CAVE_CHAINMACE_CRUSH,
                ),
                block = OsrsSeq.WILD_CAVE_CHAINMACE_DEFEND,
            ),
            Items.VIGGORAS_CHAINMACE, Items.VIGGORAS_CHAINMACE_U, Items.URSINE_CHAINMACE, Items.URSINE_CHAINMACE_U,
        )
        register(
            Look(
                intArrayOf(OsrsSeq.GHRAZI_RAPIER_ATTACK, OsrsSeq.GHRAZI_RAPIER_ATTACK, HUMAN_SWORD_SLASH, OsrsSeq.GHRAZI_RAPIER_ATTACK),
                block = OsrsSeq.WARGUILD_PARRY_DEFEND,
            ),
            Items.BELLES_FOLLY,
        )
        // Bladed staves (Staff of the dead, Toxic staff, Staff of balance): every melee style swings HUMAN_SCYTHE_SWEEP 440 (per-item OSRS
        // table of the Glabay OSRS server, attack_animations.json: 11791 / 12902 / 12904 -> 440). Block: no source names it (SOURCE_GAP),
        // so the class block stays.
        register(
            Look(all(HUMAN_SCYTHE_SWEEP), block = OsrsSeq.OSRS_DEFEND_STAFF),
            Items.STAFF_OF_THE_DEAD, Items.TOXIC_STAFF_UNCHARGED, Items.TOXIC_STAFF_OF_THE_DEAD, Items.STAFF_OF_BALANCE,
        )
        // Staves (Bash / Pound / Focus): HUMAN_AXE_CHOP 393 - RuneLite combat-logger, observed in OSRS: "HUMAN_AXE_CHOP, // Staff bash".
        // (The xrsps table says 419 HUMAN_STAFFORB_PUMMEL; the combat-logger is the in-game observation, so it wins.)
        register(
            Look(all(OsrsSeq.HUMAN_AXE_CHOP), block = OsrsSeq.OSRS_DEFEND_STAFF),
            Items.TRIDENT_OF_THE_SEAS, Items.TRIDENT_OF_THE_SEAS_FULL, Items.UNCHARGED_TRIDENT, Items.TRIDENT_OF_THE_SWAMP,
            Items.UNCHARGED_TOXIC_TRIDENT, Items.TRIDENT_OF_THE_SEAS_E, Items.UNCHARGED_TRIDENT_E, Items.TRIDENT_OF_THE_SWAMP_E,
            Items.UNCHARGED_TOXIC_TRIDENT_E, Items.THAMMARONS_SCEPTRE, Items.THAMMARONS_SCEPTRE_U, Items.THAMMARONS_SCEPTRE_A, Items.THAMMARONS_SCEPTRE_AU,
            Items.ACCURSED_SCEPTRE, Items.ACCURSED_SCEPTRE_U, Items.ACCURSED_SCEPTRE_A, Items.ACCURSED_SCEPTRE_AU, Items.SANGUINESTI_STAFF, Items.SANGUINESTI_STAFF_UNCHARGED, OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF, OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF_UNCHARGED, OsrsRaidUpgrades.EYE_OF_AYAK, OsrsRaidUpgrades.EYE_OF_AYAK_UNCHARGED, Items.MYSTIC_SMOKE_STAFF,
            Items.ANCIENT_SCEPTRE, Items.ANCIENT_SCEPTRE_L, Items.BLOOD_ANCIENT_SCEPTRE, Items.ICE_ANCIENT_SCEPTRE, Items.SMOKE_ANCIENT_SCEPTRE,
            Items.SHADOW_ANCIENT_SCEPTRE, Items.BLOOD_ANCIENT_SCEPTRE_L, Items.ICE_ANCIENT_SCEPTRE_L, Items.SMOKE_ANCIENT_SCEPTRE_L,
            Items.SHADOW_ANCIENT_SCEPTRE_L, Items.PURGING_STAFF, Items.SMOKE_BATTLESTAFF, Items.MIST_BATTLESTAFF, Items.MYSTIC_MIST_STAFF,
            Items.DUST_BATTLESTAFF, Items.MYSTIC_DUST_STAFF, Items.LAVA_BATTLESTAFF_OR, Items.STEAM_BATTLESTAFF_OR, Items.MYSTIC_STEAM_STAFF_OR,
            Items.SLAYERS_STAFF_E, 26288, 26292, // Bryophyta's staff (uncharged / charged): a battlestaff
        )
        // Wands: HUMAN_STAFF_PUMMEL 414 - combat-logger "Wand melee auto"; the Glabay per-item table agrees (21006 Kodai, 12422 3rd age wand).
        register(Look(all(OsrsSeq.HUMAN_STAFF_PUMMEL), block = OsrsSeq.OSRS_DEFEND_WAND), Items.KODAI_WAND, Items.THIRDAGE_WAND, Items.DRAGON_HUNTER_WAND)
        // Thrown: against players OSRS plays the classic throw (darts II_HUMAN_DART_THROW 6600, thrownaxes HUMAN_STAKE2 929, same ids in
        // 667), against npcs the _PVN versions (combat-logger: "II_HUMAN_DART_THROW_PVN, // Dart throw", "HUMAN_STAKE2_PVN, // Rune knife,
        // thrownaxe").
        // Every dart, not only the imported ones: the 667 copy of seq 6600 has no replay mode (default RESTART_LOOP) and lasts exactly
        // 2 ticks, so a rapid 2-tick throw arriving while the last one was still on its final frame did not restart - the dart flew
        // without a throw (owner 2026-09-25, dragon darts). The OSRS copies (15801 / 15791) carry replay mode 1 and restart.
        register(
            Look(all(OsrsSeq.II_HUMAN_DART_THROW), attackPvn = all(OsrsSeq.II_HUMAN_DART_THROW_PVN), block = OsrsSeq.OSRS_DEFEND_RANGED),
            *gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Darts.DARTS.toIntArray(),
        )
        register(Look(all(OsrsSeq.HUMAN_STAKE2), attackPvn = all(OsrsSeq.HUMAN_STAKE2_PVN), block = OsrsSeq.OSRS_DEFEND_RANGED), Items.DRAGON_THROWNAXE)
        // Chinchompas: HUMAN_CHINCHOMPA_ATTACK 2779, against npcs _PVN 7618 (combat-logger "HUMAN_CHINCHOMPA_ATTACK_PVN, // Chinchompa").
        register(
            Look(all(OsrsSeq.HUMAN_CHINCHOMPA_ATTACK), attackPvn = all(OsrsSeq.HUMAN_CHINCHOMPA_ATTACK_PVN), block = OsrsSeq.OSRS_DEFEND_CHINCHOMPA),
            Items.BLACK_CHINCHOMPA,
        )
        // Axes (Chop / Hack slash, Smash crush, Block slash): HUMAN_AXE_HACK 395 "Axe", HUMAN_BLUNT_POUND 401 "Crush" (combat-logger).
        register(
            Look(intArrayOf(OsrsSeq.HUMAN_AXE_HACK, OsrsSeq.HUMAN_AXE_HACK, OsrsSeq.HUMAN_BLUNT_POUND, OsrsSeq.HUMAN_AXE_HACK), block = OsrsSeq.OSRS_DEFEND_AXE),
            Items.THIRDAGE_AXE, Items.GILDED_AXE,
        )
        // Pickaxes: HUMAN_BLUNT_SPIKE 400 (combat-logger "Pickaxe smash"; xrsps: pickaxe spike 400).
        register(
            Look(all(OsrsSeq.HUMAN_BLUNT_SPIKE), block = OsrsSeq.OSRS_DEFEND_AXE),
            Items.THIRDAGE_PICKAXE, Items.GILDED_PICKAXE, Items.DRAGON_PICKAXE_OR, Items.DRAGON_PICKAXE_OR_UPGRADED,
        )
        // Blunt weapons (Pound / Pummel / Block, all crush): HUMAN_BLUNT_POUND 401 (combat-logger "Crush, DWH"; Glabay 13576 -> 401).
        register(Look(all(OsrsSeq.HUMAN_BLUNT_POUND), block = OsrsSeq.OSRS_DEFEND_BLUNT), Items.DRAGON_WARHAMMER, Items.DRAGON_CANE, 26284) // 26284 = Hill giant club (ADAPTED: blunt class)
        // Gilded spade: the RuneLite replacer sets put it with the 2h swords; the combat-logger / Glabay tables with the blunt weapons.
        // Kept blunt (the two observations disagree, see OsrsWeaponLooksObservedTests).
        register(Look(all(OsrsSeq.HUMAN_BLUNT_POUND)), Items.GILDED_SPADE)
        // WAPENS-ZONDER-STIJL (nachtrun 05-12): the clue-reward weapons got their class (WeaponStyleParamTool, OSRS Wiki 'combatstyle');
        // their look is the CLASS look of this file (no per-item observation found - same rule as the Dragon cane / Gilded spade rows):
        // Pickaxe -> pickaxe row; Spiked canes + Blunt -> blunt pound; Polestaff banners + Staff of Bob the Cat -> staff bash;
        // Stab Sword (Dual sai) -> sword stab / slash; Rain bow -> bow.
        register(Look(all(OsrsSeq.HUMAN_BLUNT_SPIKE), block = OsrsSeq.OSRS_DEFEND_AXE), 25150)
        register(
            Look(all(OsrsSeq.HUMAN_BLUNT_POUND), block = OsrsSeq.OSRS_DEFEND_BLUNT),
            25212, 25214, 25216, 25280, 25284, 25340, 25414,
            // OSRS-WEAPONLOOKS-31 rest (05-12): Soulflame horn (items.yml weapon_type 8 mace) -> blunt
            25493,
        )
        // Per-item OSRS observations (RuneLite weapon-animation-replacer, OsrsWeaponLooksObservedTests) win over the class look:
        // Heavy casket = ATTACKING_CASKET 7275 / BLOCKING_CASKET 7276; Large spade = the 2h/godsword slash 7045 + smash 7054, defend
        // 7056; Clueless scroll = 2h chop 406; banners = HUMAN_BANNER_SPIKE 1428 / HUMAN_BANNER_BLOCK 1429 (the Western banners are
        // banners too); Staff of Bob the Cat = HUMAN_STAFFORB_PUMMEL 419.
        register(Look(all(OsrsSeq.ATTACKING_CASKET), block = OsrsSeq.BLOCKING_CASKET), 25299)
        register(
            Look(
                intArrayOf(OsrsSeq.DH_SWORD_UPDATE_SLASH, OsrsSeq.DH_SWORD_UPDATE_SLASH, OsrsSeq.DH_SWORD_UPDATE_SMASH, OsrsSeq.DH_SWORD_UPDATE_SMASH),
                block = OsrsSeq.DH_SWORD_UPDATE_DEFEND,
            ),
            25300,
        )
        register(Look(all(OsrsSeq.HUMAN_DHSWORD_CHOP), block = OsrsSeq.OSRS_DEFEND_BLUNT), 25344)
        register(
            Look(all(OsrsSeq.HUMAN_BANNER_SPIKE), block = OsrsSeq.HUMAN_BANNER_BLOCK),
            25345, 25347, 25349, 25351, 25353, 25709, 25710, 25711, 25712,
            // N276/03 (07-12): Castle Wars Saradomin banner 25755 (OSRS 11891) and Zamorak banner 25756 (OSRS 11892) - banners too.
            25755, 25756,
        )
        register(Look(all(OsrsSeq.HUMAN_STAFFORB_PUMMEL), block = OsrsSeq.OSRS_DEFEND_STAFF), 25416)
        // + Twinflame staff 25494 (staff bash, the staff class look)
        register(Look(all(OsrsSeq.HUMAN_AXE_CHOP), block = OsrsSeq.OSRS_DEFEND_STAFF), 25494)
        // + Wilderness sword 1-4 25480-25483 and Amy's saw 25702 (items.yml weapon_type 5, the stab-sword class)
        register(
            Look(intArrayOf(OsrsSeq.HUMAN_SWORD_STAB, OsrsSeq.HUMAN_SWORD_STAB, HUMAN_SWORD_SLASH, OsrsSeq.HUMAN_SWORD_STAB), block = HUMAN_SWORD_DEF),
            25394, 25480, 25481, 25482, 25483, 25702,
        )
        register(Look(all(OsrsSeq.HUMAN_BOW), block = OsrsSeq.OSRS_DEFEND_RANGED), 25412)
        // Granite maul: SLAYER_GRANITE_MAUL_ATTACK 1665 (combat-logger "Granite maul").
        // UITERLIJK-667 (owner 28-12-2026: "granite maul blijft osrs ook de attack animatie en spec animatie osrs"): the plain maul as well, and the
        // OSRS block (SLAYER_GRANITE_MAUL_DEFEND 1666).
        register(
            Look(all(OsrsSeq.SLAYER_GRANITE_MAUL_ATTACK), block = OsrsSeq.SLAYER_GRANITE_MAUL_DEFEND),
            Items.GRANITE_MAUL, Items.GRANITE_MAUL_ORNATE_HANDLE,
        )
        // Spears (Lunge stab / Swipe slash / Pound crush / Block stab): HUMAN_SPEAR_SPIKE 428 "Spear stab", HUMAN_SCYTHE_SWEEP 440
        // "Spear slash", HUMAN_SPEAR_LUNGE 429 "Spear crush" (combat-logger).
        register(
            Look(intArrayOf(HUMAN_SPEAR_SPIKE, HUMAN_SCYTHE_SWEEP, OsrsSeq.HUMAN_SPEAR_LUNGE, HUMAN_SPEAR_SPIKE), block = OsrsSeq.OSRS_DEFEND_SPEAR),
            Items.GILDED_SPEAR, Items.GILDED_HASTA,
        )
        // Two-handed swords (Chop / Slash slash, Smash crush, Block slash): HUMAN_DHSWORD_SLASH 407 "2h slash", HUMAN_DHSWORD_CHOP 406
        // "2h crush" (combat-logger).
        register(
            Look(
                intArrayOf(OsrsSeq.HUMAN_DHSWORD_SLASH, OsrsSeq.HUMAN_DHSWORD_SLASH, OsrsSeq.HUMAN_DHSWORD_CHOP, OsrsSeq.HUMAN_DHSWORD_SLASH),
                block = OsrsSeq.OSRS_DEFEND_2H,
            ),
            Items.GILDED_2H_SWORD,
        )
        // Colossal blade: the Barrelchest anchor's player animations - BRAIN_PLAYER_ANCHOR_ATTACK 5865 on every style, _DEFEND 5866
        // (same ids in the 667 cache, the anchor's own attack; see OsrsItemImportTool owner0929).
        // N34: the RuneLite replacer set "Colossal Blade" attacks 7516 / defends 7517 (the elder maul pair, not the anchor's 5865 / 5866);
        // the DPS-helper plugin counts the blade's attacks by 7516 too.
        register(Look(all(OsrsSeq.ELDER_MAUL_ATTACK), block = OsrsSeq.ELDER_MAUL_DEFEND), Items.COLOSSAL_BLADE)
        // Claws (Chop / Slash slash, Lunge stab, Block slash): slash HUMAN_AXE_CHOP 393 (combat-logger lists the dragon claws under 393),
        // stab D_CLAWS_PUNCH 1067 ("Claw stab").
        register(
            Look(intArrayOf(OsrsSeq.HUMAN_AXE_CHOP, OsrsSeq.HUMAN_AXE_CHOP, OsrsSeq.D_CLAWS_PUNCH, OsrsSeq.HUMAN_AXE_CHOP)),
            Items.BURNING_CLAWS,
        )
        // Imported whips: SLAYER_ABYSSAL_WHIP_ATTACK 1658 / _DEFEND 1659 as OSRS frames.
        register(
            Look(all(OsrsSeq.SLAYER_ABYSSAL_WHIP_ATTACK), block = OsrsSeq.SLAYER_ABYSSAL_WHIP_DEFEND),
            Items.FROZEN_ABYSSAL_WHIP, Items.VOLCANIC_ABYSSAL_WHIP,
        )
        // Bows and crossbows without their own sequence: HUMAN_BOW 426 "Bow"; crossbows XBOWS_HUMAN_FIRE_AND_RELOAD 4230 (PVN below).
        register(
            Look(all(OsrsSeq.HUMAN_BOW), block = OsrsSeq.OSRS_DEFEND_RANGED),
            Items.TWISTED_BOW, Items.BOW_OF_FAERDHINEN, Items.BOW_OF_FAERDHINEN_INACTIVE, Items.BOW_OF_FAERDHINEN_C, Items.MAGIC_SHORTBOW_I,
            *CrystalColours.Clan.values().map { it.bow }.filter { it != Items.BOW_OF_FAERDHINEN_C }.toIntArray(),
            Items.CRYSTAL_BOW_OSRS, Items.CRYSTAL_BOW_OSRS_INACTIVE, Items.CRAWS_BOW_U, Items.CRAWS_BOW, Items.WEBWEAVER_BOW_U, Items.WEBWEAVER_BOW,
            Items.VENATOR_BOW_UNCHARGED, Items.SCORCHING_BOW, Items.THIRDAGE_BOW, *DARK_BOWS,
        )
        register(
            Look(all(OsrsSeq.XBOWS_HUMAN_FIRE_AND_RELOAD), attackPvn = all(OsrsSeq.XBOWS_HUMAN_FIRE_AND_RELOAD_PVN), block = OsrsSeq.OSRS_DEFEND_RANGED),
            Items.ARMADYL_CROSSBOW, Items.DRAGON_CROSSBOW, Items.DRAGON_HUNTER_CROSSBOW, Items.HUNTERS_SUNLIGHT_CROSSBOW,
        )
    }

    init {
        // OSRS-ONTBREKEND-2012/01 ([OsrsMeleeWeapons]). Source per weapon: the RuneLite weapon-animation-replacer poseanim sets
        // (test resource osrs/weapon-animation-replacer-data.json: stab / slash / crush / special / defend as observed in OSRS) and
        // RuneLite gameval AnimationID; the attack-style order is the OSRS Wiki weapon category of each weapon.
        val w = OsrsMeleeWeapons
        // Saradomin sword set (= the godsword DH_SWORD_UPDATE sequences 7045 / 7054 / 7055, defend 7056): Chop / Slash / Smash / Block.
        register(
            Look(
                intArrayOf(OsrsSeq.DH_SWORD_UPDATE_SLASH, OsrsSeq.DH_SWORD_UPDATE_SLASH, OsrsSeq.DH_SWORD_UPDATE_SMASH, OsrsSeq.DH_SWORD_UPDATE_BLOCK),
                block = OsrsSeq.DH_SWORD_UPDATE_DEFEND,
            ),
            w.SARAS_BLESSED_SWORD_FULL, w.SARADOMINS_BLESSED_SWORD,
        )
        // Ghrazi rapier set: stab 8145, slash 390, defend 388 (Stab sword: Stab / Lunge / Slash / Block).
        register(
            Look(intArrayOf(OsrsSeq.GHRAZI_RAPIER_ATTACK, OsrsSeq.GHRAZI_RAPIER_ATTACK, HUMAN_SWORD_SLASH, OsrsSeq.GHRAZI_RAPIER_ATTACK), block = HUMAN_SWORD_DEF),
            w.GHRAZI_RAPIER, w.HOLY_GHRAZI_RAPIER,
        )
        // Scythe of Vitur set: slash = crush = SCYTHE_OF_VITUR_ATTACK 8056 (every style); no own defend -> the banner/scythe block 1429.
        register(
            Look(all(OsrsMeleeWeapons.SCYTHE_OF_VITUR_ATTACK), block = OsrsSeq.HUMAN_BANNER_BLOCK),
            *OsrsMeleeWeapons.SCYTHE_UNCHARGED_FOR.flatMap { listOf(it.key, it.value) }.toIntArray(),
        )
        // "Dragon longsword/Saeldor" set: stab 386, slash 390, defend 388 (Slash sword / longsword: Chop / Slash / Lunge / Block).
        // Vesta's blighted longsword, Granite longsword and the Arkan blade are longswords / slash swords with the same set.
        register(
            Look(intArrayOf(HUMAN_SWORD_SLASH, HUMAN_SWORD_SLASH, HUMAN_SWORD_STAB, HUMAN_SWORD_SLASH), block = HUMAN_SWORD_DEF),
            w.BLADE_OF_SAELDOR, w.BLADE_OF_SAELDOR_INACTIVE, *w.BLADE_OF_SAELDOR_C.toIntArray(), w.VESTAS_BLIGHTED_LONGSWORD,
            w.GRANITE_LONGSWORD, w.ARKAN_BLADE,
        )
        // Dragon sword set: stab 386, slash 390, defend 388 (Stab sword: Stab / Lunge / Slash / Block).
        register(
            Look(intArrayOf(HUMAN_SWORD_STAB, HUMAN_SWORD_STAB, HUMAN_SWORD_SLASH, HUMAN_SWORD_STAB), block = HUMAN_SWORD_DEF),
            w.DRAGON_SWORD,
        )
        // Abyssal bludgeon set: crush 3298 on every style, defend SLAYER_GRANITE_MAUL_DEFEND 1666.
        register(Look(all(OsrsSeq.ABYSSAL_BLUDGEON_CRUSH), block = OsrsSeq.SLAYER_GRANITE_MAUL_DEFEND), w.ABYSSAL_BLUDGEON)
        // Zamorakian hasta set: stab 381, slash 440, crush 393, defend 420 (Spear: Lunge / Swipe / Pound / Block).
        register(
            Look(intArrayOf(381, HUMAN_SCYTHE_SWEEP, OsrsSeq.HUMAN_AXE_CHOP, 381), block = OsrsSeq.OSRS_DEFEND_STAFF),
            w.ZAMORAKIAN_HASTA,
        )
        // "Spear" set (dragon hasta, keris): stab 381, slash 380, crush 382, defend 383 - the classic ids, the same in both caches.
        register(
            Look(intArrayOf(381, 380, 382, 381), block = OsrsSeq.OSRS_DEFEND_SPEAR),
            *w.DRAGON_HASTAS, w.SUNLIGHT_SPEAR, w.SUNSPEAR,
        )
        // Harpoons (OSRS Wiki combat style "Stab Sword": Stab / Lunge stab, Slash, Block stab), the stab sword set.
        // Local ids: dragon, crystal (+ inactive), infernal (+ uncharged) harpoon.
        register(
            Look(intArrayOf(HUMAN_SWORD_STAB, HUMAN_SWORD_STAB, HUMAN_SWORD_SLASH, HUMAN_SWORD_STAB), block = HUMAN_SWORD_DEF),
            gg.rsmod.plugins.content.areas.kourend.KourendItems.DRAGON_HARPOON,
            gg.rsmod.plugins.content.skills.fishing.FishingItems.CRYSTAL_HARPOON,
            gg.rsmod.plugins.content.skills.fishing.FishingItems.CRYSTAL_HARPOON_INACTIVE,
            gg.rsmod.plugins.content.skills.fishing.FishingItems.INFERNAL_HARPOON,
            gg.rsmod.plugins.content.skills.fishing.FishingItems.INFERNAL_HARPOON_UNCHARGED,
        )
        // Sarachnis cudgel (Wiki combat style "Spiked": Pound / Pummel crush, Spike stab, Block crush): classic mace sequences 401 / 400.
        register(
            Look(
                intArrayOf(OsrsSeq.HUMAN_BLUNT_POUND, OsrsSeq.HUMAN_BLUNT_POUND, OsrsSeq.HUMAN_BLUNT_SPIKE, OsrsSeq.HUMAN_BLUNT_POUND),
                block = OsrsSeq.OSRS_DEFEND_BLUNT,
            ),
            gg.rsmod.plugins.content.areas.kourend.KourendItems.SARACHNIS_CUDGEL,
        )
        // "Dragon mace" set (granite hammer): crush HUMAN_BLUNT_POUND 401, defend 403 (Blunt: Pound / Pummel / Block, all crush).
        // Glacial temotli (weapon type blunt, no own sequence in any source): the same blunt set.
        register(Look(all(OsrsSeq.HUMAN_BLUNT_POUND), block = OsrsSeq.OSRS_DEFEND_BLUNT), w.GRANITE_HAMMER, w.GLACIAL_TEMOTLI)
        // Halberd set (as the Noxious halberd): Jab 428 / Swipe 440 / Fend 428.
        register(Look(intArrayOf(HUMAN_SPEAR_SPIKE, HUMAN_SCYTHE_SWEEP, HUMAN_SPEAR_SPIKE, HUMAN_SPEAR_SPIKE)), w.CRYSTAL_HALBERD, w.CRYSTAL_HALBERD_INACTIVE)
        // Soulreaper axe: HUMAN_2H_AXE_ATTACK 10602 on every style, HUMAN_2H_AXE_DEFEND 10603.
        register(Look(all(OsrsSeq.HUMAN_2H_AXE_ATTACK), block = OsrsSeq.HUMAN_2H_AXE_DEFEND), w.SOULREAPER_AXE)
        // Leaf-bladed battleaxe set: slash 7004, crush BATTLEAXE_CRUSH 3852, defend 397 (Axe: Chop / Hack / Smash / Block).
        register(
            Look(
                intArrayOf(OsrsSeq.GODWARS_GODSWORD_ZAMORAK_PLAYER, OsrsSeq.GODWARS_GODSWORD_ZAMORAK_PLAYER, OsrsSeq.BATTLEAXE_CRUSH, OsrsSeq.GODWARS_GODSWORD_ZAMORAK_PLAYER),
                block = OsrsSeq.OSRS_DEFEND_AXE,
            ),
            w.LEAF_BLADED_BATTLEAXE,
        )
        // Tecpatls: TECPATL_STAB 12342 on the stab styles, the sword slash on Slash; the infernal tecpatl its own attack 13763.
        register(Look(intArrayOf(OsrsSeq.TECPATL_STAB, OsrsSeq.TECPATL_STAB, HUMAN_SWORD_SLASH, OsrsSeq.TECPATL_STAB), block = HUMAN_SWORD_DEF), w.EARTHBOUND_TECPATL)
        register(Look(all(OsrsSeq.HUMAN_INFERNAL_TECPATL_ATTACK), block = HUMAN_SWORD_DEF), w.INFERNAL_TECPATL)
        // Sulphur blades: SULPHUR_BLADE_SLASH 10990.
        register(Look(all(OsrsSeq.SULPHUR_BLADE_SLASH), block = HUMAN_SWORD_DEF), w.SULPHUR_BLADES)
    }

    /** Every imported OSRS weapon with its own OSRS look (guard: `OsrsWeaponLooksTests`). */
    val COVERED: Set<Int> get() = looks.keys + fangIds + lateLooks.keys

    /** Osmumten's fang: only the stab styles have their own sequence; Slash keeps the sword slash (combat-logger: HUMAN_SWORD_SLASH). */
    private val fangStab = OsrsSeq.HUMAN_OSMUMTENS_FANG

    /**
     * N630 (17-11, class of N629: imported weapons without a row fell back to 667 HD sequences): raid imports have no Items constant,
     * their local ids come from the raid id tables (data/cfg/toa|cox/ids.tsv), resolved on first use.
     *  - Osmumten's fang (or) = OSRS 27246 (ToA): the fang's own rules (HUMAN_OSMUMTENS_FANG 9471 on stab, block 4177, stab-sword sounds).
     *  - Elder maul = OSRS 21003 (CoX): HUMAN_ELDER_MAUL_ATTACK 7516 / HUMAN_ELDER_MAUL_BLOCK 7517 (RuneLite gameval; imported as
     *    OsrsSeq.ELDER_MAUL_ATTACK/DEFEND for the Colossal blade).
     */
    private val fangIds: Set<Int> by lazy { setOfNotNull(Items.OSMUMTENS_FANG, gg.rsmod.plugins.content.activity.toa.ToaIds.item(27246)) }
    private val lateLooks: Map<Int, Look> by lazy {
        listOfNotNull(
            gg.rsmod.plugins.content.activity.cox.CoxIds.item(21003)?.let { it to Look(all(OsrsSeq.ELDER_MAUL_ATTACK), block = OsrsSeq.ELDER_MAUL_DEFEND) },
            // Dinh's bulwark = OSRS 21015 (CoX), wiki 'Pummel' (Crush, the only attacking style). OBSERVED in OSRS (RuneLite
            // weapon-animation-replacer set "Dinh's bulwhark", OsrsWeaponLooksObservedTests): crush 7511, special 7512, DEFEND 7517 - the
            // gameval names (_CRUSH 7507 / _BASH 7511 / _BLOCK 7512) suggested otherwise; the in-game observation wins (rule of this file).
            gg.rsmod.plugins.content.activity.cox.CoxIds.item(21015)?.let { id ->
                val crush = gg.rsmod.plugins.content.activity.cox.CoxIds.seq(7511) ?: return@let null
                id to Look(all(crush), block = OsrsSeq.ELDER_MAUL_DEFEND)
            },
            // OSRS-ONTBREKEND-2012/04: Dinh's blazing bulwark = the bulwark's look (recolour).
            gg.rsmod.plugins.content.activity.cox.CoxIds.seq(7511)?.let { crush ->
                OsrsRaidUpgrades.DINHS_BLAZING_BULWARK to Look(all(crush), block = OsrsSeq.ELDER_MAUL_DEFEND)
            },
        ).toMap() + kerisLooks()
    }

    /**
     * N630 Keris partisan + ornaments (ToA ids.tsv: OSRS 25979 / 25981 breaching / 27287 corruption / 27291 the sun / 30891 amascut).
     * OBSERVED in OSRS: RuneLite weapon-animation-replacer set "Spear" lists 25979 - stand 813 (staff stance), ATTACK_STAB HUMAN_DSPEAR_STAB
     * 381, ATTACK_CRUSH HUMAN_DSPEAR_LUNGE 382, DEFEND 383. Partisan styles (wiki): Stab (stab), Lunge (stab), Pound (crush), Block (stab)
     * -> 381 / 381 / 382 / 381 (ids 380-382 are the classic sequences, same id in both caches). The OSRS video (work\keris-video) shows
     * the lunge-shaped two-hold motion (overhead, then level thrust) for both clips.
     */
    private fun kerisLooks(): Map<Int, Look> {
        val look = Look(intArrayOf(381, 381, 382, 381), block = OsrsSeq.OSRS_DEFEND_SPEAR)
        return kerisIds().associateWith { look }
    }

    /** Local ids of the Keris partisan and its 4 ornament variants (ToA id table). */
    fun kerisIds(): List<Int> = listOf(25979, 25981, 27287, 27291, 30891).mapNotNull { gg.rsmod.plugins.content.activity.toa.ToaIds.item(it) }

    fun attackAnimation(
        weaponId: Int,
        styleIndex: Int,
        againstNpc: Boolean,
        stabStyle: Boolean,
    ): Int? {
        if (weaponId in fangIds) return if (stabStyle) fangStab else null
        val look = looks[weaponId] ?: lateLooks[weaponId] ?: return null
        val table = if (againstNpc) look.attackPvn ?: look.attack else look.attack
        return table[styleIndex.coerceIn(0, 3)]
    }

    /** The fang's block: RuneLite replacer set "Osmumten's Fang" DEFEND 4177 (N34). */
    fun blockAnimation(weaponId: Int): Int? = (looks[weaponId] ?: lateLooks[weaponId])?.block ?: OsrsSeq.WARGUILD_PARRY_DEFEND.takeIf { weaponId in fangIds }

    /**
     * The weapon's own OSRS attack sound (Jagex config names, OSRS Wiki "List of sound IDs"), or null for the item's 667 attack audio.
     * The fang plays the stab sword sounds (its own fang sounds belong to the special).
     */
    fun attackSound(
        weaponId: Int,
        attackAnimation: Int,
    ): Int? =
        when (weaponId) {
            Items.DUAL_MACUAHUITL -> OsrsSfx.MACUAHUITL_CRUSH
            // Owner 2026-09-18 "uses special sound for a non special hit": OSRS Wiki sound list - stab plays stabsword_stab 2549,
            // slash stabsword_slash 2548; a_r_osmumtens_fang_sword_stab_01 (9366) is part 2 of the special only.
            in fangIds -> if (attackAnimation == fangStab) gg.rsmod.plugins.api.cfg.Sfx.STABSWORD_STAB else gg.rsmod.plugins.api.cfg.Sfx.STABSWORD_SLASH
            // Owner 2026-09-19 "noxious halberd makes no sound": OSRS Wiki "Noxious halberd" sounds - stab staff_stab 2562, slash
            // scythe_slash 2524 (same ids/names in the 667 sound table). Its sequences 428 / 440 carry no frame sounds.
            Items.NOXIOUS_HALBERD -> if (attackAnimation == HUMAN_SCYTHE_SWEEP) gg.rsmod.plugins.api.cfg.Sfx.SCYTHE_SLASH else gg.rsmod.plugins.api.cfg.Sfx.STAFF_STAB
            // Every whip-class weapon swings the OSRS whip sequence (Animations.WHIP), which has no frame sounds: OSRS "whip" 2720.
            else -> if (attackAnimation == gg.rsmod.plugins.content.combat.Animations.WHIP.slash.id || attackAnimation == OsrsSeq.SLAYER_ABYSSAL_WHIP_ATTACK) gg.rsmod.plugins.api.cfg.Sfx.WHIP else null
        }

    /** OSRS plays XBOWS_HUMAN_FIRE_AND_RELOAD_PVN against npcs for ordinary crossbows. */
    val PVN_CROSSBOWS = setOf(Items.ARMADYL_CROSSBOW, Items.DRAGON_CROSSBOW, Items.DRAGON_HUNTER_CROSSBOW, Items.HUNTERS_SUNLIGHT_CROSSBOW)
}
