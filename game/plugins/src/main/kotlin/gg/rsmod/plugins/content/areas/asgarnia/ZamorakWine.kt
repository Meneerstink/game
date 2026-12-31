package gg.rsmod.plugins.content.areas.asgarnia

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs

/**
 * The Wine of Zamorak of the two Chaos Temples (OSRS Wiki "Wine of Zamorak"). Asgarnia: "you may physically take it while all of the monks are
 * dead", Telekinetic Grab makes them aggressive; the monks' line is 2009scape's WineOfZamorakInteraction. Taking it either way, in either
 * temple, deals the damage of the Wiki table (1 below 20 Hitpoints ... 5 from 80). The Wiki also says the combat stats are "slightly drained"
 * but no source gives the amount, so nothing is drained.
 */
object ZamorakWine {
    val ASGARNIA = Tile(2931, 3515, 0)

    /** The Chaos Temple (church) in level 38 Wilderness: this is the one the hard Wilderness diary notes. */
    val WILDERNESS = Tile(2950, 3824, 0)

    private val MONKS = setOf(Npcs.MONK_OF_ZAMORAK, Npcs.MONK_OF_ZAMORAK_189)
    private const val MONK_RANGE = 8

    fun isSpawn(
        item: Int,
        tile: Tile,
    ): Boolean = item == Items.WINE_OF_ZAMORAK && (tile == ASGARNIA || tile == WILDERNESS)

    fun damage(hitpointsLevel: Int): Int = (hitpointsLevel / 20 + 1).coerceIn(1, 5)

    fun guards(npcs: List<Npc>): List<Npc> =
        npcs.filter { it.id in MONKS && it.tile.height == ASGARNIA.height && it.tile.isWithinRadius(ASGARNIA, MONK_RANGE) && it.isAlive() && !it.invisible }

    /** By hand: refused while a monk lives. The monks attack in both cases. */
    fun mayTake(
        player: Player,
        tile: Tile,
        telekinetic: Boolean,
        anger: (Npc) -> Unit,
    ): Boolean {
        if (tile != ASGARNIA) return true
        val npcs = mutableListOf<Npc>()
        player.world.npcs.forEach { npcs.add(it) }
        val guards = guards(npcs)
        guards.forEach(anger)
        return telekinetic || guards.isEmpty()
    }
}
