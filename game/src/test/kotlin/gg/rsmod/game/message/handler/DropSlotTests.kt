package gg.rsmod.game.message.handler

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Bloated toad (2875) has Drop on its first option and Release All / Release on the last two. */
class DropSlotTests {
    private val handler = IfButton1Handler()
    private val toad = arrayOf<String?>("Drop", null, null, "Release All", "Release")

    @Test
    fun `drop on another slot than the fifth drops the item`() {
        assertTrue(handler.isDropSlot(toad, handler.FIRST_OPTION))
        assertFalse(handler.isDropSlot(toad, handler.SECOND_OPTION))
        assertFalse(handler.isDropSlot(toad, handler.FOURTH_OPTION))
    }

    @Test
    fun `the fifth option keeps its own rules`() {
        assertFalse(handler.isDropSlot(toad, handler.FIFTH_OPTION))
        assertFalse(handler.isDropSlot(arrayOf(null, "Wield", null, null, "Drop"), handler.FIFTH_OPTION))
        assertFalse(handler.isDropSlot(arrayOf(null, "Wield", null, null, "Drop"), handler.SECOND_OPTION))
        assertFalse(handler.isDropSlot(null, handler.FIRST_OPTION))
    }
}
