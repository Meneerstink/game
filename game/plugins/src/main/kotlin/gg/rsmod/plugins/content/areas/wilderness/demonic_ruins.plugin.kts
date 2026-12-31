package gg.rsmod.plugins.content.areas.wilderness

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.timer.TimerKey

/* The Prayer-restoring area of the Demonic Ruins ([DemonicRuins]). */
val RUINS_TICK = TimerKey()
val RUINS_TICKS_INSIDE = AttributeKey<Int>()

on_enter_region(DemonicRuins.REGION) { player.timers[RUINS_TICK] = 1 }
on_login { if (player.tile.regionId == DemonicRuins.REGION) player.timers[RUINS_TICK] = 1 }

on_timer(RUINS_TICK) {
    if (player.tile.regionId != DemonicRuins.REGION) {
        player.attr.remove(RUINS_TICKS_INSIDE)
        return@on_timer
    }
    player.timers[RUINS_TICK] = 1
    val before = player.attr[RUINS_TICKS_INSIDE] ?: 0
    val inside = DemonicRuins.next(player.tile, before)
    player.attr[RUINS_TICKS_INSIDE] = inside
    if (inside == 0 || player.isDead()) return@on_timer
    if (before == 0) player.message(DemonicRuins.MESSAGE)
    if (inside % DemonicRuins.RESTORE_TICKS == 0) player.alterPrayerPoints(1)
}
