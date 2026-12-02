package gg.rsmod.plugins.content.npcs.definitions.barrows

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * BOSSES-BARROWS-GWD 26 (bot probes/barrows_puzzle.py, rb 02-12 07:30): a crypt rat hit the player while he answered the puzzle;
 * auto-retaliate's route replaced the step through the door ("grind open" + "The door is blocked.", solved puzzle lost). Every
 * tunnel-door crossing (plain door and puzzle answer) must drop the fight and cross in a locking queue, like the CoX tightrope.
 */
class BarrowsDoorCombatTests {
    private val src = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/barrows/barrows.plugin.kts").readText()

    @Test fun `no tunnel door crosses in a plain queue that a fight can take over`() {
        assertFalse(Regex("""player\.queue\s*\{\s*passDoor""").containsMatchIn(src), "a plain player.queue { passDoor(..) } is back")
    }

    @Test fun `both the door click and the puzzle answer use the guarded crossing`() {
        assertEquals(2, Regex("""crossTunnelDoor\(player, (obj|door)\)""").findAll(src).count())
        val helper = src.substringAfter("fun crossTunnelDoor(").substringBefore("suspend fun QueueTask.passDoor")
        assertTrue("resetInteractions()" in helper, "the fight is not dropped first")
        assertTrue("lockingQueue(lockState = gg.rsmod.game.model.LockState.FULL)" in helper, "the crossing is not locked")
    }
}
