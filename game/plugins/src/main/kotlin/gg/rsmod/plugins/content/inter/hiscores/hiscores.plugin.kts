package gg.rsmod.plugins.content.inter.hiscores

import gg.rsmod.game.tools.importer.OsrsUiWindowsPort as W

/**
 * DMM-OSRS-GELIJK 03 (10-12): the OSRS in-game Hiscores ([HiscoresUi], OSRS hiscores 894 in popout 728).
 *  ::hiscores [name]   opens it on your own profile (or [name]'s)
 *  "Look up"           (name field) asks a name
 *  "In-world lookup"   toggles the "Lookup" right-click option on players (saved)
 *  "Lookup" on a player opens his profile
 *  a click on a skill  prints the OSRS tooltip (rank, experience, remaining xp)
 */

on_command("hiscores") {
    val name = player.getCommandArgs().joinToString(" ").trim()
    HiscoresUi.open(player, name.ifEmpty { player.username })
}

on_login {
    if (player.attr[HiscoresUi.LOOKUP_ENABLED] == true) HiscoresUi.applyLookupOption(player)
}

on_player_option(HiscoresUi.LOOKUP_OPTION) {
    val target = player.getInteractingPlayer()
    player.resetFacePawn()
    HiscoresUi.open(player, target.username)
}

val HISC = HiscoresUi.iface
if (HISC != null) {
    on_button(interfaceId = HISC, component = W.HISC_INPUT) {
        player.queue {
            val name = inputString("Enter a name to look up:").trim()
            if (name.isNotEmpty()) HiscoresUi.show(player, name)
        }
    }
    on_button(interfaceId = HISC, component = W.HISC_TOGGLE) { HiscoresUi.toggleLookup(player) }
    // skills, Combat, Overall, Activities and Bosses (DMM-OSRS-GELIJK 46)
    HiscoresUi.HITS.forEach { c ->
        on_button(interfaceId = HISC, component = c) { HiscoresUi.clickEntry(player, c) }
    }
}
