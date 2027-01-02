package gg.rsmod.game.message

import gg.rsmod.game.message.encoder.MessageGameEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 2-1-2027: the client draws nothing for a <...> it does not know, so "Usage: duel <name>" lost its last word. */
class GameMessageTagsTests {
    @Test
    fun `what is no tag is shown and the tags keep working`() {
        assertEquals("Usage: ::ban <lt>player<gt> <lt>hours<gt>", MessageGameEncoder.shown("Usage: ::ban <player> <hours>"))
        assertEquals("<lt>last 10 characters<gt>", MessageGameEncoder.shown("<last 10 characters>"))
        listOf("<col=ff0000>red</col> <shad=000000>x</shad><br><img=1><u=ffffff>u</u><str>s</str><lt>name<gt>", "1 < 2 and 3 > 2", "a <- b", "__RSPS_UI__:field|<x>").forEach {
            assertEquals(it, MessageGameEncoder.shown(it))
        }
    }

    @Test
    fun `a line never gets too long for its packet`() {
        val long = MessageGameEncoder.shown("x".repeat(225) + "<a> <b> <c>")
        assertEquals("x".repeat(225) + "[a] [b] [c]", long)
        assertTrue(long.length <= 240)
    }
}
