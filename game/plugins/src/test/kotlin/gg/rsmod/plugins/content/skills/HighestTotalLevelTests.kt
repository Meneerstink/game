package gg.rsmod.plugins.content.skills

import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import kotlin.test.Test
import kotlin.test.assertEquals

class HighestTotalLevelTests {
    /** 28-12: the message for the highest total level waited for 2475 (with Dungeoneering), which nobody can reach. */
    @Test
    fun `the highest total level is every skill that is left at 99`() {
        assertEquals(SkillSet.activeSkills().size * SkillSet.MAX_LVL, Skills.MAX_TOTAL_LVL)
    }
}
