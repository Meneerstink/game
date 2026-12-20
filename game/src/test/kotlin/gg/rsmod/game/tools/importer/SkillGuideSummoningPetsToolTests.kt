package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** SKILLGIDS-PETS-SUMMONING-1912: every OSRS pet of pets.tsv is a row in the Summoning guide 'Pets' tab. */
class SkillGuideSummoningPetsToolTests {
    private val pets = SkillGuideSummoningPetsTool.loadPets()

    private val state: Triple<Int, ByteArray, ByteArray> by lazy {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            val read = { id: Int -> library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)!! }
            val (rowScript, tab) = SkillGuideSummoningPetsTool.petsTab(read)
            val before = read(rowScript)
            Triple(tab, before, SkillGuideSummoningPetsTool.patch(before, tab, pets) ?: before)
        } finally {
            library.close()
        }
    }

    @Test
    fun `pets tsv gives 71 OSRS pets with their item`() {
        assertEquals(71, pets.size)
        assertTrue(pets.any { it.name == "Gull" && it.item == 23952 })
        assertTrue(pets.all { it.item > 0 })
    }

    @Test
    fun `the Pets tab shows every OSRS pet, sorted on level, the 667 pets stay`() {
        val (tab, _, after) = state
        val rows = SkillGuideSummoningPetsTool.rows(after, tab)
        val keys = rows.map { SkillGuideSummoningPetsTool.key(it.third) }.toSet()
        val icons = rows.map { it.second }.toSet()
        for (pet in pets) assertTrue(SkillGuideSummoningPetsTool.key(pet.name) in keys || pet.item in icons, "missing ${pet.name}")
        assertTrue(rows.any { it.third == "Bulldog" && it.first == 4 }, "667 rows stay")
        assertEquals(rows.map { it.first }.sorted(), rows.map { it.first }, "sorted on level")
        assertTrue(rows.all { it.second >= 0 })
        assertEquals(rows.size, rows.map { it.third }.toSet().size, "no double rows")
    }

    @Test
    fun `running it again changes nothing`() {
        val (tab, _, after) = state
        assertNull(SkillGuideSummoningPetsTool.patch(after, tab, pets))
    }
}
