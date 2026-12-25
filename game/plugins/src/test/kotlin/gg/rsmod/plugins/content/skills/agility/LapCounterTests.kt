package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.skills.summoning.SkillingPets
import kotlin.test.*

class LapCounterTests {
    @Test
    fun `every lap counts, also while Grace's messages are off`() {
        N11Fixture().use { f ->
            LapCounter.lap(f.player, "lap:varrock")
            LapCounter.lap(f.player, "lap:${SkillingPets.GNOME_COURSE}")
            assertTrue(LapCounter.toggle(f.player).startsWith("Sure, I've disabled"))
            LapCounter.lap(f.player, "lap:varrock")
            assertEquals(2, LapCounter.laps(f.player, "lap:varrock"))
            assertEquals(1, LapCounter.laps(f.player, "lap:${SkillingPets.GNOME_COURSE}"))
            assertFalse(LapCounter.on(f.player))
            assertTrue(LapCounter.toggle(f.player).startsWith("Sure, I've turned on"))
        }
    }

    @Test
    fun `every course has a lap name`() {
        val events = RooftopCourses.Course.values().map { "lap:${it.name.lowercase()}" } +
            listOf(SkillingPets.GNOME_COURSE, SkillingPets.BARBARIAN_COURSE, SkillingPets.WILDERNESS_COURSE, SkillingPets.WEREWOLF_COURSE, SkillingPets.AGILITY_PYRAMID).map { "lap:$it" }
        assertTrue(LapCounter.COURSES.keys.containsAll(events), "${events - LapCounter.COURSES.keys}")
    }
}
