package gg.rsmod.plugins.content.scrolls

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player

/**
 * HANDIG-0101: the Meerkats' Fetch Casket. RuneScape Wiki "Meerkat scroll (Fetch Casket)": they dig for a map or coordinate clue "without
 * causing a wizard to appear". Darkan 667 `TreasureTrailsManager.useDig(meerkat = true)` lets them find a map's spot within 12 tiles; the
 * coordinate clues take the same distance here.
 */
object TreasureTrailMeerkats {
    const val RANGE = 12

    /** Is [tile] close enough to one of the spots [row] asks a spade for? */
    fun inRange(
        row: TreasureTrailStepCatalogue.Step,
        tile: Tile,
    ): Boolean =
        row.action == TreasureTrailStepCatalogue.Action.DIG && !row.tornPart &&
            row.points.any { it.height == tile.height && maxOf(kotlin.math.abs(it.x - tile.x), kotlin.math.abs(it.z - tile.z)) <= RANGE }

    /** Finishes the first carried dig clue whose spot is close by; false when there is none, or while its guardian is already up. */
    fun fetch(player: Player): Boolean {
        if (TreasureTrailGuardians.session(player) != null) return false
        for (tier in ClueScrollTier.values()) {
            val step = ClueScrollManager.activeStep(player, tier) as? TreasureTrailSourceStep ?: continue
            if (!inRange(step.source, player.tile)) continue
            return ClueStepContract.capture(player, step)?.advance(player) ?: false
        }
        return false
    }
}
