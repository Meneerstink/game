package gg.rsmod.game.message.decoder

import gg.rsmod.game.message.MessageDecoder
import gg.rsmod.game.message.impl.EventMouseClickMessage

class EventMouseClickDecoder : MessageDecoder<EventMouseClickMessage>() {
    override fun decode(
        opcode: Int,
        opcodeIndex: Int,
        values: HashMap<String, Number>,
        stringValues: HashMap<String, String>,
    ): EventMouseClickMessage {
        val timing = values.getValue("timing").toInt()
        val position = values.getValue("position").toInt()
        return EventMouseClickMessage(
            x = position and 0xFFFF,
            y = position ushr 16,
            intervalUnits = timing and 0x7FFF,
            rightClick = timing and 0x8000 != 0,
        )
    }
}
