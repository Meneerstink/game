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
class LinkedAccounts(private val file: File, private val vpn: VpnNetworks) {
    /**
     * [name] shares an address ([sameIp]) and / or a PC code ([samePc]) with the account that was asked for. [onlyVpn]: every
     * shared address is a VPN, where strangers meet too.
     */
    data class Link(val name: String, val sameIp: Boolean, val samePc: Boolean, val onlyVpn: Boolean = false)

    private data class Seen(val name: String, val ip: String, val pc: String)

    private val seen = LinkedHashSet<Seen>()

    init {
        // The first login builds this list: an unreadable file may cost staff the history, never a player the login.
        try {
            if (file.exists()) {
                file.forEachLine { line ->
                    val parts = line.split('\t')
                    if (parts.size == 3 && parts[0].isNotBlank()) seen += Seen(parts[0], parts[1], parts[2])
                }
            }
        } catch (e: IOException) {
            logger.warn("PROBLEM Could not read {}: {}", file.name, e.message)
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

    @Synchronized
    fun usedVpn(name: String): Boolean = seen.any { it.name.equals(name, ignoreCase = true) && isVpn(it.ip) }

    private fun isVpn(ip: String): Boolean = BannedAddresses.parse(ip) in vpn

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
            .map { rows ->
                val shared = rows.map { it.ip }.filter { it in ips }
                Link(rows.first().name, shared.isNotEmpty(), rows.any { it.pc in pcs }, shared.isNotEmpty() && shared.all(::isVpn))
            }
            .filter { it.sameIp || it.samePc }
            .sortedBy { it.name.lowercase() }
    }

    companion object : KLogging() {
        val world by lazy { LinkedAccounts(SharedDataFiles.of("data/linked_accounts.tsv"), VpnNetworks.world) }
    }
}
