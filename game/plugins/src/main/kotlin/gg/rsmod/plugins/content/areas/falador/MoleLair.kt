package gg.rsmod.plugins.content.areas.falador

import gg.rsmod.game.message.impl.HintArrowMessage
import gg.rsmod.game.message.impl.HintArrowTileMessage
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.mechanics.lightsource.LightSource

/**
 * BUGZOEK-2912: nobody could reach the Giant Mole. Digging on a mole hill of Falador Park did nothing and the rope out of the lair had no code either.
 * The six hills are the same in the OSRS Wiki ("Mole hill") and 2009scape (GiantMoleNPC), whose light source rule, landing and lines these are; the way
 * out into the park is Darkan's (Falador.java 12230). OSRS too wants a light source down there.
 */
object MoleLair {
    val HILLS: Set<Tile> =
        setOf(Tile(3005, 3376), Tile(2999, 3375), Tile(2996, 3377), Tile(2989, 3378), Tile(2984, 3387), Tile(2987, 3387))
    val LANDING = Tile(1752, 5237)
    val EXIT = Tile(2996, 3378)
    const val DARK = "It's going to be dark down there, I should bring a light source."
    const val DROPPED = "You seem to have dropped down into a network of mole tunnels."

    private const val HINT_SLOT = 2
    private const val HINT_TICKS = 50
    private const val HINT_HEIGHT = 100
    private const val DIG_TICKS = 2

    /** The number of the player's last look for the mole: a later one keeps its own arrow. */
    private val LOOK = AttributeKey<Int>()

    fun inside(tile: Tile): Boolean = tile.x in 1728..1791 && tile.z in 5120..5247

    /** The spade's Dig on a hill; false anywhere else. */
    fun dig(player: Player): Boolean {
        if (player.tile !in HILLS) return false
        if (LightSource.getActiveLightSource(player) == null) {
            player.message(DARK)
            return true
        }
        player.lockingQueue(lockState = LockState.FULL) {
            player.animate(Anims.DIG_SPADE)
            player.playSound(Sfx.DIGSPADE)
            wait(1) // the first wait of a fresh queue ends a cycle early, see Barrows.digMound
            wait(DIG_TICKS)
            player.moveTo(LANDING)
            player.message(DROPPED)
        }
        return true
    }

    /** Falador shield 4, Find-mole (667) / Falador shield 3 and 4 in OSRS: shows where the mole has dug itself to. */
    fun findMole(player: Player) {
        val mole = if (inside(player.tile)) player.world.npcs.firstOrNull { it.id == Npcs.GIANT_MOLE && it.isAlive() && inside(it.tile) } else null
        if (mole == null) {
            player.message("The shield can't find the Giant Mole from here.")
            return
        }
        val look = (player.attr[LOOK] ?: 0) + 1
        player.attr[LOOK] = look
        player.write(HintArrowTileMessage(slot = HINT_SLOT, x = mole.tile.x, z = mole.tile.z, level = 0, height = HINT_HEIGHT))
        player.message("The shield points you to the Giant Mole.")
        player.world.queue {
            var left = HINT_TICKS
            while (left-- > 0 && player.isOnline && inside(player.tile) && player.attr[LOOK] == look) wait(1)
            if (player.isOnline && player.attr[LOOK] == look) player.write(HintArrowMessage(slot = HINT_SLOT, type = HintArrowMessage.TYPE_CLEAR))
        }
    }
}
