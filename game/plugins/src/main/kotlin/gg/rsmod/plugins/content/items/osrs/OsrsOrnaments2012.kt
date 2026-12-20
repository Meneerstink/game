package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.plugins.api.cfg.Items

/**
 * OSRS-ONTBREKEND-2012/11 (owner 20-12 'van punt 11 willen we alles'): import batch punt-11-ornament (tx-20261220-075806, ids
 * 26080-26156). OSRS Wiki (20-12) for every ornamented item: "<kit> used on <base>", purely cosmetic (same stats and effects as
 * the base), "can be reverted anytime, returning the [base] and kit" (Dismantle). Here every kit is untradeable and sold in the
 * Deadman Shop (owner rule K01 deel 5: every kit in one of the stores, nowhere else; OSRS gets them from Leagues / Bounty Hunter /
 * clue rewards, which this server does not have). Mystic (dusk) comes from the Brimstone chest in OSRS, absent here: Nigel sells it
 * (owner rule 20-12 (c), [gg.rsmod.plugins.content.mechanics.deadman.NigelWares.Gear]).
 *
 * The rows join [OsrsOrnamentKits.ALL] (attach with the "Are you sure" item GUI, Dismantle, death: plain item to the killer, kit to
 * the victim's gravestone). Charges (tentacle, tridents) stay on the item when the kit goes on or off ([withBase]).
 * Behaviour: [BASE_OF] maps each ornamented item to its base; the void set, specials, powered staves, tentacle, god books, weapon
 * looks and combat configs list the (or) ids next to the base.
 *
 * ADAPTED: cache 2686 has no "Uncharged trident (o)" (OSRS added it in June 2026), so the Trident of the Seas (o) stays the (o)
 * item at 0 charges ([PoweredStaves.Staff.SEAS_O]).
 */
object OsrsOrnaments2012 {
    // Kits (OSRS 26421, 26479, 26541, 26707, 26709, 26713, 26717, 27098, 28017, 33308, 33311).
    const val VARIETY_KIT = 26080
    const val VOID_KIT = 26082
    const val MYSTIC_KIT = 26084
    const val DRAGON_CLAWS_KIT = 26086
    const val DRAGON_WARHAMMER_KIT = 26087
    const val ARMADYL_KIT = 26088
    const val BANDOS_KIT = 26089
    const val ELDER_MAUL_KIT = 26090
    const val BOUNTY_HUNTER_KIT = 26091
    const val DEMONIC_STAFF_KIT = 26092
    const val DEMONIC_TRIDENT_KIT = 26094

    // Mystic (dusk) (OSRS 23047-23059), tradeable, noted ids +1.
    const val MYSTIC_HAT_DUSK = 26096
    const val MYSTIC_ROBE_TOP_DUSK = 26098
    const val MYSTIC_ROBE_BOTTOM_DUSK = 26100
    const val MYSTIC_GLOVES_DUSK = 26102
    const val MYSTIC_BOOTS_DUSK = 26104
    val MYSTIC_DUSK = listOf(MYSTIC_HAT_DUSK, MYSTIC_ROBE_TOP_DUSK, MYSTIC_ROBE_BOTTOM_DUSK, MYSTIC_GLOVES_DUSK, MYSTIC_BOOTS_DUSK)

