package gg.rsmod.plugins.content.mechanics.death

import gg.rsmod.game.model.World
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.refreshBonuses
import gg.rsmod.plugins.content.items.osrs.Blowpipe
import gg.rsmod.plugins.content.items.osrs.OsrsOrnamentKits
import gg.rsmod.plugins.content.items.osrs.StaffOfTheDead
import gg.rsmod.plugins.content.scrolls.ClueDeathItems

/**
 * Untradeable combat items that break instead of dropping on an unprotected PvP death.
 *
 * OSRS Wiki (fetched 2026-09-13): "Avernic defender" - killed in PvP without protection, the item
 * becomes broken and remains with the player; the killer receives 600,000 coins (the repair cost).
 * "Items Kept on Death" lists the Avernic defender among untradeables that become broken with the
 * repair cost going to the killer. PvM deaths keep the normal recovery route.
 */
object PvpDeathBreakables {
    /**
     * @param repairCost the OSRS-sourced Perdu repair cost - see [BrokenItemRepair] and [RepairPrices].
     * @param killerCoins historical (the sourced coin statement per item); owner 2026-09-26: the killer always receives the repair
     * price ([RepairPrices]), so this value is no longer used.
     */
    data class Breakable(
        val itemId: Int,
        val brokenId: Int,
        val killerCoins: Int,
        val repairCost: Int,
        /** OSRS Wiki "(broken)" table, column "Broken above 20 Wilderness": Yes - it breaks there too instead of being lost. */
        val breaksAboveTwenty: Boolean = false,
    )

    /**
     * - Avernic defender: item page, broken + 600,000 coins (the repair cost) for the killer - repair
     *   cost and killer coins are the same 600,000 for this item.
     * - Infernal cape: "Items Kept on Death" below level 20 - kept broken, the PKer receives the repair cost;
     *   item page repair cost 225,000 (since 20 September 2023, again the same value for both). Above level 20 the
     *   page says it turns into a pile of coins for the PKer, but no amount is sourced, so the below-20 rule applies
     *   everywhere - OWNER_APPROVED 2026-09-13 ("Combat exactness audit", `OSRS_IMPORT_MASTER.yml`: "provisional
     *   below-20 PvP death rule approved"), not merely a provisional guess.
     * - Imbued god capes: item page - broken below level 20, "no coins go to the killer"; repair 96,000 at Perdu
     *   (`OSRS_IMPORT_MASTER.yml` "Batch capesrings"); above-20 behaviour is not sourced (same PROVISIONAL rule).
     */
    private val entries =
        listOf(
            Breakable(Items.AVERNIC_DEFENDER, Items.AVERNIC_DEFENDER_BROKEN, killerCoins = 600_000, repairCost = 600_000),
            Breakable(Items.INFERNAL_CAPE, Items.INFERNAL_CAPE_BROKEN, killerCoins = 225_000, repairCost = 225_000),
            Breakable(Items.IMBUED_SARADOMIN_CAPE, Items.IMBUED_SARADOMIN_CAPE_BROKEN, killerCoins = 0, repairCost = 96_000),
            Breakable(Items.IMBUED_GUTHIX_CAPE, Items.IMBUED_GUTHIX_CAPE_BROKEN, killerCoins = 0, repairCost = 96_000),
            Breakable(Items.IMBUED_ZAMORAK_CAPE, Items.IMBUED_ZAMORAK_CAPE_BROKEN, killerCoins = 0, repairCost = 96_000),
            // Ava's assembler (raw wiki): unprotected in PvP it "will remain in the player's inventory, but will become
            // broken"; repair 240,000 coins at Perdu. Coins for the killer are not stated: none are dropped (SOURCE_GAP).
            Breakable(Items.AVAS_ASSEMBLER, Items.AVAS_ASSEMBLER_BROKEN, killerCoins = 0, repairCost = 240_000),
            // OSRS-IMPORT capes (item pages): "it will remain in the player's inventory; however, the item will be in a broken, unusable
            // state" (repair at Perdu: imbued max capes 99,000, assembler max capes and Masori assembler 240,000, Dizana's max cape
            // 400,000). Coins for the killer are not stated (none). Dizana's max cape above level 20 ("converted to coins", amount
            // unstated) uses the below-20 rule everywhere (OWNER_APPROVED, like the Infernal cape - see above). SOURCE_GAP: the Masori crafting kit
            // "placed in their gravestone" is not modelled (no gravestone here).
            Breakable(Items.IMBUED_SARADOMIN_MAX_CAPE, Items.IMBUED_SARADOMIN_MAX_CAPE_BROKEN, killerCoins = 0, repairCost = 99_000),
            Breakable(Items.IMBUED_GUTHIX_MAX_CAPE, Items.IMBUED_GUTHIX_MAX_CAPE_BROKEN, killerCoins = 0, repairCost = 99_000),
            Breakable(Items.IMBUED_ZAMORAK_MAX_CAPE, Items.IMBUED_ZAMORAK_MAX_CAPE_BROKEN, killerCoins = 0, repairCost = 99_000),
            Breakable(Items.ASSEMBLER_MAX_CAPE, Items.ASSEMBLER_MAX_CAPE_BROKEN, killerCoins = 0, repairCost = 240_000),
            Breakable(Items.MASORI_ASSEMBLER, Items.MASORI_ASSEMBLER_BROKEN, killerCoins = 0, repairCost = 240_000),
            Breakable(Items.MASORI_ASSEMBLER_MAX_CAPE, Items.MASORI_ASSEMBLER_MAX_CAPE_BROKEN, killerCoins = 0, repairCost = 240_000),
            Breakable(Items.DIZANAS_MAX_CAPE, Items.DIZANAS_MAX_CAPE_BROKEN, killerCoins = 0, repairCost = 400_000),
            // OSRS-ONTBREKEND-2012/04: Ghommal's avernic defender 5 / 6 break like the Avernic defender (after it in this list, so the
            // broken defender still repairs into the plain Avernic defender - the Nigel upgrade is lost).
            Breakable(gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_5, Items.AVERNIC_DEFENDER_BROKEN, killerCoins = 600_000, repairCost = 600_000),
            Breakable(gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.GHOMMALS_AVERNIC_DEFENDER_6, Items.AVERNIC_DEFENDER_BROKEN, killerCoins = 600_000, repairCost = 600_000),
        ).associateBy { it.itemId } + N247_BREAKABLES.associateBy { it.itemId } +
            gg.rsmod.plugins.content.items.osrs.AncientCape.breakables().associateBy { it.itemId }

    /** A broken id repairs into the first (canonical) item that breaks into it (Void helms and Elite void have 667 copies). */
    private val byBrokenId = entries.values.groupBy { it.brokenId }.mapValues { it.value.first() }

