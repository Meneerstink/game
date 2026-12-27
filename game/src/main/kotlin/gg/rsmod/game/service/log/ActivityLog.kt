package gg.rsmod.game.service.log

import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.service.world.VpnNetworks
import mu.KLogging
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.APPEND
import java.nio.file.StandardOpenOption.CREATE
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * What players did with items and each other, for staff (AC-4): logins, drops, pick-ups, player kills, trades and Grand
 * Exchange fills, one line each in `logs/spelers/<date>.log`. Chat and private messages are never written here. A day
 * file is deleted after [KEEP_DAYS] days (checked at the start of the server and at the first line of a new day).
 *
 * Off until [start] ([FileLoggerService.init]), so unit tests write nothing. Callers are on the game thread; the file is
 * written by one background thread, and a failing disk may never reach the game.
 */
object ActivityLog : KLogging() {
    private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss")
    const val KEEP_DAYS = 30L

    private var directory: Path? = null
    private var writer: ExecutorService? = null

    /** The last day old files were deleted; only read and written on the writer thread. */
    private var cleaned: LocalDate? = null

    @Synchronized
    fun start(directory: Path = Path.of("logs", "spelers")) {
        stop()
        this.directory = directory
        writer = Executors.newSingleThreadExecutor { job -> Thread(job, "activity-log").apply { isDaemon = true } }
        writer?.execute {
            cleaned = LocalDate.now()
            deleteOld(directory, LocalDate.now())
        }
    }

    /** Writes what is still queued and turns the log off. */
    @Synchronized
    fun stop() {
        writer?.let {
            it.shutdown()
            it.awaitTermination(5, TimeUnit.SECONDS)
        }
        writer = null
        directory = null
    }

    /** One line: time, [kind], then `key=value` for every non-null field. */
    @Synchronized
    fun write(
        kind: String,
        vararg fields: Pair<String, Any?>,
    ) {
        val target = directory ?: return
        val now = LocalDateTime.now()
        val line =
            fields.filter { it.second != null }.joinToString(" ", "${now.format(TIME)} $kind ", "\n") { (key, value) ->
                "$key=${value.toString().filterNot(Char::isISOControl)}"
            }
        writer?.execute {
            if (cleaned != now.toLocalDate()) {
                cleaned = now.toLocalDate()
                deleteOld(target, now.toLocalDate())
            }
            try {
                Files.createDirectories(target)
                Files.writeString(target.resolve("${now.toLocalDate()}.log"), line, CREATE, APPEND)
            } catch (e: IOException) {
                logger.warn("PROBLEM Could not write the activity log: {}", e.message)
            }
        }
    }

    /** Deletes the day files in [directory] from more than [KEEP_DAYS] days before [today]; any other file stays. */
    internal fun deleteOld(
        directory: Path,
        today: LocalDate,
    ) {
        try {
            if (!Files.isDirectory(directory)) return
            Files.newDirectoryStream(directory, "*.log").use { files ->
                files.filter { file -> dayOf(file)?.isBefore(today.minusDays(KEEP_DAYS)) == true }.forEach(Files::deleteIfExists)
            }
        } catch (e: IOException) {
            logger.warn("PROBLEM Could not delete old activity logs: {}", e.message)
        }
    }

    private fun dayOf(file: Path): LocalDate? =
        try {
            LocalDate.parse(file.fileName.toString().removeSuffix(".log"))
        } catch (_: DateTimeParseException) {
            null
        }

    fun login(client: Client) =
        write(
            "LOGIN",
            "account" to quoted(client),
            "ip" to client.ipAddress?.hostAddress,
            "vpn" to if (client.ipAddress in VpnNetworks.world) "yes" else null,
            "pc" to client.uuid.ifEmpty { null },
        )

    /** How many accounts logged in on [day]; null when that day has no log (any more). */
    fun accounts(
        day: LocalDate,
        directory: Path? = this.directory,
    ): Int? {
        val file = directory?.resolve("$day.log")?.takeIf(Files::exists) ?: return null
        return Files.newBufferedReader(file).useLines { lines ->
            lines.filter { " LOGIN account=" in it }.map { it.substringAfter("account=\"").substringBefore('"').lowercase() }.toSet().size
        }
    }

    fun items(items: Iterable<Item>): String = items.joinToString(",", "[", "]") { "${it.id}x${it.amount}" }

    fun quoted(player: Player): String = quoted(player.username)

    /** Names can hold spaces. */
    fun quoted(name: String): String = "\"$name\""
}