    const val VOID_KNIGHT_TOP_OR = 26106
    const val VOID_KNIGHT_ROBE_OR = 26107
    const val VOID_KNIGHT_GLOVES_OR = 26108
    const val ELITE_VOID_TOP_OR = 26109
    const val ELITE_VOID_ROBE_OR = 26110
    const val VOID_MAGE_HELM_OR = 26111
    const val VOID_RANGER_HELM_OR = 26112
    const val VOID_MELEE_HELM_OR = 26113
    const val VOID_KNIGHT_TOP_L_OR = 26114
    const val VOID_KNIGHT_ROBE_L_OR = 26115
    const val VOID_KNIGHT_GLOVES_L_OR = 26116
    const val ELITE_VOID_TOP_L_OR = 26117
    const val ELITE_VOID_ROBE_L_OR = 26118
    const val VOID_MAGE_HELM_L_OR = 26119
    const val VOID_RANGER_HELM_L_OR = 26120
    const val VOID_MELEE_HELM_L_OR = 26121
    const val ABYSSAL_WHIP_OR = 26122
    const val ABYSSAL_TENTACLE_OR = 26123
    const val RUNE_CROSSBOW_OR = 26124
    const val BOOK_OF_BALANCE_OR = 26125
    const val BOOK_OF_DARKNESS_OR = 26126
    const val BOOK_OF_LAW_OR = 26127
    const val BOOK_OF_WAR_OR = 26128
    const val HOLY_BOOK_OR = 26129
    const val UNHOLY_BOOK_OR = 26130
    const val MYSTIC_HAT_OR = 26131
    const val MYSTIC_ROBE_TOP_OR = 26132
    const val MYSTIC_ROBE_BOTTOM_OR = 26133
    const val MYSTIC_GLOVES_OR = 26134
    const val MYSTIC_BOOTS_OR = 26135
    const val DRAGON_CLAWS_OR = 26136
    const val DRAGON_WARHAMMER_OR = 26137
    const val ARMADYL_HELMET_OR = 26138
    const val ARMADYL_CHESTPLATE_OR = 26139
    const val ARMADYL_CHAINSKIRT_OR = 26140
    const val BANDOS_CHESTPLATE_OR = 26141
    const val BANDOS_TASSETS_OR = 26142
    const val BANDOS_BOOTS_OR = 26143
    const val ELDER_MAUL_OR = 26144
    const val FIGHTER_TORSO_OR = 26145
    const val FIGHTER_TORSO_L_OR = 26146
    const val HELM_OF_NEITIZNOT_OR = 26147
    const val IBANS_STAFF_O = 26148
    const val TRIDENT_OF_THE_SWAMP_O = 26149
    const val UNCHARGED_TOXIC_TRIDENT_O = 26150
    const val TRIDENT_OF_THE_SWAMP_E_O = 26151
    const val UNCHARGED_TOXIC_TRIDENT_E_O = 26152
    const val TRIDENT_OF_THE_SEAS_O = 26153
    const val TRIDENT_OF_THE_SEAS_FULL_O = 26154
    const val TRIDENT_OF_THE_SEAS_E_O = 26155
    const val UNCHARGED_TRIDENT_E_O = 26156

    /** Elder maul (CoX, OSRS 21003, data/cfg/cox/ids.tsv). */
    const val ELDER_MAUL = 24936