    /**
     * N247 (owner 2026-10-23: "bij death raken de items nu niet broken zoals void en meer"): the OSRS "(broken)" items (OSRS Wiki
     * "(broken)" - PvP breakable items table: repair cost at Perdu, "Broken above 20 Wilderness"), imported in batch "broken"
     * (tx-20261024-194237). Before, these broke as a hidden attribute and kept their own icon and name. The 667 copies of a piece
     * (second Void helm set, the Elite void variants) break into the same item.
     */
    private val N247_BREAKABLES: List<Breakable>
        get() =
            listOf(
                Breakable(Items.FIRE_CAPE, Items.FIRE_CAPE_BROKEN, 0, 150_000, breaksAboveTwenty = true),
                Breakable(Items.FIRE_MAX_CAPE, Items.FIRE_MAX_CAPE_BROKEN, 0, 150_000, breaksAboveTwenty = true),
                Breakable(Items.BRONZE_DEFENDER, Items.BRONZE_DEFENDER_BROKEN, 0, 1_000, breaksAboveTwenty = true),
                Breakable(Items.IRON_DEFENDER, Items.IRON_DEFENDER_BROKEN, 0, 2_000, breaksAboveTwenty = true),
                Breakable(Items.STEEL_DEFENDER, Items.STEEL_DEFENDER_BROKEN, 0, 2_500, breaksAboveTwenty = true),
                Breakable(Items.BLACK_DEFENDER, Items.BLACK_DEFENDER_BROKEN, 0, 5_000, breaksAboveTwenty = true),
                Breakable(Items.MITHRIL_DEFENDER, Items.MITHRIL_DEFENDER_BROKEN, 0, 15_000, breaksAboveTwenty = true),
                Breakable(Items.ADAMANT_DEFENDER, Items.ADAMANT_DEFENDER_BROKEN, 0, 25_000, breaksAboveTwenty = true),
                Breakable(Items.RUNE_DEFENDER, Items.RUNE_DEFENDER_BROKEN, 0, 35_000, breaksAboveTwenty = true),
                Breakable(Items.DRAGON_DEFENDER, Items.DRAGON_DEFENDER_BROKEN, 0, 240_000, breaksAboveTwenty = true),
                // OSRS Wiki "Dragon defender (t)": it "will become broken" (repair 240,000 at Perdu) and "The ornament kit will be lost";
                // repaired it is the plain Dragon defender (the canonical owner of the broken id, listed first).
                Breakable(Items.DRAGON_DEFENDER_T, Items.DRAGON_DEFENDER_BROKEN, 0, 240_000, breaksAboveTwenty = true),
                // K01 deel 5: OSRS Wiki "Rune defender (t)" the same - "it will remain in the player's inventory, but will become broken"
                // (35,000 at Perdu), "The ornament kit will be lost". Before, the killer got the (untradeable) Rune defender and the kit.
                Breakable(Items.RUNE_DEFENDER_T, Items.RUNE_DEFENDER_BROKEN, 0, 35_000, breaksAboveTwenty = true),
                Breakable(Items.VOID_KNIGHT_TOP, Items.VOID_KNIGHT_TOP_BROKEN, 0, 180_000),
                Breakable(Items.VOID_KNIGHT_TOP_10611, Items.VOID_KNIGHT_TOP_BROKEN, 0, 180_000),
                Breakable(Items.VOID_KNIGHT_ROBE, Items.VOID_KNIGHT_ROBE_BROKEN, 0, 180_000),
                Breakable(Items.VOID_KNIGHT_GLOVES, Items.VOID_KNIGHT_GLOVES_BROKEN, 0, 120_000),
                // N472 (owner 2026-10-31: "net als Void"): the deflector costs the same 150 points as the gloves, so the same repair
                // price; its broken form is a clone of 19712 (cache tx-20261031-102734). The old unwearable 19711 breaks the same way.
                Breakable(Items.VOID_KNIGHT_DEFLECTOR_19712, Items.VOID_KNIGHT_DEFLECTOR_BROKEN, 0, 120_000),
                Breakable(Items.VOID_KNIGHT_DEFLECTOR, Items.VOID_KNIGHT_DEFLECTOR_BROKEN, 0, 120_000),
                Breakable(Items.VOID_MAGE_HELM, Items.VOID_MAGE_HELM_BROKEN, 0, 160_000),
                Breakable(Items.VOID_MAGE_HELM_11674, Items.VOID_MAGE_HELM_BROKEN, 0, 160_000),
                Breakable(Items.VOID_RANGER_HELM, Items.VOID_RANGER_HELM_BROKEN, 0, 160_000),
                Breakable(Items.VOID_RANGER_HELM_11675, Items.VOID_RANGER_HELM_BROKEN, 0, 160_000),
                Breakable(Items.VOID_MELEE_HELM, Items.VOID_MELEE_HELM_BROKEN, 0, 160_000),
                Breakable(Items.VOID_MELEE_HELM_11676, Items.VOID_MELEE_HELM_BROKEN, 0, 160_000),
                Breakable(Items.ELITE_VOID_KNIGHT_TOP, Items.ELITE_VOID_TOP_BROKEN, 0, 250_000),
                Breakable(Items.ELITE_VOID_KNIGHT_TOP_19787, Items.ELITE_VOID_TOP_BROKEN, 0, 250_000),
                Breakable(Items.ELITE_VOID_KNIGHT_TOP_19789, Items.ELITE_VOID_TOP_BROKEN, 0, 250_000),
                Breakable(Items.ELITE_VOID_KNIGHT_ROBE, Items.ELITE_VOID_ROBE_BROKEN, 0, 250_000),
                Breakable(Items.ELITE_VOID_KNIGHT_ROBE_19788, Items.ELITE_VOID_ROBE_BROKEN, 0, 250_000),
                Breakable(Items.ELITE_VOID_KNIGHT_ROBE_19790, Items.ELITE_VOID_ROBE_BROKEN, 0, 250_000),
                Breakable(Items.FIGHTER_TORSO, Items.FIGHTER_TORSO_BROKEN, 0, 150_000),
                Breakable(Items.INFERNAL_MAX_CAPE, Items.INFERNAL_MAX_CAPE_BROKEN, 0, 225_000),
                Breakable(Items.DIZANAS_QUIVER, Items.DIZANAS_QUIVER_BROKEN, 0, 270_000),
                Breakable(Items.DIZANAS_QUIVER_UNCHARGED, Items.DIZANAS_QUIVER_BROKEN, 0, 270_000),
                Breakable(Items.BLESSED_DIZANAS_QUIVER, Items.BLESSED_DIZANAS_QUIVER_BROKEN, 0, 400_000),
            )

    val ALL: Collection<Breakable> get() = entries.values

    fun breakableFor(itemId: Int): Breakable? = entries[gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics.base(itemId)]

    /** The [Breakable] a broken item [brokenId] repairs back into, or `null` if it isn't one of these. */
    fun forBroken(brokenId: Int): Breakable? = byBrokenId[brokenId]

    /**
     * Removes breakable and ornamented stacks from a Wilderness death's lost list so [DeathExecutor]
     * never drops them as-is; returns the filtered result and the removed stacks for [execute].
     */
    /**
     * Items with their own OSRS conversion on an unprotected PvP death (owner 2026-09-26: unchanged). Every other
     * untradeable - including the broken-id [entries] and the rune pouch - follows [UntradeableDeathProtection].
     */
    /**
     * Death audit 2026-10-04 (owner: "OSRS conversion" for charged/imbued/modified gear; data agent-handoffs/
     * perdu-death-data-2026-10-04.md). What the killer receives for these unprotected items, OSRS Wiki:
     *  - imbued rings: "dying to another player will cause the imbued ring to lose its imbued status" -> the plain ring;
     *    "Ring of suffering (r)/(ri)": the plain ring, the recoil charges are lost;
     *  - "Magic shortbow (i)": "will drop a regular magic shortbow for the person who killed them";
     *  - Slayer helmets (any): "Dropped to the PKer as a black mask ... The other parts are lost";
     *  - "Neitiznot faceguard": "If lost in PvP, it will revert to the normal helm of Neitiznot and basilisk jaw";
     *  - Amulet of rancour (s), volcanic/frozen whip, painted dark bows: "Dropped to the PKer as base item, recolour is destroyed";
     *  - Lava/Steam battlestaff (or): "the staff will revert to its default appearance";
     *  - Dragonfire ward / Ancient wyvern shield: "when recovered, the ... will be completely uncharged".
     * Venator bow and Tonalztics of Ralos ("Chargable items": "the tradeable uncharged item, and ... the items that would result
     * from uncharging the item") are in [killerItems] with their charges.
     */
    /** Imported OSRS Slayer helmet (i) (p48-items import; no constant in [Items]). */
    const val SLAYER_HELMET_I = 25484

