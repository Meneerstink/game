package gg.rsmod.plugins.content.drops

import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachIds

/** Source rows for Deadman: Annihilation. Empty tables make no roll. */
internal object DeadmanGlobalLootTable {
    data class Entry(val itemId: Int, val amount: Int, val slots: Int = 1)

    data class Table(val minimumCombatLevel: Int, val slots: Int = 0, val entries: List<Entry> = emptyList())

    // https://oldschool.runescape.wiki/w/Deadman:_Annihilation#Global_loot_table
    val common = Table(minimumCombatLevel = 0)
    val rare = Table(minimumCombatLevel = 50)
    val emblems = Table(
        minimumCombatLevel = 100,
        slots = 300,
        entries = listOf(Entry(BreachIds.ARCHAIC_EMBLEM_TIER_5, amount = 1)),
    )
    val tables = listOf(common, rare, emblems)
}
