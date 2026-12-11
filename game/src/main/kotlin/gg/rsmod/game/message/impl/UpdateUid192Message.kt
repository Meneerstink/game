package gg.rsmod.game.message.impl

import gg.rsmod.net.codec.login.Uid192
import java.nio.ByteBuffer
import java.util.zip.CRC32

/** ServerProt.UPDATE_UID192 (56): the cache UID followed by the client's standard CRC-32. */
class UpdateUid192Message(uid: ByteArray) : RawPayloadMessage(checkedPayload(uid)) {
    private companion object {
        fun checkedPayload(uid: ByteArray): ByteArray {
            require(uid.size == Uid192.LENGTH)
            val crc = CRC32().apply { update(uid) }
            return ByteBuffer.allocate(Uid192.LENGTH + Int.SIZE_BYTES).put(uid).putInt(crc.value.toInt()).array()
        }
    }
}
