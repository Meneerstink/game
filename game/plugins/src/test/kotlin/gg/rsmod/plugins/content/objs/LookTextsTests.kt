package gg.rsmod.plugins.content.objs

import gg.rsmod.plugins.content.objs.looks.LookTexts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** SNELPLAN-3112 R2: the table of look, search, read and inspect texts (sources named per entry in LookTexts.kt). */
class LookTextsTests {
    @Test
    fun `no object option has two answers`() {
        val keys = LookTexts.texts.flatMap { e -> e.ids.map { it to e.option } }
        assertEquals(keys.size, keys.toSet().size)
        val nothing = LookTexts.nothing.flatMap { it.second.toList() }
        assertEquals(nothing.size, nothing.toSet().size)
        // An object with its own search text, or a haystack, does not also "find nothing".
        val searched = keys.filter { it.second == "search" }.map { it.first }.toSet() + LookTexts.haystacks.toSet()
        assertTrue(nothing.none { it in searched }, nothing.filter { it in searched }.toString())
    }

    @Test
    fun `every line has a kind and a text without wiki markup`() {
        LookTexts.texts.forEach { e ->
            assertTrue(e.ids.isNotEmpty() && e.lines.isNotEmpty(), e.option)
            e.lines.forEach { line ->
                assertTrue(line.length > 4 && line[1] == ':' && line[0] in "mbpo", line)
                assertTrue(listOf("{", "}", "|", "[[", "''").none { it in line }, line)
                // The message box holds five lines of 62 characters.
                if (line[0] == 'b') assertTrue(line.length <= 302, line)
            }
        }
    }

    @Test
    fun `a click finds its text and only for its own option`() {
        val orrery = assertNotNull(LookTexts.find(25401, "view"))
        assertEquals(listOf("o:Oooooh, bizarre!"), orrery.lines)
        assertNull(LookTexts.find(25401, "search"))
        assertEquals("tapestry", LookTexts.nothingNoun(44214))
        assertTrue(16708 in LookTexts.mirrors)
        assertTrue(300 in LookTexts.haystacks)
        assertTrue(2711 in LookTexts.trapStairs && 4543 in LookTexts.strangeWalls)
    }

    @Test
    fun `a gravestone of Fenkenstrain names who lies there`() {
        assertTrue(5168 in LookTexts.gravestones)
        assertEquals("Ed Lestwit", LookTexts.graveNames[3608 to 3491])
    }

    @Test
    fun `each stone tablet of Underground Pass has its own poem`() {
        val poems = (3295..3299).map { assertNotNull(LookTexts.find(it, "read")).lines.drop(2).joinToString(" ") }
        assertEquals(5, poems.toSet().size)
        assertTrue(poems.first().startsWith("b:All those who thirst for knowledge"))
    }
}
