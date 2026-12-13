package gg.rsmod.game.service.world

import mu.KLogging
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress

/**
 * Known VPN networks (AC-4): a flag for staff, never a reason to refuse a login. Looked up in a file on the server, so no
 * player address ever leaves it. Source of the file: https://github.com/X4BNet/lists_vpn (output/vpn/ipv4.txt).
 */
class VpnNetworks(lines: Sequence<String>) {
    /** Start and end of every network, sorted by start and merged where they touch. */
    private val starts: LongArray
    private val ends: LongArray

    init {
        val merged = ArrayList<LongArray>()
        lines.mapNotNull(::parse).sortedBy { it.first }.forEach { network ->
            val last = merged.lastOrNull()
            if (last != null && network.first <= last[1] + 1) {
                last[1] = maxOf(last[1], network.last)
            } else {
                merged += longArrayOf(network.first, network.last)
            }
        }
        starts = LongArray(merged.size) { merged[it][0] }
        ends = LongArray(merged.size) { merged[it][1] }
    }

    operator fun contains(address: InetAddress?): Boolean {
        val value = (address as? Inet4Address)?.let(::toLong) ?: return false
        val found = starts.binarySearch(value)
        val index = if (found >= 0) found else -found - 2
        return index >= 0 && value <= ends[index]
    }

    companion object : KLogging() {
        /** A wider network than this is a broken line: it would flag a large part of the internet. */
        private const val WIDEST_PREFIX = 8

        val world by lazy { of(File("data/cfg/vpn_networks.txt")) }

        fun of(file: File): VpnNetworks {
            if (!file.exists()) {
                logger.warn("PROBLEM {} is missing: no login is marked as VPN", file.name)
                return VpnNetworks(emptySequence())
            }
            return try {
                file.useLines(block = ::VpnNetworks)
            } catch (e: IOException) {
                logger.warn("PROBLEM Could not read {}, no login is marked as VPN: {}", file.name, e.message)
                VpnNetworks(emptySequence())
            }
        }

        private fun parse(line: String): LongRange? {
            val parts = line.trim().split('/')
            if (parts.size != 2) return null
            val prefix = parts[1].toIntOrNull()?.takeIf { it in WIDEST_PREFIX..32 } ?: return null
            val address = BannedAddresses.parse(parts[0]) as? Inet4Address ?: return null
            val size = 1L shl (32 - prefix)
            val start = toLong(address) / size * size
            return start until start + size
        }

        private fun toLong(address: Inet4Address): Long = address.address.fold(0L) { value, byte -> (value shl 8) or (byte.toLong() and 0xFF) }
    }
}