    /** Imported OSRS Ring of wealth (i) 25487 (uncharged) and (i5)..(i1) 25488..25492 -> the plain ring with the same charges. */
    const val RING_OF_WEALTH_I_IMBUE_COINS = 50_000

    /**
     * SALVE-EI-DOOD (owner 30-11, A). OSRS Wiki "Ring of wealth (i)": "the imbue will be removed from the ring and converted to
     * 50,000 coins. In a PvP death, the coins appear in the inventory of the player who killed you". Unprotected, the killer gets
     * the plain (tradeable) ring and those coins. ADAPTED: this 667 cache has no Ring of wealth (5), so (i5) becomes (4).
     */
    val RING_OF_WEALTH_I_PLAIN: Map<Int, Int> =
        mapOf(
            25487 to Items.RING_OF_WEALTH, 25488 to Items.RING_OF_WEALTH_4, 25489 to Items.RING_OF_WEALTH_4,
            25490 to Items.RING_OF_WEALTH_3, 25491 to Items.RING_OF_WEALTH_2, 25492 to Items.RING_OF_WEALTH_1,
        )

    val PVP_BASE: Map<Int, List<Int>> =
        mapOf(
            Items.RING_OF_THE_GODS_I to listOf(Items.RING_OF_THE_GODS),
            // OSRS Wiki "Chugging barrel": lost in PvP it "will revert to its tradeable, disassembled state, dropping as loot to the PKer,
            // and the potions inside will be deleted" - also below level 20 Wilderness.
            gg.rsmod.plugins.content.items.potion.ChuggingBarrel.ASSEMBLED to listOf(gg.rsmod.plugins.content.items.potion.ChuggingBarrel.LOOSE),
            Items.TYRANNICAL_RING_I to listOf(Items.TYRANNICAL_RING),
            Items.TREASONOUS_RING_I to listOf(Items.TREASONOUS_RING),
            Items.RING_OF_SUFFERING_I to listOf(Items.RING_OF_SUFFERING),
            Items.RING_OF_SUFFERING_R to listOf(Items.RING_OF_SUFFERING),
            Items.RING_OF_SUFFERING_RI to listOf(Items.RING_OF_SUFFERING),
            // Owner 2026-10-06 ("yes give berserker ring to"): the same OSRS rule on "Berserker ring (i)" / "Warrior ring (i)".
            Items.BERSERKER_RING_I to listOf(Items.BERSERKER_RING),
            Items.WARRIOR_RING_I to listOf(Items.WARRIOR_RING),
            // Owner 2026-10-06 ("Yes, 20,000 Loyalty"): Seers ring (i) / Archers ring (i), the same imbue route and refund.
            Items.SEERS_RING_I to listOf(Items.SEERS_RING),
            Items.ARCHERS_RING_I to listOf(Items.ARCHERS_RING),
            // N537 (owner 2026-11-02: '(i)-items horen onruilbaar - geldt voor meer items'): the other imbued rings of this cache are
            // untradeable now and lose their imbue the same way (the killer gets the tradeable plain ring). Lunar ring (i) and Ring of
            // charos (a)(i) have an untradeable base: they follow the untradeable rules (Perdu).
            Items.GOLD_RING_I to listOf(Items.GOLD_RING),
            Items.SAPPHIRE_RING_I to listOf(Items.SAPPHIRE_RING),
            Items.EMERALD_RING_I to listOf(Items.EMERALD_RING),
            Items.RUBY_RING_I to listOf(Items.RUBY_RING),
            Items.DIAMOND_RING_I to listOf(Items.DIAMOND_RING),
            Items.DRAGONSTONE_RING_I to listOf(Items.DRAGONSTONE_RING),
            Items.ONYX_RING_I to listOf(Items.ONYX_RING),
            Items.MAGIC_SHORTBOW_I to listOf(Items.MAGIC_SHORTBOW),
            Items.SLAYER_HELMET to listOf(Items.BLACK_MASK),
            Items.SLAYER_HELMET_E to listOf(Items.BLACK_MASK),
            Items.SLAYER_HELMET_CHARGED to listOf(Items.BLACK_MASK),
            Items.FULL_SLAYER_HELMET to listOf(Items.BLACK_MASK),
            Items.FULL_SLAYER_HELMET_E to listOf(Items.BLACK_MASK),
            Items.FULL_SLAYER_HELMET_CHARGED to listOf(Items.BLACK_MASK),
            // SALVE-EI-DOOD (owner 30-11, A): the imported OSRS Slayer helmet (i) the same ("Slayer helmet (imbued or
            // non-imbued): Dropped to the PKer as a black mask"). No imbue refund: this server sells no imbue route for it.
            SLAYER_HELMET_I to listOf(Items.BLACK_MASK),
            // OSRS-ONTBREKEND-2012/09: every recoloured Slayer helmet and its (i) the same (the head is lost with the colour).
        ) + gg.rsmod.plugins.content.items.osrs.SlayerHelmColours.ALL.associateWith { listOf(Items.BLACK_MASK) } + mapOf(
            // ENDURANCE-RING-TRADEABLE (01-12): imported OSRS Ring of endurance 25469 (charged, untradeable) - Wiki has no own PvP rule,
            // so "Items Kept on Death" chargeable items: the killer gets the tradeable uncharged ring 25470; the stamina charges are lost
            // ("All of the stamina charges will not be refunded upon uncharging the ring").
            25469 to listOf(25470),
            // OSRS-ONTBREKEND-2012/03+04 (Nigel upgrades, OsrsRaidUpgrades): the killer gets the plain item, the upgrade is lost - the
            // holy staff as the uncharged Sanguinesti staff (charges lost, like the Sanguinesti), the blazing bulwark as Dinh's bulwark.
            gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF to listOf(Items.SANGUINESTI_STAFF_UNCHARGED),
            gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.HOLY_SANGUINESTI_STAFF_UNCHARGED to listOf(Items.SANGUINESTI_STAFF_UNCHARGED),
            gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.DINHS_BLAZING_BULWARK to listOf(gg.rsmod.plugins.content.items.osrs.OsrsRaidUpgrades.DINHS_BULWARK),
            Items.NEITIZNOT_FACEGUARD to listOf(Items.HELM_OF_NEITIZNOT, Items.BASILISK_JAW),
            Items.AMULET_OF_RANCOUR_S to listOf(Items.AMULET_OF_RANCOUR),
            Items.VOLCANIC_ABYSSAL_WHIP to listOf(Items.ABYSSAL_WHIP),
            Items.FROZEN_ABYSSAL_WHIP to listOf(Items.ABYSSAL_WHIP),
            Items.DARK_BOW_GREEN to listOf(Items.DARK_BOW),
            Items.DARK_BOW_BLUE to listOf(Items.DARK_BOW),
            Items.DARK_BOW_YELLOW to listOf(Items.DARK_BOW),
            Items.DARK_BOW_WHITE to listOf(Items.DARK_BOW),
            Items.LAVA_BATTLESTAFF_OR to listOf(Items.LAVA_BATTLESTAFF),
            Items.STEAM_BATTLESTAFF_OR to listOf(Items.STEAM_BATTLESTAFF),
            Items.MYSTIC_STEAM_STAFF_OR to listOf(Items.MYSTIC_STEAM_STAFF),
            // Night run 26-12: the charged shield is untradeable since it works as in OSRS; the killer got 1,200,000 coins instead of the shield.
            Items.DRAGONFIRE_SHIELD to listOf(Items.DRAGONFIRE_SHIELD_11284),
            // The upgrades of Nigel's shop: the killer gets the plain weapon, as with the Holy sanguinesti staff; it was 2.4-3 million coins.
            gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.HOLY_GHRAZI_RAPIER to listOf(gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.GHRAZI_RAPIER),
            gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.HOLY_SCYTHE_OF_VITUR_UNCHARGED to listOf(gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.SCYTHE_OF_VITUR_UNCHARGED),
            gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.SANGUINE_SCYTHE_OF_VITUR_UNCHARGED to listOf(gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons.SCYTHE_OF_VITUR_UNCHARGED),
            Items.DRAGONFIRE_WARD to listOf(Items.DRAGONFIRE_WARD_UNCHARGED),
            Items.ANCIENT_WYVERN_SHIELD to listOf(Items.ANCIENT_WYVERN_SHIELD_UNCHARGED),
            // Owner Q14=A (2026-10-06), OSRS Wiki "Elidinis' ward (f)": "it can be dismantled to return the sigil and ward. However, the
            // soul runes will not be returned" - the killer gets the tradeable parts, the soul runes are lost. "Elidinis' ward (or)":
            // the same, and "the Menaphite ornament kit will be placed in their gravestone" ([VICTIM_GRAVE]).
            Items.ELIDINIS_WARD_F to listOf(Items.ELIDINIS_WARD, Items.ARCANE_SIGIL),
            Items.ELIDINIS_WARD_OR to listOf(Items.ELIDINIS_WARD, Items.ARCANE_SIGIL),
            // Owner 2026-10-06 ("Killer gets hydra leather"): no OSRS PvP rule on "Ferocious gloves"; "Items Kept on Death" - untradeables
            // are "converted into their tradeable form and offered to the killer", and the gloves revert to hydra leather at the machine.
            Items.FEROCIOUS_GLOVES to listOf(Items.HYDRA_LEATHER),
            // N570: "Items Kept on Death" - untradeables are "converted into their tradeable form and offered to the killer"; the
            // Slayer's staff (e) is a Slayer's staff plus an enchantment that "crumbles to dust", so the killer gets the staff.
            Items.SLAYERS_STAFF_E to listOf(Items.SLAYERS_STAFF),
        ) + BOUNTY_HUNTER_KITTED.associateWith { listOf(OsrsOrnamentKits.forOrnamented(it)!!.base) } +
            // CONSTRUCTION-99 deel 7, OSRS Wiki "Heraldic helmet (Construction)" / "Heraldic kiteshield (Construction)": killed by
            // another player, "the helm will convert into a steel/adamant/rune full helm if it is not protected upon death".
            gg.rsmod.plugins.content.areas.poh.PohHeraldry.PAINTED_TO_BASE.mapValues { listOf(it.value) }

