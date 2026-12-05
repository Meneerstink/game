package gg.rsmod.plugins.content.quests.tab

import kotlin.test.Test
import kotlin.test.assertEquals

/** CLUE/03: 'Your The Mimic (elite) kill count' - OSRS drops the leading "The". */
class KillCountMessageTests {
    @Test
    fun `a boss named The X reads Your X kill count`() {
        assertEquals("Your Mimic (elite) kill count is: <col=ff0000>1</col>.", KillCounts.bossMessage("The Mimic (elite)", 1))
        assertEquals("Your Zulrah kill count is: <col=ff0000>1,234</col>.", KillCounts.bossMessage("Zulrah", 1234))
    }
}
