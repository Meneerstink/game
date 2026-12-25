package gg.rsmod.plugins.content.newplayer

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.mechanics.travel.ScrollMenu

/**
 * DMM-STARTPLEK-KEUZE (owner 15-12 + klikvraag 17-12 'Exact het OSRS-venster; Kourend grijs tot de import'): after the intro the new
 * player picks where to start, as in OSRS Deadman: Annihilation ("After the tutorial, players will be able to choose from the following
 * starting locations: Varrock, Lumbridge, East Ardougne, Gnome Stronghold and Kourend Castle." -
 * https://oldschool.runescape.wiki/w/Deadman:_Annihilation, Bracket worlds / Starting out). The window is the OSRS parchment menu
 * (OSRS interface 187, [ScrollMenu]). Kourend Castle can be picked since Great Kourend is on our map (24-12, build 25-12).
 * Closing the menu keeps the player at Lumbridge, where Death's Delegate already put him.
 * Punt 02 (18-12): the exact OSRS window 419 (start page) as 667 interface [INTERFACE_ID] ([DmmStartLocationInterfaceImportTool]);
 * the parchment menu stays only as the fallback for a cache without that interface.
 */
object DmmStartLocation {
    const val TITLE = "Where would you like to teleport to?"

    data class Place(val label: String, val tile: Tile)

    /**
     * OSRS "Kourend Castle Teleport" lands by the statue of King Rada I (wiki Destination 1639-1644,3671-3676; donor Zenyte
     * SpellbookTeleport KOUREND_CASTLE_TELEPORT 1644,3673). That courtyard lies outside the Deadman safe zone of the castle
     * (GuardedZones, wiki outline), and a start place is always inside one: this is the free tile of the safe zone nearest to it.
     */
    val KOUREND_CASTLE = Tile(1622, 3673, 0)

    /** Lumbridge = the intro's own end tile (next to Nigel); the others are the standard teleport/spirit-tree arrival tiles. */
    val PLACES: List<Place>
        get() =
            listOf(
                Place("Lumbridge", NewPlayerConfig.current.firstLoginTile),
                Place("Varrock", Tile(3213, 3424, 0)),
                Place("East Ardougne", Tile(2662, 3305, 0)),
                Place("Kourend Castle", KOUREND_CASTLE),
                Place("Gnome Stronghold", Tile(2462, 3444, 0)),
            )

    fun lines(): List<String> = ScrollMenu.keyed(PLACES.map { it.label })

    const val INTERFACE_ID = DmmStartLocationInterfaceImportTool.INTERFACE_ID
    private const val EVENTS_OP1 = 0x2

    /** True when the cache holds the imported OSRS 419 start page (all its components). */
    fun windowInCache(player: Player): Boolean =
        runCatching { player.world.filestore.index(3).archive(INTERFACE_ID)?.fileIds()?.size ?: 0 }.getOrDefault(0) >=
            DmmStartLocationInterfaceImportTool.COMPONENT_COUNT

    fun open(player: Player) {
        if (!windowInCache(player)) {
            ScrollMenu.open(player, TITLE, lines()) { p, row -> pick(p, row) }
            return
        }
        player.openInterface(INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
        PLACES.indices.forEach {
            player.setInterfaceEvents(INTERFACE_ID, DmmStartLocationInterfaceImportTool.button(it), -1..-1, EVENTS_OP1)
        }
        // The window in the cache was imported with a grey Kourend label (it could not be picked then): white like the others.
        val kourend = PLACES.indexOfFirst { it.tile == KOUREND_CASTLE }
        player.setComponentText(
            INTERFACE_ID,
            DmmStartLocationInterfaceImportTool.labelOf(DmmStartLocationInterfaceImportTool.button(kourend)),
            "<col=ffffff>" + PLACES[kourend].label,
        )
    }

    /** A click on component [component] of the OSRS 419 window. */
    fun click(
        player: Player,
        component: Int,
    ) {
        val row = DmmStartLocationInterfaceImportTool.buttonIndex(component)
        if (row >= 0) pick(player, row)
    }

    fun pick(
        player: Player,
        row: Int,
    ) {
        val place = PLACES.getOrNull(row) ?: return
        val tile = place.tile
        ScrollMenu.close(player)
        player.closeInterface(INTERFACE_ID)
        if (player.tile != tile) player.moveTo(tile)
        player.message("You start your adventure in ${place.label}.")
    }
}
