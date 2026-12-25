package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.mechanics.pvp.GuardedZones
import gg.rsmod.plugins.content.skills.agility.RooftopCourses.Course
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The numbers of the OSRS Wiki pages (2026-12-25). */
class RooftopCoursesTests {
    @Test
    fun `lap experience equals the wiki totals`() {
        fun total(c: Course, hard: Boolean) = (1..c.obstacles).sumOf { RooftopCourses.experience(c, it, hard) }
        assertEquals(269.7, total(Course.VARROCK, false), 0.01)
        assertEquals(570.0, total(Course.SEERS, true), 0.01)
        assertEquals(890.0, total(Course.POLLNIVNEACH, false), 0.01)
        assertEquals(1016.0, total(Course.POLLNIVNEACH, true), 0.01)
        assertEquals(780.0, total(Course.RELLEKKA, false), 0.01)
        assertEquals(920.0, total(Course.RELLEKKA, true), 0.01)
    }

    @Test
    fun `mark chance is a third or two fifths and a fifth of that at 20 levels over`() {
        assertEquals(50, RooftopCourses.markChanceOf150(Course.VARROCK, 49))
        assertEquals(10, RooftopCourses.markChanceOf150(Course.VARROCK, 50))
        assertEquals(60, RooftopCourses.markChanceOf150(Course.RELLEKKA, 99))
        assertEquals(15, RooftopCourses.rerollPercent(Course.SEERS) { true })
        assertEquals(5, RooftopCourses.rerollPercent(Course.SEERS) { it == Diaries.Tier.EASY })
        assertEquals(0, RooftopCourses.rerollPercent(Course.VARROCK) { true })
    }

    @Test
    fun `every mark lies on a roof of its course`() {
        Course.values().forEach { c -> c.marks.forEach { m -> assertTrue("${c.name} $m", c.roofs.any { it.contains(m) }) } }
    }

    @Test
    fun `roofs are no safe zone, the street below is`() {
        assertNull(GuardedZones.zoneAt(Tile(3219, 3414, 3)))
        assertNotNull(GuardedZones.zoneAt(Tile(3219, 3412, 0)))
        assertFalse(RooftopCourses.onRoof(Tile(3219, 3414, 0)))
    }

    @Test
    fun `graceful restores 20 percent in pieces and 30 as a set`() {
        assertEquals(30, Graceful.restorePercent(Graceful.PIECES.keys))
        assertEquals(17, Graceful.restorePercent(Graceful.PIECES.keys - Graceful.HOOD))
        assertEquals(0, Graceful.restorePercent(emptyList()))
    }
}
