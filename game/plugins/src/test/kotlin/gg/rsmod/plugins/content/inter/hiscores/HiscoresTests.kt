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
        assertEquals(126, p.combat)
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

    @Test
    fun `port layout of Activities and Bosses - OSRS enum order, section heights of hiscores_activities_setup`() {
        assertEquals(10, W.HISC_ACTIVITIES_ORDER.size)
        assertEquals(72, W.HISC_BOSSES_ORDER.size)
        assertEquals("Clues", W.HISC_ACTIVITIES_ORDER[HiscoresScores.CLUES].first)
        assertEquals("Collections Logged", W.HISC_ACTIVITIES_ORDER[HiscoresScores.COLLECTIONS_LOGGED].first)
        assertEquals("Abyssal Sire" to 4276, W.HISC_BOSSES_ORDER.first())
        assertEquals("Zulrah" to 4279, W.HISC_BOSSES_ORDER.last())
        assertEquals(43 + 4 * 30 + 10, W.HISC_ACTIVITIES_H)
        assertEquals(43 + 24 * 30 + 10, W.HISC_BOSSES_H)
        assertEquals(W.HISC_END + 8, W.HISC_ACT_FIRST)
        assertEquals(W.HISC_ACT_END + 8, W.HISC_BOSS_FIRST)
        assertEquals(W.HISC_BOSS_FIRST + 3 * 72, W.HISC_BOSS_END)
        assertEquals(26 + 10 + 72, HiscoresUi.HITS.toSet().size)
        // the scroll reset on open uses the same total the port gives the container (126 + 334 + 173 + 773)
        assertEquals(1406, HiscoresUi.CONTENT_HEIGHT)
    }

    @Test
    fun `boss kills, raid completions, barrows chests, clues and the collection log come from the save`() {
        val json = "{\"displayName\":\"Pker\",\"privilege\":0,\"skills\":[{\"skill\":0,\"xp\":100.0}],\"attributes\":{" +
            "\"npc_kill_counts\":{\"2042\":7,\"2044\":3,\"50\":2},\"barrows_chest_count\":12,\"cox_completions\":4,\"tempoross_kills\":3,\"obor_chest_opened\":8," +
            "\"clue_completions_easy\":5,\"clue_completions_master\":1,\"collection_log\":\"4151:1:7;11840:2:9;995:0:0\"}}"
        val p = HiscoresData.parse(json.toByteArray())!!
        assertEquals(7, p.npcKills[2042])
        assertEquals(12, p.counter("barrows_chest_count"))
        assertEquals(2, p.counter(HiscoresData.LOGGED))
        val ids = Array(W.HISC_BOSSES_ORDER.size) { IntArray(0) }
        val zulrah = HiscoresUi.BOSS_NAMES.indexOf("Zulrah")
        val kbd = HiscoresUi.BOSS_NAMES.indexOf("King Black Dragon")
        ids[zulrah] = intArrayOf(2042, 2043, 2044)
        ids[kbd] = intArrayOf(50)
        HiscoresScores.fill(p, ids)
        assertEquals(10, p.bosses[zulrah])
        assertEquals(2, p.bosses[kbd])
        assertEquals(12, p.bosses[HiscoresUi.BOSS_NAMES.indexOf("Barrows Chests")])
        assertEquals(4, p.bosses[HiscoresUi.BOSS_NAMES.indexOf("Chambers of Xeric")])
        assertEquals(6, p.activities[HiscoresScores.CLUES])
        assertEquals(2, p.activities[HiscoresScores.COLLECTIONS_LOGGED])
        assertEquals(3, p.bosses[HiscoresUi.BOSS_NAMES.indexOf("Tempoross")])
        assertEquals(8, p.bosses[HiscoresUi.BOSS_NAMES.indexOf("Obor chests opened")])
        val snap = HiscoresData.build(listOf(p), emptyList())
        assertEquals("Boss: Zulrah<br>Rank: 1<br>Score: 10", HiscoresUi.bossTooltip(snap, p, zulrah))
        assertEquals("Boss: Vorkath<br>Rank: Unranked", HiscoresUi.bossTooltip(snap, p, HiscoresUi.BOSS_NAMES.indexOf("Vorkath")))
        assertTrue(HiscoresUi.activityTooltip(snap, p, HiscoresScores.CLUES).startsWith("Clues<br>All: 6 Rank: 1<br>Beginner: 0 Rank: 0<br>Easy: 5 Rank: 1"))
        assertEquals("LMS - Rank<br>Rank: Unranked", HiscoresUi.activityTooltip(snap, p, 4))
        assertEquals("12K", HiscoresUi.short(12_345))
        assertEquals("1M", HiscoresUi.short(1_234_567))
    }

    @Test
    fun `boss names match our npc names without 'The' and case`() {
        assertEquals("nightmare", HiscoresScores.norm("The Nightmare"))
        assertEquals(HiscoresScores.norm("Kree'Arra"), HiscoresScores.norm("Kree'arra"))
    }
}
