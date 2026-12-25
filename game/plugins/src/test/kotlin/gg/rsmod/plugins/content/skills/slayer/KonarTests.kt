package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import gg.rsmod.plugins.content.skills.slayer.data.slayerData
import io.mockk.*
import kotlin.test.*

/** OSRS-GEBIED-WERKING-2412: Konar quo Maten, her locations, the Brimstone key and chest (OSRS Wiki 25-12-2026). */
class KonarTests {
    @AfterTest fun clean() { Konar.present.clear(); unmockkAll() }

    private fun npc(name: String, tile: Tile) = mockk<Npc>().also {
        every { it.id } returns 1
        every { it.def } returns NpcDef(1).apply { this.name = name }
        every { it.combatDef } returns NpcCombatDef.DEFAULT
        every { it.tile } returns tile
        every { it.owner } returns null
    }

    private fun task(a: SlayerAssignment) = slayerData.getAssignmentsForMaster(SlayerMaster.KONAR).single { it.assignment == a }

    @Test fun `every task of the table has at least one location and her numbers`() {
        val rows = slayerData.getAssignmentsForMaster(SlayerMaster.KONAR)
        assertEquals(Konar.LOCATIONS.keys, rows.map { it.assignment }.toSet() - SlayerAssignment.BOSS)
        assertEquals(rows.size, rows.map { it.assignment }.distinct().size)
        assertEquals(120..170, task(SlayerAssignment.HELLHOUNDS).amount)
        assertEquals(15.0, task(SlayerAssignment.METAL_DRAGONS).weight)
        assertEquals(8.0, task(SlayerAssignment.BOSS).weight)
        assertEquals(12.0, slayerData.getAssignmentsForMaster(SlayerMaster.DURADEL).single { it.assignment == SlayerAssignment.BOSS }.weight)
        assertEquals(listOf(0, 18, 90, 270, 450, 630, 900), listOf(4, 5, 10, 50, 100, 250, 1000).map { SlayerMaster.KONAR.pointsAt(it) })
        assertEquals(80, SlayerBlocks.cost(SlayerMaster.KONAR.id))
    }

    @Test fun `a hydra counts next to the alchemical hydra`() {
        assertTrue(SlayerTaskTable.matches(SlayerAssignment.HYDRAS, npc("Hydra", Tile(1312, 10240))))
        assertTrue(SlayerTaskTable.matches(SlayerAssignment.HYDRAS, npc("Alchemical Hydra", Tile(1312, 10240))))
    }

    @Test fun `only kills in the rolled location count and another master forgets the location`() {
        mockkObject(QuestStatus)
        N11Fixture().use { f ->
            every { QuestStatus.isCompleted(any(), any<String>()) } returns true
            every { f.player.combatLevel } returns 110
            every { f.world.random(any<Int>()) } returns 1
            Konar.present[SlayerAssignment.HELLHOUNDS] = listOf(Konar.Area.KARUULM, Konar.Area.TAVERLEY)
            assertTrue(SlayerTasks.assign(f.player, SlayerMaster.KONAR, task(SlayerAssignment.HELLHOUNDS), 130))
            assertEquals(Konar.Area.TAVERLEY, Konar.area(f.player))
            assertTrue(SlayerTaskTable.matches(f.player, npc("Hellhound", Tile(2860, 9840))))
            assertFalse(SlayerTaskTable.matches(f.player, npc("Hellhound", Tile(1320, 10200))))
            assertFalse(SlayerTaskTable.matches(f.player, npc("Hill Giant", Tile(2860, 9840))))
            assertEquals("You're currently assigned to bring balance to hellhounds in Taverley Dungeon; you have 130 more to go.", Konar.summary(f.player))
            f.player.removeSlayerAssignment()
            assertNull(f.attrs[Konar.AREA])

            val duradel = slayerData.getAssignmentsForMaster(SlayerMaster.DURADEL).single { it.assignment == SlayerAssignment.HELLHOUNDS }
            assertTrue(SlayerTasks.assign(f.player, SlayerMaster.DURADEL, duradel, 130))
            assertNull(Konar.area(f.player))
            assertTrue(SlayerTaskTable.matches(f.player, npc("Hellhound", Tile(1320, 10200))))
        }
    }

    @Test fun `a monster without a location in this world or behind a quest is no task`() {
        mockkObject(QuestStatus)
        N11Fixture().use { f ->
            every { QuestStatus.isCompleted(any(), any<String>()) } returns false
            every { f.player.combatLevel } returns 110
            Konar.present[SlayerAssignment.KURASK] = emptyList()
            Konar.present[SlayerAssignment.FIRE_GIANT] = listOf(Konar.Area.WATERFALL)
            assertFalse(SlayerTasks.assign(f.player, SlayerMaster.KONAR, task(SlayerAssignment.KURASK), 130))
            assertFalse(SlayerTasks.assign(f.player, SlayerMaster.KONAR, task(SlayerAssignment.FIRE_GIANT), 130))
            assertNull(f.attrs[SLAYER_ASSIGNMENT])
            every { QuestStatus.isCompleted(any(), "Waterfall Quest") } returns true
            assertTrue(SlayerTasks.assign(f.player, SlayerMaster.KONAR, task(SlayerAssignment.FIRE_GIANT), 130))
        }
    }

    @Test fun `the brimstone key rate follows the combat level`() {
        assertEquals(2060, BrimstoneChest.denominator(1, false)) // 100 + floor(99 x 99 / 5)
        assertEquals(100, BrimstoneChest.denominator(100, false))
        assertEquals(51, BrimstoneChest.denominator(349, false))
        assertEquals(50, BrimstoneChest.denominator(350, false))
        assertEquals(50, BrimstoneChest.denominator(900, false))
        assertEquals(83, BrimstoneChest.denominator(100, true))
    }

    @Test fun `the chest rolls a unique in one of a hundred and else a table out of sixty`() {
        assertEquals(60, BrimstoneChest.TABLE.sumOf { it.weight })
        val uniques = (0..999).mapNotNull { BrimstoneChest.unique(it) }
        assertEquals(5, uniques.count { it == BrimstoneChest.BROKEN_HASTA })
        assertEquals(5, uniques.toSet().minus(BrimstoneChest.BROKEN_HASTA).size)
        assertEquals(10, uniques.size)
        assertEquals(160..500, BrimstoneChest.amount(null))
    }
}
