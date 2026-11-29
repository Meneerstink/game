package gg.rsmod.plugins.content.mechanics.following

import gg.rsmod.game.message.impl.SetMapFlagMessage

/*
 * PATHING-DONORS deel 1 (owner 29-11 'Follow + padzoeker fixen'): player Follow as OSRS (Wiki Pathfinding "Following") and
 * Darkan EntityFollow. Every tick the follower walks onto the tile its target last stepped off (Pawn.previousStepTile), or the
 * tile behind it when that is gone (teleport, standing still since login); the old loop only routed again when the previous
 * route had run out, so the follower walked on to stale spots. It stops when either side logs out or dies, on another plane
 * and when the target is more than 16 tiles away (Darkan maxDistance 16). A map click ends it (ClickMapHandler fullInterruption).
 */

/** Furthest the target may be (in tiles on either axis) before Follow gives up. */
val MAX_FOLLOW_DISTANCE = 16

on_player_option("Follow") {
    val target = player.getInteractingPlayer()
    val follower = player
    follower.queue {
        var lastDest: Tile? = null
        while (true) {
            val dest = followStep(follower, target, lastDest) ?: break
            lastDest = dest
            wait(1)
        }
        if (follower.attr[gg.rsmod.game.model.attr.FACING_PAWN_ATTR]?.get() == target) follower.resetFacePawn()
    }
}

/** One tick of Follow; returns the tile walked to (or kept), null = stop following. */
fun followStep(
    follower: Player,
    target: Player,
    lastDest: Tile?,
): Tile? {
    if (!follower.isOnline || !target.isOnline || follower.isDead() || target.isDead()) return null
    if (follower.tile.height != target.tile.height) return null
    val dx = Math.abs(follower.tile.x - target.tile.x)
    val dz = Math.abs(follower.tile.z - target.tile.z)
    if (dx > MAX_FOLLOW_DISTANCE || dz > MAX_FOLLOW_DISTANCE) return null

    follower.facePawn(target)
    // A movement restriction (a cutscene, a minigame rule) ends it; walkTo would write its reason every tick.
    if (follower.attr.has(gg.rsmod.game.model.attr.MOVEMENT_RESTRICTION_ATTR)) return null
    // Frozen / stunned / locked (a teleport, an emote): wait without routing - walkTo would write 'A magical force stops you from
    // moving' every tick (Darkan EntityFollow also just waits on FREEZE). The distance check above ends it if the target gets away.
    if (!follower.lock.canMove() || follower.timers.has(gg.rsmod.game.model.timer.FROZEN_TIMER) ||
        follower.timers.has(gg.rsmod.game.model.timer.STUN_TIMER)
    ) {
        return lastDest ?: Tile(follower.tile)
    }

    val behind = target.previousStepTile
    val dest =
        if (behind != null && behind.height == target.tile.height &&
            Math.abs(behind.x - target.tile.x) <= 2 && Math.abs(behind.z - target.tile.z) <= 2 && !behind.sameAs(target.tile)
        ) {
            Tile(behind)
        } else {
            target.tile.transform(-target.faceDirection.getDeltaX(), -target.faceDirection.getDeltaZ())
        }

    if (follower.tile.sameAs(dest)) return dest
    // Route again only when the target's trail moved on (or the old route stopped short); same result as OSRS routing every tick.
    if (lastDest == null || !lastDest.sameAs(dest) || !follower.hasMoveDestination()) {
        follower.walkTo(dest)
        follower.write(SetMapFlagMessage(255, 255))
    }
    return dest
}
