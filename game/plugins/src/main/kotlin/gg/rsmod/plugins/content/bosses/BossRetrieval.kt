package gg.rsmod.plugins.content.bosses

import com.google.gson.Gson
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.DEATH_COFFER_ATTR
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addPreservingAttr

/**
 * OSRS Item Retrieval Service for the private boss rooms (Wiki "Item Retrieval Service"): the items of an unsafe death wait with one
 * npc for a fee, persist, and are lost for good on another unsafe death. Same transaction as MimicRecovery, with a holder per boss.
 */
object BossRetrieval {
    /**
     * Who keeps the items: [message] after the death, [reminder] at login, [fee] when they are collected; [place] as Perdu says where
     * an item is ("Your ... isn't lost - it's in [place]").
     */
    data class Holder(val key: String, val place: String, val message: String, val reminder: String, val fee: (Player) -> Int)

    enum class Result { EMPTY, NO_COINS, NO_SPACE, RETRIEVED }

    private val ITEMS = AttributeKey<String>(persistenceKey = "boss_recovery_items")
    private val HOLDER = AttributeKey<String>(persistenceKey = "boss_recovery_holder")
    private val PAID = AttributeKey<Boolean>(persistenceKey = "boss_recovery_paid")
    private val gson = Gson()
    private val holders = HashMap<String, Holder>()

    fun register(holder: Holder) { holders[holder.key] = holder }

    fun items(player: Player): List<Item> = player.attr[ITEMS]?.let { gson.fromJson(it, Array<Item>::class.java).toList() } ?: emptyList()
    fun holder(player: Player): Holder? = player.attr[HOLDER]?.takeIf { player.attr[ITEMS] != null }?.let(holders::get)
    fun holds(player: Player, holder: Holder) = player.attr[HOLDER] == holder.key && items(player).isNotEmpty()

    fun clear(player: Player) { player.attr.remove(ITEMS); player.attr.remove(HOLDER); player.attr.remove(PAID) }

    fun store(player: Player, holder: Holder, items: List<Item>) {
        player.attr[ITEMS] = gson.toJson(items.map { Item(it) })
        player.attr[HOLDER] = holder.key
        player.attr.remove(PAID)
    }

    /** What collecting costs now: a collection that did not fit was already paid. */
    fun due(player: Player, holder: Holder): Int = if (player.attr[PAID] == true) 0 else holder.fee(player)

    /** Payment and items move together or not at all; a collection that did not fit is paid only once. */
    fun retrieve(player: Player, holder: Holder): Result {
        if (!holds(player, holder)) return Result.EMPTY
        val remaining = items(player).map { Item(it) }
        val inventory = ItemContainer(player.inventory)
        val bank = ItemContainer(player.bank)
        var coffer = player.attr[DEATH_COFFER_ATTR] ?: 0
        val fee = due(player, holder)
        if (fee > 0) {
            val held = remaining.filter { it.id == Items.COINS_995 }
            val available = coffer.toLong() + bank.getItemCount(Items.COINS_995) + inventory.getItemCount(Items.COINS_995) + held.sumOf { it.amount.toLong() }
            if (available < fee) return Result.NO_COINS
            var due = fee
            minOf(due, coffer).let { coffer -= it; due -= it }
            for (container in listOf(bank, inventory)) {
                val take = minOf(due, container.getItemCount(Items.COINS_995))
                if (take > 0) { container.remove(Items.COINS_995, take, assureFullRemoval = true); due -= take }
            }
            for (item in held) { val take = minOf(due, item.amount); item.amount -= take; due -= take }
            check(due == 0)
        }
        val left = mutableListOf<Item>()
        var moved = 0
        for (item in remaining.filter { it.amount > 0 }) {
            val added = inventory.addPreservingAttr(item, assureFullInsertion = false)
            moved += added.completed
            if (added.getLeftOver() > 0) left += Item(item, added.getLeftOver())
        }
        if (moved == 0 && left.isNotEmpty()) return Result.NO_SPACE
        commit(inventory, player.inventory)
        commit(bank, player.bank)
        player.attr[DEATH_COFFER_ATTR] = coffer
        if (left.isEmpty()) clear(player) else {
            player.attr[ITEMS] = gson.toJson(left)
            player.attr[PAID] = true
        }
        return Result.RETRIEVED
    }

    private fun commit(from: ItemContainer, to: ItemContainer) {
        for (slot in 0 until from.capacity) {
            val old = to[slot]
            val next = from[slot]
            if (old?.id != next?.id || old?.amount != next?.amount || old?.attr != next?.attr) to[slot] = next
        }
    }
}
