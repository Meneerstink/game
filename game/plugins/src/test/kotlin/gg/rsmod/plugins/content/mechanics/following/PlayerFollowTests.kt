package gg.rsmod.plugins.content.mechanics.following

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerFollowTests {
    @Test
    fun `a player stops their old path when the followed player steps off their tile`() {
        val followerTile = Tile(3200, 3200)
        val oldDestination = Tile(3203, 3200)
        val follower = mockk<Player>(relaxed = true)
        val target = mockk<Player>(relaxed = true)
        every { follower.isOnline } returns true
        every { target.isOnline } returns true
        every { follower.lock.canMove() } returns true
        every { follower.tile } returns followerTile
        every { follower.hasMoveDestination() } returns true
        every { target.tile } returns Tile(3199, 3200)
        every { target.previousStepTile } returns followerTile

        assertEquals(followerTile, followStep(follower, target, oldDestination))
        verify(exactly = 1) { follower.stopMovement(cancelPendingRoute = true) }
    }
}
