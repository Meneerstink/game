package gg.rsmod.plugins.content.mechanics.following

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
