package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import gg.rsmod.plugins.content.skills.slayer.data.slayerData
import io.mockk.*
import kotlin.test.*

class SlayerTaskTableTests {
    @Test fun `early and endgame amounts and relative weights follow the pinned Wiki tables`() {
        val turael = slayerData.getAssignmentsForMaster(SlayerMaster.TURAEL)
        assertEquals(24, turael.size)
        assertEquals(15..30, turael.single { it.assignment == SlayerAssignment.BANSHEE }.amount)
        assertEquals(8.0, turael.single { it.assignment == SlayerAssignment.BANSHEE }.weight)
        assertEquals(7.0, turael.single { it.assignment == SlayerAssignment.BAT }.weight)
        assertEquals(10..20, turael.single { it.assignment == SlayerAssignment.BEAR }.amount)
        val duradel = slayerData.getAssignmentsForMaster(SlayerMaster.DURADEL)
        val abbies = duradel.single { it.assignment == SlayerAssignment.ABYSSAL_DEMON }
        assertEquals(130..200, abbies.amount)
        assertEquals(12.0, abbies.weight)
        assertEquals(200..250, abbies.extendedAmount)
        assertEquals(duradel, slayerData.getAssignmentsForMaster(SlayerMaster.KURADAL))
        assertEquals(duradel, slayerData.getAssignmentsForMaster(SlayerMaster.LAPALOK))
        assertTrue(slayerData.getAssignmentsForMaster(SlayerMaster.CHAELDAR).size > 20)
    }

    @Test fun `Sumona hands out the Nieve table with cave kraken, metal dragons and the boss category`() {
        val sumona = slayerData.getAssignmentsForMaster(SlayerMaster.SUMONA)
        assertEquals(100..120, sumona.single { it.assignment == SlayerAssignment.CAVE_KRAKEN }.amount)
        assertEquals(30..40, sumona.single { it.assignment == SlayerAssignment.METAL_DRAGONS }.amount)
        assertTrue(sumona.any { it.assignment == SlayerAssignment.SMOKE_DEVILS })
        assertTrue(sumona.any { it.assignment == SlayerAssignment.BOSS })
        assertTrue(SlayerMaster.SUMONA in SlayerTaskTable.BOSS_MASTERS)
    }

    @Test fun `a bulk definition and exact alternatives count without assigning an unrelated dragon`() {
        fun npc(name: String) = mockk<Npc>().also {
            every { it.id } returns 1
            every { it.def } returns NpcDef(1).apply { this.name = name }
            every { it.combatDef } returns NpcCombatDef.DEFAULT
        }
        assertTrue(SlayerTaskTable.matches(SlayerAssignment.BIRD, npc("Chicken")))
        assertTrue(SlayerTaskTable.matches(SlayerAssignment.BLACK_DRAGON, npc("King Black Dragon")))
        assertFalse(SlayerTaskTable.matches(SlayerAssignment.BLACK_DRAGON, npc("Lava dragon")))
        assertFalse(SlayerTaskTable.matches(SlayerAssignment.BLACK_DRAGON, npc("Revenant dragon")))
        assertFalse(SlayerTaskTable.matches(SlayerAssignment.BIRD, npc("Chicken pet")))
        assertTrue(SlayerTaskTable.matches(SlayerAssignment.JELLY, npc("Jelly")))
        assertTrue(SlayerTaskTable.matches(SlayerAssignment.TZHAAR, npc("TzHaar-Ket")))
    }

    /** Every row: the "Slayer category" of the monster's OSRS Wiki infobox (the lists had the common monsters only). */
    @Test fun `the less common monsters of the Wiki categories count for the task`() {
        val expected = mapOf(
            SlayerAssignment.TROLLS to listOf("thrower troll", "troll spectator", "stick", "twig", "berry"),
            SlayerAssignment.SCORPION to listOf("grave scorpion", "scorpia's offspring"),
            SlayerAssignment.BIRD to listOf("penguin", "oomlie bird"),
            SlayerAssignment.OGRES to listOf("zogre", "skogre", "city guard"),
            SlayerAssignment.SKELETON to listOf("giant skeleton", "undead one"),
            SlayerAssignment.ZOMBIE to listOf("undead druid", "sorebones", "skogre"),
            SlayerAssignment.GHOST to listOf("revenant imp", "revenant dragon", "revenant maledictus"),
            SlayerAssignment.VAMPYRES to listOf("vampyre juvenile"),
            SlayerAssignment.DOG to listOf("shadow hound"),
            SlayerAssignment.GREATER_DEMON to listOf("tormented demon"),
        )
        for ((task, names) in expected) assertEquals(emptyList(), names - SlayerTaskTable.variants.getValue(task), task.name)
        assertFalse("callisto" in SlayerTaskTable.variants.getValue(SlayerAssignment.SPIDER)) // a bear
        assertTrue("callisto" in SlayerTaskTable.variants.getValue(SlayerAssignment.BEAR))
    }

