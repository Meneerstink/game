package gg.rsmod.game.sync.task

import gg.rsmod.game.message.impl.RebuildNormalMessage
import gg.rsmod.game.message.impl.RebuildRegionMessage
import gg.rsmod.game.model.Coordinate
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.region.Chunk
import gg.rsmod.game.sync.SynchronizationTask

/**
 * @author Tom <rspsmods@gmail.com>
 */
object PlayerPreSynchronizationTask : SynchronizationTask<Player> {
    override fun run(pawn: Player) {
        pawn.handleFutureRoute()
        pawn.movementQueue.cycle()

        val last = pawn.lastKnownRegionBase
        val current = pawn.tile
        pawn.aggressionTolerance.update(current, pawn.world.currentCycle)

        // Compare the previous tile, not the map base: for an instance in the first allocation column (x 6400) the
        // base is 6360, so a base comparison reported "moved to instance" on every tick inside it and wiped the
        // local npc list each cycle - no npc could ever be seen there (player-owned house combat dummy, 2026-09-19).
        val previous = pawn.lastTile
        pawn.movedToInstance = previous != null && previous.x < 6400 && current.x >= 6400
        pawn.movedFromInstance = previous != null && previous.x >= 6400 && current.x < 6400

        pawn.regionRebuilt = last == null || shouldRebuildRegion(last, current)
        if (pawn.regionRebuilt) {
            val regionX = ((current.x shr 3) - (Chunk.MAX_VIEWPORT shr 4)) shl 3
            val regionZ = ((current.z shr 3) - (Chunk.MAX_VIEWPORT shr 4)) shl 3

            pawn.lastKnownRegionBase = Coordinate(regionX, regionZ, current.height)

            val xteaService = pawn.world.xteaKeyService
            val instance = pawn.world.instanceAllocator.getMap(current)
            // NPC-SYNC-VRIJE-INSTANCE (Claude 26-11, fixed 28-11): the client clears its npc list when the rebuild kind flips
            // (normal <-> instance); a released instance area at x >= 6400 gets a normal rebuild, which the x rule above misses -
            // the server kept its npcs, sent a count above the client's and the client threw 'gnpov1' and logged out.
            if (instanceFlip(pawn.lastRebuildWasInstance, instance != null)) {
                pawn.movedToInstance = true
            }
            pawn.lastRebuildWasInstance = instance != null
            val rebuildMessage =
                when {
                    instance != null -> {
                        RebuildRegionMessage(
                            current.x shr 3,
                            current.z shr 3,
                            0,
                            instance.getCoordinates(pawn.tile),
                            0,
                            // Area mode 2 keeps the client's local npcs (Novite DefaultGameEncoder dynamic map region, Matrix;
                            // Void DynamicRegionLoadType.STANDARD_NO_ENTITY_RESET). Mode 1 (from the 2011scape base) made the
                            // client clear them on every rebuild inside an instance while localNpcs kept them, so the next npc
                            // update's count was above the client's and it threw "gnpov1" and logged out (intro scene
                            // 2026-10-08, four runs). Entering or leaving an instance still clears both sides (movedToInstance).
                            2,
                            xteaService,
                        )
                    }
                    else ->
                        RebuildNormalMessage(
                            pawn.mapSize,
                            if (pawn.forceMapRefresh) 1 else 0,
                            current.x shr 3,
                            current.z shr 3,
                            xteaService,
                        )
                }
            pawn.write(rebuildMessage)
        }
    }

    /** True when a rebuild changes the client's area mode (normal map <-> instance), which empties the client's npc list. */
    fun instanceFlip(
        lastWasInstance: Boolean?,
        nowInstance: Boolean,
    ): Boolean = lastWasInstance != null && lastWasInstance != nowInstance

    private fun shouldRebuildRegion(
        old: Coordinate,
        new: Tile,
    ): Boolean {
        val dx = new.x - old.x
        val dz = new.z - old.z

        return dx <= Player.NORMAL_VIEW_DISTANCE ||
            dx >= Chunk.MAX_VIEWPORT - Player.NORMAL_VIEW_DISTANCE - 1 ||
            dz <= Player.NORMAL_VIEW_DISTANCE ||
            dz >= Chunk.MAX_VIEWPORT - Player.NORMAL_VIEW_DISTANCE - 1
    }
}
