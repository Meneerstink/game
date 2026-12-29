package gg.rsmod.game.sync.segment

import com.displee.cache.CacheLibrary
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.sync.block.UpdateBlockBuffer.NpcColour
import gg.rsmod.net.packet.GamePacketBuilder
import io.mockk.mockk
import io.netty.channel.embedded.EmbeddedChannel
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** The colours of a battle pet, read back as the 78 client's NPCList does; a wrong byte would lose every client that sees the pet. */
class NpcColoursBlockTests {
    private val world =
        World(mockk<GameContext>(relaxed = true), mockk<DevContext>(relaxed = true)).also {
            it.filestore = CacheLibrary(Paths.get("..", "data", "cache").toFile().toString())
            it.definitions.loadAll(it.filestore)
            val yaml = gg.rsmod.util.ServerProperties().loadYaml(Paths.get("..", "data", "blocks.yml").toFile())
            it.npcUpdateBlocks.load(yaml.extract("npcs"))
        }

    private fun viewer(reads: Boolean): Player = Client(EmbeddedChannel(), world).also { if (reads) it.readNpcColours() }

    private fun npc(vararg colours: NpcColour) =
        Npc(1, Tile(3200, 3200), world).also {
            it.blockBuffer.clean()
            it.setColours(colours.toList())
        }

    private fun sent(
        npc: Npc,
        added: Boolean,
        viewer: Player?,
    ): List<Int> {
        val buf = GamePacketBuilder()
        NpcUpdateBlockSegment(npc, added, viewer).encode(buf)
        return List(buf.byteBuf.writerIndex()) { buf.byteBuf.getUnsignedByte(it).toInt() }
    }

    private val colours = arrayOf(NpcColour(571, 58320, 745), NpcColour(21438, 4550))
    private val body = listOf(0x80, 0x08, 128 - 0x10, 2) + listOf(571, 58320, 745, 21438, 4550, 0).flatMap { listOf(it shr 8, it and 0xFF) }

    @Test
    fun `the colours read back as sent`() = assertEquals(body, sent(npc(*colours), false, viewer(true)))

    @Test
    fun `who comes to see the pet later gets the colours too`() {
        val npc = npc(*colours)
        npc.blockBuffer.clean()
        assertEquals(listOf(0), sent(npc, false, viewer(true)))
        val added = sent(npc, true, viewer(true))
        assertContentEquals(body.drop(2), added.takeLast(body.size - 2), "$added")
        assertEquals(0x08, added[1] and 0x08)
    }

    @Test
    fun `an older client never gets the block`() {
        assertEquals(listOf(0), sent(npc(*colours), false, viewer(false)))
        assertEquals(0, sent(npc(*colours), true, viewer(false)).let { if (it[0] and 0x80 != 0) it[1] and 0x08 else 0 })
    }

    @Test
    fun `no colours any more is one reset`() {
        val npc = npc(*colours)
        npc.blockBuffer.clean()
        npc.setColours(emptyList())
        assertEquals(listOf(0x80, 0x08, 128 - 0x1), sent(npc, false, viewer(true)))
    }
}
