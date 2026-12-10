package gg.rsmod.plugins.api.ext

import com.displee.cache.CacheLibrary
import gg.rsmod.game.model.World
import gg.rsmod.plugins.content.quests.tab.N108Ui
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * N499 (owner 2026-10-31): no chatbox options title runs over its swords. Measured with the production cache's q8_full glyph widths
 * (the title font of interfaces 228-238): the pet warning takes the wide sword pair, short titles keep the narrow one, and every
 * literal title in the plugins is listed with the pair it gets - none is wider than the 480 px title line itself.
 */
class OptionTitleSwordsTests {
    companion object {
        private val world: World by lazy {
            val w = mockk<World>(relaxed = true)
            every { w.filestore } returns CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            w
        }

        private fun width(text: String) = N108Ui.textWidth(world, OptionTitleSwords.FONT, text)

        private val TITLE = Regex("""options\((?:[^()]|\([^()]*\))*?title\s*=\s*"((?:[^"\\$]|\\.)*)"""", RegexOption.DOT_MATCHES_ALL)
    }

    @Test
    fun `the cache font measures the owner's pet title as in his screenshot`() {
        // bug-20261031-203321: "Your pet is carrying items. Pick it up?" spans 263 game px (515 screen px at 1.958) - q8_full says 265.
        assertEquals(265, width("Your pet is carrying items. Pick it up?"))
    }

    @Test
    fun `short titles keep the narrow swords, the pet warning takes the wide ones, longer ones none`() {
        assertEquals(OptionTitleSwords.Swords.NARROW, OptionTitleSwords.choose(228, width("Select an Option")))
        assertEquals(OptionTitleSwords.Swords.WIDE, OptionTitleSwords.choose(228, width("Warning: items stored in your pet!")))
        assertEquals(OptionTitleSwords.Swords.WIDE, OptionTitleSwords.choose(228, width("What would you like to talk about?")))
        assertEquals(OptionTitleSwords.Swords.NONE, OptionTitleSwords.choose(228, width("Revert the maul? The ornate handle will be destroyed.")))
        assertEquals(215, OptionTitleSwords.room(337))
        assertEquals(354, OptionTitleSwords.room(476))
        for (id in listOf(228, 230, 232, 234, 236, 238)) {
            assertEquals(OptionTitleSwords.Swords.NARROW, OptionTitleSwords.choose(id, 0), "interface $id")
            assertEquals(OptionTitleSwords.Swords.NONE, OptionTitleSwords.choose(id, 400), "interface $id")
        }
    }

    @Test
    fun `a title wider than the q8 line is drawn whole in p12 (Nigel 17-11), a fitting one keeps q8`() {
        val nigel = "Would you like to adjust earning combat experience or hitpoints experience?"
        assertTrue(width(nigel) > OptionTitleSwords.TITLE_WIDTH - 2 * OptionTitleSwords.MARGIN, "q8 measures it too wide")
        val font = OptionTitleSwords.titleFont(width(nigel)) { N108Ui.textWidth(world, it, nigel) }
        assertTrue(font != OptionTitleSwords.FONT, "a smaller font is chosen")
        assertTrue(N108Ui.textWidth(world, font, nigel) <= OptionTitleSwords.TITLE_WIDTH, "and the whole title fits")
        assertEquals(OptionTitleSwords.FONT, OptionTitleSwords.titleFont(width("Select an Option")) { N108Ui.textWidth(world, it, "Select an Option") })
    }

    @Test
    fun `class - every literal options title fits its title line and gets a sword pair it does not touch`() {
        val root = File("src/main/kotlin")
        val rows = mutableListOf<String>()
        val tooWide = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile && (it.name.endsWith(".kt") || it.name.endsWith(".kts")) }.forEach { file ->
            val text = file.readText()
            TITLE.findAll(text).forEach { m ->
                val title = m.groupValues[1].replace("\\\"", "\"")
                if (title.contains("<br>")) return@forEach
                val w = width(title)
                val swords = OptionTitleSwords.choose(228, w)
                if (swords != OptionTitleSwords.Swords.NARROW) rows += "$w px $swords  \"$title\"  (${file.name})"
                val font = OptionTitleSwords.titleFont(w) { N108Ui.textWidth(world, it, title) }
                val drawn = N108Ui.textWidth(world, font, title)
                if (drawn > OptionTitleSwords.TITLE_WIDTH) tooWide += "$drawn px in $font \"$title\" (${file.name})"
            }
        }
        println("[N499] titles that leave the narrow swords:\n" + rows.sorted().joinToString("\n"))
        // N503 D17 (2026-11-01): the "Warning: items stored in your pet!" question is gone - an upgraded pet keeps its items.
        assertTrue(tooWide.isEmpty(), "wider than the 480 px title line:\n" + tooWide.joinToString("\n"))
    }

    /**
     * INTERFACES-OSRS-GROOTTE 60: the client discards an options interface when it closes (InterfaceManager.closeSubInterface ->
     * discard), and with it the font the RspsUi hook gave its title. Two long questions in a row (both p12) must each send the font,
     * or the second one is drawn in the cache's q8 over its swords.
     */
    @Test
    fun `every opened options title sends its font again, also the same font as last time`() {
        val sent = mutableListOf<String>()
        val p = mockk<gg.rsmod.game.model.entity.Player>(relaxed = true)
        every { p.world } returns world
        every { p.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        // write has two vararg overloads (Message / Any): catch the Message one and read its arguments, flattened.
        every { p.write(*anyVararg<gg.rsmod.game.message.Message>()) } answers {
            invocation.args.flatMap { a -> if (a is Array<*>) a.toList() else listOf(a) }
                .filterIsInstance<gg.rsmod.game.message.impl.MessageGameMessage>().forEach { sent += it.message }
        }
        val nigel = "Would you like to adjust earning combat experience or hitpoints experience?"
        OptionTitleSwords.apply(p, 228, nigel)
        assertEquals(1, sent.count { "font|" in it }, "the first open sends the font: $sent")
        OptionTitleSwords.apply(p, 228, nigel)
        assertEquals(2, sent.count { "font|" in it }, "the second open (a fresh interface in the client) sends it again: $sent")
    }
}
