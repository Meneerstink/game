package gg.rsmod.plugins.content.npcs

import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.npcs.definitions.humanoids.AlKharidWarriors
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test

/** Audit 30-12: only a warrior calls his brothers; any other monster leaves the world alone. */
class AlKharidWarriorsTests {
    @Test
    fun `another monster under attack calls nobody`() {
        val world = mockk<World>(relaxed = true)
        val cow = mockk<Npc>(relaxed = true) { io.mockk.every { id } returns Npcs.ALKHARID_WARRIOR + 1; io.mockk.every { this@mockk.world } returns world }
        AlKharidWarriors.help(cow, mockk<Player>(relaxed = true))
        verify(exactly = 0) { world.npcs }
    }
}
