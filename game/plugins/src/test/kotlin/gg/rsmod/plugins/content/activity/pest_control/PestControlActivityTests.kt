package gg.rsmod.plugins.content.activity.pest_control

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * PC-ACTIVITEITSBALK-1712: the OSRS activity bar, values taken over from Zenyte/Near-Reality pestcontrol
 * (PestControlUtilities.java:35-39, PestControlInstance.java:99-124 + :417-423, PestControlStatistic.java).
 */
class PestControlActivityTests {
    @Test
    fun `donor values full 52 start half high 10 moderate 5 drain after tick 30 every 3 ticks`() {
        assertEquals(52, PC_ACTIVITY_FULL)
        assertEquals(26, PC_ACTIVITY_START)
        assertEquals(10, PC_ACTIVITY_HIGH)
        assertEquals(5, PC_ACTIVITY_MODERATE)
        assertEquals("You failed to keep your activity up during the game.", PC_ACTIVITY_FAILED_MESSAGE)
    }

    @Test
    fun `raising is capped at full and locked once the bar reached zero`() {
        assertEquals(36, PestControlHandler.raisedActivity(PC_ACTIVITY_START, PC_ACTIVITY_HIGH))
        assertEquals(31, PestControlHandler.raisedActivity(PC_ACTIVITY_START, PC_ACTIVITY_MODERATE))
        assertEquals(52, PestControlHandler.raisedActivity(50, PC_ACTIVITY_HIGH))
        assertEquals(0, PestControlHandler.raisedActivity(0, PC_ACTIVITY_HIGH), "Zenyte: activity <= 0 -> no increment")
        assertEquals(1, PestControlHandler.drainedActivity(2))
        assertEquals(0, PestControlHandler.drainedActivity(0))
    }

    @Test
    fun `the drain starts after tick 30 and hits every third tick`() {
        assertFalse(PestControlHandler.drainsOn(30))
        assertFalse(PestControlHandler.drainsOn(31))
        assertTrue(PestControlHandler.drainsOn(33))
        assertEquals(50, (1..180).count { PestControlHandler.drainsOn(it) }, "ticks 33..180 step 3")
        // An idle player starting at half is empty after 26 drains: tick 33 + 25*3 = 108 (about 65 seconds).
        var a = PC_ACTIVITY_START
        var emptyAt = -1
        for (t in 1..2000) {
            if (PestControlHandler.drainsOn(t)) a = PestControlHandler.drainedActivity(a)
            if (a == 0 && emptyAt < 0) emptyAt = t
        }
        assertEquals(108, emptyAt)
    }

    @Test
    fun `the overlay shows the bar as a percentage`() {
        assertEquals(100, PestControlHandler.activityPercent(52))
        assertEquals(50, PestControlHandler.activityPercent(26))
        assertEquals(0, PestControlHandler.activityPercent(0))
        assertEquals(100, PestControlHandler.activityPercent(60))
    }
}
