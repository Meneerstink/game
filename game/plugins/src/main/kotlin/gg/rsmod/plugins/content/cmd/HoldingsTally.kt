package gg.rsmod.plugins.content.cmd

import com.google.gson.JsonParser
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.service.Service
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.activity.cox.CoxRewards
import gg.rsmod.plugins.content.activity.duel_arena.DUEL_MATCH_ATTR
import gg.rsmod.plugins.content.activity.party_room.PartyRoom
import gg.rsmod.plugins.content.activity.toa.ToaPersonalReward
import gg.rsmod.plugins.content.inter.pricecheck.PriceChecker
import gg.rsmod.plugins.content.items.cannon.DwarfMultiCannon
import gg.rsmod.plugins.content.mechanics.exchange.GeEscrow
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeOffer
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import gg.rsmod.plugins.content.mechanics.exchange.OfferStatus
import gg.rsmod.plugins.content.mechanics.exchange.OfferType
import gg.rsmod.plugins.content.mechanics.pvp.LootKeys
import java.util.TreeMap

/**
 * TESTPLAN-3012 (owner 30-12: "het hele spel testen en afvinken met bewijs"): everything one player owns, wherever the server keeps it.
 * Count before and after an action; any difference that the action does not explain is an item lost or made.
 *
 * Every place is read from the two things the save is written from - the containers and the persistent attributes - plus what lives
 * outside the save: Grand Exchange offers, open windows that hold items, the duel stake, a placed cannon and the player's own drops on
 * the ground. A trade is not listed: until both accept, the offered items are still in the real inventory (TradeSession works on a copy).
 *
 * Notes count as the item itself. Items inside an item (rune pouch runes, blowpipe darts) count as items. A new saved text attribute has
 * to be put in [ITEM_KEYS] or [NOT_ITEMS]; HoldingsTallyTests fails until it is.
 */
object HoldingsTally {
    class Tally(private val world: World?) {
        /** place -> item id -> amount */
        val places = TreeMap<String, TreeMap<Int, Long>>()

        /** Points, charges and other numbers that must not change by themselves either. */
        val numbers = TreeMap<String, Long>()

        fun add(place: String, id: Int, amount: Long) {
            if (id <= 0 || amount <= 0) return
            places.getOrPut(place) { TreeMap() }.merge(real(id), amount, Long::plus)
        }

        /** The item itself for a note. */
        private fun real(id: Int): Int = world?.definitions?.getNullable(ItemDef::class.java, id)?.takeIf { it.noteTemplateId > 0 }?.noteLinkId ?: id

        fun add(place: String, item: Item) {
            if (item.amount <= 0) return // a bank placeholder
            add(place, item.id, item.amount.toLong())
            val attr = item.attr
            add("$place/inside", attr[ItemAttribute.ATTACHED_ITEM_ID] ?: 0, (attr[ItemAttribute.ATTACHED_ITEM_COUNT] ?: 0).toLong())
            POUCH.forEach { (id, amount) -> add("$place/inside", attr[id] ?: 0, (attr[amount] ?: 0).toLong()) }
            attr[ItemAttribute.CHARGES]?.takeIf { it != 0 }?.let { number("charges:${real(item.id)}", it.toLong()) }
        }

        fun add(place: String, container: ItemContainer?) { container?.rawItems?.forEach { if (it != null) add(place, it) } }

        fun number(name: String, value: Long) { if (value != 0L) numbers.merge(name, value, Long::plus) }

        /** item id -> amount over every place. */
        fun totals(): TreeMap<Int, Long> = TreeMap<Int, Long>().also { all -> places.values.forEach { p -> p.forEach { (id, n) -> all.merge(id, n, Long::plus) } } }

        fun json(): String =
            "{\"places\":{" + places.entries.joinToString(",") { (place, items) -> "\"$place\":{" + items.entries.joinToString(",") { "\"${it.key}\":${it.value}" } + "}" } +
                "},\"numbers\":{" + numbers.entries.joinToString(",") { "\"${it.key}\":${it.value}" } + "}}"
    }

