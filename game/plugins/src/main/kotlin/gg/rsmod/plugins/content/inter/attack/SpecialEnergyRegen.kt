package gg.rsmod.plugins.content.inter.attack

import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilBalance
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.SPECIAL_ATTACK_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.hasEquipped

/**
 * Special attack energy regeneration (OSRS Wiki "Special attacks", "Lightbearer"):
 * - 10 % every 30 seconds (50 ticks); the timer is player-wide and restarts on login.
 * - Lightbearer doubles it: 10 % every 15 seconds (25 ticks).
 * - Equipping the Lightbearer resets the timer only if natural regeneration is below half (more than 25 ticks
 *   left), so equipping just before a restore never delays it; unequipping always resets the timer.
 * One timer ([SPECIAL_ATTACK_TIMER]) carries every rule, so swapping the ring can never restore energy faster than
 * one 10 % per 25 ticks.
 */
object SpecialEnergyRegen {
    const val RESTORE_PERCENT = 10
    const val NORMAL_TICKS = 50
    const val LIGHTBEARER_TICKS = 25
    private val SIGIL_PHASE = AttributeKey<Int>()
    private val SIGIL_INTERVAL = AttributeKey<Int>()

    /** The ring takes precedence. Without it, distribute 100 ticks across three 20-second sigil cycles. */
    fun nextInterval(player: Player, wearingLightbearer: Boolean): Int {
        if (wearingLightbearer || !Sigils.effective(player, Sigil.THE_LIGHTBEARER)) {
            player.attr.remove(SIGIL_PHASE)
            player.attr.remove(SIGIL_INTERVAL)
            return interval(wearingLightbearer)
        }
        val phase = player.attr[SIGIL_PHASE] ?: 0
        val ticks = SigilBalance.ticks((phase + 1) * SigilBalance.LIGHTBEARER_SECONDS) -
            SigilBalance.ticks(phase * SigilBalance.LIGHTBEARER_SECONDS)
        player.attr[SIGIL_PHASE] = (phase + 1) % 3
        player.attr[SIGIL_INTERVAL] = ticks
        return ticks
    }

    fun displayInterval(player: Player, wearingLightbearer: Boolean): Int =
        if (wearingLightbearer) LIGHTBEARER_TICKS
        else if (Sigils.effective(player, Sigil.THE_LIGHTBEARER)) player.attr[SIGIL_INTERVAL] ?: SigilBalance.ticks(SigilBalance.LIGHTBEARER_SECONDS)
        else NORMAL_TICKS

    /** Start using the sigil at the next restore, or bring a slower natural restore forward. */
    fun onSigilChanged(player: Player, attuned: Boolean) {
        if (wearingLightbearer(player)) return
        if (!attuned) {
            val acceleratedInterval = player.attr[SIGIL_INTERVAL]
            val left = remaining(player.timers)
            if (acceleratedInterval != null && left > 0) {
                player.timers[SPECIAL_ATTACK_TIMER] = left + NORMAL_TICKS - acceleratedInterval
            }
            player.attr.remove(SIGIL_PHASE)
            player.attr.remove(SIGIL_INTERVAL)
        } else if (remaining(player.timers) > SigilBalance.ticks(SigilBalance.LIGHTBEARER_SECONDS)) {
            player.timers[SPECIAL_ATTACK_TIMER] = nextInterval(player, wearingLightbearer = false)
        }
    }

    fun wearingLightbearer(player: Player): Boolean = player.hasEquipped(EquipmentType.RING, Items.LIGHTBEARER)

    fun interval(wearingLightbearer: Boolean): Int = if (wearingLightbearer) LIGHTBEARER_TICKS else NORMAL_TICKS

    /** Ticks left on the regeneration timer, 0 when it is not running. */
    fun remaining(timers: TimerMap): Int = if (timers.exists(SPECIAL_ATTACK_TIMER)) timers[SPECIAL_ATTACK_TIMER] else 0

    fun onLogin(
        timers: TimerMap,
        wearingLightbearer: Boolean,
        ticks: Int = interval(wearingLightbearer),
    ) {
        timers[SPECIAL_ATTACK_TIMER] = ticks
    }

    fun onLightbearerEquipped(timers: TimerMap) {
        if (remaining(timers) > LIGHTBEARER_TICKS) {
            timers[SPECIAL_ATTACK_TIMER] = LIGHTBEARER_TICKS
        }
    }

    fun onLightbearerUnequipped(timers: TimerMap, ticks: Int = NORMAL_TICKS) {
        timers[SPECIAL_ATTACK_TIMER] = ticks
    }

    /** Called when the timer fires: the restored energy (capped at 100) and the timer re-armed. */
    fun onTimer(
        timers: TimerMap,
        energy: Int,
        wearingLightbearer: Boolean,
        ticks: Int = interval(wearingLightbearer),
    ): Int {
        timers[SPECIAL_ATTACK_TIMER] = ticks
        return minOf(100, energy + RESTORE_PERCENT)
    }
}
