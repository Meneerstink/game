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

    @Test
    fun `a Mimic kill names the Mimic and not one of the two caskets`() {
        listOf("mimic_elite" to "The Mimic (elite)", "mimic_master" to "The Mimic (78)").forEach { (key, name) ->
            val source = DropSources.Source(key, name, 14402, intArrayOf(14402), 186, DropSources.Group.BOSSES, DropSources.Kind.MIMIC)
            assertEquals("The Mimic", KillCounts.killName(source))
        }
        val zulrah = DropSources.Source("zulrah", "Zulrah", 1, intArrayOf(1), 725, DropSources.Group.BOSSES, DropSources.Kind.NPC)
        assertEquals("Zulrah", KillCounts.killName(zulrah))
    }
}
