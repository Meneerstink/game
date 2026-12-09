package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.every
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GuardPlanTests {
    @Test
    fun `guardplan is test only and requires a logged in player with a skull`() {
        val key = "rsps.testServer"
        val previous = System.getProperty(key)
        try {
            N11Fixture().use { f ->
                val args = listOf("teamtest4", "mage")
                System.clearProperty(key)
                assertEquals("Only on the test server.", CityGuards.setTestPlan(f.world, args))

                System.setProperty(key, "true")
                every { f.world.getPlayerForName("teamtest4") } returns null
                assertEquals("Player is offline.", CityGuards.setTestPlan(f.world, args))

                every { f.world.getPlayerForName("teamtest4") } returns f.player
                every { f.player.username } returns "teamtest4"
                assertEquals("Player has no PvP skull.", CityGuards.setTestPlan(f.world, args))
                f.timers[SKULL_ICON_DURATION_TIMER] = 100

                assertEquals("guardplan teamtest4 mage", CityGuards.setTestPlan(f.world, args))
                assertEquals(listOf(CityGuards.Kind.MAGE), CityGuards.nextPlan(f.player))
                assertTrue(CityGuards.nextPlan(f.player) in CityGuards.SPAWN_COMBINATIONS)
            }
        } finally {
            if (previous == null) System.clearProperty(key) else System.setProperty(key, previous)
        }
    }
}
