package gg.rsmod.game.message.impl

/**
 * @author Tom <rspsmods@gmail.com>
 */
data class EventCameraPositionMessage(
    val pitch: Int,
    val yaw: Int,
) : BotTelemetryMessage
