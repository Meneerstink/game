package gg.rsmod.plugins.content.newplayer

import gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool

// DMM-STARTPLEK-KEUZE/02: the five buttons of the OSRS 419 start page (Kourend Castle has no op until the Kourend import).
DmmStartLocationInterfaceImportTool.LABELS.indices.forEach { row ->
    on_button(interfaceId = DmmStartLocation.INTERFACE_ID, component = DmmStartLocationInterfaceImportTool.button(row)) {
        DmmStartLocation.click(player, DmmStartLocationInterfaceImportTool.button(row))
    }
}
