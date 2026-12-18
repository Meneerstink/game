package gg.rsmod.plugins.content.newplayer

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.travel.ScrollMenu

/**
 * DMM-STARTPLEK-KEUZE (owner 15-12 + klikvraag 17-12 'Exact het OSRS-venster; Kourend grijs tot de import'): after the intro the new
 * player picks where to start, as in OSRS Deadman: Annihilation ("After the tutorial, players will be able to choose from the following
 * starting locations: Varrock, Lumbridge, East Ardougne, Gnome Stronghold and Kourend Castle." -
 * https://oldschool.runescape.wiki/w/Deadman:_Annihilation, Bracket worlds / Starting out). The window is the OSRS parchment menu
 * (OSRS interface 187, [ScrollMenu]). Kourend Castle is greyed and cannot be picked: Kourend is not on our map yet (punt 01).
 * Closing the menu keeps the player at Lumbridge, where Death's Delegate already put him.
 */
object DmmStartLocation {
    const val TITLE = "Where would you like to teleport to?"

    data class Place(val label: String, val tile: Tile?)

    /** Lumbridge = the intro's own end tile (next to Nigel); the others are the standard teleport/spirit-tree arrival tiles. */
    val PLACES: List<Place>
        get() =
            listOf(
                Place("Lumbridge", NewPlayerConfig.current.firstLoginTile),
                Place("Varrock", Tile(3213, 3424, 0)),
                Place("East Ardougne", Tile(2662, 3305, 0)),
                Place("Kourend Castle", null),
                Place("Gnome Stronghold", Tile(2462, 3444, 0)),
            )

    fun lines(): List<String> = ScrollMenu.keyed(PLACES.map { it.label }).mapIndexed { i, line -> if (PLACES[i].tile == null) ScrollMenu.GREY + line else line }

    fun open(player: Player) {
        ScrollMenu.open(player, TITLE, lines()) { p, row -> pick(p, row) }
    }

    fun pick(
        player: Player,
        row: Int,
    ) {
        val place = PLACES.getOrNull(row) ?: return
        val tile = place.tile
        if (tile == null) {
            player.message("Kourend Castle is not available yet.")
            return
        }
        ScrollMenu.close(player)
        if (player.tile != tile) player.moveTo(tile)
        player.message("You start your adventure in ${place.label}.")
    }
}
