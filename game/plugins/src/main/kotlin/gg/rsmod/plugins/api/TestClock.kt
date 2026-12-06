package gg.rsmod.plugins.api

import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * OPSLAAN-GEREEDSCHAP/03 (test clock, soort 16): the wall clock that game rules read for daily resets, the Deadman breach
 * schedule, farming growth and other day/hour timers. On a TEST server an agent moves it forward with the command-port
 * command 'testclock +<n>m|h|d' (or 'testclock reset') to see what happens tomorrow without waiting; on live the offset
 * is never set (the command refuses outside SharedDataFiles.testServer()), so it is exactly the real clock.
 */
object TestClock {
    @Volatile
    var offsetMillis: Long = 0L
        private set

    fun millis(): Long = System.currentTimeMillis() + offsetMillis

    fun utcNow(): ZonedDateTime = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis()), ZoneOffset.UTC)

    fun utcEpochDay(): Long = utcNow().toLocalDate().toEpochDay()

    /** Moves the clock forward (never back: timers that already passed stay passed). Returns the new offset. */
    fun advance(millis: Long): Long {
        require(millis > 0) { "only forward" }
        offsetMillis += millis
        return offsetMillis
    }

    fun reset() {
        offsetMillis = 0L
    }

    /** '+90m', '+2h', '+1d' (the plus is optional) -> milliseconds, or null. */
    fun parse(arg: String): Long? {
        val m = Regex("^\\+?(\\d{1,4})([mhd])$").matchEntire(arg.trim().lowercase()) ?: return null
        val n = m.groupValues[1].toLong()
        if (n <= 0) return null
        return when (m.groupValues[2]) {
            "m" -> n * 60_000L
            "h" -> n * 3_600_000L
            else -> n * 86_400_000L
        }
    }
}
