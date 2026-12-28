package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.IfOpenSubMessage
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.INTERACTING_OBJ_ATTR
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.interf.DisplayMode
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertTrue

class DeadmanSignpostTests {
    @Test
    fun `reading a direction signpost shows the Deadman refusal without opening the display`() {
        val signposts = listOf(
            Objs.SIGNPOST_2754 to Tile(3235, 3228),
            Objs.SIGNPOST_19153 to Tile(2983, 3278),
            Objs.SIGNPOST_31296 to Tile(3200, 3200),
            Objs.SIGNPOST_18493 to Tile(3261, 3230),
            Objs.SIGNPOST_18493 to Tile(3107, 3296),
            Objs.SIGNPOST_24263 to Tile(3283, 3333),
            Objs.SIGNPOST_24263 to Tile(3268, 3332),
        )
        N11Fixture().use { f ->
            val message = loadSignposts(f)
            for ((id, tile) in signposts) read(f, id, tile)
            verify(exactly = signposts.size) { f.player.write(match<Message> { it is MessageGameMessage && it.message == message }) }
            verify(exactly = 0) { f.player.write(match<Message> { it is IfOpenSubMessage }) }
        }
    }

    @Test
    fun `a plaque still opens its display and unrelated placements of a shared loc id have no refusal`() {
        N11Fixture().use { f ->
            val message = loadSignposts(f)
            every { f.player.interfaces.displayMode } returns DisplayMode.FIXED
            read(f, Objs.SIGNPOST_10090, Tile(3200, 3200))
            read(f, Objs.SIGNPOST_18493, Tile(3200, 3200))
            read(f, Objs.SIGNPOST_24263, Tile(3200, 3200))
            verify(exactly = 1) { f.player.write(match<Message> { it is IfOpenSubMessage }) }
            verify(exactly = 0) { f.player.write(match<Message> { it is MessageGameMessage && it.message == message }) }
        }
    }

    private fun loadSignposts(f: N11Fixture): String {
        every { f.definitions.get(ObjectDef::class.java, any()) } answers {
            ObjectDef(secondArg()).apply { options[0] = "Read" }
        }
        val script = f.load("objs.Signpost_plugin")
        return script.javaClass.getDeclaredField("DMM_SIGNPOST_MESSAGE").apply { isAccessible = true }.get(script) as String
    }

    private fun read(f: N11Fixture, id: Int, tile: Tile) {
        val signpost = mockk<GameObject> { every { this@mockk.tile } returns tile }
        f.attrs[INTERACTING_OBJ_ATTR] = WeakReference(signpost)
        assertTrue(f.repo.executeObject(f.player, id, 1))
    }
}
