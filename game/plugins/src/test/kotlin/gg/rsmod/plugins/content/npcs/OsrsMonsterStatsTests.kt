package gg.rsmod.plugins.content.npcs

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 30-12: the hand-written monster definitions next to the OSRS Wiki infobox (respawn ticks, attack speed, stab defence of the dragons). */
class OsrsMonsterStatsTests {
    private fun value(file: String, key: String): Int {
        val text = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/$file.plugin.kts").readText()
        return Regex("""\b$key = (-?\d+)""").find(text)!!.groupValues[1].toInt()
    }

    @Test
    fun `an abyssal demon does not come back within two seconds`() {
        assertEquals(12, value("demons/abyssal_demon_level_124", "respawnDelay"))
        assertEquals(15, value("demons/nechryael_lvl_115", "respawnDelay"))
        assertEquals(25, value("demons/bloodveld_level_76", "respawnDelay"))
        assertEquals(14, value("humanoids/chaos_dwarf_lvl_48", "respawnDelay"))
        for (abyssal in listOf("guardian", "leech", "walker")) assertEquals(5, value("other/abyssal_$abyssal", "respawnDelay"))
    }

    @Test
    fun `the mage and the ranger attack every four ticks`() {
        assertEquals(4, value("humanoids/infernal_mage_level_66", "attackSpeed"))
        assertEquals(4, value("other/tzhaar_xil_lvl_133", "attackSpeed"))
    }

    @Test
    fun `dragons are weak to stab`() {
        for (dragon in listOf("black_dragon_level_227", "blue_dragon_level_111", "red_dragon_level_152", "green_dragon_level_79", "baby_dragon_level_48", "baby_black_dragon_level_83", "bronze_dragon")) {
            assertEquals(0, value("dragons/$dragon", "defenceStab"), dragon)
        }
        assertEquals(50, value("other/gargoyle_lvl_111", "defenceStab"))
    }
}
