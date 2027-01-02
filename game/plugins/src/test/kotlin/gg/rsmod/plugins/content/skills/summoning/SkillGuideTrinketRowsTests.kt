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
            assertEquals(tier.summoningLevel, row.level)
        }
        assertEquals(BurdenTrinkets.Tier.values().size, rows.size)
        assertEquals(listOf(25, 40, 52, 67, 80), BurdenTrinkets.Tier.values().map { it.summoningLevel })
    }

    @Test
    fun `the guide says the level every battle pet needs`() {
        val folder = listOf(File("data/cfg/pets"), File("../data/cfg/pets"), File("../../data/cfg/pets")).first { it.exists() }
        val guide = SkillGuideSummoningTool.battlePets(folder)
        assertEquals(PetTiers.STATS.entries.associate { (pet, stats) -> pet.petName to stats.summoningLevel }, guide.associate { it.name to it.level })
        assertEquals(guide.map { it.level }.sorted(), guide.map { it.level })
        assertEquals(listOf(1, 20, 40, 50, 60), guide.map { it.level }.distinct())
    }

    @Test
    fun `the guide shows every fighting pet and the two of 78 Member`() {
        val folder = listOf(File("data/cfg/pets"), File("../data/cfg/pets"), File("../../data/cfg/pets")).first { it.exists() }
        val shown = (SkillGuideSummoningTool.battlePets(folder) + SkillGuideSummoningTool.memberPets(folder)).map { it.name }
        assertEquals((BarrowsPets.Brother.values().map { it.petName } + UniquePet.values().map { it.petName }).toSet() + Membership.MEMBER_PETS, shown.toSet())
        assertEquals(shown.size, shown.toSet().size)
    }
}
