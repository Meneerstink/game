package gg.rsmod.plugins.content.quests

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems
import gg.rsmod.plugins.content.quests.foundation.MonkeyMadnessII
import gg.rsmod.plugins.content.quests.foundation.bracket.ATailOfTwoCats
import gg.rsmod.plugins.content.quests.impl.TheRestlessGhost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Hercontrole stap 6 QUESTS (N1 18-12): quest XP next to RuneLite quest-helper (OSRS) - work/hercontrole/n1kaart/questxpcmp.py.
 * 44 foundation quests equal; the one real difference was The Restless Ghost (RS3 125 XP + five ancient bones).
 */
class QuestRewardsOsrsTests {
    @Test
    fun `The Restless Ghost gives the OSRS 1,125 Prayer XP and no ancient bones`() {
        assertEquals(1125.0, TheRestlessGhost.REWARD_PRAYER_XP, 0.0)
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/quests/impl/TheRestlessGhost.kt").readText()
        assertFalse("no ancient bones in the reward", src.contains("Items.ANCIENT_BONES"))
        assertFalse(src.contains("Skills.PRAYER, 125.0"))
    }

    @Test
    fun `A Tail of Two Cats gives the Doctor's hat, Nurse hat and Mouse toy`() {
        val items = ATailOfTwoCats.reward.items.map { it.first }
        assertTrue(items.toString(), items.containsAll(listOf(Items.DOCTORS_HAT, Items.NURSE_HAT, Items.MOUSE_TOY)))
    }

    @Test
    fun `Monkey Madness II gives the Royal seed pod`() {
        assertTrue(MonkeyMadnessII.reward.items.any { it.first == DmmItems.ROYAL_SEED_POD && it.second == 1 })
    }

    @Test
    fun `QUEST-BELONING-TEKST-1712 a reward line wider than the 213 px slot wraps over two slots`() {
        val width: (String) -> Int = { it.length * 6 } // p12 averages about 6 px a character
        val lines = wrapQuestFinishLines(listOf("1 Quest Point", "6,625 Strength XP", "Thormac can enchant battlestaves for 40,000 coins"), width)
        assertEquals(listOf("1 Quest Point", "6,625 Strength XP", "Thormac can enchant battlestaves", "for 40,000 coins"), lines)
        assertTrue(lines.all { width(it) <= QUEST_FINISH_LINE_WIDTH })
        assertEquals(listOf("Short line"), wrapQuestFinishLines(listOf("Short line"), width))
    }
}
