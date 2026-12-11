package gg.rsmod.game.service.world

import gg.rsmod.net.codec.login.Uid192
import gg.rsmod.util.io.AtomicFiles
import gg.rsmod.util.io.SharedDataFiles
import java.io.File

/** Persistent cache-UID bans. Test servers use their own ban file. */
class BannedMachines(private val file: File) {
    private var banned = if (file.exists()) file.readLines().mapNotNull { Uid192.parse(it.trim()) }.toSet() else emptySet()

    @Synchronized
    fun isBanned(uid: String): Boolean = uid in banned

    @Synchronized
    fun ban(uid: String): Boolean {
        val knownUid = Uid192.parse(uid) ?: return false
        return replace(banned + knownUid)
    }

    @Synchronized
    fun unban(uid: String): Boolean {
        val knownUid = Uid192.parse(uid) ?: return false
        return replace(banned - knownUid)
    }

    private fun replace(next: Set<String>): Boolean {
        if (next == banned) return false
        AtomicFiles.writeText(file, next.sorted().joinToString("\n"))
        banned = next
        return true
    }

    companion object {
        val world by lazy { BannedMachines(SharedDataFiles.of("data/banned_machines.txt")) }
    }
}
