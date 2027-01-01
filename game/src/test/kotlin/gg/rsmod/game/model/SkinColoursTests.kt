package gg.rsmod.game.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** INTRO-NIEUW/16 + /29: vaste huidkleur-tabel (zelfde volgorde als de client SkinColours78) en wie wat mag. */
class SkinColoursTests {
    @Test
    fun `table matches the approved design order and groups`() {
        assertEquals(26, SkinColours.EXTRA.size)
        assertEquals(37, SkinColours.MAX_INDEX)
        assertEquals("Toxic Pink", SkinColours.byIndex(12)!!.name)
        assertEquals("Midnight", SkinColours.byIndex(21)!!.name)
        assertEquals("Deadman Crimson", SkinColours.byIndex(22)!!.name)
        assertEquals("Shadow", SkinColours.byIndex(27)!!.name)
        assertEquals("Periwinkle", SkinColours.byIndex(28)!!.name)
        assertEquals("Bubblegum", SkinColours.byIndex(29)!!.name)
        assertEquals("Swamp", SkinColours.byIndex(37)!!.name)
        assertEquals(16, SkinColours.EXTRA.count { it.tier == SkinColours.Tier.MEMBER })
        assertEquals(5, SkinColours.EXTRA.count { it.tier == SkinColours.Tier.UNLOCK })
        assertEquals(15, SkinColours.indicesOf(SkinColours.Tier.FREE).size)
    }

    @Test
    fun `free player keeps only free colours`() {
        (0..11).forEach { assertTrue(SkinColours.allowed(it, member = false, legendary = false, unlocked = emptySet())) }
        assertTrue(SkinColours.allowed(28, false, false, emptySet()))
        assertTrue(SkinColours.allowed(29, false, false, emptySet()))
        (12..21).forEach { assertFalse(SkinColours.allowed(it, false, false, emptySet())) }
        (listOf(22, 23) + (25..27)).forEach { assertFalse(SkinColours.allowed(it, false, false, emptySet())) }
    }

    /** Owner 1-1-2027: 'Goblin ook een gratis kleur maken'. Nothing moves: not its index, not what the bits in a save mean. */
    @Test
    fun `Goblin is free and the other Deadman colours keep their own bit`() {
        assertEquals("Goblin", SkinColours.byIndex(SkinColours.GOBLIN)!!.name)
        assertTrue(SkinColours.allowed(SkinColours.GOBLIN, member = false, legendary = false, unlocked = emptySet()))
        val bits = mapOf(0 to "Deadman Crimson", 1 to "Revenant", 3 to "Troll Stone", 4 to "Frost Giant", 5 to "Shadow")
        for ((bit, name) in bits) assertEquals(listOf(name), SkinColours.unlockedIn(1 shl bit).map { SkinColours.byIndex(it)!!.name })
        assertEquals(emptySet(), SkinColours.unlockedIn(1 shl 2), "the old bit of Goblin gives no other colour")
        assertEquals(setOf(22, 23, 25, 26, 27), SkinColours.unlockedIn(SkinColours.ALL_UNLOCKED))
        assertEquals(emptySet(), SkinColours.unlockedIn(0))
    }

    @Test
    fun `member, legendary and unlocks`() {
        val special = (12..21) + (31..36)
        assertEquals(special, SkinColours.indicesOf(SkinColours.Tier.MEMBER))
        assertEquals(listOf("Radioactive", "Cherry Bomb", "Pumpkin", "Ultraviolet", "Abyss", "Coral"), (31..36).map { SkinColours.byIndex(it)!!.name })
        special.forEach { assertFalse(SkinColours.allowed(it, member = false, legendary = false, unlocked = (0..40).toSet())) }
        special.forEach { assertTrue(SkinColours.allowed(it, member = true, legendary = false, unlocked = emptySet())) }
        special.forEach { assertTrue(SkinColours.allowed(it, member = false, legendary = true, unlocked = emptySet())) }
        assertTrue(SkinColours.allowed(23, false, false, setOf(23)))
        assertFalse(SkinColours.allowed(25, true, true, setOf(23)))
    }

    @Test
    fun `candidates and out of range are never allowed`() {
        listOf(30, 37).forEach { assertFalse(SkinColours.allowed(it, true, true, (0..40).toSet())) }
        listOf(-1, 38, 127, 255).forEach { assertFalse(SkinColours.allowed(it, true, true, (0..300).toSet())) }
    }
}
