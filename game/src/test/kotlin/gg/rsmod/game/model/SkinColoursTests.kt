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
        assertEquals(10, SkinColours.EXTRA.count { it.tier == SkinColours.Tier.MEMBER })
        assertEquals(6, SkinColours.EXTRA.count { it.tier == SkinColours.Tier.UNLOCK })
        assertEquals(14, SkinColours.indicesOf(SkinColours.Tier.FREE).size)
    }

    @Test
    fun `free player keeps only free colours`() {
        (0..11).forEach { assertTrue(SkinColours.allowed(it, member = false, legendary = false, unlocked = emptySet())) }
        assertTrue(SkinColours.allowed(28, false, false, emptySet()))
        assertTrue(SkinColours.allowed(29, false, false, emptySet()))
        (12..21).forEach { assertFalse(SkinColours.allowed(it, false, false, emptySet())) }
        (22..27).forEach { assertFalse(SkinColours.allowed(it, false, false, emptySet())) }
    }

    @Test
    fun `member, legendary and unlocks`() {
        (12..21).forEach { assertTrue(SkinColours.allowed(it, member = true, legendary = false, unlocked = emptySet())) }
        (12..21).forEach { assertTrue(SkinColours.allowed(it, member = false, legendary = true, unlocked = emptySet())) }
        assertTrue(SkinColours.allowed(23, false, false, setOf(23)))
        assertFalse(SkinColours.allowed(24, true, true, setOf(23)))
    }

    @Test
    fun `candidates and out of range are never allowed`() {
        (30..37).forEach { assertFalse(SkinColours.allowed(it, true, true, (0..40).toSet())) }
        listOf(-1, 38, 127, 255).forEach { assertFalse(SkinColours.allowed(it, true, true, (0..300).toSet())) }
    }
}
