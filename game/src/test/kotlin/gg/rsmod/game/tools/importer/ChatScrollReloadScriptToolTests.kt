package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** RAIDBERICHT-ALLEEN-FRIENDS-TAB: a chatbox that loads again (fixed <-> resizable) starts at its last line. */
class ChatScrollReloadScriptToolTests {
    private fun onload(): ByteArray {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            return library.data(ChatScrollReloadScriptTool.INDEX_SCRIPTS, ChatScrollReloadScriptTool.ONLOAD_SCRIPT, 0) ?: error("clientscript missing")
        } finally {
            library.close()
        }
    }

    @Test
    fun `the old height starts again together with the scroll`() {
        val code = ClientScriptEditor.decode(ChatScrollReloadScriptTool.patch(onload())).code
        val scroll = code.indexOfFirst { it.opcode == 43 && it.int == 7 }
        assertEquals(0, code[scroll + 1].opcode)
        assertEquals(0, code[scroll + 1].int)
        assertEquals(43, code[scroll + 2].opcode)
        assertEquals(8, code[scroll + 2].int)
        assertEquals(40, code[scroll + 3].opcode) // the call that draws the chat comes after both
    }

    @Test
    fun `a second run changes nothing`() {
        val once = ChatScrollReloadScriptTool.patch(onload())
        assertContentEquals(once, ChatScrollReloadScriptTool.patch(once))
    }
}
