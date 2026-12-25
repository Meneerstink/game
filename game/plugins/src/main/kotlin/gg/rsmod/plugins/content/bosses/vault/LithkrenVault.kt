package gg.rsmod.plugins.content.bosses.vault

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.unlocks.UnlockNpcRewards

/**
 * The Lithkren Vault (OSRS square 6223): a hall with the adamant dragons' room to the west and the rune dragons' room to the east,
 * each behind magic barriers. OSRS reaches it over Lithkren with the Digsite pendant after Dragon Slayer II; here the pendant lands in
 * the hall and the broken doors lead back to the Digsite (the island and the dungeon above it are not imported). The barriers ask
 * for the Dragon Slayer II unlock, the same one as the boat to Vorkath.
 */
object LithkrenVault {
    const val REGION = 6223
    const val LOC_BARRIER = 32153
    const val LOC_DOORS = 32132
    const val LOC_MURAL = 32144
    const val LOC_MACHINE = 32148
    /** The machinery the ferocious gloves are made at (OSRS multiloc 34628 shows this one after the quest). */
    const val LOC_MACHINERY = 33608
    /** The braziers of the hall (OSRS multiloc 54112 shows them lit). */
    const val LOC_BRAZIER = 54052

    private const val OSRS_X = 1536
    private const val OSRS_Z = 5056
    /** Just outside the area the diary counts as a Digsite pendant teleport (Varrock medium). */
    private val DIGSITE = Tile(3334, 3445)

    /** The square the vault was imported on; OSRS' own when it was free. */
    private val base: Tile by lazy {
        val region = BossIds.region(REGION) ?: REGION
        Tile((region shr 8) * 64, (region and 0xFF) * 64)
    }

    /** An OSRS coordinate of the vault as the tile it has here. */
    fun at(x: Int, z: Int): Tile = Tile(base.x + x - OSRS_X, base.z + z - OSRS_Z)

    /** Where the Digsite pendant lands: the hall, just inside the broken doors. */
    fun arrival(): Tile = at(1568, 5063)

    val ADAMANT_SPAWNS = listOf(1547 to 5073, 1549 to 5066, 1550 to 5079, 1542 to 5081, 1543 to 5067)
    val RUNE_SPAWNS = listOf(1581 to 5072, 1582 to 5079, 1584 to 5066, 1588 to 5080, 1590 to 5067)

    /** OSRS coordinate, type and rotation of the locs the server places itself (they are multilocs in OSRS). */
    val MACHINERY = Triple(1559 to 5094, 10, 2)
    val BRAZIERS = listOf(Triple(1546 to 5093, 10, 3), Triple(1558 to 5103, 10, 0), Triple(1574 to 5103, 10, 0))

    fun unlocked(player: Player): Boolean = player.attr[UnlockNpcRewards.DRAGON_SLAYER_II_UNLOCKED] == true

    /** Two steps straight through the barrier, to the tile behind it (Zenyte LithkrenVaultBarrierObject). */
    fun pass(player: Player, barrier: Tile) {
        if (!unlocked(player)) {
            player.message("The barrier will not let you through. Only those who have finished Dragon Slayer II may pass.")
            return
        }
        if (player.timers.has(FROZEN_TIMER)) {
            player.message("A magical force stops you from moving.")
            return
        }
        val to = behind(player.tile, barrier)
        if (to.sameAs(player.tile)) return
        player.lockingQueue {
            player.walkTo(to, detectCollision = false)
            wait(2)
        }
    }

    /** The tile on the other side of [barrier] seen from [from]: one step past it along each axis they differ on. */
    fun behind(from: Tile, barrier: Tile): Tile =
        Tile(barrier.x + Integer.compare(barrier.x, from.x), barrier.z + Integer.compare(barrier.z, from.z), from.height)

    fun leave(player: Player) {
        player.queue {
            if (options("Yes, back to the Digsite.", "No.", title = "Leave the Lithkren Vault?") != 1) return@queue
            player.moveTo(DIGSITE)
            player.message("You squeeze through the broken doors and find your way back to the Digsite.")
        }
    }

    fun readMural(player: Player) {
        val adamant = BossIds.npc(VaultDragons.ADAMANT)?.let(player::getNpcKillCount) ?: 0
        val rune = BossIds.npc(VaultDragons.RUNE)?.let(player::getNpcKillCount) ?: 0
        player.queue { messageBox("The mural shows dragons forged of metal.<br>Adamant dragons slain: <col=ff0000>$adamant</col><br>Rune dragons slain: <col=ff0000>$rune</col>") }
    }
}
