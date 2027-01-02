package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.tools.importer.SkillGuideSummoningTool
import gg.rsmod.plugins.content.mechanics.membership.Membership
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** SPELER-20261226-9/-10: what the Summoning guide says about our pets and the trinkets is what the server does. */
class SkillGuideTrinketRowsTests {
    @Test
    fun `the guide names every burden trinket with the number of items its pet carries`() {
        val rows = SkillGuideSummoningTool.TRINKETS.associateBy { it.item }
        for (tier in BurdenTrinkets.Tier.values()) {
            val row = rows.getValue(tier.item)
            assertEquals(tier.trinketName, row.name)
            assertEquals("Bind it to your pet: it carries ${tier.slots} items", row.line)
        }
    }

    @Test
    fun `the guide shows every fighting pet and the two of 78 Member`() {
        val folder = listOf(File("data/cfg/pets"), File("../data/cfg/pets"), File("../../data/cfg/pets")).first { it.exists() }
        val shown = (SkillGuideSummoningTool.battlePets(folder) + SkillGuideSummoningTool.memberPets(folder)).map { it.name }
        assertEquals((BarrowsPets.Brother.values().map { it.petName } + UniquePet.values().map { it.petName }).toSet() + Membership.MEMBER_PETS, shown.toSet())
        assertEquals(shown.size, shown.toSet().size)
    }
}