    private val POUCH = listOf(
        ItemAttribute.RUNE_POUCH_ID_1 to ItemAttribute.RUNE_POUCH_AMOUNT_1,
        ItemAttribute.RUNE_POUCH_ID_2 to ItemAttribute.RUNE_POUCH_AMOUNT_2,
        ItemAttribute.RUNE_POUCH_ID_3 to ItemAttribute.RUNE_POUCH_AMOUNT_3,
        ItemAttribute.RUNE_POUCH_ID_4 to ItemAttribute.RUNE_POUCH_AMOUNT_4,
    )

    private fun number(value: Any): Long = (value as? Number)?.toLong() ?: value.toString().toDoubleOrNull()?.toLong() ?: 0

    private fun pairs(tally: Tally, key: String, text: String, separator: Char) =
        text.split(separator).forEach { part ->
            val f = part.split(':')
            tally.add(key, f.getOrNull(0)?.trim()?.toIntOrNull() ?: 0, f.getOrNull(1)?.trim()?.toLongOrNull() ?: 0)
        }

    private fun json(tally: Tally, key: String, text: String) =
        JsonParser().parse(text).asJsonArray.forEach { row ->
            val o = row.asJsonObject
            val item = Item(o["id"].asInt, o["amount"].asInt)
            o["attr"]?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()?.forEach { (name, v) ->
                ItemAttribute.values().firstOrNull { it.name == name }?.let { item.attr[it] = v.asInt }
            }
            tally.add(key, item)
        }

    /** Saved attributes that hold items or coins, and how each one is written. */
    val ITEM_KEYS: Map<String, (Tally, String, Any) -> Unit> = mapOf(
        "loot_keys_slots" to { t, k, v -> (v as Collection<*>).forEach { slot -> LootKeys.decode(slot.toString()).forEach { t.add(k, it) } } },
        "boss_recovery_items" to { t, k, v -> json(t, k, v.toString()) },
        "mimic_recovery_items" to { t, k, v -> json(t, k, v.toString()) },
        "cox_unclaimed_reward" to { t, k, v -> CoxRewards.decode(v.toString()).forEach { t.add(k, it.item, it.amount.toLong()) } },
        "cox_private_storage" to { t, k, v -> pairs(t, k, v.toString(), ',') },
        "toa_personal_reward" to { t, k, v -> ToaPersonalReward.decode(v.toString()).items.forEach { t.add(k, it.id, it.amount.toLong()) } },
        "osrs_gem_bag" to { t, k, v -> pairs(t, k, v.toString(), ',') },
        "p48_fish_barrel" to { t, k, v -> pairs(t, k, v.toString(), ',') },
        "p48_herb_sack" to { t, k, v -> pairs(t, k, v.toString(), ',') },
        "p48_seed_box" to { t, k, v -> pairs(t, k, v.toString(), ',') },
        "p48_tackle_box" to { t, k, v -> pairs(t, k, v.toString(), ',') },
        "perdu_reclaims" to { t, k, v -> pairs(t, k, v.toString(), ';') },
        "poh_storage" to { t, k, v -> v.toString().split(';').forEach { f -> f.substringAfter(':', "").split(',').forEach { id -> t.add(k, id.trim().toIntOrNull() ?: 0, 1) } } },
        "poh_servant_trip_v1" to { t, k, v -> v.toString().split(',').let { t.add(k, it.getOrNull(1)?.toIntOrNull() ?: 0, it.getOrNull(2)?.toLongOrNull() ?: 0) } },
        "burden_trinkets" to { t, k, v -> v.toString().split(';').forEach { t.add(k, it.substringAfterLast('=', "").trim().toIntOrNull() ?: 0, 1) } },
        "casino_bj_stake" to { t, k, v -> t.add(k, Items.COINS_995, number(v)) },
        "casino_mines_stake" to { t, k, v -> t.add(k, Items.COINS_995, number(v)) },
        "death_coffer" to { t, k, v -> t.add(k, Items.COINS_995, number(v)) },
        "osrs_coal_bag" to { t, k, v -> t.add(k, Items.COAL, number(v)) },
        "coal_truck_coal" to { t, k, v -> t.add(k, Items.COAL, number(v)) },
        "osrs_pet_item" to { t, k, v -> t.add(k, number(v).toInt(), 1) },
        "osrs_chugging_barrel" to { t, _, v -> v.toString().split(',').forEach { p -> t.number("barrel:" + p.substringBefore(':'), p.substringAfter(':', "0").toLongOrNull() ?: 0) } },
        "foundation_pending_lamps" to { t, k, v -> t.number(k, v.toString().split(';').count { it.isNotBlank() }.toLong()) },
    )

