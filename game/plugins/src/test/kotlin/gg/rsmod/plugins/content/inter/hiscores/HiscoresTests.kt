package gg.rsmod.plugins.content.inter.hiscores

import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort as W
import gg.rsmod.plugins.api.Skills
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * DMM-OSRS-GELIJK 03 (10-12): the in-game hiscores (OSRS 894). Rules = the website export (export-highscores.mjs: privilege 0 only,
 * broken saves skipped), ranks by xp (OSRS), levels from xp ([proc,hiscores_xp_to_level]), the OSRS tooltip text of
 * [proc,hiscores_skills_display], and the port layout of [proc,hiscores_skills_setup] / [proc,hiscores_draw_entry].
 */
class HiscoresTests {
    private fun save(name: String, privilege: Int, vararg xp: Pair<Int, Int>) =
        ("{\"displayName\":\"$name\",\"privilege\":$privilege,\"skills\":[" +
            xp.joinToString(",") { "{\"skill\":${it.first},\"xp\":${it.second}.0,\"lvl\":1,\"lastLvl\":1}" } + "]}").toByteArray()

    @Test
    fun `staff saves and broken saves never enter the hiscores, as on the website`() {
        assertNotNull(HiscoresData.parse(save("Pk Bob", 0, Skills.ATTACK to 1000)))
        assertNull(HiscoresData.parse(save("Mod Ann", 2, Skills.ATTACK to 1000)))
        assertNull(HiscoresData.parse(save("Admin", 1, Skills.ATTACK to 1000)))
        assertNull(HiscoresData.parse("{\"displayName\":\"half".toByteArray()))
        assertNull(HiscoresData.parse("{\"privilege\":0,\"skills\":[]}".toByteArray()))
    }

    @Test
    fun `rank by xp, equal xp by name, 0 xp unranked, the online player replaces his own save`() {
        val a = HiscoresData.parse(save("Alpha", 0, Skills.ATTACK to 5000))!!
        val b = HiscoresData.parse(save("Bravo", 0, Skills.ATTACK to 9000))!!
        val c = HiscoresData.parse(save("Charlie", 0, Skills.ATTACK to 5000))!!
        val d = HiscoresData.parse(save("Delta", 0))!!
        var snap = HiscoresData.build(listOf(a, b, c, d), emptyList())
        assertEquals(1, snap.rank(b, Skills.ATTACK))
        assertEquals(2, snap.rank(a, Skills.ATTACK))
        assertEquals(3, snap.rank(c, Skills.ATTACK))
        assertEquals(-1, snap.rank(d, Skills.ATTACK))
        // Charlie is online with more xp than his save: the live xp counts, once
        val live = HiscoresData.Profile("charlie", IntArray(SkillSet.DEFAULT_SKILL_COUNT).also { it[Skills.ATTACK] = 20000 })
        snap = HiscoresData.build(listOf(a, b, c, d), listOf(live))
        assertEquals(4, snap.profiles.size)
        assertEquals(1, snap.rank(snap.find("Charlie")!!, Skills.ATTACK))
        assertEquals(snap.find("CHARLIE"), snap.find("charlie"))
    }

    @Test
    fun `levels from xp, overall and combat as the game shows them`() {
        val p = HiscoresData.parse(save("Max", 0, *HiscoresData.SKILLS.map { it to 13_034_431 }.toTypedArray()))!!
        assertEquals(99, p.level(Skills.ATTACK))
        assertEquals(99 * 24, p.totalLevel)
        assertEquals(138, p.combat)
        assertEquals(1, HiscoresData.levelForXp(0))
        assertEquals(2, HiscoresData.levelForXp(83))
        assertEquals(0, HiscoresUi.remaining(13_034_431))
        assertEquals(83, HiscoresUi.remaining(0))
    }

    @Test
    fun `the OSRS tooltip of a skill`() {
        val p = HiscoresData.parse(save("Max", 0, Skills.CONSTITUTION to 1154))!!
        val snap = HiscoresData.build(listOf(p), emptyList())
        val k = HiscoresUi.ORDER.indexOf(Skills.CONSTITUTION)
        assertEquals("Skill: Hitpoints<br>Rank: 1<br>Experience: 1,154<br>Remaining XP: 204", HiscoresUi.tooltip(snap, p, k))
        assertEquals("Hitpoints | Rank: 1 | Experience: 1,154 | Remaining XP: 204", HiscoresUi.opLine(HiscoresUi.tooltip(snap, p, k)))
    }

    @Test
    fun `the 24 OSRS slots are 24 different skills, Sailing slot 23 = Summoning, names as the OSRS db rows`() {
        assertEquals(24, HiscoresUi.ORDER.toSet().size)
        assertEquals(HiscoresData.SKILLS.toSet(), HiscoresUi.ORDER.toSet())
        assertEquals(Skills.SUMMONING, HiscoresUi.ORDER[23])
        assertEquals(listOf("Attack", "Hitpoints", "Mining"), HiscoresUi.NAMES.take(3))
        assertEquals(24, W.HISC_SKILLS_ORDER.size)
    }

    @Test
    fun `port layout - entries after header, toggle after the stone button, ids end where the tool checks`() {
        assertEquals(W.HISC_FIRST + 18, W.HISC_TOGGLE_TEXT)
        assertEquals(W.HISC_HEADER_FIRST + 8, W.HISC_ENTRY_FIRST)
        assertEquals(W.HISC_ENTRY_FIRST + 3 * 26, W.HISC_END)
        assertEquals(43 + 8 * 30 + 41 + 10, W.HISC_SKILLS_H)
        // the table the server reads maps both OSRS groups (written by the --apply of 10-12)
        val table = File("../../data/cfg/osrsui/interfaces.tsv")
        run {
            val rows = table.readLines()
            assertTrue(rows.any { it.startsWith("interface\t728\t") })
            assertTrue(rows.any { it.startsWith("interface\t894\t") })
        }
    }
}
