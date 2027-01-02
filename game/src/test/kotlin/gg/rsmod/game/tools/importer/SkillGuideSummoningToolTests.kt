package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** SPELER-20261226-8/-9/-10: the Summoning guide without 'Other', with our own pets and a 'Trinkets' tab. */
class SkillGuideSummoningToolTests {
    private val scripts = HashMap<Int, ByteArray>()

    /** The cache as it is, with the plan laid over it (nothing when the plan is already in). */
    private val read: (Int) -> ByteArray by lazy {
        val library = CacheLibrary(RspsPaths.data("cache"))
        val original = { id: Int -> scripts.getOrPut(id) { library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)!! } }
        SkillGuideSummoningTool.plan(original).forEach { (id, bytes) -> scripts[id] = bytes }
        original
    }

    private fun rows(tab: String): List<Triple<Int, Int, String>> {
        val rowScript = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH)).getValue(SkillGuideSummoningTool.SUMMONING)
        return SkillGuideSummoningTool.rows(read(rowScript), SkillGuideOverviewTool.tabNames(read, SkillGuideSummoningTool.SUMMONING).indexOf(tab))
    }

    @Test
    fun `Other with the effigies is gone, Trinkets says what each one does`() {
        val names = SkillGuideOverviewTool.tabNames(read, SkillGuideSummoningTool.SUMMONING)
        assertEquals(listOf("Familiars", "Battle Pets", "Summoning Scrolls", "Pets", "Equipment", "Trinkets", "Milestones"), names)
        assertEquals(SkillGuideSummoningTool.TRINKETS.map { it.item to it.text }, rows("Trinkets").map { it.second to it.third })
        for (tab in names) assertFalse(rows(tab).any { "effig" in it.third }, tab)
    }

    @Test
    fun `the battle pets have their own tab, with only their name`() {
        val rows = rows("Battle Pets")
        assertEquals(SkillGuideSummoningTool.battlePets().map { it.name }, rows.map { it.third })
        assertTrue(rows.size > 40)
        val items = rows.map { it.second }.toSet()
        assertTrue(rows("Pets").none { it.second in items })
    }

    @Test
    fun `the pets of 78 Member open the Pets tab, every other pet stays`() {
        val rows = rows("Pets")
        val own = SkillGuideSummoningTool.memberPets()
        assertEquals(own.map { it.text }, rows.take(own.size).map { it.third })
        assertTrue(listOf("Wisp", "Bulldog", "TzRek Jad").all { name -> rows.any { it.third == name } })
        assertEquals(rows.size, rows.map { it.third }.toSet().size, "no double rows")
        assertEquals(rows.map { it.first }.sorted(), rows.map { it.first }, "sorted on level")
    }

    @Test
    fun `a second run changes nothing`() {
        assertTrue(SkillGuideSummoningTool.plan(read).isEmpty())
    }
}
