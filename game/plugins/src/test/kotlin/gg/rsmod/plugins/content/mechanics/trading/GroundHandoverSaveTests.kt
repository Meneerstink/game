package gg.rsmod.plugins.content.mechanics.trading

import gg.rsmod.game.model.PlayerUID
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Nachtrun 06-12 dupe gap: a ground hand-over between two online players saves both (dropper first), anything else saves nobody extra. */
class GroundHandoverSaveTests {
    private fun player(name: String): Player = mockk<Player>(relaxed = true).also { every { it.uid } returns PlayerUID(name) }

    @Test
    fun `another online player's drop saves the dropper and then the picker`() {
        val a = player("a")
        val b = player("b")
        assertEquals(listOf(a, b), GroundHandoverSave.toSave(b, PlayerUID("a")) { if (it.value == "a") a else null })
    }

    @Test
    fun `own drop, world items and an offline dropper need no extra save`() {
        val b = player("b")
        assertTrue(GroundHandoverSave.toSave(b, PlayerUID("b")) { b }.isEmpty(), "own drop")
        assertTrue(GroundHandoverSave.toSave(b, null) { null }.isEmpty(), "world / npc item")
        assertTrue(GroundHandoverSave.toSave(b, PlayerUID("a")) { null }.isEmpty(), "dropper offline: saved at his logout")
    }
}
