package gg.rsmod.game.tools.importer

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * TAB-SUMMONING-CLANCHAT (10-12): the server reads the tab-row sprite ids at start (keybinding rows). They were derived from the
 * dossier JSON, which only exists on the build laptop, so the rb test server refused to start. These ids are now fixed and
 * must stay equal to what was written into the cache (tx-20261210-192610) and to the client's Sprites.DMM_STAR_GROUP.
 */
class BottomTabRowToolTests {
    @Test
    fun `tab row sprite ids are fixed without reading any file`() {
        assertEquals(9553, BottomTabRowTool.ACCOUNT_ICON)
        assertEquals(9550, BottomTabRowTool.CLAN_CHAT_ICON)
        assertEquals(9551, BottomTabRowTool.FRIENDS_ICON)
        assertEquals(9552, BottomTabRowTool.LOGOUT_ICON)
        assertEquals(24, BottomTabRowTool.OSRS_SPRITES.size)
    }

    @Test
    fun `dmm star is the group the client loads as name icon 4`() {
        assertEquals(DmmWorldLabels.CLIENT_STAR_GROUP, BottomTabRowTool.DMM_STAR)
    }

    @Test
    fun `replace swaps an instruction for one of another width and keeps the rest`() {
        // name "" + [PUSH_STRING "RuneScape ", op3318 0, RETURN] + metadata (count 3, 6 local counts) + footer length 0
        val body = byteArrayOf(0) + op(3) + "RuneScape ".toByteArray(Charsets.ISO_8859_1) + 0 + op(3318) + 0 + op(21) + 0
        val meta = int(3) + ByteArray(12) + byteArrayOf(0, 0)
        val script = body + meta
        val out = DmmWorldLabels.replace(script, 0, DmmWorldLabels.FRIENDS_HEADER.mapKeys { it.key - 2 })
        val decoded = ProductionTabClientScriptPatchTool.decode(out)
        assertEquals(listOf(3, 0, 21), decoded.map { it.opcode })
        assertEquals("<img=4>DMM ", decoded[0].stringOperand)
        assertEquals(DmmWorldLabels.WORLD, decoded[1].intOperand)
    }

    @Test
    fun `account sub-tab hover script swaps the three fills like OSRS 3265`() {
        // ACCOUNT-MGMT-HOVER-1812: (left, middle, right, end sprite, middle sprite) -> IF_SETGRAPHIC 3x (sprite pushed first, like script 44)
        val decoded = ProductionTabClientScriptPatchTool.decode(AccountLogoutInterfaces.tabHoverScript())
        assertEquals(listOf(33, 33, 2105, 33, 33, 2105, 33, 33, 2105, 21), decoded.map { it.opcode })
        assertEquals(listOf(3, 0, 4, 1, 3, 2), decoded.filter { it.opcode == 33 }.map { it.intOperand })
        assertEquals(18216, BottomTabRowTool.sprite(6331))
        assertEquals(18217, BottomTabRowTool.sprite(6332))
        assertEquals(setOf(6329, 6330), AccountLogoutInterfaces.HOVER_SPRITES.keys)
        assertEquals(AccountLogoutInterfaces.FILL_SPRITES, AccountLogoutInterfaces.HOVER_SPRITES.keys)
        // the OSRS list (and so the sprites already in the cache) stays as it was
        assertEquals(24, BottomTabRowTool.OSRS_SPRITES.size)
    }

    private fun op(code: Int) = byteArrayOf((code ushr 8).toByte(), code.toByte())

    private fun int(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

    private operator fun ByteArray.plus(b: Int) = this + byteArrayOf(b.toByte())
}
