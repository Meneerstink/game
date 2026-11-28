package gg.rsmod.game.sync

import gg.rsmod.game.sync.task.PlayerPreSynchronizationTask
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * NPC-SYNC-VRIJE-INSTANCE (28-11): the server clears its local npcs on the same rebuilds the client does - every flip between a
 * normal map and an instance, also a released instance area at x >= 6400 (a normal map there), which the x < 6400 rule missed.
 */
class InstanceFlipTests {
    @Test
    fun `a flip between a normal map and an instance clears, the first rebuild and same-kind rebuilds do not`() {
        assertTrue(PlayerPreSynchronizationTask.instanceFlip(lastWasInstance = true, nowInstance = false))
        assertTrue(PlayerPreSynchronizationTask.instanceFlip(lastWasInstance = false, nowInstance = true))
        assertFalse(PlayerPreSynchronizationTask.instanceFlip(lastWasInstance = true, nowInstance = true))
        assertFalse(PlayerPreSynchronizationTask.instanceFlip(lastWasInstance = false, nowInstance = false))
        assertFalse(PlayerPreSynchronizationTask.instanceFlip(lastWasInstance = null, nowInstance = true))
    }
}
