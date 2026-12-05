package gg.rsmod.plugins.content.activity.cox

import kotlin.test.Test
import kotlin.test.assertEquals

/** RUNELITE-PLUGINS-12/11 CoX Timers: the donor's MiscUtil.to_mmss / to_mmss_precise on raid ticks. */
class CoxTimersTests {

    @Test
    fun `ticks become m ss and with tick precision m ss dot tenths`() {
        assertEquals("0:00", CoxTimers.mmss(0, precise = false))
        assertEquals("1:00", CoxTimers.mmss(100, precise = false))
        assertEquals("12:34", CoxTimers.mmss(1257, precise = false)) // 754.2 s
        assertEquals("0:00.6", CoxTimers.mmss(1, precise = true))
        assertEquals("12:34.2", CoxTimers.mmss(1257, precise = true))
        assertEquals("0:00", CoxTimers.mmss(-5, precise = false))
    }
}
