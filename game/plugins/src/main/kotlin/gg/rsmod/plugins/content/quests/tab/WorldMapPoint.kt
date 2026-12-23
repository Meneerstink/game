package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.DropViewerInterfaceTool
import gg.rsmod.plugins.api.ext.openFullscreenInterface
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setVarc

/**
 * "Show on map" (Drop Viewer, the Deadman panel's breach and chest): the world map opened on [tile], the way the gameframe's map
 * button opens it on the player (world_map.plugin.kts: varc 622 = the packed tile the map centres on, 674 = the player's own marker).
 */
object WorldMapPoint {
    const val WORLD_MAP = 755

    /** [zoom]: also close by (the map's 100% step), for a single monster on the whole world map. */
    fun open(player: Player, tile: Tile, zoom: Boolean = false) {
        fun pack(t: Tile) = (t.z and 0x3fff) + ((t.x and 0x3fff) shl 14) + ((t.height and 0x3) shl 28)
        // The client runs the map's onLoad inside the open packet itself (WERELDKAART-YOU-ARE-HERE-OUD): varcs sent after it come too
        // late and the map opened on the player. 622 = where the map looks, 674 = the "You are here" marker: that one stays on the player.
        player.setVarc(622, pack(tile))
        player.setVarc(674, pack(player.tile))
        player.openFullscreenInterface(interfaceId = WORLD_MAP)
        if (zoom) {
            // The client puts the zoom back to the map's own (75%) when it has finished loading the map: ask again just after that.
            player.world.queue {
                repeat(2) {
                    wait(ZOOM_WAIT)
                    player.runClientScript(DropViewerInterfaceTool.MAP_ZOOM, ZOOM)
                    player.setComponentText(WORLD_MAP, ZOOM_TEXT, "$ZOOM%")
                }
            }
        }
    }

    private const val ZOOM_TEXT = 14
    private const val ZOOM_WAIT = 2
    private const val ZOOM = 100
}
