package gg.rsmod.game.message

import gg.rsmod.game.message.impl.UpdateUid192Message
import gg.rsmod.game.protocol.GameMessageEncoder
import gg.rsmod.net.codec.game.GamePacketEncoder
import io.netty.buffer.ByteBuf
import io.netty.channel.embedded.EmbeddedChannel
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File
import kotlin.test.assertContentEquals

/**
 * Guards the wiring between `data/packets.yml` and the three registries the server builds from it.
 *
 * Every one of these failures is otherwise invisible until boot or, worse, until a packet arrives:
 * a message registered in [MessageDecoderSet] with no structure in the file throws only when the
 * server starts, and a message with a structure but no decoder is never noticed at all - the opcode
 * simply falls through to `GamePacketDecoder`'s unknown-opcode path, which discards every byte
 * currently readable and so eats whatever unrelated packets shared that read. That is exactly how
 * the friends-chat join packet went missing.
 */
class MessageRegistrationTests {
    @Test
    fun `UID update sends opcode 56 and the client CRC without a length header`() {
        val structures = MessageStructureSet().load(packets)
        val encoders = MessageEncoderSet().apply { init() }
        val channel = EmbeddedChannel(GamePacketEncoder(null), GameMessageEncoder(encoders, structures))
        try {
            val uid = ByteArray(24) { it.toByte() }
            channel.writeOutbound(UpdateUid192Message(uid))
            val bytes = channel.readOutbound<ByteBuf>()
            try {
                val actual = ByteArray(bytes.readableBytes()).also { bytes.readBytes(it) }
                // CRC-32 of bytes 0 through 23 is 0x8295a696.
                val expected = byteArrayOf(56) + uid + byteArrayOf(0x82.toByte(), 0x95.toByte(), 0xa6.toByte(), 0x96.toByte())
                assertContentEquals(expected, actual)
            } finally {
                bytes.release()
            }
        } finally {
            channel.finishAndReleaseAll()
        }
    }

    @Test
    fun `text and name input dialogs have decoders and handlers`() {
        val structures = MessageStructureSet().load(packets)
        val decoders = MessageDecoderSet().apply { init(structures) }
        for (opcode in listOf(59, 7)) {
            assertNotNull("Missing input decoder $opcode", decoders.get(opcode))
            assertNotNull("Missing input handler $opcode", decoders.getHandler(opcode))
        }
    }

    @Test
    fun `every registered message has a structure and every structure a registration`() {
        val structures = MessageStructureSet().load(packets)

        // Throws if any message put() here has no structure in the file.
        MessageDecoderSet().init(structures)
        MessageEncoderSet()
    }

    @Test
    fun `the friends chat packets are registered in both directions`() {
        val structures = MessageStructureSet().load(packets)
        val decoders = MessageDecoderSet().apply { init(structures) }

        // ClientProt FRIENDS_CHAT_CHANGE(1): joining and leaving a channel.
        assertNotNull(decoders.get(FRIENDS_CHAT_CHANGE))
        assertNotNull(decoders.getHandler(FRIENDS_CHAT_CHANGE))

        // ServerProt UPDATE_FRIENDCHAT_CHANNEL_FULL(12) and MESSAGE_FRIENDCHANNEL(40).
        assertNotNull(structures.get(gg.rsmod.game.message.impl.UpdateFriendChatChannelFullMessage::class.java))
        assertNotNull(structures.get(gg.rsmod.game.message.impl.MessageFriendChannelMessage::class.java))
    }

    private companion object {
        private const val FRIENDS_CHAT_CHANGE = 1

        /** The tests run from the `game` subproject; the server loads the same file as `./data`. */
        private val packets = File("../data/packets.yml")
    }
}