    /**
     * Owner 2026-10-06 ("OSRS rule"), OSRS Wiki "Heavy ballista ornament kit" / "Elder chaos robes ornament kit" (Bounty Hunter, 24 May
     * 2023): "When a kitted item is lost to a PvP death, the item will be lost to the killer but the kit will be sent to the gravestone."
     * The killer gets the base item ([PVP_BASE]), the kit goes to the victim's gravestone ([VICTIM_GRAVE]); the Dagon'hai robes ornament
     * kit is the same Bounty Hunter kit family. Base and kit come from the [OsrsOrnamentKits] rows.
     */
    val BOUNTY_HUNTER_KITTED: Set<Int>
        get() =
            setOf(
                Items.HEAVY_BALLISTA_OR,
                Items.ELDER_CHAOS_TOP_OR, Items.ELDER_CHAOS_ROBE_OR, Items.ELDER_CHAOS_HOOD_OR,
                Items.DAGONHAI_HAT_OR, Items.DAGONHAI_ROBE_TOP_OR, Items.DAGONHAI_ROBE_BOTTOM_OR,
            )

    /**
     * Owner Q14=A (2026-10-06), OSRS Wiki "Granite maul (ornate handle)": "When this weapon is lost on death in PvP, it is converted
     * to 90% of Grand Exchange price of the granite maul and the ornate maul handle." Item -> the parts whose guide price counts.
     */
    val PVP_COINS_FROM_PARTS: Map<Int, List<Int>> =
        mapOf(Items.GRANITE_MAUL_ORNATE_HANDLE to listOf(Items.GRANITE_MAUL, Items.ORNATE_MAUL_HANDLE))

    const val PARTS_COINS_PERCENT = 90L

    /**
     * What an unprotected PvP conversion sends to the VICTIM's gravestone (owner Q14=A, 2026-10-06):
     *  - "Elidinis' ward (or)": "If a player loses Elidinis' ward (or) in a PvP death, the Menaphite ornament kit will be placed in
     *    their gravestone" (the kit comes from the [OsrsOrnamentKits] row);
     *  - Slayer helmets, "Items Kept on Death": "Dropped to the PKer as a black mask. The imbue cost is refunded to the victim. The
     *    other parts are lost." ADAPTED: this server's imbued tier is the 667 Full slayer helmet, paid for with a hexcrest and a
     *    focus sight (slayer_helmet.plugin.kts) instead of points or a scroll of imbuing, so those two parts are the refund. The
     *    plain Slayer helmet (e)/(charged) carry a Summoning enchantment, not a paid imbue: no refund; the stored Summoning scrolls
     *    go to the killer ([storedScrolls]);
     *  - Bounty Hunter kitted items ([BOUNTY_HUNTER_KITTED]): the ornament kit.
     */
    val VICTIM_GRAVE: Map<Int, List<Int>> by lazy {
        val fullHelmetImbue = listOf(Items.HEXCREST, Items.FOCUS_SIGHT)
        mapOf(
            Items.ELIDINIS_WARD_OR to listOfNotNull(OsrsOrnamentKits.forOrnamented(Items.ELIDINIS_WARD_OR)?.kit),
            Items.FULL_SLAYER_HELMET to fullHelmetImbue,
            Items.FULL_SLAYER_HELMET_E to fullHelmetImbue,
            Items.FULL_SLAYER_HELMET_CHARGED to fullHelmetImbue,
        ) + BOUNTY_HUNTER_KITTED.associateWith { listOf(OsrsOrnamentKits.forOrnamented(it)!!.kit) } +
            // K01 deel 5 (owner 2026-10-25: every kit untradeable, never lost): every kitted item's kit, the Blazing blowpipe's kit
            // and a carried kit itself go to the victim's gravestone (OrnamentKitRules).
            kitToGrave.associateWith { listOf(OsrsOrnamentKits.forOrnamented(it)!!.kit) } +
            mapOf(Items.BLAZING_BLOWPIPE to listOf(Items.BLOWPIPE_ORNAMENT_KIT)) +
            gg.rsmod.plugins.content.items.osrs.OrnamentKitRules.KITS.associateWith { listOf(it) }
    }

    /** Kitted items whose plain item goes to the killer and whose kit to the victim's gravestone (the rows without another rule). */
    private val kitToGrave: Set<Int> by lazy {
        gg.rsmod.plugins.content.items.osrs.OrnamentKitRules.KIT_TO_GRAVE - BOUNTY_HUNTER_KITTED - Items.ELIDINIS_WARD_OR - entries.keys -
            gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.KEPT_LIKE_BASE
    }

