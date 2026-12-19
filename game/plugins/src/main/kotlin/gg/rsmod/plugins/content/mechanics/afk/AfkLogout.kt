package gg.rsmod.plugins.content.mechanics.afk

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.LAST_ACTIVE_CYCLE_ATTR
import gg.rsmod.game.model.attr.PHOTO_ACTOR_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.DEADMAN_LOGOUT_TIMER
import gg.rsmod.plugins.content.newplayer.AfkArea

/**
 * SETTINGS-OSRS-ALLSETTINGS/18 (eigenaar 11-12 19:4x 'afk uitlogtijd kunnen we bouwen'): the OSRS All Settings row "AFK logout timer"
 * (Gameplay > Options, setting 438: 5 / 10 / 15 / 20 / 25 / 30 minutes, default 5). A player with no click, key or camera input for
 * that long (GameSystem keeps [LAST_ACTIVE_CYCLE_ATTR]) is logged out. Not while in combat ([DEADMAN_LOGOUT_TIMER] runs): the logout
 * waits until the fight is over, so an idle body is never left standing in a fight by this timer.
 * Test server: only for a player who chose a timer himself - the test bots stand idle on purpose.
 */
object AfkLogout {
    val MINUTES = AttributeKey<Int>(persistenceKey = "afk_logout_minutes")
    val OPTIONS = listOf(5, 10, 15, 20, 25, 30)
    const val DEFAULT_MINUTES = 5

    /** 0.6 s per game cycle: 100 cycles a minute. */
    const val CYCLES_PER_MINUTE = 100

    fun minutes(player: Player): Int = player.attr[MINUTES]?.takeIf { it in OPTIONS } ?: DEFAULT_MINUTES

    fun optionIndex(player: Player): Int = OPTIONS.indexOf(minutes(player))

    fun choose(player: Player, index: Int) {
        val minutes = OPTIONS.getOrNull(index) ?: return
        player.attr[MINUTES] = minutes
    }

    /** Idle long enough to be logged out (pure, for the tests). */
    fun idleTooLong(idleCycles: Int, minutes: Int): Boolean = idleCycles >= minutes * CYCLES_PER_MINUTE

    private val testServer: Boolean get() = System.getProperty("rsps.testServer") == "true"

    /**
     * FOTOTOOL3-1912 (owner 19-12 'bots verdwenen na aantal minuten'): a Photo Studio bot has no client, so it never clicks and
     * this timer logged it out of the live scene 5 minutes after it was spawned. Bots stay until the director removes them.
     */
    fun exempt(player: Player): Boolean = player.attr[PHOTO_ACTOR_ATTR] == true

    fun tick(player: Player, world: World) {
        if (player.isLogoutPending) return
        if (exempt(player)) return
        if (testServer && player.attr[MINUTES] == null) return
        if (player.timers.has(DEADMAN_LOGOUT_TIMER)) return
        // Never in the Skilling Basement (owner 26-09: players may stay AFK there as long as they like).
        if (AfkArea.contains(player.tile)) return
        val now = world.currentCycle
        val last = player.attr[LAST_ACTIVE_CYCLE_ATTR] ?: return
        if (!idleTooLong(now - last, minutes(player))) return
        player.requestLogout()
    }
}