    /** Saved numbers that are money or goods in another form. */
    val NUMBER_KEYS = setOf(
        "breach_points", "loyalty_points", "slayer_points", "pest_points", "penguin_points", "tempoross_permits", "carpenter_points", "summoning_points",
        "champions_lamps", "dwarf_cannon_lost", "dmm2_blood_money_pending", "legendary78_next_tokens", "legendary78_until", "breach_dp_earned",
        "forinthry_charges", "kharedst_memoirs_charges", "watson_stored_clues", "chronicle_charges", "giant_egg_sac_left", "crated_bananas",
    )

    /** Saved texts without items or coins (looked at one by one, 30-12). */
    val NOT_ITEMS = (
        "a_string_attr agility_laps animal_magnetism_progress arceuus_library_request arrav_progress bank_pin_hash bank_pin_pending_hash bank_pin_pending_salt " +
            "bank_pin_salt barrows_collection_log barrows_exit_corner barrows_locked_doors barrows_selected_brother battle_pet_colours biohazard_progress " +
            "blocked_tasks boss_recovery_holder burden_trinkets_owned casino_bj_active casino_bj_client_seed casino_bj_cursor casino_bj_dealer casino_bj_hands " +
            "casino_bj_insurance casino_bj_nonce casino_bj_phase casino_bj_server_seed casino_client_seed casino_history casino_mines_client_seed " +
            "casino_mines_count casino_mines_nonce casino_mines_revealed casino_mines_server_seed casino_nonce casino_revealed_nonce " +
            "casino_revealed_server_seed casino_server_seed casino_ui_bet casino_ui_dice_under casino_ui_last_stake casino_ui_mines casino_ui_target " +
            "clan_name collection_log collection_log_recent compost_on_patches cox_private_raid cox_read_books deadman_tasks_bonuses deadman_tasks_done " +
            "deadman_tasks_progress diary_claimed diary_done diary_progress diary_robin_bone_usage dizanas_quiver_ava_effect double_attributes " +
            "drop_viewer_favourites drop_viewer_recent drop_viewer_selected evil_tree_daily exiles_flags fairy_ring_last_code fairy_ring_travel_log " +
            "fighting_pet_wounds first_login_stage fist_of_guthix_fiara_identity fremennik_isles_flags fremennik_isles_progress fremennik_votes " +
            "friends_chat_channel hazeel_cult_progress hazeel_cult_side holy_grail_progress hud_hidden hud_highlight hud_one_time hud_settings " +
            "long_attributes loot_keys_claimed_keys loot_keys_claimed_value loot_keys_destroyed_value loot_keys_ground_deadlines loot_tracker " +
            "loot_tracker_raid lunar_flags lunar_given lunar_symbols mage_arena_ii_locations mahogany_contract max_cape_looks_unlocked " +
            "merlins_crystal_progress nature_spirit_progress notes npc_kill_counts osrs_pet_morphs p48_sigils_attuned patch_lives_left " +
            "perdu_lost_property pets_owned plague_city_progress poh_fixed_rooms poh_furniture poh_garden_theme_kind poh_jewellery_last_destination " +
            "poh_nexus_left_click poh_rooms prayer_book protected_patches pvp_performance pvp_performance_favourites pvp_performance_logs " +
            "quest_foundation_cohort quest_list_settings quest_tab_selected recent_commands regicide_progress roving_elves_progress slayer_assignment " +
            "slayer_extended_tasks slayer_konar_area slayer_monster_log slayer_partner slayer_partner_task slayer_previous_task slayer_stored_assignment " +
            "store_once78 underground_pass_progress"
    ).split(' ').toSet()

