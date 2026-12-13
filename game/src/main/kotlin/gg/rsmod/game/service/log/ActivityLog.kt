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
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * What players did with items and each other, for staff (AC-4): logins, drops, pick-ups, player kills, trades and Grand
 * Exchange fills, one line each in `logs/spelers/<date>.log`. Chat and private messages are never written here.
 *
 * Off until [start] ([FileLoggerService.init]), so unit tests write nothing. Callers are on the game thread; the file is
 * written by one background thread, and a failing disk may never reach the game.
 */
object ActivityLog : KLogging() {
    private val TIME = DateTimeFormatter.ofPattern("HH:mm:ss")

    private var directory: Path? = null
    private var writer: ExecutorService? = null

    @Synchronized
    fun start(directory: Path = Path.of("logs", "spelers")) {
        stop()
        this.directory = directory
        writer = Executors.newSingleThreadExecutor { job -> Thread(job, "activity-log").apply { isDaemon = true } }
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
            try {
                Files.createDirectories(target)
                Files.writeString(target.resolve("${now.toLocalDate()}.log"), line, CREATE, APPEND)
            } catch (e: IOException) {
                logger.warn("PROBLEM Could not write the activity log: {}", e.message)
            }
        }
    }

    fun login(client: Client) =
        write(
            "LOGIN",
            "account" to quoted(client),
            "ip" to client.ipAddress?.hostAddress,
            "vpn" to if (client.ipAddress in VpnNetworks.world) "yes" else null,
            "pc" to client.uuid.ifEmpty { null },
        )

    fun items(items: Iterable<Item>): String = items.joinToString(",", "[", "]") { "${it.id}x${it.amount}" }

    fun quoted(player: Player): String = quoted(player.username)

    /** Names can hold spaces. */
    fun quoted(name: String): String = "\"$name\""
}