    /**
     * Imbued items whose unprotected PvP death refunds the imbue to the victim (owner Q14=A, 2026-10-06). OSRS Wiki "Ring of the
     * gods (i)" / "Tyrannical ring (i)" / "Treasonous ring (i)" / "Ring of suffering (i)": "If not protected, dying to another player
     * will cause the imbued ring to lose its imbued status, but the player will be reimbursed the Nightmare Zone points, Zeal Tokens,
     * or Scroll of imbuing". The killer gets the plain ring ([PVP_BASE]); the refund is the price of the one imbue route this server
     * sells for the ring ([StoreCatalogue] "Imbue services": the base ring + Deadman Points, or for the Berserker / Warrior / Seers /
     * Archers ring (owner 2026-10-06, same wiki sentence on their (i) pages) + 20,000 Loyalty Points), in that route's currency.
     */
    val IMBUE_REFUNDED: Set<Int> =
        setOf(
            Items.RING_OF_THE_GODS_I, Items.TYRANNICAL_RING_I, Items.TREASONOUS_RING_I, Items.RING_OF_SUFFERING_I, Items.RING_OF_SUFFERING_RI,
            Items.BERSERKER_RING_I, Items.WARRIOR_RING_I, Items.SEERS_RING_I, Items.ARCHERS_RING_I,
        )

    data class ImbueRefund(val currency: gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Currency, val points: Int)

