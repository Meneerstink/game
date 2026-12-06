package gg.rsmod.plugins.content.starter

import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.util.io.AtomicFiles
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * STARTERPACK-OSRS/02 + 05 (eigenaar 06-12 klikvraag: anti-farm 'Per IP'): the starter pack's 50k gp is paid once per IP address,
 * also to a new account on that address ('iemand mag niet 10x zelfde account maken en de 50kgp telkens pakken'); the rest of the
 * pack is always given. Kept in data/starter_cash_ips.txt (one address per line, with the account that took it and when), so a
 * restart does not hand it out again. A connection without an address (local test servers, bots on loopback) is not limited.
 */
object StarterCashClaims {
    @Volatile var dataDir = File("data")

    private val file get() = gg.rsmod.util.io.SharedDataFiles.of(File(dataDir, "starter_cash_ips.txt").path)

    /** address -> "account time". */
    private val claimed = ConcurrentHashMap<String, String>()

    @Volatile private var loaded = false

    @Synchronized
    private fun load() {
        if (loaded) return
        loaded = true
        if (!file.exists()) return
        file.readLines().forEach { line ->
            val at = line.indexOf('=')
            if (at > 0) claimed[line.substring(0, at)] = line.substring(at + 1)
        }
    }

    @Synchronized
    private fun save() {
        runCatching { AtomicFiles.writeText(file, claimed.entries.sortedBy { it.key }.joinToString("\n") { "${it.key}=${it.value}" }) }
    }

    /** The player's address key ("ip:1.2.3.4"), or null when there is none (loopback, no connection). */
    fun addressKey(player: Player): String? {
        val client = player as? Client ?: return null
        val address = (runCatching { client.channel?.remoteAddress() }.getOrNull() as? java.net.InetSocketAddress)?.address ?: return null
        if (address.isLoopbackAddress) return null
        return "ip:" + address.hostAddress
    }

    /** True when the 50k may be paid to [player] now (and nobody on his address took it before). */
    fun mayClaim(player: Player): Boolean = mayClaim(addressKey(player))

    fun mayClaim(key: String?): Boolean {
        if (key == null) return true
        load()
        return !claimed.containsKey(key)
    }

    /** Remembers that the 50k was paid to [player] on his address. */
    fun record(player: Player) = record(addressKey(player), player.username.lowercase())

    fun record(key: String?, account: String) {
        if (key == null) return
        load()
        claimed[key] = "$account ${System.currentTimeMillis()}"
        save()
    }

    /** Tests: start empty with this directory. */
    fun resetForTest(dir: File) {
        dataDir = dir
        claimed.clear()
        loaded = false
    }
}
