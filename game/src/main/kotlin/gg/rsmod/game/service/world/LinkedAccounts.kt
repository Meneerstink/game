package gg.rsmod.game.service.world

import gg.rsmod.net.codec.login.Uid192
import gg.rsmod.util.io.SharedDataFiles
import mu.KLogging
import java.io.File
import java.io.IOException
import java.net.InetAddress

/**
 * Which accounts logged in from the same address or the same client cache (AC-4, `::linked`). Every new combination of
 * account, address and PC code is one line in [file]; a login that adds nothing new writes nothing.
 */
class LinkedAccounts(private val file: File) {
    /** [name] shares an address ([sameIp]) and / or a PC code ([samePc]) with the account that was asked for. */
    data class Link(val name: String, val sameIp: Boolean, val samePc: Boolean)

    private data class Seen(val name: String, val ip: String, val pc: String)

    private val seen = LinkedHashSet<Seen>()

    init {
        if (file.exists()) {
            file.forEachLine { line ->
                val parts = line.split('\t')
                if (parts.size == 3 && parts[0].isNotBlank()) seen += Seen(parts[0], parts[1], parts[2])
            }
        }
    }

    @Synchronized
    fun record(
        name: String,
        address: InetAddress?,
        uid: String,
    ) {
        // Everyone on the machine itself shares the loopback address (the agent's test accounts).
        val ip = address?.takeUnless { it.isLoopbackAddress }?.hostAddress.orEmpty()
        val pc = Uid192.parse(uid).orEmpty()
        if (name.isBlank() || name.any(Char::isISOControl) || (ip.isEmpty() && pc.isEmpty())) return
        val entry = Seen(name, ip, pc)
        if (!seen.add(entry)) return
        try {
            file.absoluteFile.parentFile?.mkdirs()
            file.appendText("${entry.name}\t${entry.ip}\t${entry.pc}\n")
        } catch (e: IOException) {
            logger.warn("PROBLEM Could not write {}: {}", file.name, e.message)
        }
    }

    @Synchronized
    fun isKnown(name: String): Boolean = seen.any { it.name.equals(name, ignoreCase = true) }

    /** The other accounts seen on an address or PC code of [name], by name. */
    @Synchronized
    fun of(name: String): List<Link> {
        val own = seen.filter { it.name.equals(name, ignoreCase = true) }
        val ips = own.mapNotNullTo(HashSet()) { it.ip.ifEmpty { null } }
        val pcs = own.mapNotNullTo(HashSet()) { it.pc.ifEmpty { null } }
        return seen
            .filterNot { it.name.equals(name, ignoreCase = true) }
            .groupBy { it.name.lowercase() }
            .values
            .map { rows -> Link(rows.first().name, rows.any { it.ip in ips }, rows.any { it.pc in pcs }) }
            .filter { it.sameIp || it.samePc }
            .sortedBy { it.name.lowercase() }
    }

    companion object : KLogging() {
        val world by lazy { LinkedAccounts(SharedDataFiles.of("data/linked_accounts.tsv")) }
    }
}
