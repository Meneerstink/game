package gg.rsmod.plugins.content.areas.poh

/**
 * CONSTRUCTION-99 nachtrun 27-11 (C4): the "Select" buttons of the costume-room storage interface 467 ([PohStorageUi]); the built
 * pieces open it through the object override ([PohCostume.handle]).
 */
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.api.ext.*

// INTERFACES-OSRS-GROOTTE/10: the OSRS window poh_costumes 675 ([PohCostumeOsrs]) - "Set" on a set's backing, "Take" (op 1) /
// "Examine" (op 10) on a piece, "Search", "Deposit inventory" and the close button; the side panel's "Store" is in menagerie.plugin.kts.
PohCostumeOsrs.iface?.let { costumes ->
    on_button(costumes, OsrsUiWindowsPort.COSTUME_CLOSE) { PohCostumeOsrs.close(player) }
    on_interface_close(costumes) { PohCostumeOsrs.onClosed(player) }
    on_button(costumes, OsrsUiWindowsPort.COSTUME_SEARCH) { PohCostumeOsrs.search(player) }
    on_button(costumes, OsrsUiWindowsPort.COSTUME_DEPOSITALL) { PohCostumeOsrs.depositAll(player) }
    for (kind in OsrsUiWindowsPort.COSTUME_KINDS) {
        for (i in 0 until kind.count) {
            val b = kind.block(i)
            for (c in listOf(b + 1, b + 2) + (b + 8 until b + kind.size)) {
                on_button(costumes, c) { PohCostumeOsrs.click(player, c, player.getInteractingOpcode() == 25) }
            }
        }
    }
}

(0 until PohStorageUi.ROWS).forEach { row ->
    on_button(interfaceId = PohStorageUi.INTERFACE, component = PohStorageUi.buttonComponent(row)) {
        PohStorageUi.select(player, row)
    }
}
