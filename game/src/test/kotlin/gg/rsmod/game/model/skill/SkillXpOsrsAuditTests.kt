package gg.rsmod.game.model.skill

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Soort 1 'data naast OSRS' (LANCERING-TESTPLAN/11) voor het systeem skills: de xp-tabel moet exact de OSRS-tabel zijn.
 * Bron: OSRS Wiki 'Experience' (tabel 'Experience per level'; max 200m xp per skill, level 99 = 13,034,431).
 */
class SkillXpOsrsAuditTests {
    private val osrsXp =
        mapOf(
            1 to 0,
            2 to 83,
            3 to 174,
            4 to 276,
            5 to 388,
            10 to 1_154,
            20 to 4_470,
            30 to 13_363,
            40 to 37_224,
            50 to 101_333,
            60 to 273_742,
            70 to 737_627,
            80 to 1_986_068,
            90 to 5_346_332,
            92 to 6_517_253,
            99 to 13_034_431,
        )

    @Test
    fun `xp per level equals the OSRS table`() {
        for ((level, xp) in osrsXp) {
            assertEquals(xp.toDouble(), SkillSet.getXpForLevel(level), "xp voor level $level")
        }
    }

    @Test
    fun `level for xp follows the OSRS thresholds`() {
        for ((level, xp) in osrsXp) {
            assertEquals(level, SkillSet.getLevelForXp(xp.toDouble()), "level bij precies $xp xp")
            if (level > 1) {
                assertEquals(level - 1, SkillSet.getLevelForXp(xp - 1.0), "level bij ${xp - 1} xp")
            }
        }
        assertEquals(99, SkillSet.getLevelForXp(SkillSet.MAX_XP.toDouble()))
    }

    @Test
    fun `xp cap and max level equal OSRS`() {
        assertEquals(200_000_000, SkillSet.MAX_XP)
        assertEquals(99, SkillSet.MAX_LVL)
    }
}
