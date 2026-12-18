package gg.rsmod.plugins.content.npcs.definitions.undeads

import gg.rsmod.plugins.content.npcs.definitions.undeads.MortonShadows.Step
import kotlin.test.Test
import kotlin.test.assertEquals

/** NPC-ZONDER-ANIMATIE-1312: Darkan Shade.java:83-89 - shadow becomes its shade in combat, back after 10 s without combat. */
class MortonShadowsTests {
    @Test
    fun `shadow turns into its shade when combat starts`() {
        assertEquals(Step.BECOME_SHADE, MortonShadows.step(transformed = false, lastCombatTick = 100, now = 100))
        assertEquals(Step.NONE, MortonShadows.step(transformed = false, lastCombatTick = -1, now = 100))
    }

    @Test
    fun `shade stays while fighting and sinks back after 10 seconds without combat`() {
        assertEquals(Step.NONE, MortonShadows.step(transformed = true, lastCombatTick = 100, now = 116))
        assertEquals(Step.BECOME_SHADOW, MortonShadows.step(transformed = true, lastCombatTick = 100, now = 117))
        assertEquals(Step.BECOME_SHADOW, MortonShadows.step(transformed = true, lastCombatTick = -1, now = 5))
    }

    @Test
    fun `each shadow maps to the next id as in Darkan baseId + 1`() {
        MortonShadows.SHADE_OF.forEach { (shadow, shade) -> assertEquals(shadow + 1, shade) }
        assertEquals(setOf(1240, 1243, 1245, 1247, 1249), MortonShadows.SHADE_OF.keys)
    }
}
