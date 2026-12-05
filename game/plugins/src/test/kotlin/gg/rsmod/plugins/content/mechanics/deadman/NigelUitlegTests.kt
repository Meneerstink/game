package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils
import gg.rsmod.plugins.content.mechanics.pvp.LootKeys
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * NIGEL-UITLEG (owner 05-12 'Korte begroeting': Nigel greets a new player, the rest via Talk-to - sigils, breaches, keys, starter pack).
 * T4 70b7e4bb 05-12 22:38: the question menu only had the five OSRS questions. Nigel's server lines must match the real rules, so a
 * changed limit (attuned sigils, loot keys, free slots) turns this red instead of leaving Nigel telling players something wrong.
 */
class NigelUitlegTests {
    private val source = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/deadman/NigelDialogue.kt").readText()

    @Test
    fun `the question menu offers sigils, breaches, loot keys and the starter pack`() {
        val menu = source.substringAfter("val asked = listOf(").substringBefore(")\n")
        listOf("SIGILS", "BREACHES", "KEYS", "STARTER_PACK").forEach { assertTrue("$it missing from Nigel's question menu", it in menu) }
        listOf("SIGIL_LINES", "BREACH_LINES", "KEY_LINES", "STARTER_PACK_LINES").forEach {
            assertTrue("$it is never said", "serverAnswer($it" in source)
        }
    }

    @Test
    fun `the lines match the server rules`() {
        val words = mapOf(3 to "three", 5 to "five")
        assertTrue(NigelDialogue.SIGIL_LINES.any { "up to ${words[Sigils.MAX_ATTUNED]} sigils" in it })
        assertTrue(NigelDialogue.SIGIL_LINES.any { "only at a bank" in it && "PK skull" in it })
        assertTrue(NigelDialogue.KEY_LINES.any { "at most ${words[LootKeys.MAX_KEYS]} keys" in it })
        assertTrue(NigelDialogue.KEY_LINES.any { "always lost when you die" in it })
        assertTrue(NigelDialogue.STARTER_PACK_LINES.any { "11 free inventory spaces" in it })
        val pack = File("src/main/kotlin/gg/rsmod/plugins/content/starter/DeadmanStarterPack.kt").readText()
        assertTrue("starter pack no longer needs 11 free slots", "freeSlotCount < 11" in pack)
    }
}
