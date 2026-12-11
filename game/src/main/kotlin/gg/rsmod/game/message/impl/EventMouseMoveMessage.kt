package gg.rsmod.game.message.impl

data class EventMouseMoveMessage(val samples: List<MouseMovementSample>) : BotTelemetryMessage
