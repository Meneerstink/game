package gg.rsmod.plugins.content.magic.superheat

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.smithing.data.SmeltingData

/**
 * HERC-SUPERHEAT-STAAL-1812: donor Kronos-184 io/ruin/model/skills/magic/spells/modern/SuperheatItem.java.
 * Iron ore becomes steel only from Smithing 30 with coal in the pack (then 2 coal are needed); below 30 it stays an iron bar.
 * Smithing xp = the smelting xp of the bar (steel 17.5 was missing = 0 xp); gold x2.5 with goldsmith gauntlets (here: the Smithing
 * cape perk, as at the furnace: 56.2).
 */
object Superheat {
    const val STEEL_LEVEL = 30
    const val COAL_MESSAGE = "You must cast this spell on ore, not coal."

    /** Iron ore: steel when Smithing >= 30 and at least one coal is carried (Kronos SuperheatItem.java:46). */
    fun ironMakesSteel(smithing: Int, coal: Int): Boolean = smithing >= STEEL_LEVEL && coal >= 1

    /** Kronos: bar.smeltXp = our furnace table (SmeltingData); the old superheat table had bronze 12.5 and no steel (0). */
    fun smithingXp(barId: Int, goldsmith: Boolean): Double =
        if (barId == Items.GOLD_BAR && goldsmith) 56.2
        else SmeltingData.values.firstOrNull { it.product == barId }?.experience ?: 0.0
}