    /** ornamented -> (base, kit). */
    val ROUTES: Map<Int, Pair<Int, Int>> =
        linkedMapOf(
            VOID_KNIGHT_TOP_OR to (Items.VOID_KNIGHT_TOP to VOID_KIT),
            VOID_KNIGHT_ROBE_OR to (Items.VOID_KNIGHT_ROBE to VOID_KIT),
            VOID_KNIGHT_GLOVES_OR to (Items.VOID_KNIGHT_GLOVES to VOID_KIT),
            ELITE_VOID_TOP_OR to (Items.ELITE_VOID_KNIGHT_TOP to VOID_KIT),
            ELITE_VOID_ROBE_OR to (Items.ELITE_VOID_KNIGHT_ROBE to VOID_KIT),
            VOID_MAGE_HELM_OR to (Items.VOID_MAGE_HELM to VOID_KIT),
            VOID_RANGER_HELM_OR to (Items.VOID_RANGER_HELM to VOID_KIT),
            VOID_MELEE_HELM_OR to (Items.VOID_MELEE_HELM to VOID_KIT),
            VOID_KNIGHT_TOP_L_OR to (Items.VOID_KNIGHT_TOP_L to VOID_KIT),
            VOID_KNIGHT_ROBE_L_OR to (Items.VOID_KNIGHT_ROBE_L to VOID_KIT),
            VOID_KNIGHT_GLOVES_L_OR to (Items.VOID_KNIGHT_GLOVES_L to VOID_KIT),
            ELITE_VOID_TOP_L_OR to (Items.ELITE_VOID_TOP_L to VOID_KIT),
            ELITE_VOID_ROBE_L_OR to (Items.ELITE_VOID_ROBE_L to VOID_KIT),
            VOID_MAGE_HELM_L_OR to (Items.VOID_MAGE_HELM_L to VOID_KIT),
            VOID_RANGER_HELM_L_OR to (Items.VOID_RANGER_HELM_L to VOID_KIT),
            VOID_MELEE_HELM_L_OR to (Items.VOID_MELEE_HELM_L to VOID_KIT),
            ABYSSAL_WHIP_OR to (Items.ABYSSAL_WHIP to VARIETY_KIT),
            ABYSSAL_TENTACLE_OR to (Items.ABYSSAL_TENTACLE to VARIETY_KIT),
            RUNE_CROSSBOW_OR to (Items.RUNE_CROSSBOW to VARIETY_KIT),
            BOOK_OF_BALANCE_OR to (Items.BOOK_OF_BALANCE to VARIETY_KIT),
            BOOK_OF_DARKNESS_OR to (Items.BOOK_OF_DARKNESS to VARIETY_KIT),
            BOOK_OF_LAW_OR to (Items.BOOK_OF_LAW to VARIETY_KIT),
            BOOK_OF_WAR_OR to (Items.BOOK_OF_WAR to VARIETY_KIT),
            HOLY_BOOK_OR to (Items.HOLY_BOOK to VARIETY_KIT),
            UNHOLY_BOOK_OR to (Items.UNHOLY_BOOK to VARIETY_KIT),
            MYSTIC_HAT_OR to (Items.MYSTIC_HAT to MYSTIC_KIT),
            MYSTIC_ROBE_TOP_OR to (Items.MYSTIC_ROBE_TOP to MYSTIC_KIT),
            MYSTIC_ROBE_BOTTOM_OR to (Items.MYSTIC_ROBE_BOTTOM to MYSTIC_KIT),
            MYSTIC_GLOVES_OR to (Items.MYSTIC_GLOVES to MYSTIC_KIT),
            MYSTIC_BOOTS_OR to (Items.MYSTIC_BOOTS to MYSTIC_KIT),
            DRAGON_CLAWS_OR to (Items.DRAGON_CLAWS to DRAGON_CLAWS_KIT),
            DRAGON_WARHAMMER_OR to (Items.DRAGON_WARHAMMER to DRAGON_WARHAMMER_KIT),
            ARMADYL_HELMET_OR to (Items.ARMADYL_HELMET to ARMADYL_KIT),
            ARMADYL_CHESTPLATE_OR to (Items.ARMADYL_CHESTPLATE to ARMADYL_KIT),
            ARMADYL_CHAINSKIRT_OR to (Items.ARMADYL_CHAINSKIRT to ARMADYL_KIT),
            BANDOS_CHESTPLATE_OR to (Items.BANDOS_CHESTPLATE to BANDOS_KIT),
            BANDOS_TASSETS_OR to (Items.BANDOS_TASSETS to BANDOS_KIT),
            BANDOS_BOOTS_OR to (Items.BANDOS_BOOTS to BANDOS_KIT),
            ELDER_MAUL_OR to (ELDER_MAUL to ELDER_MAUL_KIT),
            FIGHTER_TORSO_OR to (Items.FIGHTER_TORSO to BOUNTY_HUNTER_KIT),
            FIGHTER_TORSO_L_OR to (Items.FIGHTER_TORSO_L to BOUNTY_HUNTER_KIT),
            HELM_OF_NEITIZNOT_OR to (Items.HELM_OF_NEITIZNOT to BOUNTY_HUNTER_KIT),
            IBANS_STAFF_O to (Items.IBANS_STAFF to DEMONIC_STAFF_KIT),
            TRIDENT_OF_THE_SWAMP_O to (Items.TRIDENT_OF_THE_SWAMP to DEMONIC_TRIDENT_KIT),
            UNCHARGED_TOXIC_TRIDENT_O to (Items.UNCHARGED_TOXIC_TRIDENT to DEMONIC_TRIDENT_KIT),
            TRIDENT_OF_THE_SWAMP_E_O to (Items.TRIDENT_OF_THE_SWAMP_E to DEMONIC_TRIDENT_KIT),
            UNCHARGED_TOXIC_TRIDENT_E_O to (Items.UNCHARGED_TOXIC_TRIDENT_E to DEMONIC_TRIDENT_KIT),
            TRIDENT_OF_THE_SEAS_O to (Items.TRIDENT_OF_THE_SEAS to DEMONIC_TRIDENT_KIT),
            TRIDENT_OF_THE_SEAS_FULL_O to (Items.TRIDENT_OF_THE_SEAS_FULL to DEMONIC_TRIDENT_KIT),
            TRIDENT_OF_THE_SEAS_E_O to (Items.TRIDENT_OF_THE_SEAS_E to DEMONIC_TRIDENT_KIT),
            UNCHARGED_TRIDENT_E_O to (Items.UNCHARGED_TRIDENT_E to DEMONIC_TRIDENT_KIT),
        )

