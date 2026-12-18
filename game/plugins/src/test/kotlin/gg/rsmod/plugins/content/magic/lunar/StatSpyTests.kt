package gg.rsmod.plugins.content.magic.lunar

import gg.rsmod.plugins.api.Skills
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** STAT-SPY-CHATBOX-1812: Stat Spy opens the cache window 523 like Darkan instead of a chat line. */
class StatSpyTests {
    private val src = File("src/main/kotlin/gg/rsmod/plugins/content/magic/lunar/lunar_spells.plugin.kts").readText()

    @Test
    fun `all 25 skills in Darkan's row order, level at 1 + i times 4`() {
        assertEquals(25, StatSpy.ORDER.toSet().size)
        assertEquals(Skills.ATTACK, StatSpy.ORDER.first())
        assertEquals(Skills.DUNGEONEERING, StatSpy.ORDER.last())
        assertEquals(1, StatSpy.levelComponent(0))
        assertEquals(97, StatSpy.levelComponent(24)) // last row ends at 98, below Darkan's name text 103
    }

    @Test
    fun `the spell opens the window and no longer prints the stats in the chatbox`() {
        val spy = src.substringAfter("SpellbookData.STAT_SPY.component)").substringBefore("on_timer(StatSpy.WATCH)")
        assertTrue("StatSpy.open(player, target)" in spy)
        assertFalse("combat stats:" in spy)
        assertTrue("on_button(StatSpy.INTERFACE, StatSpy.CLOSE)" in spy)
    }
}
