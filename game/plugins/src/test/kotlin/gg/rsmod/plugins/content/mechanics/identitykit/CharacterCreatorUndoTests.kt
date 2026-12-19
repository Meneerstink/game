package gg.rsmod.plugins.content.mechanics.identitykit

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
}
