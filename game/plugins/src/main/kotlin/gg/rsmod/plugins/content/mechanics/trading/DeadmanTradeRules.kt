package gg.rsmod.plugins.content.mechanics.trading

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.aid.DeadmanAidRules

/**
 * DMM-OSRS-GELIJK 39 (punt 30a): OSRS Wiki Deadman Mode, Other disabled content and restrictions: "Players who have recently been in
 * combat cannot trade". "Recently" = [DeadmanAidRules.RECENT_COMBAT_TICKS] (20 ticks, the OSRS PvP-world trade lock; OSRS Wiki "PvP
 * world"). The Wiki quotes no refusal text: [SELF] and [PARTNER] are our own short OSRS-style lines (keuze agent).
 */
object DeadmanTradeRules {
    const val SELF = "You can't trade whilst you have recently been in combat."
    const val PARTNER = "That player has recently been in combat and can't trade right now."

    /** The refusal [player] gets when trading with [partner] is not allowed now; null = allowed. */
    fun refusal(
        player: Player,
        partner: Player,
    ): String? =
        when {
            DeadmanAidRules.recentlyInCombat(player) -> SELF
            DeadmanAidRules.recentlyInCombat(partner) -> PARTNER
            else -> null
        }
}
