package gg.rsmod.game.model.priv

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import java.util.concurrent.TimeUnit

/**
 * Owner 2026-10-10 (staff tools: "mute / ban / jail"): the punishment state, ported from Void `content.social.report.Mute` /
 * `Ban` - an "until" time in epoch seconds on the player, [PERMANENT] = no end ("Max value rather than -1 as small numbers are
 * loaded back from saves as ints"). Kept in the game module so the chat handlers can refuse a muted player's text; the commands
 * live in the plugins' moderation package. Bans are [gg.rsmod.game.service.world.BannedPlayers] (checked before the save loads).
 */
object Punishments {
    const val PERMANENT = Int.MAX_VALUE

    /** Void `muted_until`: typed public, global, friends/clan chat and private messages are refused until then (quick chat stays). */
    val MUTED_UNTIL = AttributeKey<Int>(persistenceKey = "muted_until")

    /** Novite `jailed`: the player stays in the jail until then (moderation plugin). */
    val JAILED_UNTIL = AttributeKey<Int>(persistenceKey = "jailed_until")

    fun epochSeconds(): Int = (System.currentTimeMillis() / 1000).toInt()

    /** Epoch seconds [hours] from now, or [PERMANENT] for 0 or less. */
    fun untilHours(hours: Int): Int =
        if (hours <= 0) PERMANENT else (epochSeconds().toLong() + TimeUnit.HOURS.toSeconds(hours.toLong())).coerceAtMost(PERMANENT - 1L).toInt()

    /** Epoch seconds [minutes] from now, or [PERMANENT] for 0 or less. */
    fun untilMinutes(minutes: Int): Int =
        if (minutes <= 0) PERMANENT else (epochSeconds().toLong() + TimeUnit.MINUTES.toSeconds(minutes.toLong())).coerceAtMost(PERMANENT - 1L).toInt()

    /** AC/12 (17-12, Zenyte SanctionCommands.kt:12 yellmute = SanctionType.YELL_MUTE): only the global (.) chat is refused. */
    val YELL_MUTED_UNTIL = AttributeKey<Int>(persistenceKey = "yell_muted_until")

    /** AC/12 (Zenyte SanctionCommands.kt:14 ipmute = MUTE at SanctionLevel.IP): every account on the address is muted. */
    val mutedAddresses by lazy { MutedAddresses(gg.rsmod.util.io.SharedDataFiles.of("data/muted_ips.txt")) }

    fun address(player: Player): java.net.InetAddress? = (player as? gg.rsmod.game.model.entity.Client)?.ipAddress

    fun ipMutedUntil(player: Player): Int? = mutedAddresses.until(address(player))

    fun isMuted(player: Player): Boolean = (player.attr[MUTED_UNTIL] ?: 0) > epochSeconds() || ipMutedUntil(player) != null

    fun isYellMuted(player: Player): Boolean = (player.attr[YELL_MUTED_UNTIL] ?: 0) > epochSeconds()

    fun isJailed(player: Player): Boolean = (player.attr[JAILED_UNTIL] ?: 0) > epochSeconds()

    /** "permanently" or "for another 2 hours 5 minutes" for an until time. */
    fun remaining(until: Int): String {
        if (until == PERMANENT) return "permanently"
        val left = (until - epochSeconds()).coerceAtLeast(0)
        val days = left / 86_400
        val hours = left % 86_400 / 3_600
        val minutes = (left % 3_600 + 59) / 60
        val parts =
            listOfNotNull(
                days.takeIf { it > 0 }?.let { "$it day${if (it == 1) "" else "s"}" },
                hours.takeIf { it > 0 }?.let { "$it hour${if (it == 1) "" else "s"}" },
                minutes.takeIf { it > 0 || (days == 0 && hours == 0) }?.let { "$it minute${if (it == 1) "" else "s"}" },
            )
        return "for another " + parts.joinToString(" ")
    }

    /** Void `sendMuteMessage`: why a muted player's chat was not sent. */
    fun muteMessage(player: Player): String {
        val own = (player.attr[MUTED_UNTIL] ?: 0).takeIf { it > epochSeconds() }
        return "You are muted ${remaining(maxOf(own ?: 0, ipMutedUntil(player) ?: 0).takeIf { it > 0 } ?: PERMANENT)} for breaking a rule."
    }

    /** True (and the player is told) when a yell-muted [player] tries the global chat. */
    fun refuseYell(player: Player): Boolean {
        if (!isYellMuted(player)) return false
        player.writeMessage("You are muted from the global chat ${remaining(player.attr[YELL_MUTED_UNTIL] ?: PERMANENT)}.")
        return true
    }

    /** True (and the player is told) when a muted [player] tries to chat. */
    fun refuseChat(player: Player): Boolean {
        if (!isMuted(player)) return false
        player.writeMessage(muteMessage(player))
        return true
    }
}

/** AC/12: persistent IP mutes ("ip until" per line, until in epoch seconds like [Punishments.MUTED_UNTIL]); expired lines drop out. */
class MutedAddresses(private val file: java.io.File) {
    private var muted: Map<java.net.InetAddress, Int> = if (file.exists()) file.readLines().mapNotNull { line ->
        val parts = line.trim().split(' ')
        val ip = parts.getOrNull(0)?.let(gg.rsmod.game.service.world.BannedAddresses::parse) ?: return@mapNotNull null
        ip to (parts.getOrNull(1)?.toIntOrNull() ?: Punishments.PERMANENT)
    }.toMap() else emptyMap()

    @Synchronized
    fun until(address: java.net.InetAddress?): Int? = address?.let { muted[it] }?.takeIf { it > Punishments.epochSeconds() }

    @Synchronized
    fun all(): Map<java.net.InetAddress, Int> = muted.filterValues { it > Punishments.epochSeconds() }

    @Synchronized
    fun mute(address: java.net.InetAddress, until: Int) = replace(all() + (address to until))

    @Synchronized
    fun unmute(address: java.net.InetAddress): Boolean = (address in all()).also { if (it) replace(all() - address) }

    private fun replace(next: Map<java.net.InetAddress, Int>) {
        gg.rsmod.util.io.AtomicFiles.writeText(file, next.entries.sortedBy { it.key.hostAddress }
            .joinToString("\n") { "${com.google.common.net.InetAddresses.toAddrString(it.key)} ${it.value}" })
        muted = next
    }
}
