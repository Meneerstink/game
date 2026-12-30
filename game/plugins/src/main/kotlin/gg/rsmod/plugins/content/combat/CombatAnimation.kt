package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.Animation
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.CombatStyle
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Darts
import gg.rsmod.plugins.content.combat.strategy.ranged.ammo.Knives
import gg.rsmod.plugins.content.items.osrs.FunnyGear

val FIRST = CombatStyle.FIRST
val SECOND = CombatStyle.SECOND
val THIRD = CombatStyle.THIRD
val FOURTH = CombatStyle.FOURTH

data class style(
    /**
     * Combat Style, CombatStyle.FIRST
     */
    val combatStyle: CombatStyle,
    /**
     *Attack Animation, Animation(id)
     */
    val attackAnimation: Animation,
)

enum class CombatAnimation(
    vararg val combatstyle: style,
    val blockAnimation: Animation = Animation(424),
    val weaponType: WeaponType = WeaponType.NONE,
    val equipType: EquipmentType = EquipmentType.WEAPON,
    val itemIds: List<Int> = emptyList(),
) {
    // DEFAULTS

    UNARMED(
        style(CombatStyle.FIRST, Animations.PUNCH.crush),
        style(CombatStyle.SECOND, Animations.KICK.crush),
        style(CombatStyle.THIRD, Animations.PUNCH.crush),
        blockAnimation = Animations.BLOCK.block,
        weaponType = WeaponType.NONE,
        itemIds = listOf(-1),
    ),

    SHIELD(
        blockAnimation = Animations.SHIELD.block,
        equipType = EquipmentType.SHIELD,
    ),

    WHIP(
        style(CombatStyle.FIRST, Animations.WHIP.slash),
        style(CombatStyle.SECOND, Animations.WHIP.slash),
        style(CombatStyle.THIRD, Animations.WHIP.slash),
        blockAnimation = Animations.WHIP.block,
        weaponType = WeaponType.WHIP,
    ),

    BOW(
        style(CombatStyle.FIRST, Animations.BOW.default),
        style(CombatStyle.SECOND, Animations.BOW.default),
        style(CombatStyle.THIRD, Animations.BOW.default),
        weaponType = WeaponType.BOW,
    ),
    SLING(
        style(CombatStyle.FIRST, Animations.SLING.default),
        style(CombatStyle.SECOND, Animations.SLING.default),
        style(CombatStyle.THIRD, Animations.SLING.default),
        weaponType = WeaponType.SLING,
    ),

    CROSSBOW(
        style(CombatStyle.FIRST, Animations.CROSSBOW.default),
        style(CombatStyle.SECOND, Animations.CROSSBOW.default),
        style(CombatStyle.THIRD, Animations.CROSSBOW.default),
        weaponType = WeaponType.CROSSBOW,
    ),

    STAFF(
        style(CombatStyle.FIRST, Animations.STAFF.crush),
        style(CombatStyle.SECOND, Animations.STAFF.crush),
        style(CombatStyle.THIRD, Animations.STAFF.crush),
        blockAnimation = Animations.STAFF.block,
        weaponType = WeaponType.STAFF,
    ),

    LONGSWORD(
        style(CombatStyle.FIRST, Animations.LONGSWORD.slash),
        style(CombatStyle.SECOND, Animations.LONGSWORD.slash),
        style(CombatStyle.THIRD, Animations.LONGSWORD.stab),
        style(CombatStyle.FOURTH, Animations.LONGSWORD.slash),
        blockAnimation = Animations.LONGSWORD.block,
        weaponType = WeaponType.LONG_SWORD,
        equipType = EquipmentType.WEAPON,
    ),

    DAGGER(
        style(CombatStyle.FIRST, Animations.SHORTSWORD.stab),
        style(CombatStyle.SECOND, Animations.SHORTSWORD.stab),
        style(CombatStyle.THIRD, Animations.SHORTSWORD.slash),
        style(CombatStyle.FOURTH, Animations.SHORTSWORD.stab),
        blockAnimation = Animations.SHORTSWORD.block,
        weaponType = WeaponType.DAGGER,
        equipType = EquipmentType.WEAPON,
    ),

    MACE(
        style(CombatStyle.FIRST, Animations.MACE.crush),
        style(CombatStyle.SECOND, Animations.MACE.crush),
        style(CombatStyle.THIRD, Animations.MACE.stab),
        style(CombatStyle.FOURTH, Animations.MACE.crush),
        blockAnimation = Animations.MACE.block,
        weaponType = WeaponType.MACE,
        equipType = EquipmentType.WEAPON,
    ),

    HALBERD(
        style(CombatStyle.FIRST, Animations.HALBERD.stab),
        style(CombatStyle.SECOND, Animations.HALBERD.slash),
        style(CombatStyle.THIRD, Animations.HALBERD.stab),
        blockAnimation = Animations.HALBERD.block,
        weaponType = WeaponType.HALBERD,
        equipType = EquipmentType.WEAPON,
    ),

    SPEAR(
        style(CombatStyle.FIRST, Animations.SPEAR.stab),
        // Swipe (slash) is the spear sweep 440 - Void 667 weapon.anims.toml spear_swipe = 440 and Novite 667
        // getWeaponAttackEmote "spear" style 1 = 440 agree; 429 is not a swipe in either (D5 family check, Vesta's spear).
        style(CombatStyle.SECOND, Animation(440)),
        // Pound (crush) is 429: Darkan config.json (every spear, style 2) and OSRS MELEE_SPEAR_CRUSH (WAPENS-667-VANAF-50-2812).
        style(CombatStyle.THIRD, Animations.SPEAR.crush),
        blockAnimation = Animations.SPEAR.block,
        weaponType = WeaponType.SPEAR,
        equipType = EquipmentType.WEAPON,
    ),

    HAMMER(
        style(CombatStyle.FIRST, Animations.WARHAMMER.crush),
        style(CombatStyle.SECOND, Animations.WARHAMMER.crush),
        style(CombatStyle.THIRD, Animations.WARHAMMER.crush),
        blockAnimation = Animations.WARHAMMER.block,
        weaponType = WeaponType.HAMMER,
        equipType = EquipmentType.WEAPON,
    ),

    // 28-12: flowers, bouquets, the basket of eggs, the carrot and the like swing like a hammer; stab and slash of the hammer do not exist (-1).
    HAMMER_EXTRA(
        style(CombatStyle.FIRST, Animations.WARHAMMER.crush),
        style(CombatStyle.SECOND, Animations.WARHAMMER.crush),
        style(CombatStyle.THIRD, Animations.WARHAMMER.crush),
        blockAnimation = Animations.WARHAMMER.block,
        weaponType = WeaponType.HAMMER_EXTRA,
        equipType = EquipmentType.WEAPON,
    ),

    CLAWS(
        style(CombatStyle.FIRST, Animations.CLAWS.slash),
        style(CombatStyle.SECOND, Animations.CLAWS.slash),
        style(CombatStyle.THIRD, Animations.CLAWS.stab),
        style(CombatStyle.FOURTH, Animations.CLAWS.slash),
        blockAnimation = Animations.CLAWS.block,
        weaponType = WeaponType.CLAWS,
    ),

    // Staff of light class (Void donor weapon.anims.toml: staff_of_light_jab 15072, _swipe 15071, _fend 414, _defend 12806). The imported
    // OSRS bladed staves share the class; their own OSRS attack sequences are not documented by any source read so far (SOURCE_GAP).
    BLADED_STAFF(
        style(CombatStyle.FIRST, Animation(15072)),
        style(CombatStyle.SECOND, Animation(15071)),
        style(CombatStyle.THIRD, Animation(414)),
        blockAnimation = Animation(12806),
        weaponType = WeaponType.BLADED_STAFF,
    ),

    // Dinh's bulwark (HERCONTROLE-COX/11): its own OSRS looks come from OsrsWeaponLooks; this is the generic fallback it had as a hammer.
    BULWARK(
        style(CombatStyle.FIRST, Animations.WARHAMMER.crush),
        style(CombatStyle.SECOND, Animations.WARHAMMER.crush),
        blockAnimation = Animations.WARHAMMER.block,
        weaponType = WeaponType.BULWARK,
        equipType = EquipmentType.WEAPON,
    ),

    // NON DEFAULTS, additions under here

    KNIFE(
        style(CombatStyle.FIRST, Animations.THROWING_KNIFE.default),
        style(CombatStyle.SECOND, Animations.THROWING_KNIFE.default),
        style(CombatStyle.THIRD, Animations.THROWING_KNIFE.default),
        weaponType = WeaponType.THROWN,
        itemIds = listOf(*Knives.KNIVES),
    ),

    DART(
        style(CombatStyle.FIRST, Animations.THROWING_DART.default),
        style(CombatStyle.SECOND, Animations.THROWING_DART.default),
        style(CombatStyle.THIRD, Animations.THROWING_DART.default),
        weaponType = WeaponType.THROWN,
        // OSRS-IMPORT: blowpipes attack with their imported OSRS sequences (OsrsWeaponLooks, read first); this entry only keeps
        // their block animation in the thrown class.
        itemIds = listOf(*Darts.DARTS, *gg.rsmod.plugins.content.items.osrs.Blowpipe.CHARGED_IDS.toTypedArray()),
    ),

    // Morrigan's javelins and throwing axes throw with their own sequences, not the generic thrown 929 (owner 2026-10-08, intro
    // scene: "i saw the hit but not the weapon"): Darkan items config.json attackAnims 13879-13882 -> 10501,
    // 13883 -> 10504; Novite 667 PlayerCombat.getWeaponAttackEmote "javelin" 10501, "morrigan's throwing axe" 10504.
    MORRIGANS_JAVELIN(
        style(CombatStyle.FIRST, Animation(10501)),
        style(CombatStyle.SECOND, Animation(10501)),
        style(CombatStyle.THIRD, Animation(10501)),
        weaponType = WeaponType.THROWN,
        itemIds =
            listOf(
                Items.MORRIGANS_JAVELIN, Items.MORRIGANS_JAVELIN_P, Items.MORRIGANS_JAVELIN_P_13881, Items.MORRIGANS_JAVELIN_P_13882,
            ),
    ),
    MORRIGANS_THROWING_AXE(
        style(CombatStyle.FIRST, Animation(10504)),
        style(CombatStyle.SECOND, Animation(10504)),
        style(CombatStyle.THIRD, Animation(10504)),
        weaponType = WeaponType.THROWN,
        itemIds = listOf(Items.MORRIGANS_THROWING_AXE),
    ),

    // WAPENS-667-VANAF-50-2812: the two weapons of the Herblore Habitat throw with their own 667 sequences: the spear throw 3236 and the
    // overhead swing 3128 (same animation base as their walk sequences, next to the sequences of their graphics 466 / 467-469).
    SAGAIE(
        style(CombatStyle.FIRST, Animation(3236)),
        style(CombatStyle.SECOND, Animation(3236)),
        style(CombatStyle.THIRD, Animation(3236)),
        weaponType = WeaponType.THROWN,
        itemIds = listOf(Items.SAGAIE),
    ),
    BOLAS(
        style(CombatStyle.FIRST, Animation(3128)),
        style(CombatStyle.SECOND, Animation(3128)),
        style(CombatStyle.THIRD, Animation(3128)),
        weaponType = WeaponType.THROWN,
        itemIds = listOf(Items.BOLAS),
    ),

    DEFENDERS(
        blockAnimation = Animations.DEFENDER.block,
        itemIds =
            listOf(
                Items.BRONZE_DEFENDER,
                Items.IRON_DEFENDER,
                Items.STEEL_DEFENDER,
                Items.BLACK_DEFENDER,
                Items.MITHRIL_DEFENDER,
                Items.ADAMANT_DEFENDER,
                Items.RUNE_DEFENDER,
                Items.RUNE_DEFENDER_T,
                Items.DRAGON_DEFENDER,
                Items.DRAGON_DEFENDER_T,
                Items.AVERNIC_DEFENDER,
                // K01 2026-10-25: the Trouver-locked defenders block like the defender itself.
                Items.MITHRIL_DEFENDER_L, Items.ADAMANT_DEFENDER_L, Items.RUNE_DEFENDER_L, Items.RUNE_DEFENDER_LT,
                Items.DRAGON_DEFENDER_L, Items.DRAGON_DEFENDER_LT, Items.AVERNIC_DEFENDER_L,
                // OSRS-ONTBREKEND-2012/04: Ghommal's avernic defender 5 / 6.
                gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_5,
                gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_6,
            ),
    ),

    // Owner 2026-09-29 (D5) "vesta longsword verdwijnt ook als je ermee attackt": Vesta's longsword (and its deg id) plays
    // its own sequences - Void 667 weapon_animations.toml [vestas_longsword]: default 12311, lunge 12310, defend 388
    // (melee.anims.toml); Novite 667 PlayerCombat.getWeaponAttackEmote "longsword": style 2 (Lunge) 12310, else 12311. The
    // cache style set is 6 (Chop / Slash / Lunge / Block, item param 686), so the third box is the lunge.
    VESTAS_LONGSWORD(
        style(CombatStyle.FIRST, Animation(12311)),
        style(CombatStyle.SECOND, Animation(12311)),
        style(CombatStyle.THIRD, Animation(12310)),
        style(CombatStyle.FOURTH, Animation(12311)),
        blockAnimation = Animation(388),
        weaponType = WeaponType.LONG_SWORD,
        equipType = EquipmentType.WEAPON,
        itemIds = listOf(Items.VESTAS_LONGSWORD, Items.VESTAS_LONGSWORD_DEG),
    ),
    // WAPENS-667-VANAF-50-2812 (owner 28-12 "elke 667 wapen controleren en in orde maken"): these weapons have their own swings in the 667 cache
    // and swung like any hammer, spear or crossbow. Sequences per style: RuneLite Weapon Animation Replacer (OSRS, src/test/resources/osrs) and
    // the 667 donor Darkan data/items/config.json; the 667 cache keeps the OSRS numbers for these old ones.
    DHAROKS_GREATAXE_OWN(
        style(CombatStyle.FIRST, Animation(2067)),
        style(CombatStyle.SECOND, Animation(2067)),
        style(CombatStyle.THIRD, Animation(2066)),
        style(CombatStyle.FOURTH, Animation(2067)),
        blockAnimation = Animation(424),
        weaponType = WeaponType.AXE,
        itemIds = listOf(Items.DHAROKS_GREATAXE, Items.DHAROKS_GREATAXE_100, Items.DHAROKS_GREATAXE_75, Items.DHAROKS_GREATAXE_50, Items.DHAROKS_GREATAXE_25, Items.DHAROKS_GREATAXE_0),
    ),
    GUTHANS_WARSPEAR_OWN(
        style(CombatStyle.FIRST, Animation(2080)),
        style(CombatStyle.SECOND, Animation(2081)),
        style(CombatStyle.THIRD, Animation(2082)),
        style(CombatStyle.FOURTH, Animation(2080)),
        blockAnimation = Animation(430),
        weaponType = WeaponType.SPEAR,
        itemIds = listOf(Items.GUTHANS_WARSPEAR, Items.GUTHANS_WARSPEAR_100, Items.GUTHANS_WARSPEAR_75, Items.GUTHANS_WARSPEAR_50, Items.GUTHANS_WARSPEAR_25, Items.GUTHANS_WARSPEAR_0),
    ),
    KARILS_CROSSBOW_OWN(
        style(CombatStyle.FIRST, Animation(2075)),
        style(CombatStyle.SECOND, Animation(2075)),
        style(CombatStyle.THIRD, Animation(2075)),
        blockAnimation = Animation(424),
        weaponType = WeaponType.CROSSBOW,
        itemIds = listOf(Items.KARILS_CROSSBOW, Items.KARILS_CROSSBOW_100, Items.KARILS_CROSSBOW_75, Items.KARILS_CROSSBOW_50, Items.KARILS_CROSSBOW_25, Items.KARILS_CROSSBOW_0),
    ),
    TORAGS_HAMMERS_OWN(
        style(CombatStyle.FIRST, Animation(2068)),
        style(CombatStyle.SECOND, Animation(2068)),
        style(CombatStyle.THIRD, Animation(2068)),
        blockAnimation = Animation(424),
        weaponType = WeaponType.HAMMER,
        itemIds = listOf(Items.TORAGS_HAMMERS, Items.TORAGS_HAMMERS_100, Items.TORAGS_HAMMERS_75, Items.TORAGS_HAMMERS_50, Items.TORAGS_HAMMERS_25, Items.TORAGS_HAMMERS_0),
    ),
    VERACS_FLAIL_OWN(
        style(CombatStyle.FIRST, Animation(2062)),
        style(CombatStyle.SECOND, Animation(2062)),
        style(CombatStyle.THIRD, Animation(2062)),
        style(CombatStyle.FOURTH, Animation(2062)),
        blockAnimation = Animation(2063),
        weaponType = WeaponType.MACE,
        itemIds = listOf(Items.VERACS_FLAIL, Items.VERACS_FLAIL_100, Items.VERACS_FLAIL_75, Items.VERACS_FLAIL_50, Items.VERACS_FLAIL_25, Items.VERACS_FLAIL_0),
    ),
    AHRIMS_STAFF_OWN(
        style(CombatStyle.FIRST, Animation(2078)),
        style(CombatStyle.SECOND, Animation(2078)),
        style(CombatStyle.THIRD, Animation(2078)),
        blockAnimation = Animation(420),
        weaponType = WeaponType.STAFF,
        itemIds = listOf(Items.AHRIMS_STAFF, Items.AHRIMS_STAFF_100, Items.AHRIMS_STAFF_75, Items.AHRIMS_STAFF_50, Items.AHRIMS_STAFF_25, Items.AHRIMS_STAFF_0),
    ),
    GRANITE_MAUL_OWN(
        style(CombatStyle.FIRST, Animation(1665)),
        style(CombatStyle.SECOND, Animation(1665)),
        style(CombatStyle.THIRD, Animation(1665)),
        blockAnimation = Animation(1666),
        weaponType = WeaponType.HAMMER,
        itemIds = listOf(Items.GRANITE_MAUL),
    ),
    BARRELCHEST_ANCHOR_OWN(
        style(CombatStyle.FIRST, Animation(5865)),
        style(CombatStyle.SECOND, Animation(5865)),
        style(CombatStyle.THIRD, Animation(5865)),
        style(CombatStyle.FOURTH, Animation(5865)),
        blockAnimation = Animation(5866),
        weaponType = WeaponType.MACE,
        itemIds = listOf(Items.BARRELCHEST_ANCHOR),
    ),
    // The Tzhaar maul: 2661 with its own sound in the 667 cache (Darkan).
    TZHAAR_KET_OM_OWN(
        style(CombatStyle.FIRST, Animation(13691)),
        style(CombatStyle.SECOND, Animation(13691)),
        style(CombatStyle.THIRD, Animation(13691)),
        blockAnimation = Animation(1661),
        weaponType = WeaponType.HAMMER,
        itemIds = listOf(Items.TZHAARKETOM, 23770), // 23770 = Tzhaar-ket-om (t)
    ),
    TOKTZ_XIL_UL_OWN(
        style(CombatStyle.FIRST, Animation(2614)),
        style(CombatStyle.SECOND, Animation(2614)),
        style(CombatStyle.THIRD, Animation(2614)),
        blockAnimation = Animation(424),
        weaponType = WeaponType.THROWN,
        itemIds = listOf(Items.TOKTZXILUL),
    ),
    DRAGON_DAGGER_OWN(
        style(CombatStyle.FIRST, Animation(376)),
        style(CombatStyle.SECOND, Animation(376)),
        style(CombatStyle.THIRD, Animation(377)),
        style(CombatStyle.FOURTH, Animation(376)),
        blockAnimation = Animation(378),
        weaponType = WeaponType.DAGGER,
        itemIds = listOf(Items.DRAGON_DAGGER, Items.DRAGON_DAGGER_P, Items.DRAGON_DAGGER_P_5680, Items.DRAGON_DAGGER_P_5698),
    ),
    // Darkan: stab 12006, swipe 12005, pound 12009, block 12008.
    ZAMORAKIAN_SPEAR_OWN(
        style(CombatStyle.FIRST, Animation(12006)),
        style(CombatStyle.SECOND, Animation(12005)),
        style(CombatStyle.THIRD, Animation(12009)),
        style(CombatStyle.FOURTH, Animation(12006)),
        blockAnimation = Animation(12008),
        weaponType = WeaponType.SPEAR,
        itemIds = listOf(Items.ZAMORAKIAN_SPEAR),
    ),
    // Swung like a godsword, in OSRS and in Darkan.
    SARADOMIN_SWORD_OWN(
        style(CombatStyle.FIRST, Animation(7041)),
        style(CombatStyle.SECOND, Animation(7041)),
        style(CombatStyle.THIRD, Animation(7048)),
        style(CombatStyle.FOURTH, Animation(7049)),
        blockAnimation = Animation(7050),
        weaponType = WeaponType.TWO_HANDED,
        itemIds = listOf(Items.SARADOMIN_SWORD),
    ),
    // The great axe of the islands: Dharok's swings with sound (Darkan 12002 / 12003).
    BALMUNG_OWN(
        style(CombatStyle.FIRST, Animation(12003)),
        style(CombatStyle.SECOND, Animation(12003)),
        style(CombatStyle.THIRD, Animation(12002)),
        style(CombatStyle.FOURTH, Animation(12003)),
        blockAnimation = Animation(424),
        weaponType = WeaponType.AXE,
        itemIds = listOf(Items.BALMUNG),
    ),
    BRACKISH_BLADE_OWN(
        style(CombatStyle.FIRST, Animation(13049)),
        style(CombatStyle.SECOND, Animation(13049)),
        style(CombatStyle.THIRD, Animation(13048)),
        style(CombatStyle.FOURTH, Animation(13049)),
        blockAnimation = Animation(378),
        weaponType = WeaponType.DAGGER,
        itemIds = listOf(Items.BRACKISH_BLADE),
    ),
    // 28-12: the rubber chicken and the Ivandis flail have their own swing and block in the 667 cache: sequences 1833 / 1834 and 9097 / 9048
    // hold item 4566 and 13117 themselves (seq opcode 7); 2009scape item_configs.json gives the same numbers. The flail punched and kicked.
    RUBBER_CHICKEN_OWN(
        style(CombatStyle.FIRST, Animation(1833)),
        style(CombatStyle.SECOND, Animation(1833)),
        style(CombatStyle.THIRD, Animation(1833)),
        blockAnimation = Animation(1834),
        weaponType = WeaponType.HAMMER_EXTRA,
        itemIds = listOf(Items.RUBBER_CHICKEN, 10732),
    ),
    IVANDIS_FLAIL_OWN(
        style(CombatStyle.FIRST, Animation(9097)),
        style(CombatStyle.SECOND, Animation(9097)),
        style(CombatStyle.THIRD, Animation(9097)),
        style(CombatStyle.FOURTH, Animation(9097)),
        blockAnimation = Animation(9048),
        weaponType = WeaponType.FLAIL,
        itemIds = (Items.IVANDIS_FLAIL_30..13146).toList(),
    ),
    // GRAPPIG-2912 ([gg.rsmod.plugins.content.items.osrs.FunnyGear]): the OSRS moves HUMAN_SKI_ATTACK / _DEFEND, HUMAN_CARROT_SWORD_ATTACK and
    // HUMAN_APE_ATTACK / _DEFEND; the baguette swings like a sword (Near-Reality item definitions: 390).
    SKIS_OWN(
        style(CombatStyle.FIRST, Animation(FunnyGear.seq(9347))),
        style(CombatStyle.SECOND, Animation(FunnyGear.seq(9347))),
        style(CombatStyle.THIRD, Animation(FunnyGear.seq(9347))),
        blockAnimation = Animation(FunnyGear.seq(9348)),
        itemIds = FunnyGear.ids(26649),
    ),
    CARROT_SWORD_OWN(
        style(CombatStyle.FIRST, Animation(FunnyGear.seq(8640))),
        style(CombatStyle.SECOND, Animation(FunnyGear.seq(8640))),
        style(CombatStyle.THIRD, Animation(FunnyGear.seq(8640))),
        weaponType = WeaponType.HAMMER_EXTRA,
        itemIds = FunnyGear.ids(24537),
    ),
    CURSED_BANANA_OWN(
        style(CombatStyle.FIRST, Animation(FunnyGear.seq(6278))),
        style(CombatStyle.SECOND, Animation(FunnyGear.seq(6278))),
        style(CombatStyle.THIRD, Animation(FunnyGear.seq(6278))),
        blockAnimation = Animation(FunnyGear.seq(6279)),
        weaponType = WeaponType.HAMMER_EXTRA,
        itemIds = FunnyGear.ids(25500),
    ),
    STALE_BAGUETTE_OWN(
        style(CombatStyle.FIRST, Animation(390)),
        style(CombatStyle.SECOND, Animation(390)),
        style(CombatStyle.THIRD, Animation(390)),
        weaponType = WeaponType.HAMMER_EXTRA,
        itemIds = FunnyGear.ids(20590),
    ),
    // Boxing gloves are claws to the combat tab (OSRS Wiki, category Claw), but they punch: HUMAN_BOXING_JAB / _BLOCK (RuneLite gameval AnimationID, from the
    // 2006 boxing ring and so in this cache as well).
    BOXING_GLOVES_OWN(
        style(CombatStyle.FIRST, Animation(3678)),
        style(CombatStyle.SECOND, Animation(3678)),
        style(CombatStyle.THIRD, Animation(3678)),
        style(CombatStyle.FOURTH, Animation(3678)),
        blockAnimation = Animation(3679),
        weaponType = WeaponType.CLAWS,
        itemIds = listOf(7671, 7673) + FunnyGear.ids(11705, 11706),
    ),
    // (Declared last on purpose: getItemAnimation's weapon-type fallback takes the FIRST entry of a type, which must stay LONGSWORD.)
    ;

    companion object {
        fun getCorrectStyle(
            combatAnimation: CombatAnimation,
            combatStyle: CombatStyle = CombatStyle.FIRST,
        ): style? {
            return combatAnimation.combatstyle.find { it.combatStyle == combatStyle }
        }

        /**
         * The swing of one weapon (Dharok's greataxe, Saradomin sword) is not the swing of its type: axes and two-handed swords have no entry
         * here (CombatConfigs) and took the first weapon of their type. Unarmed and the knife are the entries of their type.
         */
        private fun CombatAnimation.forWholeType(): Boolean = itemIds.isEmpty() || this == UNARMED || this == KNIFE

        fun getItemAnimation(
            itemId: Int = -1,
            weaponType: Int = -1,
            equipType: Int = -1,
        ): CombatAnimation? {
            // id are prioritised over weapontype
            var matchingCombatAnimation = CombatAnimation.values().find { itemId in it.itemIds }
            // if fail to find by idMatching, check by weaponType
            if (matchingCombatAnimation == null) {
                matchingCombatAnimation = CombatAnimation.values().find { it.weaponType.id == weaponType && it.forWholeType() }
            }
            // if fail to find by weaponTypeMatching, check by equiptype
            if (matchingCombatAnimation == null) {
                matchingCombatAnimation = CombatAnimation.values().find { it.equipType.id == equipType }
            }
            return matchingCombatAnimation
        }
    }
}
