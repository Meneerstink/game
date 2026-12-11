package gg.rsmod.game.message.impl

import gg.rsmod.game.message.Message

/** Client input observed separately from the game action queue. */
sealed interface BotTelemetryMessage : Message

data class EventMouseClickMessage(
    val x: Int,
    val y: Int,
    val intervalUnits: Int,
    val rightClick: Boolean,
) : BotTelemetryMessage

data class EventMouseMoveMessage(val samples: List<MouseMovementSample>) : BotTelemetryMessage

/** x and y are either relative deltas or absolute coordinates, with (-1, -1) meaning outside the canvas. */
data class MouseMovementSample(
    val x: Int,
    val y: Int,
    val intervalUnits: Int,
    val relative: Boolean,
)