    /** The imbue refund of one [itemId] (null when it has none); a missing or ambiguous shop route is a PROBLEM line, no refund. */
    fun imbueRefund(itemId: Int): ImbueRefund? {
        if (itemId !in IMBUE_REFUNDED) return null
        val routes =
            gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.ENTRIES.filter {
                it.kind == gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Kind.UPGRADE && it.purchaseItem == itemId
            }
        val route = routes.singleOrNull()
        if (route == null) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.ITEM) {
                "PvP imbue refund: item $itemId has ${routes.size} imbue routes in StoreCatalogue (need exactly 1) - no refund"
            }
            return null
        }
        return ImbueRefund(route.currency, route.price)
    }

    /**
     * N503 D13/D14 (owner 2026-11-01): a pet or a burden trinket lost on a PvP death goes to the victim's gravestone as itself (its
     * attributes kept) - never to the killer, never kept.
     */
    fun petOrTrinket(itemId: Int): Boolean =
        gg.rsmod.plugins.content.skills.summoning.Pets.isPetItem(itemId) || gg.rsmod.plugins.content.skills.summoning.BurdenTrinkets.isTrinket(itemId)

    /** Victim-side items of a converted [item] ([VICTIM_GRAVE]), per stack. */
    fun victimGraveItems(item: Item): List<Item> =
        if (petOrTrinket(item.id) || ClueDeathItems.contains(item.id)) listOf(Item(item)) else VICTIM_GRAVE[item.id]?.map { Item(it, item.amount) } ?: emptyList()

    fun converts(itemId: Int): Boolean {
        // OSRS-ONTBREKEND-2012/11: an (or) item converts (plain item to the killer, kit to the gravestone) unless its base is one
        // of the lockable untradeables, which keep the base's own rule (OsrsOrnaments2012.KEPT_LIKE_BASE).
        if (itemId in gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012.BASE_OF) return itemId in kitToGrave
        val base = gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics.base(itemId)!!
        if (base != itemId) {
            // An Elven Clan colour is only a look: it converts exactly when the standard item does.
            if (itemId in gg.rsmod.plugins.content.items.osrs.CrystalColours.BASE) return converts(base)
            val skin = gg.rsmod.plugins.content.mechanics.deadman.NigelRewardStore.active?.contract?.skins?.firstOrNull { it.cosmetic == itemId }
            // Imbued god capes break/Perdu like their base, handled by UntradeableDeathProtection.
            return skin?.unlock != gg.rsmod.plugins.content.mechanics.deadman.NigelRewardStore.Reward.CAPE_FABRIC || converts(base)
        }
        return gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.FORTUITY.matches(itemId) || gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.isChargedScythe(itemId) ||
            petOrTrinket(itemId) || ClueDeathItems.contains(itemId) || itemId in PVP_BASE || itemId in RING_OF_WEALTH_I_PLAIN || itemId in PVP_COINS_FROM_PARTS || itemId == Items.VENATOR_BOW || itemId == Items.TONALZTICS_OF_RALOS ||
            OsrsOrnamentKits.forPvpConversion(itemId) != null || itemId in kitToGrave ||
            gg.rsmod.plugins.content.items.osrs.OrnamentKitRules.isKit(itemId) || itemId == Items.TOXIC_BLOWPIPE ||
            itemId == Items.BLAZING_BLOWPIPE ||
            itemId == Items.BOW_OF_FAERDHINEN || itemId == Items.AMULET_OF_BLOOD_FURY || itemId == Items.TOXIC_STAFF_OF_THE_DEAD ||
            itemId in gg.rsmod.plugins.content.items.osrs.AvernicTreads.UPGRADED || itemId == Items.ANCIENT_SCEPTRE ||
            itemId in gg.rsmod.plugins.content.items.osrs.Demonbane.SYNAPSE_PRODUCTS ||
            gg.rsmod.plugins.content.items.osrs.PoweredStaves.chargedTierOf(itemId) != null ||
            gg.rsmod.plugins.content.items.osrs.RevenantWeapons.isCharged(itemId) ||
            itemId in gg.rsmod.plugins.content.items.osrs.RevenantBows.UNCHARGED_FOR || itemId == Items.SERPENTINE_HELM ||
            itemId == Items.BRACELET_OF_ETHEREUM ||
            pointsDeath(itemId) || crystalSeedOnDeath(itemId) != null
    }

    /**
     * OSRS Wiki "Crystal equipment": "Upon death in the Wilderness, the killer will receive the seed form of the crystal equipment."
     * Crystal armour (active or inactive) gives its Crystal armour seeds (as many as its Revert returns: helm 1, legs 2, body 3,
     * [gg.rsmod.plugins.content.items.osrs.CrystalEquipment.revertSeedCount]), the classic OSRS crystal bow its Crystal seed. The Bow of Faerdhinen has its own rule (inactive bow).
     */
    fun crystalSeedOnDeath(itemId: Int): Int? =
        gg.rsmod.plugins.content.items.osrs.CrystalEquipment.REVERT_SEED[itemId]
            ?: if (itemId == Items.CRYSTAL_BOW_OSRS || itemId == Items.CRYSTAL_BOW_OSRS_INACTIVE) Items.CRYSTAL_SEED else null

    /**
     * OSRS Wiki "Items Kept on Death", rows "Degradeable items" / "Degraded items" (Barrows and Moon equipment): PvP - "Dropped to
     * the PKer as the item's broken version". "Amulet of the Damned": the used amulet "will turn to dust" on death (the full one
     * drops as usual). Audit 2026-10-04 (degradation), [gg.rsmod.plugins.content.items.armor.CombatPoints].
     */
    fun pointsDeath(itemId: Int): Boolean {
        val chain = gg.rsmod.plugins.content.items.armor.CombatPoints.chainFor(itemId) ?: return false
        return chain.end >= 0 || itemId != chain.unused
    }

    fun split(result: DeathResolutionResult): Pair<DeathResolutionResult, List<DeathSlotItem>> {
        if (result.context != DeathContext.WILDERNESS_PVP) return result to emptyList()
        val (converting, rest) = result.itemRisk.lost.partition { converts(it.item.id) }
        if (converting.isEmpty()) return result to emptyList()
        return result.copy(itemRisk = result.itemRisk.copy(lost = rest)) to converting
    }

    /**
     * Converts each stack for the killer (its OSRS conversion) - broken items and repair coins are [UntradeableDeathProtection]'s job.
     *
     * Owner 2026-09-18 (#6): every killer-bound item goes through [drop] instead of straight onto the
     * floor, so `death.plugin.kts` can feed it into the same loot-key plan as the plain lost items -
     * a kill gives a loot key OR ground loot, never a key with converted loot lying beside it. The
     * default sink spawns ground loot, for callers outside the loot-key flow.
     */
    /**
     * @param toGrave receives the victim-side items ([VICTIM_GRAVE]); `death.plugin.kts` puts them in the victim's gravestone.
     * @param prices Grand Exchange guide prices for [PVP_COINS_FROM_PARTS].
     */
    fun execute(
        world: World,
        result: DeathResolutionResult,
        breaking: List<DeathSlotItem>,
        toGrave: (Item) -> Unit = {},
        prices: ItemRiskValueProvider = GuidePriceValueProvider(world),
        drop: (Item) -> Unit = { world.spawn(PvpLootTimes.groundItem(it, result.victim.tile, result.killer)) },
    ): Int {
        val victim = result.victim
        var equipmentChanged = false
        for (slotItem in breaking) {
            val container =
                when (slotItem.source) {
                    DeathContainerSource.INVENTORY -> victim.inventory
                    DeathContainerSource.EQUIPMENT -> victim.equipment
                }
            val current = container[slotItem.slot]?.takeIf { it.id == slotItem.item.id } ?: continue
            val loot = killerItems(current, prices, victim) ?: continue
            container[slotItem.slot] = null
            if (slotItem.source == DeathContainerSource.EQUIPMENT) equipmentChanged = true
            loot.forEach(drop)
            if (current.id == gg.rsmod.plugins.content.items.potion.ChuggingBarrel.ASSEMBLED) gg.rsmod.plugins.content.items.potion.ChuggingBarrel.clear(victim)
            if (storedScrolls(victim, current) != null) {
                victim.attr.remove(gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear.SCROLL_ATTR)
                victim.attr.remove(gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear.COUNT_ATTR)
            }
            victimGraveItems(current).forEach(toGrave)
            refundImbue(victim, current)
        }
        if (equipmentChanged) victim.refreshBonuses()
        return 0
    }

    /** Credits the victim the imbue of a lost imbued item ([imbueRefund]) in the currency it was bought with. */
    private fun refundImbue(
        victim: gg.rsmod.game.model.entity.Player,
        item: Item,
    ) {
        val refund = imbueRefund(item.id) ?: return
        val total = refund.points.toLong() * item.amount
        val attr = refund.currency.attr
        gg.rsmod.game.model.attr.PointBalance.adjust(victim.attr, attr, total) // N106: stops at 2,147,483,647
        val name = runCatching { victim.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, item.id)?.name }.getOrNull() ?: "imbued item"
        victim.message("Your $name lost its imbue. You have been refunded ${"%,d".format(total)} ${if (total == 1L) refund.currency.singular else refund.currency.plural}.")
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "PvP imbue refund: ${victim.username} ${item.id}x${item.amount} -> $total ${refund.currency.name}" }
    }

    /**
     * The Summoning scrolls stored in a lost charged helmet (owner 2026-10-06 "Scrolls to killer"), or null. OSRS Wiki "Items Kept on
     * Death", "Chargable items": "drops the items that would result from uncharging the item to the PKer" - uncharging a charged helmet
     * gives back its scrolls ([gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear.uncharge]). The scrolls are kept per player
     * (Void), so only the charged id of a headgear row carries them.
     */
    fun storedScrolls(
        victim: gg.rsmod.game.model.entity.Player,
        item: Item,
    ): Item? {
        val headgear = gg.rsmod.plugins.content.skills.summoning.EnchantedHeadgear
        if (headgear.forItem(item.id)?.charged != item.id) return null
        val scroll = victim.attr[headgear.SCROLL_ATTR] ?: return null
        val count = victim.attr[headgear.COUNT_ATTR] ?: 0
        return if (count > 0) Item(scroll, count) else null
    }

    /**
     * What the killer receives for one unprotected [item] that [converts] (its OSRS conversion), or `null` when it has none and
     * stays where it is. The one source for the real death ([execute]), the Items Kept on Death screen and the risk skull
     * ([DeathRules.pvpLoss]), so the screen shows exactly what the death drops (owner 2026-10-04: "exactly 100%").
     * [prices] (Grand Exchange guide prices) is needed for the [PVP_COINS_FROM_PARTS] items; every real caller passes it.
     * [victim] adds the Summoning scrolls stored in a charged helmet ([storedScrolls]); every real caller passes it.
     */
    fun killerItems(
        item: Item,
        prices: ItemRiskValueProvider? = null,
        victim: gg.rsmod.game.model.entity.Player? = null,
    ): List<Item>? = conversion(item, prices, victim)?.map { coinsForUntradeable(it, victim) }

    /**
     * Night run 26-12: what is left after the kit or the recolour comes off can itself be untradeable (a god book, Iban's staff, a Keris
     * partisan, a corrupted Bow of Faerdhinen). The killer then gets what that plain item gives on a death, its coins - never the item.
     */
    internal val UNTRADEABLE_BASES =
        setOf(
            Items.HOLY_BOOK, Items.UNHOLY_BOOK, Items.BOOK_OF_BALANCE, Items.BOOK_OF_LAW, Items.BOOK_OF_WAR, Items.BOOK_OF_DARKNESS,
            Items.IBANS_STAFF, 24649 /* Keris partisan */, Items.BOW_OF_FAERDHINEN_C,
        )

    private fun coinsForUntradeable(
        item: Item,
        victim: gg.rsmod.game.model.entity.Player?,
    ): Item {
        if (item.id !in UNTRADEABLE_BASES) return item
        val definitions = victim?.world?.definitions ?: return item
        val coins = UntradeableDeathProtection.lostCoins(definitions, item)
        return if (coins > 0) Item(Items.COINS_995, coins.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) else item
    }

    private fun conversion(
        item: Item,
        prices: ItemRiskValueProvider?,
        victim: gg.rsmod.game.model.entity.Player?,
    ): List<Item>? {
        val id = item.id
        gg.rsmod.plugins.content.mechanics.deadman.DeadmanCosmetics.baseItem(item)?.let { base -> return conversion(base, prices, victim) ?: listOf(base) }
        // OSRS-ONTBREKEND-2012/11: an Abyssal tentacle (or) reaches here as its base: "If the abyssal tentacle is not protected upon
        // death, it will fully degrade into a kraken tentacle" (the plain one degrades before the split, AbyssalTentacle.degradeLost).
        if (id == Items.ABYSSAL_TENTACLE) return listOf(Item(Items.KRAKEN_TENTACLE, item.amount))
        if (gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.FORTUITY.matches(id)) return listOfNotNull(
            gg.rsmod.plugins.content.mechanics.deadman.Dmm2Ids.ItemId.FORTUITY_EMPTY.local?.let { Item(it) }, Item(Items.COINS_995, gg.rsmod.plugins.content.mechanics.deadman.DeadmanTrinkets.FORTUITY_DEPOSIT))
        gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons.scytheEmptyOf(id)?.let { return conversion(Item(it), prices, victim) ?: listOf(Item(it)) }
        if (ClueDeathItems.contains(id)) return emptyList()
        PVP_BASE[id]?.let { parts -> return parts.map { Item(it, item.amount) } + listOfNotNull(victim?.let { storedScrolls(it, item) }) }
        RING_OF_WEALTH_I_PLAIN[id]?.let { plain ->
            return listOf(Item(plain, item.amount), Item(Items.COINS_995, RING_OF_WEALTH_I_IMBUE_COINS * item.amount))
        }
        PVP_COINS_FROM_PARTS[id]?.let { parts -> return partsCoins(id, parts, item.amount, prices) }
        if (id == Items.VENATOR_BOW) {
            return listOfNotNull(Item(Items.VENATOR_BOW_UNCHARGED, 1), gg.rsmod.plugins.content.items.osrs.VenatorBow.essence(item).takeIf { it > 0 }?.let { Item(Items.ANCIENT_ESSENCE, it) })
        }
        if (id == Items.TONALZTICS_OF_RALOS) {
            return listOfNotNull(Item(Items.TONALZTICS_OF_RALOS_UNCHARGED, 1), gg.rsmod.plugins.content.items.osrs.Tonalztics.charges(item).takeIf { it > 0 }?.let { Item(Items.SUNFIRE_SPLINTERS, it) })
        }
        if (id == Items.TOXIC_BLOWPIPE || id == Items.BLAZING_BLOWPIPE) {
            // OSRS Wiki "Toxic blowpipe": unprotected, "all scale and dart charges will appear on the floor alongside
            // the blowpipe" - the empty blowpipe, its darts and its scales drop for the killer. Blazing blowpipe: the Toxic
            // blowpipe as well; its kit (untradeable, K01 deel 5) goes to the victim's gravestone ([VICTIM_GRAVE]).
            val loot = mutableListOf(Item(Items.TOXIC_BLOWPIPE_EMPTY, 1))
            Blowpipe.dart(item)?.let { loot += Item(it.itemId, Blowpipe.darts(item)) }
            Blowpipe.scales(item).takeIf { it > 0 }?.let { loot += Item(Items.ZULRAHS_SCALES, it) }
            return loot
        }
        // OSRS Wiki "Crystal body": on a PvP death "the body will revert to 3 crystal armour seeds" (legs 2, helm 1).
        crystalSeedOnDeath(id)?.let { seed -> return List(gg.rsmod.plugins.content.items.osrs.CrystalEquipment.revertSeedCount(id)) { Item(seed, 1) } }
        if (pointsDeath(id)) {
            // OSRS Wiki "Items Kept on Death": Barrows and Moon equipment are "dropped to the PKer as the item's broken version".
            val chain = gg.rsmod.plugins.content.items.armor.CombatPoints.chainFor(id)!!
            return if (chain.end >= 0) listOf(Item(chain.end, item.amount)) else emptyList()
        }
        // OSRS Wiki "Bow of Faerdhinen": "On unprotected death in PvP, the inactive bow is dropped, and all shards used
        // to charge it will be lost."
        if (id == Items.BOW_OF_FAERDHINEN) return listOf(Item(Items.BOW_OF_FAERDHINEN_INACTIVE, 1))
        // OSRS Wiki "Amulet of blood fury": unprotected PvP death - "the amulet is converted to a normal amulet of fury;
        // the blood shard and any remaining charges are lost" (the fury is lost to the killer as usual).
        if (id == Items.AMULET_OF_BLOOD_FURY) return listOf(Item(Items.AMULET_OF_FURY, 1))
        // OSRS Wiki "Ancient sceptre": "Unprotected PvP deaths convert it to an Ancient staff for the killer" (the icon is lost).
        if (id == Items.ANCIENT_SCEPTRE) return listOf(Item(Items.ANCIENT_STAFF, 1))
        // OSRS Wiki "Emberlight", "Scorching bow", "Purging staff" (2026-09-17): "A player killer will receive the synapse from their
        // opponent if it is not one of the protected items." The rest of the weapon is lost.
        if (id in gg.rsmod.plugins.content.items.osrs.Demonbane.SYNAPSE_PRODUCTS) return listOf(Item(Items.TORMENTED_SYNAPSE, 1))
        if (gg.rsmod.plugins.content.items.osrs.RevenantWeapons.isCharged(id)) {
            // OSRS Wiki (revenant weapons): "Upon death in the Wilderness, stored ether is always dropped" - the killer gets the
            // uncharged weapon and every ether, the activation deposit included (the Uncharge refund).
            val (uncharged, ether) = gg.rsmod.plugins.content.items.osrs.RevenantWeapons.uncharge(item)
            return listOf(Item(uncharged.id, 1), Item(Items.REVENANT_ETHER, ether))
        }
        if (id in gg.rsmod.plugins.content.items.osrs.RevenantBows.UNCHARGED_FOR) {
            // OSRS Wiki "Craw's bow": "any revenant ether stored as ammo within the bow will always be dropped and the initial
            // 1,000 activation ether will always disappear"; "Webweaver bow": "... will always be dropped and the initial 1,000
            // activation ether will always be provided to the killer". The killer gets the uncharged bow as well.
            val loot = mutableListOf(Item(gg.rsmod.plugins.content.items.osrs.RevenantBows.UNCHARGED_FOR.getValue(id), 1))
            revenantBowEther(item).takeIf { it > 0 }?.let { loot += Item(Items.REVENANT_ETHER, it) }
            return loot
        }
        if (id == Items.BRACELET_OF_ETHEREUM) {
            // HERC-DOODREGELS-ZENYTE: OSRS Wiki "Bracelet of ethereum": "always lost on death, and any ether stored within it will be
            // dropped as well ... player killers will always receive the remaining ether within it as loot". Zenyte
            // BraceletOfEthereumItemAction.kt:15-21: the uncharged bracelet plus the stored ether. Before, the charged (untradeable)
            // bracelet went the untradeable route (killer got High Alchemy coins, the ether vanished).
            val ether = gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantGear.ether(item)
            return listOfNotNull(Item(Items.BRACELET_OF_ETHEREUM_UNCHARGED, item.amount), ether.takeIf { it > 0 }?.let { Item(Items.REVENANT_ETHER, it) })
        }
        if (id == Items.SERPENTINE_HELM) {
            // OSRS Wiki "Serpentine helm": "If a player dies with the helmet in PvP and it is not protected, any scales that were
            // used to charge it will appear on the floor along with the uncharged helmet."
            val scales = gg.rsmod.plugins.content.items.osrs.SerpentineHelm.scales(item)
            return listOfNotNull(Item(Items.SERPENTINE_HELM_UNCHARGED, 1), scales.takeIf { it > 0 }?.let { Item(Items.ZULRAHS_SCALES, it) })
        }
        gg.rsmod.plugins.content.items.osrs.PoweredStaves.chargedTierOf(id)?.let {
            // OSRS Wiki "Trident of the Seas": "If lost on death, only the uncharged trident will appear on the
            // floor" - explicitly sourced for both tridents. SOURCE_GAP (ADAPTED): the Sanguinesti staff's own page
            // does not restate this, but it is the same charged-powered-staff mechanic (`PoweredStaves.Staff`) and
            // this is applied to it too rather than leaving its charges droppable intact - flagged, not silently
            // assumed equally sourced.
            return listOf(Item(it.uncharged, 1))
        }
        if (id in gg.rsmod.plugins.content.items.osrs.AvernicTreads.UPGRADED) {
            // OSRS Wiki "Avernic treads": "the base avernic treads and any applied boots will be dropped for the killer and all
            // used tears will be lost."
            return listOf(Item(Items.AVERNIC_TREADS, 1)) +
                gg.rsmod.plugins.content.items.osrs.AvernicTreads.appliedBoots(id).map { Item(it, 1) }
        }
        if (id == Items.TOXIC_STAFF_OF_THE_DEAD) {
            // OSRS Wiki "Toxic staff of the dead": "any scales that were used to charge it will appear on the floor along with
            // the uncharged staff."
            val scales = StaffOfTheDead.scales(item)
            return listOfNotNull(Item(Items.TOXIC_STAFF_UNCHARGED, 1), scales.takeIf { it > 0 }?.let { Item(Items.ZULRAHS_SCALES, it) })
        }
        // K01 deel 5: a carried kit is never lost - it goes to the victim's gravestone ([VICTIM_GRAVE]), nothing for the killer.
        if (gg.rsmod.plugins.content.items.osrs.OrnamentKitRules.isKit(id)) return emptyList()
        // N503 D13/D14: a pet or a burden trinket goes to the victim's gravestone ([victimGraveItems]), nothing for the killer.
        if (petOrTrinket(id)) return emptyList()
        // "Items Kept on Death": dropped to the PKer as the non-ornamented item; its kit goes to the victim's gravestone (every kit is
        // untradeable since K01 deel 5 - before, the PKer got the tradeable kit as well).
        if (id in kitToGrave) return listOf(Item(OsrsOrnamentKits.forOrnamented(id)!!.base, item.amount))
        OsrsOrnamentKits.forPvpConversion(id)?.let { return listOf(Item(it.base, item.amount), Item(it.kit, item.amount)) }
        return null
    }

    /**
     * [PARTS_COINS_PERCENT] of the parts' Grand Exchange guide price, as coins for the killer ([PVP_COINS_FROM_PARTS]). Without a
     * price source, or when the parts have no guide price, nothing can be converted: a PROBLEM line and no coins.
     */
    private fun partsCoins(
        itemId: Int,
        parts: List<Int>,
        amount: Int,
        prices: ItemRiskValueProvider?,
    ): List<Item> {
        if (prices == null) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.ITEM) { "PvP conversion of $itemId to coins called without Grand Exchange prices" }
            return emptyList()
        }
        val each = parts.sumOf { prices.getValue(it).coerceAtLeast(0L) } * PARTS_COINS_PERCENT / 100L
        val coins = (each * amount).coerceAtMost(Int.MAX_VALUE.toLong())
        if (coins <= 0L) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.ITEM) { "PvP conversion of $itemId to coins: parts $parts have no Grand Exchange price" }
            return emptyList()
        }
        return listOf(Item(Items.COINS_995, coins.toInt()))
    }

    /** The ether a lost or protected revenant bow gives the killer: what it stores, plus the 1,000 deposit for the Webweaver bow. */
    private fun revenantBowEther(bow: Item): Int {
        val stored = gg.rsmod.plugins.content.items.osrs.RevenantBows.ether(bow)
        val deposit = if (bow.id == Items.WEBWEAVER_BOW) gg.rsmod.plugins.content.items.osrs.RevenantBows.ACTIVATION_ETHER else 0
        return stored + deposit
    }

    /**
     * Also a protected Ring of wealth (i) (SALVE-EI-DOOD 06): the victim keeps the plain ring, the killer gets the 50,000 imbue coins.
     * OSRS Wiki, every revenant weapon page: on a death in the Wilderness the stored ether "will always be dropped, even if it is
     * one of the player's protected items". A protected chainmace or sceptre keeps its activation and loses only the stored ether;
     * a protected Craw's or Webweaver bow is left uncharged (the deposit disappears, or goes to the killer for the Webweaver bow -
     * [revenantBowEther]). Returns the ether for the killer.
     */
    fun stripProtectedEther(
        victim: gg.rsmod.game.model.entity.Player,
        result: DeathResolutionResult,
    ): List<Item> {
        if (result.context != DeathContext.WILDERNESS_PVP) return emptyList()
        val dropped = mutableListOf<Item>()
        var equipmentChanged = false
        for (slotItem in result.itemRisk.protected) {
            val container =
                when (slotItem.source) {
                    DeathContainerSource.INVENTORY -> victim.inventory
                    DeathContainerSource.EQUIPMENT -> victim.equipment
                }
            val current = container[slotItem.slot]?.takeIf { it.id == slotItem.item.id } ?: continue
            when {
                // SALVE-EI-DOOD 06: OSRS Wiki "Ring of wealth (i)": "regardless if it is an item kept on death, the imbue will be removed
                // from the ring and converted to 50,000 coins. In a PvP death, the coins appear in the inventory of the player who killed you."
                current.id in RING_OF_WEALTH_I_PLAIN -> {
                    dropped += Item(Items.COINS_995, RING_OF_WEALTH_I_IMBUE_COINS * current.amount)
                    container[slotItem.slot] = Item(RING_OF_WEALTH_I_PLAIN.getValue(current.id), current.amount)
                    if (slotItem.source == DeathContainerSource.EQUIPMENT) equipmentChanged = true
                }
                current.id in gg.rsmod.plugins.content.items.osrs.RevenantBows.UNCHARGED_FOR -> {
                    revenantBowEther(current).takeIf { it > 0 }?.let { dropped += Item(Items.REVENANT_ETHER, it) }
                    container[slotItem.slot] = Item(gg.rsmod.plugins.content.items.osrs.RevenantBows.UNCHARGED_FOR.getValue(current.id), 1)
                    if (slotItem.source == DeathContainerSource.EQUIPMENT) equipmentChanged = true
                }
                gg.rsmod.plugins.content.items.osrs.RevenantWeapons.isCharged(current.id) -> {
                    val stored = gg.rsmod.plugins.content.items.osrs.RevenantWeapons.ether(current)
                    if (stored <= 0) continue
                    dropped += Item(Items.REVENANT_ETHER, stored)
                    container[slotItem.slot] =
                        Item(current.id, current.amount).copyAttr(current).also { it.attr[gg.rsmod.game.model.item.ItemAttribute.CHARGES] = 0 }
                    if (slotItem.source == DeathContainerSource.EQUIPMENT) equipmentChanged = true
                }
            }
        }
        if (equipmentChanged) victim.refreshBonuses()
        return dropped
    }

    /**
     * SALVE-EI-DOOD 06: OSRS Wiki "Ring of wealth (i)": on ANY death "the imbue will be removed from the ring and converted to 50,000
     * coins ... in a PvM death, the coins will instead go to your grave". For a PvM death: every Ring of wealth (i) the victim carries
     * becomes the plain ring (same charges) in place, BEFORE the death is resolved; returns the coins for the gravestone. (A PvP death
     * is handled in [killerItems] / [stripProtectedEther]: the coins go to the killer.)
     */
    fun stripWealthImbuePvm(victim: gg.rsmod.game.model.entity.Player): Int {
        var coins = 0
        var worn = false
        listOf(victim.inventory, victim.equipment).forEach { container ->
            for (slot in 0 until container.capacity) {
                val item = container[slot] ?: continue
                val plain = RING_OF_WEALTH_I_PLAIN[item.id] ?: continue
                container[slot] = Item(plain, item.amount)
                coins += RING_OF_WEALTH_I_IMBUE_COINS * item.amount
                if (container === victim.equipment) worn = true
            }
        }
        if (worn) victim.refreshBonuses()
        return coins
    }

    /**
     * OSRS Wiki "Amulet of the Damned" / audit 2026-10-04 (degradation): the used amulet turns to dust on death - PvM and PvP, kept
     * or not (the full amulet goes the normal way). Removed before the death is resolved, so it is never kept, dropped or graved.
     */
    fun crumbleUsedAmulets(victim: gg.rsmod.game.model.entity.Player): Int {
        var crumbled = 0
        listOf(victim.inventory, victim.equipment).forEach { container ->
            for (slot in 0 until container.capacity) {
                if (container[slot]?.id == Items.AMULET_OF_THE_DAMNED) {
                    container[slot] = null
                    crumbled++
                }
            }
        }
        if (crumbled > 0) {
            victim.refreshBonuses()
            victim.message("<col=ff0000>Your amulet of the damned has crumbled to dust.")
        }
        return crumbled
    }
}
