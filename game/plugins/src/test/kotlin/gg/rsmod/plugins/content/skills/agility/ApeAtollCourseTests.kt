package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.plugins.content.diaries.Diaries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AUDIT-2612: nobody could finish the Ape Atoll course, so the hard Western Provinces diary could not be done. */
class ApeAtollCourseTests {
    @Test
    fun `a lap is worth the 580 experience of OSRS`() {
        assertEquals(6, ApeAtollCourse.XP.size)
        assertEquals(580.0, ApeAtollCourse.XP.sum() + ApeAtollCourse.LAP_XP)
    }

    @Test
    fun `every agility lap a diary asks for is a lap some course gives`() {
        fun laps(t: Diaries.Trigger): List<String> =
            when (t) {
                is Diaries.Trigger.Ev -> listOf(t.key).filter { it.startsWith("lap:") }
                is Diaries.Trigger.Steps -> t.steps.flatMap(::laps)
                is Diaries.Trigger.All -> t.parts.flatMap(::laps)
                else -> emptyList()
            }
        val asked = Diaries.TASKS.flatMap { laps(it.trigger) }.toSet()
        assertTrue(ApeAtollCourse.EVENT in asked)
        // The werewolf trainer sends his own event with the stick.
        assertEquals(emptyList(), (asked - LapCounter.COURSES.keys - "lap:werewolf").toList())
    }
}
