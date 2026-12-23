package gg.rsmod.game.message.handler

import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.attr.AttributeKey

/**
 * OSRS "Ctrl+click to invert run mode" (standard on): holding Ctrl on a walk click runs while the run button is off and walks
 * while it is on, for that click only. The run button itself does not change. The client sends movement type 1 for Ctrl and 2 for
 * Ctrl+Shift (which teleports staff; for a player it is a plain Ctrl click). At 0% energy the forced run still walks (MovementQueue).
 */
object CtrlClickRun {
    const val RUN_VARP = 173

    /** OSRS setting 207 (enum order Never / Walk -> Run Only / Run -> Walk Only / Always): the stored option; absent = [ALWAYS]. */
    val MODE = AttributeKey<Int>(persistenceKey = "ctrl_click_run_mode")
    const val NEVER = 0
    const val WALK_TO_RUN = 1
    const val RUN_TO_WALK = 2
    const val ALWAYS = 3

    fun stepType(
        movementType: Int,
        runState: Int,
        mode: Int = ALWAYS,
    ): MovementQueue.StepType =
        when {
            movementType != 1 && movementType != 2 -> MovementQueue.StepType.NORMAL
            runState == 1 -> if (mode == RUN_TO_WALK || mode == ALWAYS) MovementQueue.StepType.FORCED_WALK else MovementQueue.StepType.NORMAL
            else -> if (mode == WALK_TO_RUN || mode == ALWAYS) MovementQueue.StepType.FORCED_RUN else MovementQueue.StepType.NORMAL
        }
}
