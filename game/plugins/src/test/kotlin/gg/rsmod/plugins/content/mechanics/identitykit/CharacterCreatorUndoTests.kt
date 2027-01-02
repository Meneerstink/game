package gg.rsmod.plugins.content.mechanics.identitykit

import gg.rsmod.game.model.Appearance
import gg.rsmod.game.model.Gender
import gg.rsmod.game.model.LegendaryLooks
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.interf.DisplayMode
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** CHARCUST-TERUGKNOP-1812: the Undo button steps back through every change, down to the look he had before the window opened. */
class CharacterCreatorUndoTests {
    private fun state() =
        CharacterCreator.State(
            female = false,
            looks = intArrayOf(0, 10, 18, 26, 33, 36, 42),
            colours = intArrayOf(3, 16, 16, 0, 1),
            firstLogin = false,
            origin = Tile(3222, 3222),
            displayMode = DisplayMode.values().first(),
        )

    @Test
    fun `nothing to undo when the window just opened`() {
        assertFalse(CharacterCreator.undo(state()))
    }

    @Test
    fun `undo after many randomise clicks comes back to his own look`() {
        val s = state()
        val ownLooks = s.looks.copyOf()
        val ownColours = s.colours.copyOf()
        repeat(20) { round ->
            CharacterCreator.remember(s)
            s.female = round % 2 == 0
            s.looks.indices.forEach { s.looks[it] = round * 7 + it }
            s.colours.indices.forEach { s.colours[it] = round + it }
            s.legendaryLook = round % 9
        }
        repeat(20) { assertTrue(CharacterCreator.undo(s)) }
        assertFalse(s.female)
        assertContentEquals(ownLooks, s.looks)
        assertContentEquals(ownColours, s.colours)
        assertEquals(-1, s.legendaryLook)
        assertFalse(CharacterCreator.undo(s))
    }

    @Test
    fun `one undo reverts only the last change`() {
        val s = state()
        CharacterCreator.remember(s)
        s.colours[1] = 5
        CharacterCreator.remember(s)
        s.colours[1] = 9
        assertTrue(CharacterCreator.undo(s))
        assertEquals(5, s.colours[1])
        assertEquals(1, s.history.size)
    }

    @Test
    fun `history keeps the last 50 steps`() {
        val s = state()
        repeat(80) {
            CharacterCreator.remember(s)
            s.colours[0] = it
        }
        assertEquals(CharacterCreator.UNDO_STEPS, s.history.size)
    }

    @Test
    fun `undo button uses the old list info ids 1296 and 1297`() {
        assertEquals(1296, CharacterCreatorUi.UNDO_TEXT)
        assertEquals(1297, CharacterCreatorUi.CLICK_UNDO)
    }

    /** Owner 29-12-2026: no top and no trousers are kits of our own behind the Legendary looks, one set per gender. */
    @Test
    fun `no top and no trousers are known by their kits`() {
        val bare = gg.rsmod.game.model.BareKits
        assertEquals(778, bare.FIRST)
        assertEquals(6, listOf(true, false).flatMap { listOf(bare.top(it), bare.arms(it), bare.legs(it)) }.distinct().size)
        val s = state()
        assertFalse(CharacterCreator.isBare(s, CharacterCreator.PART_TOP))
        s.looks[2] = bare.top(false)
        s.looks[5] = bare.legs(false)
        assertTrue(CharacterCreator.isBare(s, CharacterCreator.PART_TOP))
        assertTrue(CharacterCreator.isBare(s, CharacterCreator.PART_LEGS))
        assertFalse(CharacterCreator.isBare(s, CharacterCreator.PART_ARMS))
    }

    @Test
    fun `the window opens with the character as he is now`() {
        val plain = Appearance(intArrayOf(48, 1000, 57, 62, 69, 71, 79), intArrayOf(0, 3, 16, 17, 0, 12, 0, 0, 0, 0, 0), Gender.FEMALE)
        val s = CharacterCreator.asHeIs(plain, false, Tile(3222, 3222), DisplayMode.values().first())
        assertTrue(s.female)
        assertContentEquals(plain.looks, s.looks)
        assertContentEquals(plain.colors, s.colours)
        assertEquals(-1, s.legendaryLook)
        assertFalse(s.memberTab)
        assertFalse(CharacterCreator.undo(s), "nothing was changed yet")

        val reaper = Appearance(LegendaryLooks.looksFor(13, false), plain.colors, Gender.MALE)
        val worn = CharacterCreator.asHeIs(reaper, false, Tile(3222, 3222), DisplayMode.values().first())
        assertEquals(13, worn.legendaryLook)
        assertTrue(worn.memberTab, "on the Looks tab")
    }
}
