package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.agility.darkanForceMoveFor

/**
 * QUESTS-VOLLEDIG/43: Dad's giant swing. OSRS Wiki "Dad": "a 1/3 chance of a giant swing that throws players back and briefly stuns
 * them ... standing near a wall [ignores] the knockback effect, but retaining the stun"; Troll Stronghold: he can "send players
 * flying, temporarily stunning them". Mechanics from Darkan-727 Dad.kt mapDadCombat: npc anim 7282, the player slides up to 4 tiles
 * back with anim 10070 (start 1, speed 40 client cycles) facing Dad, stun 2, the swing's own melee hit; a push never leaves the arena
 * (x > 2912, z < 3619). The chance is the OSRS one (Darkan rolls 1 in 2 and only above 330 of 1200 lifepoints; OSRS names no limit).
 */
object DadPush {
    const val NPC_ANIM = 7282
    const val PLAYER_ANIM = 10070
    const val MAX_TILES = 4
    private const val ARENA_MIN_X_EXCLUSIVE = 2912
    private const val ARENA_MAX_Z_EXCLUSIVE = 3619

    /** Whether this swing of [npc] on [target] is the giant swing (1 in 3, Dad on a player only). */
    fun rolls(npc: Npc, target: Pawn): Boolean = npc.id == Npcs.DAD && target is Player && npc.world.random(2) == 0

    /** One step away from [npc]'s footprint for a [player] beside it: -1, 0 or 1 per axis. */
    fun away(npc: Npc, player: Tile): Pair<Int, Int> {
        val size = npc.getSize().coerceAtLeast(1)
        val dx = when {
            player.x < npc.tile.x -> -1
            player.x >= npc.tile.x + size -> 1
            else -> 0
        }
        val dz = when {
            player.z < npc.tile.z -> -1
            player.z >= npc.tile.z + size -> 1
            else -> 0
        }
        return dx to dz
    }

    /** The farthest tile up to [MAX_TILES] straight away from Dad that the player can slide to; null against a wall. */
    fun landing(npc: Npc, player: Player): Tile? {
        val (dx, dz) = away(npc, player.tile)
        if (dx == 0 && dz == 0) return null
        val dir = Direction.between(player.tile, player.tile.transform(dx, dz))
        var at = player.tile
        var last: Tile? = null
        repeat(MAX_TILES) {
            if (!npc.world.collision.canTraverse(at, dir, projectile = false, water = false)) return last
            val next = at.transform(dx, dz)
            if (next.x <= ARENA_MIN_X_EXCLUSIVE || next.z >= ARENA_MAX_Z_EXCLUSIVE) return last
            at = next
            last = next
        }
        return last
    }

    /** After Dad's melee swing on [player]: the giant-swing animation, the stun and (when there is room) the push back. */
    fun push(npc: Npc, player: Player) {
        npc.animate(NPC_ANIM)
        val to = landing(npc, player)
        player.facePawn(npc)
        player.stun(2)
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.COMBAT) {
            "dad push ${player.username} from ${player.tile.x},${player.tile.z} to ${to?.let { "${it.x},${it.z}" } ?: "wall (stun only)"}"
        }
        if (to == null) return
        player.queue(gg.rsmod.game.model.queue.TaskPriority.STRONG) {
            darkanForceMoveFor(player, to, startCycles = 1, speedCycles = 40, anim = PLAYER_ANIM, resumeTicks = 2,
                direction = Direction.between(to, player.tile))
        }
    }
}
