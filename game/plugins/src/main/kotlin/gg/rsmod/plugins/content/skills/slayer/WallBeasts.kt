package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.MOVEMENT_RESTRICTION_ATTR
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.combat.getCombatTarget

/**
 * AUDIT-SLAYER-AFMAKEN (25-12): the wall beasts of the Lumbridge Swamp Caves. The holes stood in the wall but nothing ever came out.
 *
 * OSRS Wiki (Wall beast): a spiny helmet or Slayer helmet is needed to start the fight ("Your helmet repels the wall beast!"); without
 * one "a player will be grabbed and hurt without a chance to retaliate", up to 18. A new hole is there as soon as the beast is dead.
 * Running past skips the tile in front of the hole. Animations, tiles and the 13-18 of the grab: 2009scape WallBeastBehavior.kt.
 */
object WallBeasts {
    val HOLES = listOf(Tile(3161, 9547), Tile(3162, 9574), Tile(3164, 9556), Tile(3198, 9554), Tile(3198, 9572), Tile(3215, 9560), Tile(3216, 9588))
    const val REPELLED = "Your helmet repels the wall beast!"

    private const val HOLE_REPELLED = 1805
    private const val HOLE_REACHES = 1806
    private const val HOLE_GRABS = 1807
    private const val HOLE_LETS_GO = 1808
    private const val PLAYER_GRABBED = 1810
    private const val PLAYER_DROPPED = 1811
    val GRAB_DAMAGE = 13..18

    /** The tile right in front of a hole. */
    fun trigger(hole: Tile): Tile = hole.transform(0, -1)

    fun protected(player: Player): Boolean =
        SlayerEquipment.headProtection(player, "spiny helmet") || SlayerEquipment.headProtection(player, "spiked helmet")

    private val busy = java.util.Collections.newSetFromMap(java.util.WeakHashMap<Npc, Boolean>())

    fun passed(player: Player, tile: Tile) {
        val world = player.world
        if (player.isDead() || player.isLocked()) return
        val hole = world.npcs.firstOrNull { it.id == Npcs.HOLE_IN_THE_WALL && it.isSpawned() && it.spawnTile.sameAs(tile) } ?: return
        if (!busy.add(hole)) return
        if (protected(player)) wake(player, hole) else grab(player, hole)
    }

    private fun wake(player: Player, hole: Npc) {
        val world = hole.world
        player.stopMovement(cancelPendingRoute = true)
        player.faceTile(hole.tile)
        player.message(REPELLED)
        hole.animate(HOLE_REPELLED)
        world.queue {
            wait(1)
            val beast = swap(hole)
            if (beast == null) {
                busy.remove(hole)
                return@queue
            }
            if (world.players.contains(player) && !player.isDead()) beast.attack(player)
            wait(4)
            while (beast.isSpawned() && !beast.isDead() && fighting(beast)) wait(1)
            // Dead: the ordinary death (animation, loot, Slayer count) takes it away. Otherwise the player left and it draws back.
            while (beast.isSpawned() && beast.isDead()) wait(1)
            if (beast.isSpawned()) {
                beast.resetInteractions()
                world.remove(beast)
            }
            hole.tile = Tile(hole.spawnTile)
            world.spawn(hole)
            busy.remove(hole)
        }
    }

    /** The hole becomes the beast on the same tile; it never leaves the wall. */
    internal fun swap(hole: Npc): Npc? {
        val world = hole.world
        val beast = Npc(Npcs.WALL_BEAST, Tile(hole.tile), world).apply {
            respawnOverride = false
            walkRadius = 0
            attr[MOVEMENT_RESTRICTION_ATTR] = "wall beast"
        }
        world.remove(hole)
        if (!world.spawn(beast)) {
            world.spawn(hole)
            return null
        }
        return beast
    }

    private fun fighting(beast: Npc): Boolean {
        val target = beast.getCombatTarget()
        return target is Player && beast.world.players.contains(target) && !target.isDead() && target.tile.isWithinRadius(beast.tile, 8) &&
            (beast.timers.has(ACTIVE_COMBAT_TIMER) || target.tile.isWithinRadius(beast.tile, 1))
    }

    private fun grab(player: Player, hole: Npc) {
        val world = hole.world
        player.stopMovement(cancelPendingRoute = true)
        player.faceTile(hole.tile)
        player.lock = LockState.FULL
        hole.animate(HOLE_REACHES)
        world.queue {
            wait(1)
            hole.animate(HOLE_GRABS)
            player.animate(PLAYER_GRABBED)
            wait(4)
            hole.animate(HOLE_LETS_GO)
            if (world.players.contains(player)) {
                player.unlock()
                if (!player.isDead()) {
                    player.animate(PLAYER_DROPPED)
                    player.hit(GRAB_DAMAGE.random())
                }
            }
            wait(2)
            busy.remove(hole)
        }
    }
}
