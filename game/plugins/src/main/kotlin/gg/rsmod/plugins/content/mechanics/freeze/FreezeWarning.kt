package gg.rsmod.plugins.content.mechanics.freeze

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.ext.message

enum class FreezeWarning(val text: String) {
    THAW("The freeze cast upon you is beginning to thaw."),
    FADE("The holding effect is beginning to fade.");

    internal fun schedule(target: Player, duration: Int) {
        target.attr.remove(PENDING)
        target.timers.remove(TIMER)
        if (duration <= LEAD_TICKS) return
        target.attr[PENDING] = Pending(this, target.lastTeleportCycle)
        target.timers[TIMER] = duration - LEAD_TICKS
    }

    private data class Pending(val warning: FreezeWarning, val lastTeleportCycle: Int)

    companion object {
        // OSRS Wiki, Freeze and Pillar (Revenant Caves): thaw starts three ticks before expiry.
        private const val LEAD_TICKS = 3
        private val PENDING = AttributeKey<Pending>(resetOnDeath = true)
        val TIMER = TimerKey(resetOnDeath = true)

        fun send(target: Player) {
            val pending = target.attr[PENDING] ?: return
            target.attr.remove(PENDING)
            if (!target.isOnline || target.isDead() || target.lastTeleportCycle != pending.lastTeleportCycle) return
            if (!target.timers.has(FROZEN_TIMER) || target.timers[FROZEN_TIMER] != LEAD_TICKS) return
            val leashedSource = target.attr[FreezeLeash.SOURCE_ATTR]
            if (leashedSource != null && !FreezeLeash.inRange(target, leashedSource.get())) return
            target.message("<col=ff0000>${pending.warning.text}</col>")
        }
    }
}