    @Test fun `assignment commit rejects second request and preserves the first count and points`() {
        N11Fixture().use { f ->
            every { f.player.combatLevel } returns 50
            val task = slayerData.getAssignmentsForMaster(SlayerMaster.TURAEL).single { it.assignment == SlayerAssignment.BIRD }
            assertTrue(SlayerTasks.assign(f.player, SlayerMaster.TURAEL, task, 15))
            assertFalse(SlayerTasks.assign(f.player, SlayerMaster.TURAEL, task, 30, 60))
            assertEquals(15, f.attrs[SLAYER_AMOUNT])
            assertEquals(SlayerMaster.TURAEL.id, f.attrs[SLAYER_MASTER])
            assertFalse(f.attrs.has(SLAYER_POINTS))
        }
    }

    @Test fun `extensions apply to the next ordinary assignment and low levels or blocks reject it`() {
        N11Fixture().use { f ->
            every { f.player.combatLevel } returns 100
            val task = slayerData.getAssignmentsForMaster(SlayerMaster.VANNAKA).single { it.assignment == SlayerAssignment.ANKOU }
            assertEquals(25..35, SlayerTaskTable.amount(f.player, task, SlayerMaster.VANNAKA))
            f.attrs[Krystilia.EXTENDED] = mutableListOf(task.assignment.identifier)
            assertEquals(91..150, SlayerTaskTable.amount(f.player, task, SlayerMaster.VANNAKA))
            SlayerBlocks.tasks(f.player, SlayerMaster.VANNAKA.id).add(task.assignment.identifier)
            assertFalse(SlayerTasks.assign(f.player, SlayerMaster.VANNAKA, task, 100))
            assertNull(f.attrs[SLAYER_ASSIGNMENT])
            SlayerBlocks.tasks(f.player, SlayerMaster.VANNAKA.id).clear()
            every { f.player.combatLevel } returns 3
            assertFalse(SlayerTasks.assign(f.player, SlayerMaster.VANNAKA, task, 100))
        }
    }

    @Test fun `native wrappers resolve to the same master and existing non OSRS masters stay registered`() {
        assertEquals(SlayerMaster.TURAEL, SlayerMaster.getMaster(8461))
        assertEquals(SlayerMaster.MAZCHNA, SlayerMaster.getMaster(8464))
        assertEquals(SlayerMaster.DURADEL, SlayerMaster.getMaster(8310))
        assertEquals(SlayerMaster.SUMONA, SlayerMaster.getMaster(7779))
        assertEquals(SlayerMaster.SPRIA, SlayerMaster.getMaster(8462))
        assertEquals(SlayerMaster.LAPALOK, SlayerMaster.getMaster(8467))
    }

    @Test fun `Wilderness assignment commit rechecks levels blocks unlocks and amount without replacing a task`() {
        N11Fixture().use { f ->
            val task = Krystilia.TASKS.single { it.assignment == SlayerAssignment.SPIDER }
            every { f.skills.getMaxLevel(gg.rsmod.plugins.api.Skills.SLAYER) } returns 1
            assertFalse(Krystilia.assign(f.player, task, 70, 15081))
            every { f.skills.getMaxLevel(gg.rsmod.plugins.api.Skills.SLAYER) } returns 99
            SlayerBlocks.tasks(f.player, 15081).add(task.assignment.identifier)
            assertFalse(Krystilia.assign(f.player, task, 70, 15081))
            SlayerBlocks.tasks(f.player, 15081).clear()
            assertFalse(Krystilia.assign(f.player, task, 0, 15081))
            assertFalse(Krystilia.assign(f.player, Krystilia.TASKS.single { it.assignment == SlayerAssignment.JELLY }, 100, 15081))
            assertNull(f.attrs[SLAYER_ASSIGNMENT])
            assertTrue(Krystilia.assign(f.player, task, 70, 15081))
            assertFalse(Krystilia.assign(f.player, task, 75, 15081))
            assertEquals(70, f.attrs[SLAYER_AMOUNT])
        }
    }
}
