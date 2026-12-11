package gg.rsmod.game.service.world

import com.google.common.net.InetAddresses
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import gg.rsmod.net.codec.login.LoginResultType
import gg.rsmod.net.codec.login.Uid192
import mu.KLogging
import java.io.File
import java.io.IOException
import java.net.InetAddress

/**
 * @author Tom <rspsmods@gmail.com>
 */
class SimpleWorldVerificationService(
    exceptionFile: File = File(RspsPaths.data("cfg/ip_exceptions.toml")),
    private val bannedAddresses: BannedAddresses = BannedAddresses.world,
    private val bannedMachines: BannedMachines = BannedMachines.world,
) : WorldVerificationService {
    private val ipExceptions = loadExceptions(exceptionFile)

    override fun interceptLoginResult(
        world: World,
        client: Client,
    ): LoginResultType? =
        when {
            world.rebootTimer != -1 && world.rebootTimer < World.REJECT_LOGIN_REBOOT_THRESHOLD -> LoginResultType.SERVER_UPDATE
            bannedAddresses.isBanned(client.ipAddress) -> LoginResultType.IP_BAN
            bannedMachines.isBanned(client.uuid) -> LoginResultType.IP_BAN
            BannedPlayers.isBanned(client.loginUsername) || BannedPlayers.isBanned(client.username) -> LoginResultType.ACCOUNT_BANNED
            world.getPlayerForName(client.username) != null -> LoginResultType.ALREADY_ONLINE
            // PawnList.add starts at index 1. Index 0 is reserved.
            world.players.count() >= world.players.capacity - 1 -> LoginResultType.WORLD_FULL
            exceedsMultilogLimit(world, client) -> LoginResultType.MAX_PLAYERS
            else -> null
        }

    /**
     * LoginWorker checks and registers in the same game-thread job. Registered avatars keep their
     * slots until logout removes them, including during a Deadman disconnect hold.
     */
    private fun exceedsMultilogLimit(world: World, client: Client): Boolean {
        val ip = client.ipAddress ?: return false
        if (isExempt(client, ip)) return false
        val uid = Uid192.parse(client.uuid)
        var sameIp = 0
        var sameUid = 0
        for (player in world.players.entries) {
            if (player !is Client) continue
            val connectedIp = player.ipAddress ?: continue
            if (isExempt(player, connectedIp)) continue
            if (connectedIp == ip && ++sameIp >= 2) return true
            if (uid != null && player.uuid == uid && ++sameUid >= 2) return true
        }
        return false
    }

    private fun isExempt(client: Client, ip: InetAddress): Boolean =
        client.privilege.powers.isNotEmpty() || ip.isLoopbackAddress || ip in ipExceptions

    private fun loadExceptions(file: File): Set<InetAddress> {
        if (!file.exists()) return emptySet()
        return try {
            file.readLines().mapIndexedNotNull { index, line ->
                val entry = line.substringBefore('#').trim()
                if (entry.isEmpty()) return@mapIndexedNotNull null
                val parsed = EXCEPTION_ENTRY.matchEntire(entry)
                if (parsed == null || !InetAddresses.isInetAddress(parsed.groupValues[1])) {
                    logger.warn("PROBLEM Invalid IP exception in {} at line {}.", file.name, index + 1)
                    return@mapIndexedNotNull null
                }
                InetAddresses.forString(parsed.groupValues[1]).takeIf { parsed.groupValues[2] == "true" }
            }.toSet()
        } catch (e: IOException) {
            logger.warn("PROBLEM Could not read IP exceptions from {}.", file.name, e)
            emptySet()
        }
    }

    private companion object : KLogging() {
        val EXCEPTION_ENTRY = Regex(""""([0-9a-fA-F:.]+)"\s*=\s*(true|false)""")
    }
}
