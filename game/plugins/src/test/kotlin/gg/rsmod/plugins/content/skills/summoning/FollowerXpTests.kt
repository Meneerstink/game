package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/** SPELER-20261228-8 (owner 29-12): what a familiar or fighting pet earns is counted apart, so the client can show it as its own small drop. */
class FollowerXpTests {
    private val counted = IntArray(25)
    private val skills = SkillSet(maxSkills = 25)

    /** The rate of the account is 4x; the whole experience the client sees is what counts. */
    private fun owner(): Player {
        val owner = mockk<Player>(relaxed = true)
        every { owner.skills } returns skills
        every { owner.followerXp } returns counted
        every { owner.addXp(any<Int>(), any<Double>(), any<Boolean>(), any<Boolean>()) } answers {
            skills.setBaseXp(firstArg(), skills.getCurrentXp(firstArg()) + secondArg<Double>() * 4)
        }
        return owner
    }

    @Test
    fun `the follower's part is exactly what the totals went up by, however the fractions fall`() {
        val owner = owner()
        val strength = skills.getCurrentXp(Skills.STRENGTH).toInt()
        val hitpoints = skills.getCurrentXp(Skills.CONSTITUTION).toInt()
        repeat(7) { FamiliarCombat.creditExperience(owner, FamiliarSkillFocus.STRENGTH, 4 + it) }
        assertEquals(skills.getCurrentXp(Skills.STRENGTH).toInt() - strength, counted[Skills.STRENGTH])
        assertEquals(skills.getCurrentXp(Skills.CONSTITUTION).toInt() - hitpoints, counted[Skills.CONSTITUTION])
        assertEquals(49 * 4 * 4, counted[Skills.STRENGTH])
    }

    @Test
    fun `the player's own experience is not the follower's`() {
        val owner = owner()
        owner.addXp(Skills.ATTACK, 40.0)
        FamiliarCombat.creditExperience(owner, FamiliarSkillFocus.NONE, 10)
        assertEquals(0, counted.sum())
    }
}
