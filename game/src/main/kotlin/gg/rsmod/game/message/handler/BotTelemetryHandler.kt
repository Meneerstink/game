package gg.rsmod.game.message.handler

import gg.rsmod.game.message.MessageHandler
import gg.rsmod.game.message.impl.BotTelemetryMessage
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client

/** Called on the receive thread. It updates only the synchronized connection-local measurements. */
class BotTelemetryHandler<T : BotTelemetryMessage> : MessageHandler<T> {
    override fun handle(client: Client, world: World, message: T) {
        client.botTelemetry.record(message)
    }
}
