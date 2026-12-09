package gg.rsmod.plugins.content.skills.woodcutting

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.INTERACTING_OBJ_ATTR
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.skills.farming.logic.PatchState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertTrue

class GuardedGatheringTests {
    private val refusal = "You can't do that whilst in a guarded area, it's guarded!"

    @Test
    fun `natural yew and magic trees are blocked just inside the guarded edge`() {
        for (tree in listOf(TreeType.YEW, TreeType.MAGIC)) {
            N11Fixture().use { f ->
                val treeObject = DynamicObject(tree.objectIds.first(), 10, 0, Tile(3174, 3420))
                every { f.player.tile } returns treeObject.tile
                every { f.world.isSpawned(treeObject) } returns true
                f.player.queue { Woodcutting.chopDownTree(this, treeObject, tree) }
                f.queues.cycle()
                verify(exactly = 1) {
                    f.player.write(match<Message> { it is MessageGameMessage && it.message == refusal })
                }
                verify(exactly = 0) { f.world.isSpawned(treeObject) }
            }
        }
    }

    @Test
    fun `outside the guarded edge and for a planted tree the normal checks run`() {
        for ((x, patch) in listOf(3173 to null, 3174 to mockk<PatchState>())) {
            N11Fixture().use { f ->
                val treeObject = DynamicObject(Objs.YEW, 10, 0, Tile(x, 3420))
                every { f.player.tile } returns treeObject.tile
                every { f.world.isSpawned(treeObject) } returns true
                f.player.queue { Woodcutting.chopDownTree(this, treeObject, TreeType.YEW, patch) }
                f.queues.cycle()
                verify(exactly = 1) {
                    f.player.write(match<Message> {
                        it is MessageGameMessage && it.message == "You do not have an axe which you have the woodcutting level to use."
                    })
                }
            }
        }
    }

    @Test
    fun `pick flax refuses inside the guarded edge before granting an item`() {
        N11Fixture().use { f ->
            val id = Objs.FLAX_2646
            val flax = DynamicObject(id, 10, 0, Tile(3174, 3420))
            every { f.definitions.get(ObjectDef::class.java, id) } returns ObjectDef(id).apply { options[0] = "Pick" }
            every { f.player.tile } returns flax.tile
            every { f.world.isSpawned(flax) } returns true
            f.attrs[INTERACTING_OBJ_ATTR] = WeakReference(flax)
            f.load("objs.pick.Pick_flax_plugin")

            assertTrue(f.repo.executeObject(f.player, id, 1))
            verify(exactly = 1) {
                f.player.write(match<Message> { it is MessageGameMessage && it.message == refusal })
            }
            assertTrue(f.inventory.isEmpty)
        }
    }
}
