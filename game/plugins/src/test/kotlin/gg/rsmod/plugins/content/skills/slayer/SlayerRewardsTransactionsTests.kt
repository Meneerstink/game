package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import io.mockk.*
import kotlin.test.*

class SlayerRewardsTransactionsTests {
    private fun fixture(points: Int = 0) = N11Fixture().also { f ->
        f.attrs[SLAYER_POINTS] = points
        every { f.player.getSlayerPointsCount() } answers { PointBalance.of(f.attrs, SLAYER_POINTS) }
        every { f.player.subtractSlayerPoints(any()) } answers { PointBalance.take(f.attrs, SLAYER_POINTS, firstArg()) }
        every { f.player.addSlayerPoints(any()) } answers { PointBalance.add(f.attrs, SLAYER_POINTS, firstArg()) }
    }

    @Test fun `bulk monsters without an explicit Slayer XP override still award their hitpoint XP`() {
        val n = mockk<Npc>(relaxed = true)
        every { n.attr } returns AttributeMap()
        every { n.combatDef } returns NpcCombatDef.DEFAULT.copy(lifepoints = 300, slayerXp = 0.0, xpMultiplier = 1.0)
        assertEquals(30.0, SlayerXp.forKill(n))
        every { n.combatDef } returns NpcCombatDef.DEFAULT.copy(lifepoints = 300, slayerXp = 45.0, xpMultiplier = 1.0)
        assertEquals(45.0, SlayerXp.forKill(n))
    }

