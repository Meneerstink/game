package gg.rsmod.plugins.content.skills.herblore

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.ItemContents
import gg.rsmod.plugins.content.items.potion.PotionDecanting

class ZahurDecanting(definitions: DefinitionSet, families: List<IntArray> = PotionDecanting.cacheFamilies(definitions)) {
    private data class Family(val ids: List<Int>, val vial: Int)
    private data class Dose(val family: Family, val amount: Int)

    private val doses = buildMap {
        fun register(ids: List<Int>, vial: Int) {
            val family = Family(ids, vial)
            ids.forEachIndexed { index, id -> put(id, Dose(family, PotionDecanting.DOSES - index)) }
        }
        for (family in families) {
            val container = PotionDecanting.emptyContainer(family.last())
            // Only real vial potions: an unknown drink (-1, e.g. Guthix rest in a cup or keg ales) is never a vial family,
            // otherwise decanting turns cups/kegs into vials and buys 'missing' vials for them (tester FAIL 17-12 03:24).
            if (container != Items.VIAL) continue
            register(family.toList(), Items.VIAL)
            val notes = family.map { definitions.noteFor(it) }
            if (notes.all { it > 0 }) register(notes, Items.VIAL_NOTED)
        }
    }

    fun decant(inventory: ItemContainer, target: Int, vialPrice: Long): String {
        require(target in 1..PotionDecanting.DOSES && vialPrice > 0)
        val staged = ItemContainer(inventory)
        val potions = (0 until staged.capacity).mapNotNull { slot ->
            val item = staged[slot]?.takeUnless { it.hasAnyAttr() } ?: return@mapNotNull null
            val dose = doses[item.id] ?: return@mapNotNull null
            Triple(slot, item.amount, dose)
        }.groupBy { it.third.family }
        if (potions.isEmpty()) return "You don't have any potions for me to decant."

        val outputs = mutableMapOf<Int, Long>()
        val vials = mutableMapOf<Int, Long>()
        for ((family, entries) in potions) {
            val total = entries.sumOf { (_, count, dose) -> count.toLong() * dose.amount }
            val full = total / target
            val remainder = (total % target).toInt()
            val oldCount = entries.sumOf { it.second.toLong() }
            val newCount = full + if (remainder == 0) 0 else 1
            vials.merge(family.vial, oldCount - newCount, Long::plus)
            for (entry in entries) staged[entry.first] = null
            if (full > 0) outputs[family.ids[PotionDecanting.DOSES - target]] = full
            if (remainder > 0) outputs[family.ids[PotionDecanting.DOSES - remainder]] = 1
        }

        var purchased = 0L
        for ((vial, balance) in vials) {
            if (balance >= 0) {
                if (balance > 0) outputs[vial] = balance
                continue
            }
            var needed = -balance
            for (slot in 0 until staged.capacity) {
                val item = staged[slot] ?: continue
                if (item.id != vial || item.hasAnyAttr()) continue
                val used = minOf(needed, item.amount.toLong()).toInt()
                if (used == 0) break
                item.amount -= used
                staged[slot] = item.takeIf { it.amount > 0 }
                needed -= used
            }
            purchased += needed
        }
        val coins = staged.getItemCount(Items.COINS_995).toLong()
        if (purchased > coins / vialPrice) return "You don't have enough coins to buy the extra vials."
        if (purchased > 0 && !staged.remove(Items.COINS_995, (purchased * vialPrice).toInt()).hasSucceeded()) {
            return "You don't have enough coins to buy the extra vials."
        }
        for ((id, count) in outputs) {
            if (count > Int.MAX_VALUE || !staged.add(id, count.toInt()).hasSucceeded()) return ItemContents.NO_SPACE
        }
        Zahur.commit(inventory, staged)
        return "I've decanted your potions."
    }
}

internal fun DefinitionSet.noteFor(id: Int): Int {
    val note = get(ItemDef::class.java, id).noteLinkId
    if (note <= 0) return -1
    val definition = get(ItemDef::class.java, note)
    return if (definition.noted && definition.noteLinkId == id) note else -1
}
