package gg.rsmod.plugins.content.items.lamps

import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.api.Skills
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * INTERFACES-OSRS-GROOTTE/20 (09-12): the OSRS lamp window xpreward 240 ([proc,xpreward_update], Joshua-F osrs-dumps): every slot
 * is one skill, the stat names of the port match our skills, and both windows share the confirm rules.
 */
class LampUiTests {
    @Test
    fun `the 24 OSRS slots are 24 different skills in enum_421 order, Sailing slot 7 = Summoning`() {
        assertEquals(OsrsUiWindowsPort.LAMP_SLOTS.keys.toList(), LampUi.SKILL_OF.keys.toList())
        assertEquals(24, LampUi.SKILL_OF.values.toSet().size)
        assertEquals(Skills.SUMMONING, LampUi.SKILL_OF[7])
        assertEquals(Skills.CONSTITUTION, LampUi.SKILL_OF[8])
        assertEquals(Skills.RUNECRAFTING, LampUi.SKILL_OF[14])
        assertEquals(Skills.HUNTER, LampUi.SKILL_OF[25])
        // the op of every slot is the OSRS stat name (enum_680) of its skill
        val names = mapOf(
            Skills.ATTACK to "Attack", Skills.STRENGTH to "Strength", Skills.RANGED to "Ranged", Skills.MAGIC to "Magic",
            Skills.DEFENCE to "Defence", Skills.SUMMONING to "Summoning", Skills.CONSTITUTION to "Hitpoints", Skills.PRAYER to "Prayer",
            Skills.AGILITY to "Agility", Skills.HERBLORE to "Herblore", Skills.THIEVING to "Thieving", Skills.CRAFTING to "Crafting",
            Skills.RUNECRAFTING to "Runecraft", Skills.SLAYER to "Slayer", Skills.FARMING to "Farming", Skills.MINING to "Mining",
            Skills.SMITHING to "Smithing", Skills.FISHING to "Fishing", Skills.COOKING to "Cooking", Skills.FIREMAKING to "Firemaking",
            Skills.WOODCUTTING to "Woodcutting", Skills.FLETCHING to "Fletching", Skills.CONSTRUCTION to "Construction",
            Skills.HUNTER to "Hunter",
        )
        for ((slot, skill) in LampUi.SKILL_OF) {
            assertEquals(names.getValue(skill), OsrsUiWindowsPort.LAMP_SLOTS.getValue(slot).first, "slot $slot")
        }
    }

    @Test
    fun `confirm text - grey Confirm until a stat is chosen, then Confirm stat in orange`() {
        assertEquals("Confirm", LampUi.confirmText(null))
        assertEquals("<col=ff981f>Confirm: Attack</col>", LampUi.confirmText("Attack"))
    }

    /** LAMP-HUNTER-CONSTRUCTION (09-12): only the removed skills (Dungeoneering) are refused; OSRS lamps allow Hunter and Construction. */
    @Test
    fun `lamps refuse only the removed skills, not Hunter or Construction`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/items/lamps/lamp_interface.plugin.kts").readText()
        val line = src.lines().first { it.startsWith("val blockedSkills") }
        assertTrue("Skills.HUNTER" !in line, line)
        assertTrue("Skills.CONSTRUCTION" !in line, line)
        assertTrue("SkillSet.REMOVED_SKILLS" in line, line)
    }

    @Test
    fun `both windows use one confirm - Druidic Ritual, blocked skills and the rubbed lamp reward`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/items/lamps/lamp_interface.plugin.kts").readText()
        assertTrue("confirmLamp(player, interfaceEntry.skillId)" in src, "667 window")
        assertTrue("LampUi.button(player, c) { skill -> confirmLamp(player, skill) }" in src, "OSRS window")
        assertTrue("skill == Skills.HERBLORE && !player.finishedQuest(DruidicRitual)" in src)
        val genie = File("src/main/kotlin/gg/rsmod/plugins/content/items/lamps/genie_lamp.plugin.kts").readText()
        assertTrue("LampUi.open(player)" in genie)
    }
}
