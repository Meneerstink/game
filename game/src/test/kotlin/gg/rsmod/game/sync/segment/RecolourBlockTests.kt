package gg.rsmod.game.sync.segment

import com.displee.cache.CacheLibrary
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.net.packet.GamePacketBuilder
import io.mockk.mockk
import io.netty.channel.embedded.EmbeddedChannel
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * DONATOR-WAPENS-CHECK/13: the RECOL (colour tint) block, read back byte for byte with the 667 client's own readers
 * (com.jagex.core.io.Packet: g1b_alt1 = b - 128, g1b_alt2 = -b, g1b_alt3 = 128 - b, ig2 little-endian, g2_alt3 little-endian
 * with the low byte - 128, g2 big-endian) in the order of NPCList / PlayerList.processExtendedInfo. A wrong byte here
 * would desync every client that sees the tinted entity.
 */
class RecolourBlockTests {
    private val world =
        World(mockk<GameContext>(relaxed = true), mockk<DevContext>(relaxed = true)).also {
            it.filestore = CacheLibrary(Paths.get("..", "data", "cache").toFile().toString())
            it.definitions.loadAll(it.filestore)
            val yaml = { gg.rsmod.util.ServerProperties().loadYaml(Paths.get("..", "data", "blocks.yml").toFile()) }
            it.npcUpdateBlocks.load(yaml().extract("npcs"))
            it.playerUpdateBlocks.load(yaml().extract("players"))
        }

    private class Reader(val d: ByteArray) {
        var pos = 0
        fun g1() = d[pos++].toInt() and 0xFF
        fun g1b() = d[pos++].toInt().toByte().toInt()
        fun g1_alt3() = (128 - d[pos++]) and 0xFF
        fun g1b_alt1() = (d[pos++] - 128).toByte().toInt()
        fun g1b_alt2() = (-d[pos++]).toByte().toInt()
        fun g1b_alt3() = (128 - d[pos++]).toByte().toInt()
        fun g2(): Int { pos += 2; return ((d[pos - 2].toInt() and 0xFF) shl 8) + (d[pos - 1].toInt() and 0xFF) }
        fun ig2(): Int { pos += 2; return (d[pos - 2].toInt() and 0xFF) + ((d[pos - 1].toInt() and 0xFF) shl 8) }
        fun g2_alt3(): Int { pos += 2; return ((d[pos - 2] - 128) and 0xFF) + ((d[pos - 1].toInt() and 0xFF) shl 8) }
    }

    private fun bytes(buf: GamePacketBuilder): ByteArray = buf.byteBuf.let { b -> ByteArray(b.writerIndex()).also { b.getBytes(0, it) } }

    @Test
    fun `npc RECOL is the only block and reads back as sent`() {
        val npc = Npc(1, Tile(3200, 3200), world)
        npc.blockBuffer.clean()
        npc.recolour(hue = 0, saturation = 6, lightness = 28, amount = 112, startCycles = 0, endCycles = 240)
        val buf = GamePacketBuilder()
        NpcUpdateBlockSegment(npc, false).encode(buf)
        val r = Reader(bytes(buf))
        var flags = r.g1()
        if (flags and 0x80 != 0) flags += r.g1() shl 8
        if (flags and 0x8000 != 0) flags += r.g1() shl 16
        assertEquals(0x200 or 0x80, flags, "only RECOL (0x200) + the second-byte marker")
        assertEquals(listOf(0, 6, 28, 112, 0, 240), listOf(r.g1b_alt1(), r.g1b_alt3(), r.g1b(), r.g1_alt3(), r.ig2(), r.g2()))
        assertEquals(r.d.size, r.pos, "no bytes left over")
    }

    @Test
    fun `npc RECOL with negative hue and a later start reads back as sent`() {
        val npc = Npc(1, Tile(3200, 3200), world)
        npc.blockBuffer.clean()
        npc.recolour(hue = -20, saturation = -128, lightness = 127, amount = 255, startCycles = 300, endCycles = 65535)
        val buf = GamePacketBuilder()
        NpcUpdateBlockSegment(npc, false).encode(buf)
        val r = Reader(bytes(buf))
        r.g1(); r.g1()
        assertEquals(listOf(-20, -128, 127, 255, 300, 65535), listOf(r.g1b_alt1(), r.g1b_alt3(), r.g1b(), r.g1_alt3(), r.ig2(), r.g2()))
        assertEquals(r.d.size, r.pos)
    }

    @Test
    fun `player RECOL is the only block and reads back as sent`() {
        val p =
            Client(EmbeddedChannel(), world).also {
                it.loginUsername = "recoltest"
                it.username = "recoltest"
                it.tile = Tile(3162, 3489)
                it.lastTile = Tile(3162, 3489)
            }
        p.blockBuffer.clean()
        p.recolour(hue = -5, saturation = 6, lightness = -28, amount = 200, startCycles = 30, endCycles = 270)
        val buf = GamePacketBuilder()
        PlayerUpdateBlockSegment(p, false).encode(buf)
        val r = Reader(bytes(buf))
        // PlayerList: one byte, a second when 0x80, a third when 0x800.
        var flags = r.g1()
        if (flags and 0x80 != 0) flags += r.g1() shl 8
        if (flags and 0x800 != 0) flags += r.g1() shl 16
        assertEquals(0x20000, flags and 0x20000, "RECOL bit")
        assertEquals(0, flags and 0x7F and 0x40000.inv() and 0x20000.inv(), "no other low-byte blocks")
        assertEquals(listOf(-5, 6, -28, 200, 30, 270), listOf(r.g1b_alt3(), r.g1b_alt3(), r.g1b_alt2(), r.g1(), r.g2_alt3(), r.g2()))
        assertEquals(r.d.size, r.pos, "no bytes left over")
    }
}
