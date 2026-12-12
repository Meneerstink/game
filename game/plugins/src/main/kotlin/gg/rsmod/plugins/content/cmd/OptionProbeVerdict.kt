package gg.rsmod.plugins.content.cmd

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.exchange.GeHouseLoops

object OptionProbeVerdict {
    fun classify(
        handled: Boolean,
        before: Map<Int, Long>,
        after: Map<Int, Long>,
        option: String,
        tradeableInput: Boolean,
        beforeValue: Long,
        afterValue: Long,
        houseRoundTripProfit: Long,
    ): String {
        if (!handled) return "GEEN-HANDLER"
        if (before == after) return "NOOP"
        if (houseRoundTripProfit > 0) return "DUPE"

        val input = before.entries.singleOrNull()?.takeIf { it.value == 1L }?.key
        val sceptreBase = GeHouseLoops.accursedSceptreBases[input]
        if (sceptreBase != null && option.equals("Dismantle", ignoreCase = true)) {
            val parts = mapOf(sceptreBase to 1L, Items.SKULL_OF_VETION to 1L)
            if (after == parts) return "OK"
            if (parts.keys.all { (after[it] ?: 0L) >= 1L }) return "DUPE"
        }

        return when {
            afterValue > beforeValue + maxOf(1000L, beforeValue / 10) -> if (tradeableInput) "DUPE" else "MEER"
            afterValue < beforeValue - maxOf(1000L, beforeValue / 2) -> "MINDER"
            else -> "OK"
        }
    }

    fun hasHouseBreakRule(input: Int, after: Map<Int, Long>): Boolean =
        GeHouseLoops.routesOf(input).any { route ->
            route.breaks && route.amount == 1 && route.parts.mapValues { it.value.toLong() } == after
        }
}
