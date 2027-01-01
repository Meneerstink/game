package gg.rsmod.plugins.content.bosses

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.bosses.gorillas.DemonicGorillas
import gg.rsmod.plugins.content.bosses.zulrah.ZulrahShrine
import gg.rsmod.plugins.content.quests.QuestStatus
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** BAAS-QUEST-EISEN-0101 (owner 1-1-2027 "ja"): Zulrah and the Demonic gorillas ask the quest OSRS asks. */
class BossQuestTests {
    @Test
    fun `each boss asks for its own quest`() {
        val player = mockk<Player>(relaxed = true)
        mockkObject(QuestStatus)
        try {
            every { QuestStatus.isCompleted(player, any<String>()) } returns false
            assertFalse(ZulrahShrine.mayTravel(player))
            assertFalse(DemonicGorillas.mayEnter(player))
            every { QuestStatus.isCompleted(player, "Regicide") } returns true
            assertTrue(ZulrahShrine.mayTravel(player))
            assertFalse(DemonicGorillas.mayEnter(player))
            every { QuestStatus.isCompleted(player, "Monkey Madness II") } returns true
            assertTrue(DemonicGorillas.mayEnter(player))
        } finally {
            unmockkObject(QuestStatus)
        }
    }
}
