package gg.rsmod.game.service.world

import com.google.common.net.InetAddresses
import gg.rsmod.util.io.AtomicFiles
import gg.rsmod.util.io.SharedDataFiles
import java.io.File
import java.net.InetAddress

/** Persistent literal-address bans. Test servers get a private file, like username bans. */
class BannedAddresses(private val file: File) {
    private var banned = if (file.exists()) file.readLines().mapNotNull { parse(it.trim()) }.toSet() else emptySet()

    @Synchronized
    fun isBanned(address: InetAddress?): Boolean = address != null && address in banned

    @Synchronized
    fun ban(address: InetAddress): Boolean = replace(banned + address)

    @Synchronized
    fun unban(address: InetAddress): Boolean = replace(banned - address)

    private fun replace(next: Set<InetAddress>): Boolean {
        if (next == banned) return false
        AtomicFiles.writeText(file, next.map(InetAddresses::toAddrString).sorted().joinToString("\n"))
        banned = next
        return true
    }

    companion object {
        val world by lazy { BannedAddresses(SharedDataFiles.of("data/banned_ips.txt")) }

        fun parse(value: String): InetAddress? =
            value.takeIf(InetAddresses::isInetAddress)?.let(InetAddresses::forString)
    }
}
