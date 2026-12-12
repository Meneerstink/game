package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.message.impl.LogoutFullMessage
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.KillGrace
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/**
 * Deadman logout (owner 2026-09-17, superseding the 2026-09-16 "always a countdown" rule): the shared
 * 7-second countdown opens only when the player is PK-skulled or in combat (a boss fight never
 * counts - [DeadmanTimerGate]); otherwise the logout happens at once.
 */
fun performLogout(player: gg.rsmod.game.model.entity.Player) {
    // Deadman PvP guards plan (2026-09-16): "logging out ... ends it early" - the kill grace
    // period does not persist meaningfully once logged out, but is cleared here for correctness.
    KillGrace.endEarly(player)
    player.requestLogout(deadmanDelayHandled = true)
    player.write(LogoutFullMessage())
    player.channelClose()
}

fun requestLogout(player: gg.rsmod.game.model.entity.Player) {
    if (DeadmanTimerGate.needsCountdown(player)) {
        SevenSecondAction.start(player, SevenSecondAction.Kind.LOGOUT) { performLogout(player) }
    } else {
        performLogout(player)
    }
}

// TAB-SUMMONING-CLANCHAT (owner 2026-12-10): the Logout tab of the bottom row (panel 1287) - the same logout.
gg.rsmod.plugins.api.ext.PaneMountHooks.register(gg.rsmod.game.tools.importer.AccountLogoutInterfaces.LOGOUT) { p ->
    p.setInterfaceEvents(gg.rsmod.game.tools.importer.AccountLogoutInterfaces.LOGOUT, gg.rsmod.game.tools.importer.AccountLogoutInterfaces.LOGOUT_BUTTON, -1..-1, 0x2)
}

on_button(interfaceId = gg.rsmod.game.tools.importer.AccountLogoutInterfaces.LOGOUT, component = gg.rsmod.game.tools.importer.AccountLogoutInterfaces.LOGOUT_BUTTON) {
    requestLogout(player)
}

on_button(interfaceId = 182, component = 13) {
    requestLogout(player)
}

// "Exit to Lobby" is hidden in the cache. The live check (live_ronde.sh) and the test scripts still log out through this component.
on_button(interfaceId = 182, component = 6) {
    requestLogout(player)
}

