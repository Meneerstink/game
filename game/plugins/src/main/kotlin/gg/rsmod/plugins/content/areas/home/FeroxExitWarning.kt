package gg.rsmod.plugins.content.areas.home

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.options

/**
 * TANDWIEL-MENU-OPSCHONEN/06 (owner 10-12: the OSRS default, no switch in the settings menu). OSRS Wiki "Barrier (Ferox Enclave)": passing
 * through shows "a warning about the teleblock mechanic", disabled with "Yes, and don't ask again."; OSRS setting "Show warning on exiting
 * Ferox Enclave". The OSRS text goes on about a safe strip outside the walls; this map has none (the far side is Wilderness at once), so that
 * sentence is left out. `warnings` and the Doomsayer ([gg.rsmod.plugins.content.mechanics.pvp.DangerWarning.setActive]) turn it back on.
 */
object FeroxExitWarning {
    /** "Yes, and don't ask again."; saved with the player. */
    val NO_WARNING = AttributeKey<Boolean>(persistenceKey = "ferox_exit_no_warning")

    const val TITLE = "Continue through the Barrier?"
    val LINES =
        arrayOf(
            "When returning to the Enclave, if you are teleblocked, you",
            "will not be allowed to enter the Enclave until the teleblock",
            "has worn off.",
        )
    val OPTIONS = arrayOf("Yes.", "Yes, and don't ask again.", "No.")

    fun needed(
        player: Player,
        goingOutward: Boolean,
        gate: BountyHunterHome.GateInfo,
    ): Boolean = goingOutward && gate.exitsToWilderness && player.attr[NO_WARNING] != true

    /** Handles the answer (1-based); true = go through. */
    fun answer(
        player: Player,
        choice: Int,
    ): Boolean {
        if (choice == 2) player.attr[NO_WARNING] = true
        return choice == 1 || choice == 2
    }

    /** Runs [pass] at once, or after the player said yes. */
    fun ask(
        player: Player,
        goingOutward: Boolean,
        gate: BountyHunterHome.GateInfo,
        pass: () -> Unit,
    ) {
        if (!needed(player, goingOutward, gate)) return pass()
        player.queue {
            messageBox(*LINES)
            if (answer(player, options(*OPTIONS, title = TITLE))) pass()
        }
    }
}
