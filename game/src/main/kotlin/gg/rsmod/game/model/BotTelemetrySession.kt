package gg.rsmod.game.model

import gg.rsmod.game.message.impl.BotTelemetryMessage
import gg.rsmod.game.message.impl.EventAppletFocusMessage
import gg.rsmod.game.message.impl.EventCameraPositionMessage
import gg.rsmod.game.message.impl.EventMouseClickMessage
import gg.rsmod.game.message.impl.EventMouseMoveMessage
import it.unimi.dsi.fastutil.ints.IntOpenHashSet
import java.util.concurrent.TimeUnit

/** One connection's measurements. Packet receipt can race with logout on the game thread. */
internal class BotTelemetrySession {
    private val clickPositions = IntOpenHashSet()
    private var positionsCapped = false
    private var clicks = 0L
    private var clicksWithoutMovement = 0L
    private var sawMovement = false
    private var minClickIntervalMs = Int.MAX_VALUE
    private var totalClickIntervalMs = 0L
    private var focused = true
    private var spanStartNanos: Long? = null
    private var longestFocusedMouseInputNanos = 0L
    private var finished = false

    @Synchronized
    fun record(message: BotTelemetryMessage, nowNanos: Long = System.nanoTime()) {
        if (finished) return
        when (message) {
            is EventMouseClickMessage -> {
                val position = message.x or (message.y shl 16)
                if (clickPositions.size < MAX_TRACKED_POSITIONS) {
                    clickPositions.add(position)
                } else if (!positionsCapped && position !in clickPositions) {
                    positionsCapped = true
                }
                if (!sawMovement) clicksWithoutMovement++
                sawMovement = false
                // The first wire interval is relative to client state from before the session.
                if (clicks > 0) {
                    val intervalMs = message.intervalUnits * CLICK_INTERVAL_UNIT_MS
                    minClickIntervalMs = minOf(minClickIntervalMs, intervalMs)
                    totalClickIntervalMs += intervalMs
                }
                clicks++
                recordMouseInput(nowNanos)
            }
            is EventMouseMoveMessage -> {
                if (message.samples.any { if (it.relative) it.x != 0 || it.y != 0 else it.x >= 0 }) {
                    sawMovement = true
                    recordMouseInput(nowNanos)
                }
            }
            is EventAppletFocusMessage -> {
                if (message.state == 0) {
                    focused = false
                    spanStartNanos = null
                    sawMovement = false
                } else if (message.state == 1) {
                    focused = true
                }
            }
            is EventCameraPositionMessage -> Unit
        }
    }

    private fun recordMouseInput(nowNanos: Long) {
        if (!focused) return
        // Use the first and last mouse input within a focused span. An idle period while the
        // window remains focused has no explicit boundary in these packets.
        val start = spanStartNanos ?: nowNanos.also { spanStartNanos = it }
        longestFocusedMouseInputNanos = maxOf(longestFocusedMouseInputNanos, nowNanos - start)
    }

    @Synchronized
    fun finish(): BotTelemetrySummary? {
        if (finished) return null
        finished = true
        val result = BotTelemetrySummary(
            clicks = clicks,
            distinctClickPositions = clickPositions.size,
            positionsCapped = positionsCapped,
            clicksWithoutMovement = clicksWithoutMovement,
            minClickIntervalMs = if (clicks > 1) minClickIntervalMs else null,
            meanClickIntervalMs = if (clicks > 1) totalClickIntervalMs.toDouble() / (clicks - 1) else null,
            longestFocusedMouseInputMs = TimeUnit.NANOSECONDS.toMillis(longestFocusedMouseInputNanos),
        )
        clickPositions.clear()
        return result
    }

    private companion object {
        const val CLICK_INTERVAL_UNIT_MS = 50
        // Bound memory for long sessions. The logged count becomes a lower bound once full.
        const val MAX_TRACKED_POSITIONS = 4096
    }
}

internal data class BotTelemetrySummary(
    val clicks: Long,
    val distinctClickPositions: Int,
    val positionsCapped: Boolean,
    val clicksWithoutMovement: Long,
    val minClickIntervalMs: Int?,
    val meanClickIntervalMs: Double?,
    val longestFocusedMouseInputMs: Long,
)
