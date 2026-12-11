package gg.rsmod.game.message.decoder

import gg.rsmod.game.message.MessageDecoder
import gg.rsmod.game.message.MessageStructure
import gg.rsmod.game.message.impl.EventMouseMoveMessage
import gg.rsmod.game.message.impl.MouseMovementSample
import gg.rsmod.net.packet.DataType
import gg.rsmod.net.packet.GamePacketReader

/** MainLogicManager writes movement records of 2, 3, 5 or 6 bytes after the packet length. */
class EventMouseMoveDecoder : MessageDecoder<EventMouseMoveMessage>() {
    override fun decode(opcode: Int, structure: MessageStructure, reader: GamePacketReader): EventMouseMoveMessage {
        val samples = ArrayList<MouseMovementSample>()
        while (reader.readableBytes > 0) {
            val prefix = reader.getUnsigned(DataType.BYTE).toInt()
            val remaining = when (prefix) {
                in 0..127 -> 1
                in 128..159 -> 2
                in 192..223 -> 4
                in 224..255 -> 5
                else -> return discard(reader)
            }
            if (reader.readableBytes < remaining) return discard(reader)
            samples += when (remaining) {
                1 -> {
                    val packed = (prefix shl 8) or reader.getUnsigned(DataType.BYTE).toInt()
                    MouseMovementSample((packed shr 6 and 63) - 32, (packed and 63) - 32, prefix shr 4, relative = true)
                }
                2 -> {
                    val x = reader.getUnsigned(DataType.BYTE).toInt() - 128
                    val y = reader.getUnsigned(DataType.BYTE).toInt() - 128
                    MouseMovementSample(x, y, prefix - 128, relative = true)
                }
                else -> {
                    val interval = if (remaining == 4) {
                        prefix - 192
                    } else {
                        ((prefix - 224) shl 8) or reader.getUnsigned(DataType.BYTE).toInt()
                    }
                    val position = reader.getSigned(DataType.INT).toInt()
                    if (position == Int.MIN_VALUE) {
                        MouseMovementSample(-1, -1, interval, relative = false)
                    } else {
                        MouseMovementSample(position and 0xFFFF, position ushr 16, interval, relative = false)
                    }
                }
            }
        }
        return EventMouseMoveMessage(samples)
    }

    private fun discard(reader: GamePacketReader): EventMouseMoveMessage {
        reader.getBytes(ByteArray(reader.readableBytes))
        return EventMouseMoveMessage(emptyList())
    }

    override fun decode(
        opcode: Int,
        opcodeIndex: Int,
        values: HashMap<String, Number>,
        stringValues: HashMap<String, String>,
    ): EventMouseMoveMessage = error("Mouse movements require their packed payload")
}
