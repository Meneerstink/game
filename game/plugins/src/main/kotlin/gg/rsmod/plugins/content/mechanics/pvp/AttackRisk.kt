package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.death.SafeDeath
import gg.rsmod.plugins.content.mechanics.photo.PhotoStudio
import gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp

/**
 * DMM-OSRS-GELIJK/40 (owner 10-12 "Bouwen"). OSRS Wiki "Deadman Mode", 2 September 2026: "Players must now risk at least 100,000 GP in
 * alch value to attack other players." Same value as the raid lobbies ([DeadmanRaidLobby.alchemyRisk]): what a PvP death would cost.
 * The Wiki says nothing about fighting back, so that stays as it was: whoever is attacked may always hit back. A fight that has begun
 * is not stopped when food or ammunition brings the value below the limit.
 */
object AttackRisk {
    const val MIN_RISK = 100_000L
    const val REFUSAL = "You must be risking at least 100,000 GP in alchemy value to attack other players."

    /** Whether the risk rule alone stops this attack; false when another rule (guards, bracket, protection) already forbids it. */
    fun blocks(
        attacker: Player,
        target: Player,
        risk: (Player) -> Long = DeadmanRaidLobby::alchemyRisk,
    ): Boolean =
        attacker !== target &&
            !PhotoStudio.paired(attacker, target) &&
            !PracticePvp.areMatched(attacker, target) &&
            !SafeDeath.isSafe(attacker) &&
            !PvpSkull.isRetaliation(attacker, target) &&
            !PvpSkull.isRetaliation(target, attacker) &&
            AreaState.canFightIgnoringOwnProtection(attacker, target) &&
            risk(attacker) < MIN_RISK
}
