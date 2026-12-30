package gg.rsmod.plugins.content.skills.farming.data.blocks

import gg.rsmod.game.model.item.Item

data class SeedGrowth(
    val growthStages: Int,
    val canDisease: Boolean,
    val diseaseSlots: Int,
    val protectionPayment: Item?,
    val waterVarbit: Int?,
    val diseaseVarbit: Int,
    val diedVarbit: Int,
    /** What the gardener asks besides [protectionPayment] (the spirit tree: three different items). */
    val extraPayment: List<Item> = emptyList(),
) {
    val payments: List<Item> get() = listOfNotNull(protectionPayment) + extraPayment
}
