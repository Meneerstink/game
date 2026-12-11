package gg.rsmod.game.model

import gg.rsmod.game.message.impl.EventAppletFocusMessage
import gg.rsmod.game.message.impl.EventMouseClickMessage
import gg.rsmod.game.message.impl.EventMouseMoveMessage
import gg.rsmod.game.message.impl.MouseMovementSample
import java.nio.file.Files
import java.time.LocalDate
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BotTelemetrySessionTests {
    @Test
    fun `rapid clicks at one position and a movement between clicks`() {
        val session = BotTelemetrySession()
        session.record(EventMouseClickMessage(3, 5, 32767, false), 0)
        repeat(1000) { session.record(EventMouseClickMessage(3, 5, 0, false), it.toLong()) }
        session.record(EventMouseMoveMessage(listOf(MouseMovementSample(1, 0, 0, relative = true))), 1_000_000)
        session.record(EventMouseClickMessage(5, 3, 2, true), 2_000_000)
        val result = assertNotNull(session.finish())
        assertEquals(1002L, result.clicks)
        assertEquals(2, result.distinctClickPositions)
        assertEquals(1001L, result.clicksWithoutMovement)
        assertEquals(0, result.minClickIntervalMs)
        assertEquals(100.0 / 1001, result.meanClickIntervalMs)
    }

    @Test
    fun `focus loss separates activity spans and logout ignores later packets`() {
        val session = BotTelemetrySession()
        val click = EventMouseClickMessage(3, 5, 1, false)
        session.record(click, 0)
        session.record(click, 3_600_000_000_000)
        session.record(EventAppletFocusMessage(0), 3_601_000_000_000)
        session.record(EventAppletFocusMessage(1), 7_200_000_000_000)
        session.record(click, 7_201_000_000_000)
        session.record(click, 7_202_000_000_000)
        assertEquals(3_600_000L, assertNotNull(session.finish()).longestFocusedMouseInputMs)
        session.record(click, 8_000_000_000_000)
        assertNull(session.finish())
    }

    @Test
    fun `position storage remains bounded and exposes when its count is a lower bound`() {
        val session = BotTelemetrySession()
        repeat(4096) { session.record(EventMouseClickMessage(it, 5, 0, false), 0) }
        session.record(EventMouseClickMessage(0, 5, 0, true), 1)
        session.record(EventMouseClickMessage(4096, 5, 0, false), 2)
        val summary = assertNotNull(session.finish())
        assertEquals(4096, summary.distinctClickPositions)
        assertTrue(summary.positionsCapped)
        assertEquals(4098L, summary.clicks)
    }

    @Test
    fun `two accounts and a client without telemetry write independent summaries`() {
        val directory = createTempDirectory("botmeting")
        val date = LocalDate.of(2026, 12, 11)
        val logfile = directory.resolve("$date.log")
        try {
            val first = BotTelemetrySession()
            val second = BotTelemetrySession()
            first.record(EventMouseClickMessage(3, 5, 1, false), 10)
            val firstSummary = assertNotNull(first.finish())
            val secondSummary = assertNotNull(second.finish())
            assertNull(secondSummary.minClickIntervalMs)
            assertNull(secondSummary.meanClickIntervalMs)
            assertEquals(0L, secondSummary.longestFocusedMouseInputMs)
            BotTelemetryLog.append("teamtest3", firstSummary, directory, date)
            BotTelemetryLog.append("teamtest4", secondSummary, directory, date)
            val lines = Files.readAllLines(logfile)
            assertEquals(2, lines.size)
            assertTrue(lines[0].startsWith("account=teamtest3 clicks=1 distinctClickPositions=1 "))
            assertTrue(lines[1].startsWith("account=teamtest4 clicks=0 distinctClickPositions=0 "))
        } finally {
            Files.deleteIfExists(logfile)
            Files.delete(directory)
        }
    }
}
