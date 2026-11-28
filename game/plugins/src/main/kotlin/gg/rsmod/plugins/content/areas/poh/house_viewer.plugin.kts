package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.tools.importer.HouseViewerInterfaceImportTool as T

/** HOUSE-VIEWER (owner 28-11): House Options "View House" and the House Viewer's buttons and map cells - see [PohViewer]. */

on_button(interfaceId = T.HOUSE_OPTIONS, component = T.VIEW_HOUSE) {
    PohViewer.open(player)
}

on_button(interfaceId = PohViewer.VIEWER, component = T.CLOSE) { PohViewer.close(player) }
on_button(interfaceId = PohViewer.VIEWER, component = T.MOVE) { PohViewer.clickMove(player) }
on_button(interfaceId = PohViewer.VIEWER, component = T.ROTATE) { PohViewer.clickRotate(player) }
on_button(interfaceId = PohViewer.VIEWER, component = T.DELETE) { PohViewer.clickDelete(player) }
on_button(interfaceId = PohViewer.VIEWER, component = T.CANCEL) { PohViewer.clickCancel(player) }
on_button(interfaceId = PohViewer.VIEWER, component = T.DONE) { PohViewer.clickDone(player) }
on_button(interfaceId = PohViewer.VIEWER, component = T.CLOCKWISE_BUTTON) { PohViewer.clickTurn(player, clockwise = true) }
on_button(interfaceId = PohViewer.VIEWER, component = T.ANTICLOCKWISE_BUTTON) { PohViewer.clickTurn(player, clockwise = false) }
on_button(interfaceId = PohViewer.VIEWER, component = T.DUNGEON) { PohViewer.clickLevel(player, PohRooms.DUNGEON) }
on_button(interfaceId = PohViewer.VIEWER, component = T.GROUND) { PohViewer.clickLevel(player, PohRooms.GROUND_FLOOR) }
on_button(interfaceId = PohViewer.VIEWER, component = T.UPSTAIRS) { PohViewer.clickLevel(player, PohRooms.UPSTAIRS) }

for (row in 0 until T.CELLS) {
    for (col in 0 until T.CELLS) {
        on_button(interfaceId = PohViewer.VIEWER, component = T.cell(col, row)) { PohViewer.clickCell(player, col, row) }
    }
}
