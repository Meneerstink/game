package gg.rsmod.plugins.api

import gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach
import java.io.File
import java.time.ZonedDateTime
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** OPSLAAN-GEREEDSCHAP/03: the test clock and that game rules read it (not the bare wall clock). */
class TestClockTests {
    @AfterTest
    fun tearDown() = TestClock.reset()

    @Test
    fun `OPSLAAN-GEREEDSCHAP-03 parse accepts minutes hours days and refuses the rest`() {
        assertEquals(90 * 60_000L, TestClock.parse("+90m"))
        assertEquals(2 * 3_600_000L, TestClock.parse("2h"))
        assertEquals(86_400_000L, TestClock.parse("+1d"))
        assertNull(TestClock.parse("-1d"))
        assertNull(TestClock.parse("+0h"))
        assertNull(TestClock.parse("tomorrow"))
    }

    @Test
    fun `OPSLAAN-GEREEDSCHAP-03 one day forward moves the UTC day by one and reset returns to the real clock`() {
        val day = TestClock.utcEpochDay()
        TestClock.advance(86_400_000L)
        assertEquals(day + 1, TestClock.utcEpochDay())
        assertTrue(TestClock.millis() - System.currentTimeMillis() in 86_399_000L..86_401_000L)
        TestClock.reset()
        assertEquals(0L, TestClock.offsetMillis)
        assertEquals(day, TestClock.utcEpochDay())
    }

    @Test
    fun `a clock jump across UTC days skips stale breach openings and reset restores today's schedule`() {
        val originalSchedule = DeadmanBreach.schedule
        try {
            DeadmanBreach.schedule = DeadmanBreach.Schedule(hours = listOf(19), randomPerDay = false)
            val now = ZonedDateTime.parse("2026-12-07T14:12:42Z")
            val tomorrow = now.plusDays(1)

            DeadmanBreach.resyncSchedule(now)
            assertEquals("The next breach opens in 0 hour(s) and 0 minute(s).", DeadmanBreach.statusLine(tomorrow))
            DeadmanBreach.resyncSchedule(tomorrow)
            assertEquals(tomorrow.withHour(19).withMinute(0).withSecond(0), DeadmanBreach.nextOpening)
            assertEquals("The next breach opens in 4 hour(s) and 47 minute(s).", DeadmanBreach.statusLine(tomorrow))
            DeadmanBreach.resyncSchedule(now)
            assertEquals(now.withHour(19).withMinute(0).withSecond(0), DeadmanBreach.nextOpening)
        } finally {
            DeadmanBreach.schedule = originalSchedule
            DeadmanBreach.resyncSchedule()
        }
    }

    @Test
    fun `OPSLAAN-GEREEDSCHAP-07 testclock breach lands 30 s before the next opening at any hour`() {
        val originalSchedule = DeadmanBreach.schedule
        try {
            DeadmanBreach.schedule = DeadmanBreach.Schedule(hours = listOf(10, 19), randomPerDay = false)
            // 07:02 (the T4 hour: '+2h' fell short, '+3h' jumped over 10:00) and 15:40 (between two openings)
            for ((now, opening) in listOf("2026-12-10T07:02:16Z" to "2026-12-10T10:00:00Z", "2026-12-10T15:40:00Z" to "2026-12-10T19:00:00Z")) {
                val t = ZonedDateTime.parse(now)
                DeadmanBreach.resyncSchedule(t)
                val jump = DeadmanBreach.jumpToJustBeforeNext(t)
                assertEquals(ZonedDateTime.parse(opening).minusSeconds(30), t.plusNanos(jump * 1_000_000L), now)
                // after the jump the schedule keeps that opening (a resync does not skip it)
                DeadmanBreach.resyncSchedule(t.plusNanos(jump * 1_000_000L))
                assertEquals(ZonedDateTime.parse(opening), DeadmanBreach.nextOpening, now)
            }
            // already within 30 s: no move
            val close = ZonedDateTime.parse("2026-12-10T09:59:50Z")
            DeadmanBreach.resyncSchedule(close)
            assertEquals(0L, DeadmanBreach.jumpToJustBeforeNext(close))
        } finally {
            DeadmanBreach.schedule = originalSchedule
            DeadmanBreach.resyncSchedule()
        }
    }

    @Test
    fun `OPSLAAN-GEREEDSCHAP-03 no game rule reads the bare UTC wall clock`() {
        val root = listOf(File("src/main/kotlin"), File("plugins/src/main/kotlin")).first { it.isDirectory }
        val bare = Regex("""LocalDate\.now\((java\.time\.)?ZoneOffset\.UTC\)|ZonedDateTime\.now\((java\.time\.)?ZoneOffset\.UTC\)""")
        val hits =
            root.walkTopDown()
                .filter { it.isFile && (it.name.endsWith(".kt") || it.name.endsWith(".kts")) && it.name != "TestClock.kt" }
                .flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> if (bare.containsMatchIn(l)) "${f.name}:${i + 1}" else null } }
                .toList()
        assertEquals(emptyList(), hits, "use TestClock.utcNow()/utcEpochDay() so 'testclock' can move it")
    }

    @Test
    fun `OPSLAAN-GEREEDSCHAP-05 day and week rules on epoch millis read the test clock too`() {
        val root = listOf(File("src/main/kotlin"), File("plugins/src/main/kotlin")).first { it.isDirectory }
        val rules = listOf("bork.plugin.kts", "PenguinHideAndSeekHandler.kt", "ValidPkKill.kt", "PvpRespawnChest.kt", "LootKeys.kt")
        val found = root.walkTopDown().filter { it.isFile && it.name in rules }.toList()
        assertEquals(rules.toSet(), found.map { it.name }.toSet(), "every rule file still exists")
        val bare = found.filter { "System.currentTimeMillis()" in it.readText() }.map { it.name }
        assertEquals(emptyList(), bare, "use TestClock.millis() so 'testclock +1d' reaches these rules")
    }
}
