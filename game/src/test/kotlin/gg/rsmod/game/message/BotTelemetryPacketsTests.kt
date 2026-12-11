package gg.rsmod.game.message

import gg.rsmod.game.message.impl.EventAppletFocusMessage
import gg.rsmod.game.message.impl.EventCameraPositionMessage
import gg.rsmod.game.message.impl.EventMouseClickMessage
import gg.rsmod.game.message.impl.EventMouseMoveMessage
import gg.rsmod.game.message.impl.MouseMovementSample
import gg.rsmod.game.model.BotTelemetrySession
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.LAST_ACTIVE_CYCLE_ATTR
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.protocol.PacketMetadata
import gg.rsmod.game.service.GameService
import gg.rsmod.game.system.GameSystem
import gg.rsmod.net.codec.game.GamePacketDecoder
import gg.rsmod.net.packet.GamePacket
import gg.rsmod.net.packet.GamePacketReader
import gg.rsmod.net.packet.PacketType
import io.mockk.every
import io.mockk.mockk
import io.netty.buffer.Unpooled
import io.netty.channel.ChannelHandlerContext
import io.netty.channel.embedded.EmbeddedChannel
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BotTelemetryPacketsTests {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "data/packets.yml").isFile }
    private val structures = MessageStructureSet().load(File(root, "data/packets.yml"))
    private val decoders = MessageDecoderSet().apply { init(structures) }

    @Test
    fun `client mouse click bytes are decoded`() {
        // MainLogicManager: p2_alt3(0x8007), p4_alt2(x=321, y=456).
        assertEquals(EventMouseClickMessage(321, 456, 7, true), decode(84, PacketType.FIXED, 0x87, 0x80, 1, 0x41, 1, 0xC8))
        assertEquals(EventMouseClickMessage(65535, 32768, 0, false), decode(84, PacketType.FIXED, 0x80, 0, 0xFF, 0xFF, 0x80, 0))
    }

    @Test
    fun `client mouse movement bytes are decoded`() {
        val message = decode(
            29, PacketType.VARIABLE_BYTE,
            0x18, 0xA3,                          // p2: 1 time unit, relative (2, 3).
            0x88, 0xA0, 0x60,                    // p1 + p2: 8 units, relative (32, -32).
            0xC7, 0x02, 0x58, 0x02, 0x26,        // p1 + p4: 7 units, absolute (550, 600).
            0xE0, 0x20, 0x80, 0, 0, 0,          // p2 + p4: 32 units, outside the canvas.
        )
        assertEquals(
            listOf(
                MouseMovementSample(2, 3, 1, true),
                MouseMovementSample(32, -32, 8, true),
                MouseMovementSample(550, 600, 7, false),
                MouseMovementSample(-1, -1, 32, false),
            ),
            assertIs<EventMouseMoveMessage>(message).samples,
        )
        assertTrue(assertIs<EventMouseMoveMessage>(decode(29, PacketType.VARIABLE_BYTE, 0x18, 0xA3, 0xE0, 0x20)).samples.isEmpty())
    }

    @Test
    fun `client camera and focus bytes are decoded`() {
        assertEquals(EventCameraPositionMessage(123, 1548), decode(5, PacketType.FIXED, 0, 123, 6, 12))
        assertEquals(0, assertIs<EventAppletFocusMessage>(decode(93, PacketType.FIXED, 0)).state)
        assertEquals(1, assertIs<EventAppletFocusMessage>(decode(93, PacketType.FIXED, 1)).state)
    }

    @Test
    fun `measurements survive a burst without consuming the action queue or resetting AFK`() {
        val world = mockk<World>(relaxed = true)
        val service = mockk<GameService>()
        val client = mockk<Client>(relaxed = true)
        val attr = AttributeMap()
        val session = BotTelemetrySession()
        every { world.currentCycle } returns 100
        every { service.messageStructures } returns structures
        every { service.messageDecoders } returns decoders
        every { service.maxMessagesPerCycle } returns 1
        every { client.isOnline } returns true
        every { client.attr } returns attr
        every { client.botTelemetry } returns session
        attr[LAST_ACTIVE_CYCLE_ATTR] = 40
        val channel = EmbeddedChannel(GamePacketDecoder(null, PacketMetadata(structures)))
        val system = GameSystem(channel, world, client, service)
        val context = mockk<ChannelHandlerContext>()
        try {
            val input = Unpooled.buffer()
            repeat(50) {
                input.writeByte(29).writeByte(2).writeShort(0x18A3)
                input.writeByte(84).writeBytes(byteArrayOf(0x80.toByte(), 0, 1, 0x41, 1, 0xC8.toByte()))
            }
            input.writeByte(5).writeShort(123).writeShort(1548)
            input.writeByte(93).writeByte(0)
            channel.writeInbound(input)
            while (true) {
                val inbound = channel.readInbound() ?: break
                val packet = assertIs<GamePacket>(inbound)
                system.receiveMessage(context, packet)
                assertEquals(0, packet.payload.refCnt())
            }
            system.handleMessages()
            assertEquals(40, attr[LAST_ACTIVE_CYCLE_ATTR])
            // A legacy keyboard packet after the whole burst still reaches the original action path.
            channel.writeInbound(Unpooled.buffer().writeByte(68).writeByte(3).writeByte(1).writeShort(0))
            system.receiveMessage(context, assertIs<GamePacket>(channel.readInbound()))
            system.handleMessages()
            assertEquals(100, attr[LAST_ACTIVE_CYCLE_ATTR])
            val summary = assertNotNull(session.finish())
            assertEquals(50L, summary.clicks)
            assertEquals(0L, summary.clicksWithoutMovement)
        } finally {
            channel.finish()
        }
    }

    private fun decode(opcode: Int, type: PacketType, vararg bytes: Int): Message {
        val payload = Unpooled.wrappedBuffer(ByteArray(bytes.size) { bytes[it].toByte() })
        try {
            val decoder = assertNotNull(decoders.get(opcode), "Missing decoder for opcode $opcode")
            return decoder.decode(opcode, assertNotNull(structures.get(opcode)), GamePacketReader(GamePacket(opcode, type, payload)))
                .also { assertEquals(0, payload.readableBytes()) }
        } finally {
            payload.release()
        }
    }
}
