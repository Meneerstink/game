package gg.rsmod.plugins.content.mechanics.trading

import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.entity.Player

/**
 * Nachtrun 06-12 (DUPE-ECONOMIE, found while extending logoutprobe): every player saves on his own autosave timer. A item handed over
 * on the ground (A drops, B picks up) left a gap: B's autosave comes, then a hard stop (crash, kill) before A's autosave - after the
 * restart A still has the item (old save) and B has it too (new save). A completed trade already saves both at once
 * (TradeSession.persistNow x2); a pick-up of another player's drop now does the same: the dropper first, then the picker.
 * A dropper who is offline was saved at his logout (with the item gone), so only an online dropper needs it.
 */
object GroundHandoverSave {
    /** Test server only (command `handoversave off|on`): off = the old behaviour, so the probe can show the gap before/after. */
    @Volatile
    var enabled = true

    /** Who must be saved right now for [picker] taking an item dropped for [from] (empty = nothing handed over between players). */
    fun toSave(
        picker: Player,
        from: PlayerUID?,
        online: (PlayerUID) -> Player?,
    ): List<Player> {
        if (from == null || from.value == picker.uid.value) return emptyList()
        val dropper = online(from) ?: return emptyList()
        if (dropper === picker) return emptyList()
        return listOf(dropper, picker)
    }
}
