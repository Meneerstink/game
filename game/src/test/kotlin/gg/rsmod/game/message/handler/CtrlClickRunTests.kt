package gg.rsmod.game.message.handler

import com.displee.cache.CacheLibrary
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.message.impl.MoveGameClickMessage
import gg.rsmod.game.message.impl.MoveMinimapClickMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import io.mockk.mockk
import io.netty.channel.embedded.EmbeddedChannel
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** TANDWIEL-MENU-OPSCHONEN 08: OSRS "Ctrl+click to invert run mode" - Ctrl runs while the run button is off and walks while it is on. */
class CtrlClickRunTests {
    private val world =
        World(mockk<GameContext>(relaxed = true), mockk<DevContext>(relaxed = true)).also {
            it.filestore = CacheLibrary(Paths.get("..", "data", "cache").toFile().toString())
            it.definitions.loadAll(it.filestore)
            it.coroutineDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        }

    /** Tiles moved in the first tick after clicking 4 tiles east. */
    private fun firstTick(
        ctrl: Boolean,
        runOn: Boolean,
        energy: Double = 100.0,
        minimap: Boolean = false,
    ): Int {
        val start = Tile(3222, 3218)
        val p = Client(EmbeddedChannel(), world)
        p.gameSystem = mockk(relaxed = true)
        p.loginUsername = "ctrlclick"
        p.username = "ctrlclick"
        p.tile = start
        p.lastTile = Tile(start)
        p.runEnergy = energy
        p.varps.setState(CtrlClickRun.RUN_VARP, if (runOn) 1 else 0)
        val type = if (ctrl) 1 else 0
        if (minimap) {
            ClickMinimapHandler().handle(p, world, MoveMinimapClickMessage(start.x + 4, start.z, type))
        } else {
            ClickMapHandler().handle(p, world, MoveGameClickMessage(start.x + 4, start.z, type))
        }
        assertTrue(p.movementQueue.hasDestination(), "the click set off")
        assertEquals(ctrl != runOn, p.isRunning(), "the energy drain follows this click, not the run button")
        p.movementQueue.cycle()
        assertEquals(if (runOn) 1 else 0, p.varps[CtrlClickRun.RUN_VARP].state, "the run button itself stays as it was")
        p.movementQueue.clear()
        assertEquals(runOn, p.isRunning(), "only for that click")
        return p.tile.x - start.x
    }

    @Test
    fun `ctrl inverts the run button for a click in the world and on the minimap`() {
        for (minimap in listOf(false, true)) {
            assertEquals(1, firstTick(ctrl = false, runOn = false, minimap = minimap))
            assertEquals(2, firstTick(ctrl = false, runOn = true, minimap = minimap))
            assertEquals(2, firstTick(ctrl = true, runOn = false, minimap = minimap))
            assertEquals(1, firstTick(ctrl = true, runOn = true, minimap = minimap))
        }
    }

    @Test
    fun `ctrl without energy walks`() {
        assertEquals(1, firstTick(ctrl = true, runOn = false, energy = 0.0))
    }

    @Test
    fun `the setting limits what ctrl inverts`() {
        val normal = gg.rsmod.game.model.MovementQueue.StepType.NORMAL
        val run = gg.rsmod.game.model.MovementQueue.StepType.FORCED_RUN
        val walk = gg.rsmod.game.model.MovementQueue.StepType.FORCED_WALK
        // walking, then running, with Ctrl held
        fun both(mode: Int) = CtrlClickRun.stepType(1, 0, mode) to CtrlClickRun.stepType(1, 1, mode)
        assertEquals(normal to normal, both(CtrlClickRun.NEVER))
        assertEquals(run to normal, both(CtrlClickRun.WALK_TO_RUN))
        assertEquals(normal to walk, both(CtrlClickRun.RUN_TO_WALK))
        assertEquals(run to walk, both(CtrlClickRun.ALWAYS))
    }
}
