package gg.rsmod.game.message.encoder

import gg.rsmod.game.message.MessageEncoder
import gg.rsmod.game.message.impl.MessageGameMessage

/**
 * @author Tom <rspsmods@gmail.com>
 */
class MessageGameEncoder : MessageEncoder<MessageGameMessage>() {
    override fun extract(
        message: MessageGameMessage,
        key: String,
    ): Number =
        when (key) {
            "type" -> message.type
            "empty_int" -> 0
            "check_ignore" -> if (message.username != null) 1 else 0
            else -> throw Exception("Unhandled value key.")
        }

    override fun extractBytes(
        message: MessageGameMessage,
        key: String,
    ): ByteArray =
        when (key) {
            "username" -> {
                if (message.username != null) {
                    val data = ByteArray(message.username.length + 1)
                    System.arraycopy(message.username.toByteArray(gg.rsmod.util.io.BufferUtils.JAGEX_CHARSET), 0, data, 0, data.size - 1)
                    data[data.size - 1] = 0
                    data
                } else {
                    ByteArray(0)
                }
            }
            "message" -> {
                val text = shown(message.message)
                val data = ByteArray(text.length + 1)
                System.arraycopy(text.toByteArray(gg.rsmod.util.io.BufferUtils.JAGEX_CHARSET), 0, data, 0, data.size - 1)
                data[data.size - 1] = 0
                data
            }
            else -> throw Exception("Unhandled value key.")
        }

    companion object {
        /** The tags the client's Font reads; it draws nothing for any other <...>. */
        private val TAG = Regex("/?(col|shad|str|u|argb)(=.*)?|br|img=.*|lt|gt|nbsp|shy|times|euro|copy|reg")
        private val BRACKETS = Regex("<([a-zA-Z/][^<>]*)>")

        /** The packet length is one byte. */
        private const val LONGEST = 240

        /**
         * 2-1-2027: "Usage: ::ban <player> <hours>" showed as "Usage: ::ban  ", because the client takes <player> for a tag it does not know.
         * What is no tag goes out as <lt>player<gt>, or as [player] when the line would get too long. Lines for the client itself stay as they are.
         */
        fun shown(text: String): String {
            if ('<' !in text || text.startsWith("__RSPS")) return text
            fun replaced(open: String, close: String) = BRACKETS.replace(text) { if (TAG.matches(it.groupValues[1])) it.value else open + it.groupValues[1] + close }
            return replaced("<lt>", "<gt>").takeIf { it.length <= LONGEST } ?: replaced("[", "]")
        }
    }
}
