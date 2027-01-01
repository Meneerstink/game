package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.content.activity.cox.CoxRaids
import gg.rsmod.plugins.content.activity.cox.rooms.CoxRooms
import gg.rsmod.plugins.content.activity.toa.het.HetRoom
import gg.rsmod.plugins.content.activity.toa.puzzles.ToaPuzzles

/**
 * TOA-COX-PUZZELHULP (owner 1-1): the next step of a raid puzzle lights up on the floor. The room works it out from its own state, the client
 * draws it (RspsPuzzleHelp) while the "Raid Puzzle Helper" plugin is on: `pz|<kind>,<x>,<z>,<size>,<label>;...`, continued in `pz+|...`.
 */
object PuzzleHelp {
    /** A puzzle room that knows its next step. */
    interface Guide {
        fun help(player: Player): List<Mark>
    }

    /** NOW = do this, NEXT = comes after it, the colours = what a crab has to be hit with. */
    enum class Kind(val code: Char) { NOW('n'), NEXT('l'), RED('r'), GREEN('g'), BLUE('b'), WHITE('w') }

    /** [size] x [size] tiles from the south-west [tile]. */
    data class Mark(val tile: Tile, val kind: Kind = Kind.NOW, val label: String = "", val size: Int = 1)

    private val SENT = AttributeKey<List<String>>()
    private val NONE = listOf("pz|")

    fun payloads(marks: List<Mark>): List<String> {
        val out = mutableListOf<String>()
        var line = StringBuilder("pz|")
        var empty = true
        for (m in marks) {
            val entry = "${m.kind.code},${m.tile.x},${m.tile.z},${m.size},${m.label}"
            if (!empty && line.length + entry.length + 1 > ClientHud.MAX_PAYLOAD) {
                out += line.toString()
                line = StringBuilder("pz+|")
                empty = true
            }
            if (!empty) line.append(';')
            line.append(entry)
            empty = false
        }
        return out + line.toString()
    }

    private fun guide(player: Player): Guide? =
        ToaPuzzles.of(player) as? Guide
            ?: HetRoom.LIVE.firstOrNull { it.hpHud(player) != null }
            ?: CoxRaids.raidAt(player.tile)?.let { raid -> CoxRooms.rooms(raid).firstOrNull { it is Guide && !it.completed && it.contains(player.tile) } as? Guide }

    fun sync(player: Player) {
        val now = guide(player)?.let { payloads(it.help(player)) } ?: NONE
        if (now == (player.attr[SENT] ?: NONE)) return
        player.attr[SENT] = now
        now.forEach { ClientHud.send(player, it) }
    }

    /** A login: the client starts empty. */
    fun reset(player: Player) {
        player.attr.remove(SENT)
    }
}
