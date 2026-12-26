package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.DAMAGE_CREDIT_ATTR
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.zoneTile
import gg.rsmod.plugins.content.mechanics.death.SafeDeath
import gg.rsmod.plugins.content.mechanics.photo.PhotoStudio
import gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestWorld

/**
 * DMM-OSRS-GELIJK/40 (owner 10-12 "Bouwen"). OSRS Wiki "Deadman Mode", 2 September 2026: "Players must now risk at least 100,000 GP in
 * alch value to attack other players." Same value as the raid lobbies ([DeadmanRaidLobby.alchemyRisk]): what a PvP death would cost.
 * The owner chose to apply the minimum throughout the fight, including retaliation, with 500,000 at the Deadman's Chest.
 */
object AttackRisk {
    const val MIN_RISK = 100_000L
    const val CHEST_MIN_RISK = 500_000L
    const val REFUSAL = "You must be risking at least 100,000 GP in alchemy value to attack other players."
    const val CHEST_REFUSAL = "You must be risking at least 500,000 GP in alchemy value to attack other players near the Deadman's Chest."

    /** Only the conformance suite sets this, on its own bots: they fight without belongings, so every PvP scenario was refused. */
    val CONFORMANCE_BOT_ATTR = AttributeKey<Boolean>()

    /** The risk message, if the existing PvP rules otherwise permit the fight. */
    fun refusal(
        source: Pawn,
        target: Pawn,
        risk: (Player) -> Long = DeadmanRaidLobby::alchemyRisk,
    ): String? {
        if (target !is Player) return null
        val attacker = source as? Player ?: source.attr[DAMAGE_CREDIT_ATTR]?.get() as? Player ?: return null
        if (attacker.attr[CONFORMANCE_BOT_ATTR] == true) return null
        if (attacker === target || PhotoStudio.paired(attacker, target) || PracticePvp.areMatched(attacker, target) ||
            SafeDeath.isSafe(attacker) || gg.rsmod.plugins.content.activity.deadman_finale.DeadmanFinale.areOpponents(attacker, target) || !AreaState.canFightIgnoringOwnProtection(attacker, target)
        ) return null

        val nearChest = DeadmanChestWorld.isAtActiveChest(attacker.world, attacker.zoneTile(), source.zoneTile(), target.zoneTile())
        val atRisk = risk(attacker)
        return when {
            nearChest && atRisk < CHEST_MIN_RISK -> CHEST_REFUSAL
            atRisk < MIN_RISK -> REFUSAL
            else -> null
        }
    }
}
