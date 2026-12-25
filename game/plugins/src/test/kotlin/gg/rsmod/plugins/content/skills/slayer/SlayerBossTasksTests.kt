package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.skills.slayer.data.slayerData
import io.mockk.*
import kotlin.test.*

class SlayerBossTasksTests {
    @Test fun `bosses occupy one weight twelve category rather than multiplying its probability by the pool size`() {
        val rows = slayerData.getAssignmentsForMaster(SlayerMaster.DURADEL)
        assertEquals(1, rows.count { it.assignment == SlayerAssignment.BOSS })
        assertEquals(12.0, rows.single { it.assignment == SlayerAssignment.BOSS }.weight)
        assertTrue(slayerData.getAssignmentsForMaster(SlayerMaster.CHAELDAR).none { it.assignment == SlayerAssignment.BOSS })
        assertEquals(3..36, SlayerBossTasks.tasks.single { it.assignment == SlayerAssignment.BARROWS_BROTHERS }.amount)
        assertEquals(3..35, SlayerBossTasks.tasks.single { it.assignment == SlayerAssignment.KING_BLACK_DRAGON }.amount)
    }

    @Test fun `closing quantity dialogue reserves the boss and a second request cannot reroll or debit it again`() {
        mockkObject(QuestStatus)
        try {
            N11Fixture().use { f ->
                every { f.player.combatLevel } returns 100
                every { QuestStatus.isCompleted(f.player, any<String>()) } returns true
                every { f.player.subtractSlayerPoints(any()) } answers { PointBalance.take(f.attrs, SLAYER_POINTS, firstArg()) }
                f.attrs[SLAYER_POINTS] = 100
                f.attrs[Krystilia.BOSSES] = true
                val boss = SlayerBossTasks.tasks.single { it.assignment == SlayerAssignment.KING_BLACK_DRAGON }
                f.attrs[SlayerPartners.PARTNER] = "recently accepted partner"
                assertFalse(SlayerBossTasks.reserve(f.player, SlayerMaster.DURADEL, boss, 60))
                assertEquals(100, f.attrs[SLAYER_POINTS])
                f.attrs.remove(SlayerPartners.PARTNER)
                assertTrue(SlayerBossTasks.reserve(f.player, SlayerMaster.DURADEL, boss, 60))
                assertEquals(40, f.attrs[SLAYER_POINTS])
                assertEquals(0, f.attrs[SLAYER_AMOUNT])
                assertTrue(f.attrs[SlayerBossTasks.PENDING] == true)
                assertFalse(SlayerBossTasks.reserve(f.player, SlayerMaster.DURADEL, boss, 60))
                assertFalse(SlayerBossTasks.finish(f.player, 2))
                assertFalse(SlayerBossTasks.finish(f.player, 36))
                assertTrue(SlayerBossTasks.finish(f.player, 35))
                assertFalse(SlayerBossTasks.finish(f.player, 3))
                assertEquals(35, f.attrs[SLAYER_AMOUNT])
                assertEquals(40, f.attrs[SLAYER_POINTS])
                assertNull(f.attrs[SlayerBossTasks.PENDING])
            }
        } finally { unmockkObject(QuestStatus) }
    }

    @Test fun `only Konar gives the Alchemical Hydra and the later bosses have their OSRS Slayer levels`() {
        assertEquals(1, SlayerBossTasks.tasks.single { it.assignment == SlayerAssignment.SARACHNIS }.level)
        N11Fixture().use { f ->
            f.attrs[Krystilia.BOSSES] = true
            every { f.player.skills.getMaxLevel(any()) } returns 99
            fun offered(master: SlayerMaster) = SlayerBossTasks.eligible(f.player, master).map { it.assignment }
            assertTrue(SlayerAssignment.ALCHEMICAL_HYDRA in offered(SlayerMaster.KONAR))
            assertFalse(SlayerAssignment.ALCHEMICAL_HYDRA in offered(SlayerMaster.DURADEL))
            assertTrue(SlayerAssignment.SARACHNIS in offered(SlayerMaster.DURADEL))
        }
    }
}
