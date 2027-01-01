package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/** BOOST-SUPERCOMBAT-ICOON (owner 1-1): the potion behind a boost is named while one of its skills is still raised. */
class BoostPotionsTests {
    private val skills = SkillSet(25)
    private val player =
        mockk<Player>(relaxed = true).also {
            every { it.skills } returns skills
            every { it.attr } returns AttributeMap()
        }

    private fun drink(item: Int, vararg raised: Int, by: Int = 5) {
        val before = BoostPotions.levels(player)
        raised.forEach { skills.setCurrentLevel(it, skills.getMaxLevel(it) + by) }
        BoostPotions.drank(player, item, before)
    }

    private fun mask(vararg skill: Int) = skill.fold(0) { all, it -> all or (1 shl it) }

    @Test
    fun `a super combat is shown for its three skills until they are all back`() {
        drink(Items.SUPER_COMBAT_POTION_4, Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE)
        assertEquals("bpot|${Items.SUPER_COMBAT_POTION_4}:${mask(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE)}", BoostPotions.payload(player))
        listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE).forEach { skills.setCurrentLevel(it, skills.getMaxLevel(it)) }
        assertEquals("bpot|", BoostPotions.payload(player))
    }

    @Test
    fun `two potions stand side by side and a prayer potion is no boost`() {
        drink(Items.SUPER_STRENGTH_4, Skills.STRENGTH)
        drink(Items.SUPER_ATTACK_4, Skills.ATTACK)
        drink(Items.PRAYER_POTION_4, Skills.PRAYER)
        assertEquals(
            setOf("${Items.SUPER_STRENGTH_4}:${mask(Skills.STRENGTH)}", "${Items.SUPER_ATTACK_4}:${mask(Skills.ATTACK)}"),
            BoostPotions.payload(player).substringAfter("|").split(";").toSet(),
        )
    }
}
