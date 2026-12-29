package gg.rsmod.plugins.content.combat.scripts.impl

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ABYSSAL-DEMON-TELEPORT (2026-12-29): a demon in the Abyss sent everybody to the Slayer Tower. */
class AbyssalDemonTeleportTests {
    private fun demon(at: Tile): Npc = mockk<Npc>(relaxed = true).also { every { it.tile } returns at }

    private fun world(free: Boolean): World =
        mockk<World>(relaxed = true).also {
            every { it.collision.isClipped(any()) } returns !free
            every { it.collision.raycast(any<Tile>(), any<Tile>(), any()) } returns free
        }

    @Test
    fun `outside the tower he stays around himself`() {
        val here = Tile(3040, 4830, 0)
        repeat(200) {
            val to = assertNotNull(AbyssalDemonCombatScript.randomTile(world(free = true), demon(here)))
            assertTrue(to != here && to.height == here.height && abs(to.x - here.x) <= 4 && abs(to.z - here.z) <= 4, "$to")
        }
        assertNull(AbyssalDemonCombatScript.randomTile(world(free = false), demon(here)), "nowhere to go")
    }

    @Test
    fun `in the tower he keeps to its room`() {
        repeat(200) {
            val to = assertNotNull(AbyssalDemonCombatScript.randomTile(world(free = true), demon(Tile(3415, 3565, 2))))
            assertTrue(to.x in 3409..3430 && to.z in 3555..3576 && to.height == 2, "$to")
        }
    }
}
