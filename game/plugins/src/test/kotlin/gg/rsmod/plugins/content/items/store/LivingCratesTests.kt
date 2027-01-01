package gg.rsmod.plugins.content.items.store

import gg.rsmod.game.tools.importer.LivingCrateTool
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** LEVENDE-CRATES-2912 (owner 29-12). */
class LivingCratesTests {
    @Test
    fun `the first box of a kind refuses twice, later ones one in ten`() {
        assertEquals(2, LivingCrates.refusals(first = true, inARow = false, random = Random(1)))
        assertEquals(2, LivingCrates.refusals(first = true, inARow = true, random = Random(1)))
        assertEquals(0, LivingCrates.refusals(first = false, inARow = true, random = Random(1)))
        val random = Random(78)
        val rolls = (1..10_000).map { LivingCrates.refusals(first = false, inARow = false, random = random) }
        assertTrue(rolls.all { it in 0..1 })
        assertTrue(rolls.sum() in 850..1150, "${rolls.sum()} of 10000")
    }

    @Test
    fun `every box has its own monster and an answer to each attempt`() {
        assertEquals(StoreItems.BOXES.toSet(), LivingCrates.Crate.values().map { it.box }.toSet())
        for (crate in LivingCrates.Crate.values()) {
            assertEquals(LivingCrates.Try.values().toSet(), crate.answers.keys, crate.name)
            val made = LivingCrateTool.CRATES.single { it.npc == crate.npc }
            assertEquals(StoreItems.ALL.getValue(crate.box).first, made.name)
        }
    }
}
