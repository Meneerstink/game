package gg.rsmod.game.message.encoder

import gg.rsmod.game.message.MessageEncoder
import gg.rsmod.game.message.impl.IfSetPlayerModelSelfMessage

/** INTRO-NIEUW/18: see [IfSetPlayerModelSelfMessage]. */
class IfSetPlayerModelSelfEncoder : MessageEncoder<IfSetPlayerModelSelfMessage>() {
    override fun extract(
        message: IfSetPlayerModelSelfMessage,
        key: String,
    ): Number =
        when (key) {
            "hash" -> message.hash
            else -> throw Exception("Unhandled value key.")
        }

    override fun extractBytes(
        message: IfSetPlayerModelSelfMessage,
        key: String,
    ): ByteArray = throw Exception("Unhandled value key.")
}