    /**
     * The (or) pieces of the untradeable lockable sets (Void, elite void, Fighter torso, also their (l) forms): on a PvP death they
     * break, lock or are kept exactly like the base piece ([gg.rsmod.plugins.content.mechanics.death.UntradeableDeathProtection]), and
     * the kit goes back to the victim instead of the killer getting the plain piece.
     */
    val KEPT_LIKE_BASE: Set<Int> =
        ROUTES.filter { (_, route) -> route.second == VOID_KIT || route.first == Items.FIGHTER_TORSO || route.first == Items.FIGHTER_TORSO_L }.keys

    /** The [KEPT_LIKE_BASE] pieces do not convert on a PvP death ([OsrsOrnamentKits.Ornament.pvpConvert] false). */
    val ORNAMENTS: List<OsrsOrnamentKits.Ornament> =
        ROUTES.map { (ornamented, route) -> OsrsOrnamentKits.Ornament(ornamented, route.first, route.second, pvpConvert = ornamented !in KEPT_LIKE_BASE) }

    /** ornamented -> base (behaviour lookups). */
    val BASE_OF: Map<Int, Int> = ROUTES.mapValues { it.value.first }

    /** The (or) ids whose base is in [bases], for lists that name the base items. */
    fun ornamentsOf(vararg bases: Int): IntArray = ROUTES.filterValues { it.first in bases }.keys.toIntArray()

    /** [ids] plus the (or) id of each of them. */
    fun withOrnaments(vararg ids: Int): IntArray = ids + ornamentsOf(*ids)

    /** The base item id behind an (or) id; any other id is returned as is. */
    fun base(id: Int): Int = BASE_OF[id] ?: id

    /**
     * The base item behind an (or) item, attributes (charges) kept; null for any other item. Joins
     * [gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics.baseItem], so specials, weapon speed and sounds, autocast, spell
     * staff checks (Iban blast), crossbow ammo and the death rules all treat the (or) item as its base.
     */
    fun baseItem(item: gg.rsmod.game.model.item.Item): gg.rsmod.game.model.item.Item? =
        BASE_OF[item.id]?.let { gg.rsmod.game.model.item.Item(it, item.amount).copyAttr(item) }

    val KITS: List<Int> =
        listOf(VARIETY_KIT, VOID_KIT, MYSTIC_KIT, DRAGON_CLAWS_KIT, DRAGON_WARHAMMER_KIT, ARMADYL_KIT, BANDOS_KIT, ELDER_MAUL_KIT,
            BOUNTY_HUNTER_KIT, DEMONIC_STAFF_KIT, DEMONIC_TRIDENT_KIT)
}
