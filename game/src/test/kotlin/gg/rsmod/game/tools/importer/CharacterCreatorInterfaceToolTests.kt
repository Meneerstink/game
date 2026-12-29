package gg.rsmod.game.tools.importer

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

/** INTRO-NIEUW/26: the Account Management string patch ('View Inbox' -> 'Character customization') is exact and idempotent. */
class CharacterCreatorInterfaceToolTests {
    private fun bytes(vararg parts: Any): ByteArray =
        parts.fold(ByteArray(0)) { acc, p ->
            acc +
                when (p) {
                    is String -> p.toByteArray(Charsets.ISO_8859_1) + 0
                    is Int -> byteArrayOf(p.toByte())
                    else -> error(p)
                }
        }

    @Test
    fun `replaces the one string and keeps the bytes around it`() {
        val before = bytes(255, 4, "View Inbox", 7, 9)
        val after = CharacterCreatorInterfaceTool.replaceString(before, "View Inbox", "Character customization", "t")
        assertContentEquals(bytes(255, 4, "Character customization", 7, 9), after)
    }

    @Test
    fun `a second run changes nothing`() {
        val done = bytes(255, 4, "Character customization", 7)
        assertSame(done, CharacterCreatorInterfaceTool.replaceString(done, "View Inbox", "Character customization", "t"))
    }

    @Test
    fun `refuses when the old string is missing or twice`() {
        assertFailsWith<IllegalStateException> {
            CharacterCreatorInterfaceTool.replaceString(bytes(255, "Other"), "View Inbox", "Character customization", "t")
        }
        assertFailsWith<IllegalStateException> {
            CharacterCreatorInterfaceTool.replaceString(bytes(255, "View Inbox", "View Inbox"), "View Inbox", "Character customization", "t")
        }
    }

    /** INTRO-NIEUW/34: label 48 goes to two lines from the original AND from the earlier one-line patch. */
    @Test
    fun `the button label becomes two lines from either earlier text`() {
        val olds = listOf("View Inbox", "Character customization")
        val want = bytes(255, "Character<br>customization", 3)
        assertContentEquals(want, CharacterCreatorInterfaceTool.replaceString(bytes(255, "View Inbox", 3), olds, "Character<br>customization", "t"))
        assertContentEquals(want, CharacterCreatorInterfaceTool.replaceString(bytes(255, "Character customization", 3), olds, "Character<br>customization", "t"))
        assertSame(want, CharacterCreatorInterfaceTool.replaceString(want, olds, "Character<br>customization", "t"))
    }

    /** Owner 29-12-2026: the button on Account Management is called Customization, from every text it ever had. */
    @Test
    fun `the button is called Customization from every earlier text`() {
        for (component in listOf(44, 48)) {
            val (olds, new) = CharacterCreatorInterfaceTool.ACCOUNT_STRINGS.getValue(component)
            val want = bytes(255, "Customization", 3)
            olds.forEach { assertContentEquals(want, CharacterCreatorInterfaceTool.replaceString(bytes(255, it, 3), olds, new, "t")) }
            assertSame(want, CharacterCreatorInterfaceTool.replaceString(want, olds, new, "t"))
        }
    }

    /** INTRO-NIEUW/33: 1286:46/47 point from the envelope (9568 = 00 00 25 60) to the head icon (9923 = 00 00 26 c3). */
    @Test
    fun `swaps the envelope sprite for the head icon once`() {
        val before = byteArrayOf(-1, 5, 0, 0x16, 0, 0, 0x25, 0x60, 0, 0)
        val after = CharacterCreatorInterfaceTool.replaceSprite(before, 9568, 9923, "t")
        assertContentEquals(byteArrayOf(-1, 5, 0, 0x16, 0, 0, 0x26, 0xc3.toByte(), 0, 0), after)
        assertSame(after, CharacterCreatorInterfaceTool.replaceSprite(after, 9568, 9923, "t"))
        assertFailsWith<IllegalStateException> { CharacterCreatorInterfaceTool.replaceSprite(byteArrayOf(1, 2, 3, 4), 9568, 9923, "t") }
    }

    @Test
    fun `the head icon is a 22x22 sprite outside the creator range`() {
        kotlin.test.assertTrue(CharacterCreatorInterfaceTool.HEAD_ICON_SPRITE > CharacterCreatorInterfaceTool.SPRITE_LAST)
        val png = java.io.File(CharacterCreatorInterfaceTool.DEFAULT_DIR, "account_head_icon.png")
        if (png.exists()) {
            val img = javax.imageio.ImageIO.read(png)
            kotlin.test.assertEquals(22, img.width)
            kotlin.test.assertEquals(22, img.height)
            CharacterCreatorInterfaceTool.encodeExact(img) // <= 255 colours
        }
    }
}
