package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.game.tools.importer.PetArrowTool
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.NpcHeight
import gg.rsmod.plugins.api.ext.PET_FREEZE_REST_TICKS
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** PETNERF-2812 and SPELER-20261228-1: the numbers the owner chose on 2026-12-28. */
class PetNerfTests {
    private fun player(strength: Int): Player {
        var level = strength
        val skills = mockk<SkillSet>(relaxed = true)
        every { skills.getCurrentLevel(Skills.STRENGTH) } answers { level }
        every { skills.getMaxLevel(Skills.STRENGTH) } returns 99
        every { skills.setCurrentLevel(Skills.STRENGTH, any()) } answers { level = secondArg() }
        return mockk<Player>(relaxed = true).also {
            every { it.skills } returns skills
            every { it.timers } returns TimerMap()
            every { it.attr } returns AttributeMap()
        }
    }

    @Test
    fun `a boost loses one level, never all of it, once in ninety seconds`() {
        assertEquals(150, BarrowsPets.DRAIN_REST)
        val boosted = player(118)
        assertEquals(1, BarrowsPets.weaken(boosted, Skills.STRENGTH, BarrowsPets.EFFECT_DRAIN))
        assertEquals(117, boosted.skills.getCurrentLevel(Skills.STRENGTH))
        assertEquals(0, BarrowsPets.weaken(boosted, Skills.STRENGTH, BarrowsPets.SPECIAL_DRAIN), "another pet, or a special, within the ninety seconds")
        boosted.timers.remove(BarrowsPets.DRAIN_REST_TIMER)
        assertEquals(2, BarrowsPets.weaken(boosted, Skills.STRENGTH, BarrowsPets.SPECIAL_DRAIN))
        assertEquals(115, boosted.skills.getCurrentLevel(Skills.STRENGTH))
    }

    @Test
    fun `a brewed player is drained too`() {
        val brewed = player(80)
        assertEquals(1, BarrowsPets.weaken(brewed, Skills.STRENGTH, BarrowsPets.EFFECT_DRAIN))
        assertEquals(79, brewed.skills.getCurrentLevel(Skills.STRENGTH))
    }

    @Test
    fun `a monster never ends up more than ten below its level`() {
        val stats = Npc.Stats(8)
        val monster = mockk<Npc>(relaxed = true)
        every { monster.stats } returns stats
        every { monster.timers } returns TimerMap()
        stats.setMaxLevel(NpcSkills.STRENGTH, 50)
        stats.setCurrentLevel(NpcSkills.STRENGTH, 50)
        repeat(12) {
            BarrowsPets.weaken(monster, Skills.STRENGTH, BarrowsPets.EFFECT_DRAIN)
            monster.timers.remove(BarrowsPets.DRAIN_REST_TIMER)
        }
        assertEquals(40, stats.getCurrentLevel(NpcSkills.STRENGTH))
    }

    @Test
    fun `the numbers he chose`() {
        assertEquals(listOf(1, 2), listOf(BarrowsPets.EFFECT_DRAIN, BarrowsPets.SPECIAL_DRAIN))
        assertEquals(listOf(5, 3, 300), listOf(BarrowsPets.ICE_FREEZE_TICKS, BarrowsPets.ICE_CLEAVE_TICKS, PET_FREEZE_REST_TICKS))
        assertEquals(listOf(5, 150), listOf(BarrowsPets.MIASMA_TICKS, BarrowsPets.MIASMA_PET_REST))
        assertEquals(listOf(1, 50), listOf(BarrowsPets.FEEDS, BarrowsPets.FEED_REST))
        assertEquals(listOf(6, 5, 5, 2), listOf(BarrowsPets.GUTHAN_HEAL, BarrowsPets.PECKER_HEAL, BarrowsPets.AID_HEAL, BarrowsPets.RAGE_EXTRA))
    }

    @Test
    fun `an arrow ends lower on something lower than a man, never higher`() {
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns SummoningTestCache.definitions
        every { world.filestore } returns SummoningTestCache.library
        val man = NpcHeight.top(world, 1)
        val crocodile = NpcHeight.top(world, 1993)
        println("[78] heights: man=$man crocodile=$crocodile jackal=${NpcHeight.top(world, 1994)} guard=${NpcHeight.top(world, 5920)} dragon=${NpcHeight.top(world, 54)}")
        assertTrue(man in 700..900, "man $man")
        assertTrue(crocodile in 80..520, "crocodile $crocodile")
        assertEquals(36, NpcHeight.scaled(36, 1600), "a giant is hit where a man is")
        assertTrue(NpcHeight.scaled(36, crocodile) < 24)
        assertEquals(6, NpcHeight.scaled(36, 1))
    }

    @Test
    fun `what a pet shows on himself is a copy at his own size`() {
        val copies = PetArrowTool.COPIES.associate { (id, source, _) -> source to id }
        assertEquals(PetArrows.copies, copies.filterValues { it > PetArrows.AMLODD }, "the tool and PetArrows have the same ids")
        assertEquals(PetArrowTool.COPIES.size, PetArrowTool.COPIES.map { it.first }.toSet().size)
        for (pet in FightingPet.ALL) {
            val shown = listOfNotNull(pet.graphic, BarrowsPets.move(pet)?.graphic).filter { it >= 0 }
            for (graphic in shown) {
                val own = PetArrows.onPet(graphic)
                assertTrue(own in PetArrowTool.COPIES.map { it.first }, "${pet.petName} shows $graphic at a man's size")
                assertEquals(if (pet.scale == 128) PetArrowTool.BIRD else pet.scale, PetArrowTool.COPIES.first { it.first == own }.third, "${pet.petName}: $graphic")
            }
        }
        // Power of Death has a size of its own (100 of 128), counted in; the rest stays as it was.
        val shrunk = PetArrowTool.shrunk(byteArrayOf(1, 10, 24, 5, 0, 100, 4, 0, 100, 7, 5, 0), 80)
        assertEquals(listOf<Byte>(4, 0, 62, 5, 0, 62, 1, 10, 24, 7, 5, 0), shrunk.toList())
    }
}
