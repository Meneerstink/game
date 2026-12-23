package gg.rsmod.plugins.content.mechanics.afk

/**
 * SETTINGS-OSRS-ALLSETTINGS/18: checks [AfkLogout] every 10 cycles (6 s) for every online player - the timer pattern of
 * beginner_protection.plugin.kts.
 */
val afkLogoutTimer = TimerKey()

on_login {
    player.timers[afkLogoutTimer] = AfkLogout.CHECK_EVERY
}

on_timer(afkLogoutTimer) {
    AfkLogout.tick(player, world)
    player.timers[afkLogoutTimer] = AfkLogout.CHECK_EVERY
}