    /** Keys made per clue spot, pouch, quest or skill. */
    private const val STASH = "clue_stash_"
    private const val RUNE_POUCH = "pouch_rune_essence_"
    val NOT_ITEM_PREFIXES = listOf("quest_choice_", "skillcape_daily_")

    /** Whether the tally knows what to do with this saved text; the pending escrow is read in [live], next to the offers. */
    fun knows(key: String): Boolean =
        key in ITEM_KEYS || key in NOT_ITEMS || key == GeEscrow.PENDING.persistenceKey || key.startsWith(STASH) || NOT_ITEM_PREFIXES.any(key::startsWith)

    /** Everything a player save holds: its containers and its attributes ([gg.rsmod.game.model.attr.AttributeMap.toPersistentMap]). */
    fun saved(world: World?, containers: Map<String, ItemContainer>, attributes: Map<String, Any>): Tally {
        val tally = Tally(world)
        containers.forEach { (name, container) -> tally.add(name, container) }
        attributes.forEach { (key, value) ->
            when {
                key in ITEM_KEYS -> ITEM_KEYS.getValue(key)(tally, key, value)
                key.startsWith(STASH) -> json(tally, STASH, value.toString())
                key.startsWith(RUNE_POUCH) -> tally.add(RUNE_POUCH, Items.RUNE_ESSENCE, number(value))
                key in NUMBER_KEYS -> tally.number(key, number(value))
            }
        }
        val scroll = attributes["enchanted_headgear_scroll"]
        if (scroll != null) tally.add("enchanted_headgear", number(scroll).toInt(), number(attributes["enchanted_headgear_count"] ?: 0))
        return tally
    }

    /** What an offer still holds for its owner: the unspent coins or unsold items, and what is waiting to be collected. */
    fun offer(tally: Tally, offer: GrandExchangeOffer) {
        if (offer.status == OfferStatus.ACTIVE) {
            if (offer.type == OfferType.BUY) {
                tally.add("ge", Items.COINS_995, offer.remaining.toLong() * offer.pricePerItem)
            } else {
                tally.add("ge", offer.itemId, offer.remaining.toLong())
            }
        }
        tally.add("ge", Items.COINS_995, offer.collectableCoins)
        tally.add("ge", offer.itemId, offer.collectableItems.toLong())
    }

    fun live(player: Player): Tally {
        val world = player.world
        val tally = saved(world, player.containers.entries.associate { it.key.name to it.value }, player.attr.toPersistentMap())
        val ge = world.getService<Service>(GrandExchangeService::class.java) as? GrandExchangeService
        ge?.offersFor(player.username.lowercase())?.forEach { offer(tally, it) }
        player.attr[GeEscrow.PENDING]?.let(GeEscrow::decode)?.let { (token, items) ->
            if (ge?.hasEscrow(player.username.lowercase(), token) != true) items.forEach { (id, n) -> tally.add("ge_pending", id, n.toLong()) }
        }
        tally.add("price_checker", PriceChecker.container(player))
        tally.add("party_room", PartyRoom.offered(player))
        player.attr[DUEL_MATCH_ATTR]?.let { tally.add("duel_stake", it.stakeOf(player)) }
        DwarfMultiCannon.of(player)?.let {
            tally.number("cannon_placed", 1)
            tally.number("cannon_balls", it.balls.toLong())
        }
        world.getGroundItem { drop ->
            if (drop.isOwnedBy(player)) tally.add("ground", drop.asItem())
            false
        }
        return tally
    }
}
