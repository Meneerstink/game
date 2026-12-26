package gg.rsmod.game.message.encoder

import gg.rsmod.game.message.MessageEncoder
import gg.rsmod.game.message.impl.MessagePrivateReceivedMessage
import gg.rsmod.game.model.social.ChatMessageIds
import gg.rsmod.net.packet.GamePacketBuilder
import gg.rsmod.util.Misc

class MessagePrivateReceivedEncoder : MessageEncoder<MessagePrivateReceivedMessage>() {
    override fun extract(
        message: MessagePrivateReceivedMessage,
        key: String,
    ): Number =
        when (key) {
            "filtered" -> 1
            "id_hi" -> ChatMessageIds.high(message.messageId)
            "id_lo" -> ChatMessageIds.low(message.messageId)
            "player_rank" -> message.crown
            else -> throw Exception("Unhandled value key.")
        }

    override fun extractBytes(
        message: MessagePrivateReceivedMessage,
        key: String,
    ): ByteArray =
        when (key) {
            "username" -> {
                val buf = GamePacketBuilder()
                buf.putString(Misc.formatForDisplay(message.username))

                val data = ByteArray(buf.byteBuf.readableBytes())
                buf.byteBuf.readBytes(data)
                data
            }
            "username_unfiltered" -> {
                val buf = GamePacketBuilder()
                buf.putString(Misc.formatForDisplay(message.username))

                val data = ByteArray(buf.byteBuf.readableBytes())
                buf.byteBuf.readBytes(data)
                data
            }
            "message" -> {
                val buf = GamePacketBuilder()
                val compressed = ByteArray(256)
                val offset = message.world.huffman.compress(Misc.formatSentence(message.message), compressed)

                buf.putSmart(message.message.length)
                buf.putBytes(compressed, 0, offset)

                val data = ByteArray(buf.byteBuf.readableBytes())
                buf.byteBuf.readBytes(data)
                data
            }
            else -> throw Exception("Unhandled value key.")
        }
}
