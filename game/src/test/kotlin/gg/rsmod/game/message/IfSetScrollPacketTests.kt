package gg.rsmod.game.message

import gg.rsmod.net.packet.DataType
import gg.rsmod.util.ServerProperties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.nio.file.Paths

/**
 * INTRO-NIEUW/34 (11-12): pins IF_SETSCROLLPOS to the 667 client reader, ServerConnectionReader IF_SETSCROLLPOS: position
 * g2_alt2 (big-endian, low byte - 128 = ADD), idAndSlot g4_alt1 (little-endian int). With NEGATE the Character Creator lists
 * landed 60-110 px off (608 -> 544, 266 -> 374).
 */
class IfSetScrollPacketTests {
    @Test
    fun `IF_SETSCROLLPOS matches the client reader`() {
        val packet = outPacket("gg.rsmod.game.message.impl.IfSetScrollVerticalMessage")
        assertEquals(8, packet.get<Int>("opcode"))
        assertEquals("FIXED", packet.get<String>("type"))
        val fields = packet.get<ArrayList<*>>("structure")!!.map { it as LinkedHashMap<*, *> }
        assertEquals(listOf("height", "hash"), fields.map { it["name"] })
        assertEquals(listOf("SHORT", "INT"), fields.map { it["type"] })
        assertEquals(listOf(null, "LITTLE"), fields.map { it["order"] })
        assertEquals(listOf("ADD", null), fields.map { it["trans"] })
        assertEquals(6, fields.sumOf { DataType.valueOf(it["type"] as String).bytes })
    }

    private fun outPacket(message: String): ServerProperties {
        val properties = ServerProperties().loadYaml(Paths.get("..", "data", "packets.yml").toFile())
        val packets = properties.get<ArrayList<*>>("out-packets")!!
        val match = packets.map { it as LinkedHashMap<*, *> }.firstOrNull { it["message"] == message }
        assertNotNull("$message is not registered in packets.yml", match)
        @Suppress("UNCHECKED_CAST")
        return ServerProperties().loadMap(match as Map<String, Any>)
    }
}
