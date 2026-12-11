package gg.rsmod.game.model

import mu.KLogging
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.APPEND
import java.nio.file.StandardOpenOption.CREATE
import java.time.LocalDate

internal object BotTelemetryLog : KLogging() {
    @Synchronized
    fun append(
        account: String,
        summary: BotTelemetrySummary,
        directory: Path = Path.of("logs", "botmeting"),
        date: LocalDate = LocalDate.now(),
    ) {
        val name = account.filterNot(Char::isISOControl)
        val line = "account=$name clicks=${summary.clicks} distinctClickPositions=${summary.distinctClickPositions}" +
            " positionsCapped=${summary.positionsCapped} clicksWithoutMovement=${summary.clicksWithoutMovement}" +
            " minClickIntervalMs=${summary.minClickIntervalMs ?: "-"} meanClickIntervalMs=${summary.meanClickIntervalMs ?: "-"}" +
            " longestFocusedMouseInputMs=${summary.longestFocusedMouseInputMs}\n"
        try {
            Files.createDirectories(directory)
            Files.writeString(directory.resolve("$date.log"), line, CREATE, APPEND)
        } catch (_: IOException) {
            logger.warn("Could not write session measurements to logs/botmeting.")
        } catch (_: SecurityException) {
            logger.warn("Could not write session measurements to logs/botmeting.")
        }
    }
}