    @Test fun `an Unlock box in the OSRS window charges once and a second confirm charges nothing (INTERFACES-OSRS-GROOTTE 42)`() {
        fixture(200).use { f ->
            val t = gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool
            val ui = gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi
            val index = t.UNLOCKS.indexOfFirst { it.name == "Gargoyle Smasher" }
            val box = t.UNLOCK_FIRST_BOX + index * t.BOX_STRIDE + t.PART_UNLOCK_OP
            ui.button(f.player, box, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertEquals(80, f.attrs[SLAYER_POINTS])
            assertTrue(ui.unlocked(f.player, t.UNLOCKS[index]))
            ui.button(f.player, box, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertEquals(80, f.attrs[SLAYER_POINTS])
        }
    }

    private fun withQuestPoints(qp: Int, block: () -> Unit) {
        mockkObject(QuestStatus, gg.rsmod.plugins.content.diaries.Diaries)
        try {
            every { QuestStatus.points(any()) } returns qp
            every { gg.rsmod.plugins.content.diaries.Diaries.hasClaimed(any(), any(), any()) } returns false
            block()
        } finally { unmockkObject(QuestStatus, gg.rsmod.plugins.content.diaries.Diaries) }
    }

    @Test fun `the Tasks tab cancels the current task once for 30 points (INTERFACES-OSRS-GROOTTE 26)`() = withQuestPoints(0) {
        fixture(100).use { f ->
            val t = gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool
            val ui = gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.HILL_GIANT.identifier
            f.attrs[SLAYER_AMOUNT] = 42
            f.attrs[SLAYER_MASTER] = SlayerMaster.TURAEL.id
            ui.button(f.player, t.TASKS_FIRST + t.T_CANCEL + 2, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertEquals(70, f.attrs[SLAYER_POINTS])
            assertNull(f.attrs[SLAYER_AMOUNT])
            // No task: the Cancel overlay opens nothing, so a confirm charges nothing.
            ui.button(f.player, t.TASKS_FIRST + t.T_CANCEL + 2, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertEquals(70, f.attrs[SLAYER_POINTS])
        }
    }

    @Test fun `Block in the Tasks tab pays the master's price and Unblock frees exactly that slot`() = withQuestPoints(100) {
        fixture(100).use { f ->
            val t = gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool
            val ui = gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.BEAR.identifier
            f.attrs[SLAYER_AMOUNT] = 10
            f.attrs[SLAYER_MASTER] = SlayerMaster.TURAEL.id
            ui.button(f.player, t.TASKS_FIRST + t.T_BLOCK + 2, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertEquals(60, f.attrs[SLAYER_POINTS])
            assertEquals(listOf("Bears"), SlayerBlocks.tasks(f.player, SlayerMaster.TURAEL.id))
            assertNull(f.attrs[SLAYER_ASSIGNMENT])
            // A stale row (the block is gone) unblocks nothing; the real row unblocks once, without a refund.
            assertFalse(SlayerBlocks.unblock(f.player, 0, "Spiders"))
            ui.button(f.player, t.TASKS_FIRST + t.T_ROW_FIRST + 4, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertTrue(SlayerBlocks.tasks(f.player, SlayerMaster.TURAEL.id).isEmpty())
            assertEquals(60, f.attrs[SLAYER_POINTS])
        }
    }

    @Test fun `block slots follow OSRS - six quest point slots then the diary slot 7`() = withQuestPoints(400) {
        fixture(0).use { f ->
            val ui = gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi
            assertEquals(6, SlayerBlocks.questSlots(f.player))
            assertEquals(6, SlayerBlocks.slots(f.player))
            assertEquals(listOf(0, 1, 6), ui.blockRows(2, true, 3))
            assertEquals(listOf(0, 1, 2), ui.blockRows(2, false, 3))
            assertEquals((0 until 7).toList(), ui.blockRows(6, true, 9))
        }
    }

    @Test fun `Store and Unstore in the Tasks tab need Task Storage and swap the tasks`() = withQuestPoints(0) {
        fixture(50).use { f ->
            val t = gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool
            val ui = gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.HILL_GIANT.identifier
            f.attrs[SLAYER_AMOUNT] = 44
            f.attrs[SLAYER_MASTER] = SlayerMaster.VANNAKA.id
            ui.button(f.player, t.TASKS_FIRST + t.T_STORE + 2, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertEquals(44, f.attrs[SLAYER_AMOUNT])
            f.attrs[SlayerTaskTable.unlockKey("Task Storage")] = true
            ui.button(f.player, t.TASKS_FIRST + t.T_STORE + 2, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertNull(f.attrs[SLAYER_AMOUNT])
            assertEquals(SlayerAssignment.HILL_GIANT.identifier to 44, SlayerStorage.stored(f.player))
            ui.button(f.player, t.TASKS_FIRST + t.T_STORE + 3, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertEquals(44, f.attrs[SLAYER_AMOUNT])
            assertNull(SlayerStorage.stored(f.player))
            assertEquals(50, f.attrs[SLAYER_POINTS])
        }
    }

    @Test fun `Extend everything in the window pays the catalogue price for the remaining extensions`() {
        fixture(10_000).use { f ->
            val t = gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool
            val ui = gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi
            val price = SlayerRewards.remainingCost(f.player)
            ui.button(f.player, t.EXTEND_BAR, 1)
            ui.button(f.player, t.CONFIRM_OPS_FIRST, 1)
            assertEquals(10_000 - price, f.attrs[SLAYER_POINTS])
            assertTrue(t.EXTENDS.all { ui.extended(f.player, it) })
        }
    }

    @Test fun `a full inventory buys nothing and loses no points`() {
        fixture(100).use { f ->
            repeat(28) { f.inventory.add(100000 + it, 1) }
            gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi.button(f.player,
                gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool.BUY_FIRST, 2)
            assertEquals(100, f.attrs[SLAYER_POINTS])
            assertEquals(0, f.inventory.getItemCount(gg.rsmod.plugins.api.cfg.Items.RING_OF_SLAYING_8))
            assertEquals(0, f.inventory.freeSlotCount)
        }
    }

    @Test fun `a banked rune pouch prevents buying another even with sufficient points`() {
        fixture(1000).use { f ->
            f.bank.add(gg.rsmod.plugins.api.cfg.Items.RUNE_POUCH, 1)
            gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi.button(f.player,
                gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool.BUY_FIRST + 6, 2)
            assertEquals(1000, f.attrs[SLAYER_POINTS])
            assertEquals(0, f.inventory.getItemCount(gg.rsmod.plugins.api.cfg.Items.RUNE_POUCH))
            assertEquals(1, f.bank.getItemCount(gg.rsmod.plugins.api.cfg.Items.RUNE_POUCH))
        }
    }

    @Test fun `normal point milestones and the first four completions use the correct master's rate`() {
        val expected = mapOf(1 to 0, 4 to 0, 5 to 8, 10 to 40, 50 to 120, 100 to 200, 250 to 280, 500 to 280, 1000 to 400)
        expected.forEach { (streak, points) -> assertEquals(points, SlayerMaster.VANNAKA.pointsAt(streak)) }
        assertEquals(0, SlayerMaster.TURAEL.pointsAt(1000))
        assertEquals(0, SlayerMaster.SPRIA.pointsAt(1000))
        assertEquals(6, SlayerMaster.MAZCHNA.pointsAt(5))
        assertEquals(750, SlayerMaster.DURADEL.pointsAt(1000))
    }

    @Test fun `a final task kill awards points once using the assigning master and ignores a wrong monster`() {
        fixture().use { f ->
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.HILL_GIANT.identifier
            f.attrs[SLAYER_AMOUNT] = 1
            f.attrs[SLAYER_MASTER] = SlayerMaster.VANNAKA.id
            f.attrs[SlayerBlocks.REWARD_MASTER] = SlayerMaster.DURADEL.id
            f.attrs[CONSECUTIVE_SLAYER_TASKS] = 9
            val n = mockk<Npc>(relaxed = true)
            every { n.attr } returns AttributeMap()
            every { n.def } returns NpcDef(1).apply { name = "Cow" }
            every { n.combatDef } returns NpcCombatDef.DEFAULT.copy(slayerXp = 35.0)
            f.player.handleDecrease(n)
            assertEquals(1, f.attrs[SLAYER_AMOUNT])
            every { n.def } returns NpcDef(1).apply { name = "Hill giant" }
            f.player.handleDecrease(n)
            f.player.handleDecrease(n)
            assertEquals(10, f.attrs[CONSECUTIVE_SLAYER_TASKS])
            assertEquals(40, f.attrs[SLAYER_POINTS])
            assertNull(f.attrs[SLAYER_ASSIGNMENT])
            verify(exactly = 1) { f.player.addSlayerPoints(40) }
        }
    }

    @Test fun `insufficient points and double cancel preserve the task or balance`() {
        fixture(29).use { f ->
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.HILL_GIANT.identifier
            f.attrs[SLAYER_AMOUNT] = 42
            assertFalse(SlayerTasks.cancel(f.player))
            assertEquals(42, f.attrs[SLAYER_AMOUNT])
            assertEquals(29, f.attrs[SLAYER_POINTS])
            f.attrs[SLAYER_POINTS] = 30
            assertTrue(SlayerTasks.cancel(f.player))
            assertFalse(SlayerTasks.cancel(f.player))
            assertEquals(0, f.attrs[SLAYER_POINTS])
            assertNull(f.attrs[SLAYER_AMOUNT])
        }
    }

    @Test fun `unlock and extend cannot debit twice or charge an unaffordable purchase`() {
        fixture(399).use { f ->
            val helmet = SlayerRewards.unlocks.single { it.name == "Malevolent Masquerade" }
            assertFalse(SlayerRewards.unlock(f.player, helmet))
            assertFalse(f.attrs.has(SLAYER_HELM_CREATION))
            assertEquals(399, f.attrs[SLAYER_POINTS])
            f.attrs[SLAYER_POINTS] = 500
            assertTrue(SlayerRewards.unlock(f.player, helmet))
            assertFalse(SlayerRewards.unlock(f.player, helmet))
            assertEquals(100, f.attrs[SLAYER_POINTS])
            val extension = SlayerRewards.extensions.single { it.assignment == SlayerAssignment.ANKOU }
            assertTrue(SlayerRewards.extend(f.player, extension))
            assertFalse(SlayerRewards.extend(f.player, extension))
            assertEquals(0, f.attrs[SLAYER_POINTS])
            assertTrue(SlayerRewards.disableExtension(f.player, extension))
            assertFalse(SlayerRewards.extend(f.player, extension))
        }
    }

    @Test fun `per-master block lists use quest slots and old global blocks are refunded only once`() {
        mockkObject(QuestStatus)
        try {
            fixture(0).use { f ->
                every { QuestStatus.points(f.player) } returns 100
                f.attrs[BLOCKED_TASKS] = mutableListOf("Bears", "Bears", "Spiders")
                SlayerBlocks.migrate(f.player)
                SlayerBlocks.migrate(f.player)
                assertEquals(200, f.attrs[SLAYER_POINTS])
                f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.BEAR.identifier
                f.attrs[SLAYER_AMOUNT] = 10
                f.attrs[SLAYER_MASTER] = SlayerMaster.TURAEL.id
                assertFalse(SlayerBlocks.blockCurrent(f.player, SlayerMaster.VANNAKA.id))
                assertTrue(SlayerBlocks.blockCurrent(f.player, SlayerMaster.TURAEL.id))
                assertEquals(160, f.attrs[SLAYER_POINTS])
                assertEquals(listOf("Bears"), SlayerBlocks.tasks(f.player, SlayerMaster.SPRIA.id))
                assertTrue(SlayerBlocks.tasks(f.player, SlayerMaster.VANNAKA.id).isEmpty())
                assertFalse(SlayerBlocks.blockCurrent(f.player, SlayerMaster.TURAEL.id))
            }
        } finally { unmockkObject(QuestStatus) }
    }

    @Test fun `storage swaps preserve remaining kills and Wilderness identity without changing either streak or points`() {
        fixture(123).use { f ->
            f.attrs[SlayerTaskTable.unlockKey("Task Storage")] = true
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.REVENANT.identifier
            f.attrs[SLAYER_AMOUNT] = 17
            f.attrs[SLAYER_MASTER] = 15081
            f.attrs[Krystilia.TASK] = true
            f.attrs[Krystilia.STREAK] = 9
            f.attrs[CONSECUTIVE_SLAYER_TASKS] = 23
            assertTrue(SlayerStorage.store(f.player))
            assertFalse(SlayerStorage.store(f.player))
            assertNull(f.attrs[SLAYER_ASSIGNMENT])
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.HILL_GIANT.identifier
            f.attrs[SLAYER_AMOUNT] = 44
            f.attrs[SLAYER_MASTER] = SlayerMaster.VANNAKA.id
            assertTrue(SlayerStorage.retrieve(f.player))
            assertEquals(17, f.attrs[SLAYER_AMOUNT])
            assertTrue(Krystilia.active(f.player))
            assertTrue(SlayerStorage.retrieve(f.player))
            assertEquals(44, f.attrs[SLAYER_AMOUNT])
            assertFalse(Krystilia.active(f.player))
            assertEquals(123, f.attrs[SLAYER_POINTS])
            assertEquals(9, f.attrs[Krystilia.STREAK])
            assertEquals(23, f.attrs[CONSECUTIVE_SLAYER_TASKS])
        }
    }
}
