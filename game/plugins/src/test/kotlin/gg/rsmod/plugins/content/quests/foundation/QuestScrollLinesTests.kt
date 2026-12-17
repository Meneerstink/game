package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.plugins.content.quests.foundation.bracket.JunglePotion
import kotlin.test.Test
import kotlin.test.assertEquals

/** QUEST-BELONING-TEKST-1712/01: the quest-complete scroll shows the quest-point line once (OSRS), not twice. */
class QuestScrollLinesTests {
    @Test
    fun `Jungle Potion scroll shows 1 Quest Point once`() {
        val lines = FoundationRewards.scrollLines(JunglePotion.pointReward, JunglePotion.reward.lines)
        assertEquals(listOf("1 Quest Point", "775 Herblore XP"), lines)
    }

    @Test
    fun `plural quest-point line in the reward list is not repeated`() {
        assertEquals(
            listOf("3 Quest Points", "2,500 coins"),
            FoundationRewards.scrollLines(3, listOf("3 Quest Points", "2,500 coins")),
        )
    }

    @Test
    fun `reward lines without a quest-point line stay as they are`() {
        assertEquals(listOf("2 Quest Points", "A lamp"), FoundationRewards.scrollLines(2, listOf("A lamp")))
    }
}
