package gg.rsmod.game.message.handler

import gg.rsmod.game.model.MovementQueue

/**
 * OSRS "Ctrl+click to invert run mode" (standard on): holding Ctrl on a walk click runs while the run button is off and walks
 * while it is on, for that click only. The run button itself does not change. The client sends movement type 1 for Ctrl and 2 for
 * Ctrl+Shift (which teleports staff; for a player it is a plain Ctrl click). At 0% energy the forced run still walks (MovementQueue).
 */
object CtrlClickRun {
    const val RUN_VARP = 173

    fun stepType(
        movementType: Int,
        runState: Int,
    ): MovementQueue.StepType =
        when {
            movementType != 1 && movementType != 2 -> MovementQueue.StepType.NORMAL
            runState == 1 -> MovementQueue.StepType.FORCED_WALK
            else -> MovementQueue.StepType.FORCED_RUN
        }
}
