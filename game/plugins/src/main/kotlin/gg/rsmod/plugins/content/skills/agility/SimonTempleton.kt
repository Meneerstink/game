package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.items.ItemContents

object SimonTempleton {
    private val plunder = mapOf(
        Items.IVORY_COMB to 50, Items.POTTERY_SCARAB to 75, Items.POTTERY_STATUETTE to 100,
        Items.STONE_SEAL to 150, Items.STONE_SCARAB to 175, Items.STONE_STATUETTE to 200,
        Items.GOLD_SEAL to 750, Items.GOLDEN_SCARAB to 1_000, Items.GOLDEN_STATUETTE to 1_250,
    )
    private val notedPlunder = mapOf(
        Items.IVORY_COMB_NOTED to Items.IVORY_COMB, Items.POTTERY_SCARAB_NOTED to Items.POTTERY_SCARAB,
        Items.POTTERY_STATUETTE_NOTED to Items.POTTERY_STATUETTE, Items.STONE_SEAL_NOTED to Items.STONE_SEAL,
        Items.STONE_SCARAB_NOTED to Items.STONE_SCARAB, Items.STONE_STATUETTE_NOTED to Items.STONE_STATUETTE,
        Items.GOLD_SEAL_NOTED to Items.GOLD_SEAL, Items.GOLDEN_SCARAB_NOTED to Items.GOLDEN_SCARAB,
        Items.GOLDEN_STATUETTE_NOTED to Items.GOLDEN_STATUETTE,
    )
    private val prices = plunder + notedPlunder.mapValues { (_, id) -> plunder.getValue(id) } + (Items.PYRAMID_TOP to 10_000)
    val usableArtefacts = plunder.keys + Items.PYRAMID_TOP

    fun redemptionPrice(itemId: Int): Int? = prices[itemId]

    fun offer(player: Player, tops: Boolean, slot: Int? = null): Map<Int, Int> {
        val inventory = player.inventory
        if (tops) {
            val count = inventory.getItemCount(Items.PYRAMID_TOP)
            return if (count > 0) mapOf(Items.PYRAMID_TOP to count) else emptyMap()
        }
        if (slot != null) {
            val id = inventory[slot]?.id ?: return emptyMap()
            return if (id in plunder) mapOf(id to 1) else emptyMap()
        }
        val accepted = if (Diaries.tierDone(player, Diaries.Diary.DESERT, Diaries.Tier.EASY)) {
            plunder.keys + notedPlunder.keys
        } else {
            plunder.keys
        }
        return accepted.associateWith(inventory::getItemCount).filterValues { it > 0 }
    }

    fun value(offer: Map<Int, Int>): Long = offer.entries.sumOf { (id, count) -> prices.getValue(id).toLong() * count }

    fun sell(player: Player, confirmed: Map<Int, Int>, tops: Boolean, slot: Int? = null): String {
        if (confirmed.isEmpty() || confirmed != offer(player, tops, slot)) return "You have no artefacts to sell."
        val payout = value(confirmed)
        val inventory = player.inventory
        if (payout + inventory.getItemCount(Items.COINS_995) > Int.MAX_VALUE) return "You can't carry that many coins."
        val staged = ItemContainer(inventory)
        for ((id, count) in confirmed) {
            val beginSlot = if (tops) -1 else slot ?: -1
            if (!staged.remove(id, count, beginSlot = beginSlot).hasSucceeded()) return "You have no artefacts to sell."
        }
        if (!staged.add(Items.COINS_995, payout.toInt()).hasSucceeded()) return ItemContents.NO_SPACE
        for (index in 0 until inventory.capacity) {
            if (inventory[index]?.id != staged[index]?.id || inventory[index]?.amount != staged[index]?.amount) {
                inventory[index] = staged[index]
            }
        }
        if (!tops) Diaries.event(player, "templeton:sell")
        return "Simon pays you $payout coins for the artefacts."
    }
}
