package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.plugins.api.ext.*

/** House Options panel 398 (house_options.plugin.kts): the answers of the buttons that act on the house, outside it (A40). */
object HouseOptions {
    /** Darkan HousePlayerManager.expelGuests. */
    const val EXPEL_OUTSIDE = "You can only expel guests when you are in your own house."

    /** Darkan House.leaveHouse. */
    const val LEAVE_OUTSIDE = "You're not in a house."

    /** Opens 398 in the Settings tab: from the old tab (261:8) and from Controls Settings (CONTROLS-SETTINGS). */
    fun open(player: gg.rsmod.game.model.entity.Player) {
        player.setVarbit(PlayerHouse.BUILD_MODE_VARBIT, if (PlayerHouse.isBuildMode(player)) 1 else 0)
        if (player.attr[PlayerHouse.ARRIVAL_CHOSEN_ATTR] != true) player.setVarbit(PlayerHouse.ARRIVAL_VARBIT, 1)
        PohRooms.sendRoomCount(player)
        player.openInterface(398, gg.rsmod.plugins.api.InterfaceDestination.SETTINGS_TAB)
        // HOUSE-VIEWER: 'View House' (35) is an if3 layer with an op - the client only sends its click with the OP1 event flag.
        player.setInterfaceEvents(398, gg.rsmod.game.tools.importer.HouseViewerInterfaceImportTool.VIEW_HOUSE, -1..-1, 2)
    }
}
