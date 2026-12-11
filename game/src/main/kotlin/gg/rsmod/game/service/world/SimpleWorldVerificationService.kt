package gg.rsmod.game.service.world

import com.google.common.net.InetAddresses
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Client
import gg.rsmod.net.codec.login.LoginResultType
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
) : WorldVerificationService {
    private val ipExceptions = loadExceptions(exceptionFile)

    override fun interceptLoginResult(
        world: World,
        client: Client,
    ): LoginResultType? =
        when {
            world.rebootTimer != -1 && world.rebootTimer < World.REJECT_LOGIN_REBOOT_THRESHOLD -> LoginResultType.SERVER_UPDATE
            bannedAddresses.isBanned(client.ipAddress) -> LoginResultType.IP_BAN
            BannedPlayers.isBanned(client.loginUsername) || BannedPlayers.isBanned(client.username) -> LoginResultType.ACCOUNT_BANNED
            world.getPlayerForName(client.username) != null -> LoginResultType.ALREADY_ONLINE
            // PawnList.add starts at index 1. Index 0 is reserved.
            world.players.count() >= world.players.capacity - 1 -> LoginResultType.WORLD_FULL
            exceedsIpLimit(world, client) -> LoginResultType.MAX_PLAYERS
            else -> null
        }

    /**
     * LoginWorker checks and registers in the same game-thread job. Registered avatars keep their
     * slots until logout removes them, including during a Deadman disconnect hold.
     */
    private fun exceedsIpLimit(world: World, client: Client): Boolean {
        val ip = client.ipAddress ?: return false
        if (client.privilege.powers.isNotEmpty() || ip.isLoopbackAddress || ip in ipExceptions) return false
        return world.players.count { it is Client && it.privilege.powers.isEmpty() && it.ipAddress == ip } >= 2
    }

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
