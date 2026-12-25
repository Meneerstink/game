package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.Server
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.World
import gg.rsmod.game.plugin.Plugin
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.areas.wilderness.WildernessBossTestSupport
import gg.rsmod.plugins.content.skills.woodcutting.TreeType
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** OSRS-GEBIED-WERKING-2412: the skilling objects of the imported OSRS maps answer their options. */
class ImportedMapObjectsTests {
    companion object {
        val definitions = WildernessBossTestSupport.definitions
        val world = mockk<World>(relaxed = true)
        val repo = PluginRepository(world)

        init {
            every { world.definitions } returns definitions
            every { world.plugins } returns repo
            every { world.executePlugin(any(), any()) } answers {
                val logic = secondArg<Plugin.() -> Unit>()
                logic(Plugin(firstArg()))
            }
            // A stand-in for what the sink and range scripts bind on the rev-667 locs.
            repo.bindItemOnObject(Objs.SINK_873, 1925) {}
            repo.bindItemOnObject(Objs.RANGE, 317) {}
            // Something another script already answers keeps its own handler.
            repo.bindObject(67311, 1) {}
            WildernessBossTestSupport.script("gg.rsmod.plugins.content.areas.kourend.Kourend_skilling_objects_plugin", repo, world)
            repo.executeWorldInit(world)
        }

        fun slot(id: Int, option: String): Int = definitions.get(ObjectDef::class.java, id).options.indexOfFirst { it.equals(option, true) } + 1
    }

    private fun assertAnswers(option: String, vararg ids: Int) =
        ids.forEach { id ->
            val slot = slot(id, option)
            assertTrue(slot > 0, "loc $id has no $option")
            assertTrue(slot in repo.boundObjectOptions(id), "loc $id '${definitions.get(ObjectDef::class.java, id).name}' does not answer $option")
        }

    @Test
    fun `the trees and rocks of Kourend can be cut and mined and become empty`() {
        assertAnswers("Chop down", 67289, 67310, 70951, 71036, 67298, 62660, 70952, 70950, 62661, 68120, 67379, 67305, 67980, 68112, 68118, 69192)
        assertAnswers("Mine", 68141, 68142, 68143, 68121, 68129, 68139, 68140, 68147, 68148, 68149, 68150, 68151, 68152, 68144, 68145, 69985, 69986)
        listOf(67310, 71036, 62660, 70950, 68120, 67980, 68112, 68118).forEach { assertTrue(definitions.get(ObjectDef::class.java, it).depleted > 0, "tree $it") }
        assertEquals(ImportedMapObjects.EMPTY_ROCK_1, definitions.get(ObjectDef::class.java, 68141).depleted)
        assertEquals(ImportedMapObjects.EMPTY_ROCK_2, definitions.get(ObjectDef::class.java, 68142).depleted)
    }

    @Test
    fun `crops, ranges, anvils, looms and furniture answer`() {
        assertAnswers("Pick", 67123, 66356, 67500, 67248, 68531, 68550, 67124)
        assertAnswers("Cook", 67838, 62720, 69201, 69380, 67870, 68817)
        assertAnswers("Smith", 69967, 67382)
        assertAnswers("Weave", 67961)
        assertAnswers("Search", 69624, 70465, 68020, 68513, 67151, 70235)
        assertAnswers("Open", 68940, 67647, 62644)
        assertAnswers("Smelt", ImportedMapObjects.LOVAKITE_FURNACE)
        assertAnswers("Cut", 70080, 70081)
        assertAnswers("Enter", 70089, 70090)
    }

    @Test
    fun `items used on an imported sink or range do what they do on the old ones`() {
        assertTrue(repo.hasItemOnObjectHandler(68053), "sink")
        assertTrue(repo.hasItemOnObjectHandler(67838), "range")
        assertFalse(repo.hasItemOnObjectHandler(70080), "a tree has nothing to share")
    }

    @Test
    fun `every kind of tree has a stump and every rev-667 twin exists`() {
        ImportedMapObjects.TREES.forEach { (name, kind) ->
            assertNotNull(definitions.getNullable(ObjectDef::class.java, kind.second), "$name ${kind.first} stump ${kind.second}")
        }
        ImportedMapObjects.TWINS.forEach { twin ->
            assertTrue(slot(twin.twin, twin.option) > 0, "${twin.option} on ${twin.twin}")
        }
        // Wiki: a redwood takes 440 ticks of cutting and comes back after 199.
        assertEquals(199, TreeType.REDWOOD.respawnTime)
        assertEquals(440, gg.rsmod.plugins.content.skills.woodcutting.ForestryTimer.despawnTicks(TreeType.REDWOOD))
    }
}
