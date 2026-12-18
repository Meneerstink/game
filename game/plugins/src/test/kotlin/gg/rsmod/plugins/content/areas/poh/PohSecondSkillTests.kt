package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * CON-TWEEDE-SKILL-1812: the furniture that needs a second skill, as the OSRS cache (dbtable furniture, level_requirement;
 * Joshua-F osrs-dumps config/dump.dbrow) and TSPS-241 House.Construction.js:1436-1443 (boostable, "You need <skill> level N
 * to build that.", Runecraft).
 */
class PohSecondSkillTests {
    private fun player(level: Int): Player {
        val skills = SkillSet(25)
        for (s in listOf(Skills.COOKING, Skills.SMITHING, Skills.RUNECRAFTING)) skills.setBaseLevel(s, level)
        val player = mockk<Player>(relaxed = true)
        every { player.skills } returns skills
        return player
    }

    @Test
    fun `every second-skill row is a real piece of our furniture data`() {
        for (key in PohBuild.SECOND_SKILL.keys) {
            val deco = assertNotNull(PohFurniture.DECOS[key], key)
            assertEquals(PohBuild.SECOND_SKILL[key], PohBuild.secondSkillOf(deco.objs.first()), key)
        }
    }

    @Test
    fun `the OSRS cache levels`() {
        val levels = PohBuild.SECOND_SKILL.mapValues { it.value.second }
        assertEquals(listOf(5, 14, 24, 29, 39, 44), listOf("BASIC_BEER_BARREL", "CIDER_BARREL", "ASGARNIAN_ALE_BARREL", "GREENMANS_ALE_BARREL", "DRAGON_BITTER_BARREL", "CHEFS_DELIGHT_BARREL").map { levels.getValue(it) })
        assertEquals(listOf(68, 88, 99), listOf("MITHRIL_ARMOUR", "ADAMANT_ARMOUR", "RUNE_ARMOUR").map { levels.getValue(it) })
        assertEquals(listOf(14, 44), listOf("RUNE_CASE1", "RUNE_CASE2").map { levels.getValue(it) })
    }

    @Test
    fun `too low refuses with the TSPS line, high enough or no second skill passes`() {
        val cider = PohFurniture.DECOS.getValue("CIDER_BARREL").objs.first()
        val rune = PohFurniture.DECOS.getValue("RUNE_ARMOUR").objs.first()
        val case2 = PohFurniture.DECOS.getValue("RUNE_CASE2").objs.first()
        val low = player(10)
        assertEquals("You need Cooking level 14 to build that.", PohBuild.secondSkillRefusal(low, cider))
        assertEquals("You need Smithing level 99 to build that.", PohBuild.secondSkillRefusal(low, rune))
        assertEquals("You need Runecraft level 44 to build that.", PohBuild.secondSkillRefusal(low, case2))
        val high = player(99)
        assertNull(PohBuild.secondSkillRefusal(high, cider))
        assertNull(PohBuild.secondSkillRefusal(high, rune))
        assertNull(PohBuild.secondSkillRefusal(low, 13293), "a dining table has no second skill")
    }

    @Test
    fun `every build route asks`() {
        val poh = File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh")
        assertTrue("secondSkillRefusal(player, piece.obj)" in File(poh, "PohBuild.kt").readText())
        assertTrue("PohBuild.secondSkillRefusal(player, piece.obj)" in File(poh, "PohBuildUi.kt").readText())
        assertTrue("PohBuild.secondSkillRefusal(player, deco.objs.first())" in File(poh, "PohConstruct.kt").readText())
    }
}
