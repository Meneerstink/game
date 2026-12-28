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
    /** The values per stage when they do not follow each other from [diseaseVarbit] / [diedVarbit]; the first stage (never ill) is -1. */
    val diseaseVarbits: List<Int>? = null,
    val diedVarbits: List<Int>? = null,
)
