package gg.rsmod.plugins.content.items.store

import gg.rsmod.plugins.content.skills.summoning.Pets
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** SPELER-20270102-13: the rewards window tells exactly what is in boxes.yml. */
class StoreRewardsWindowTests {
    private val config = assertNotNull(StoreBoxConfig.load(File("../../data/cfg/store/boxes.yml")), "boxes.yml is refused")

    init {
        val dir = "../../data/cfg/pets"
        Pets.load(File("$dir/pets.tsv"), File("$dir/pet_tiers.tsv"), File("$dir/pets_667.tsv"))
    }

    private val words = StoreRewardsWindow.words(config, StoreItems.DEAD_COLD_CHEST) { if (it == StoreItems.DEADMAN_KEY) 7 else 0 }
    private val parts = words.split("|")

    @Test
    fun `the three chests and the pots, the jackpot first and then the best chance`() {
        assertEquals("2", parts[0])
        assertEquals(1 + 3 + config.pots.size, parts.size)
        assertEquals(listOf("25~7", "75~0", "25~0"), parts.subList(1, 4).map { it.substringBefore('^') })
        for ((i, box) in StoreRewardsWindow.CHESTS.withIndex()) {
            val lines = parts[1 + i].split("^").drop(1).map { it.split("~") }
            assertTrue(lines.all { it.size == 7 })
            assertEquals(100, lines.sumOf { it[0].toInt() })
            assertEquals("1", lines[0][2])
            assertEquals(lines.drop(1).map { it[0].toInt() }.sortedDescending(), lines.drop(1).map { it[0].toInt() })
            assertEquals(config.boxes.getValue(box).prizes.map { it.name }.toSet(), lines.map { it[1] }.toSet())
        }
        for (pot in parts.drop(4)) assertEquals(100, pot.split("^").sumOf { it.substringBefore('~').toInt() })
    }

    @Test
    fun `every prize shows its picture and everything it can be`() {
        val lines = parts.drop(1).flatMap { it.split("^") }.map { it.split("~") }.filter { it.size == 7 }
        for (line in lines) {
            assertTrue(line[3].toInt() > 0, line[1])
            if (line[4] == "-1") assertTrue(line[6].split(",").all { it.toInt() > 0 }, line[1]) else assertEquals("", line[6])
        }
        fun prize(name: String) = lines.first { it[1] == name }
        assertEquals(listOf("2", "24936,22876,22878,22880"), prize("Elder maul or Ancestral").drop(5), "a set counts as one and shows its pieces")
        assertEquals("25", prize("Strong gear")[5])
        assertTrue(prize("Strong gear")[6].startsWith("19784,"), "Korasi's sword first, as in the drawing")
        assertEquals("4", prize("Trinket")[5], "the same trinket once")
        assertEquals("${StoreBoxes.fightingPets().size}", prize("Combat pet")[5])
        assertEquals("28", prize("Boss pet")[5])
        assertEquals(listOf("1", "995"), prize("3 to 5 million coins").drop(5))
    }

    @Test
    fun `it fits in one packet and no name breaks it`() {
        assertTrue(words.length < 14_000, "${words.length}")
        val names = config.boxes.values.flatMap { it.prizes }.map { it.name } + config.pots.values.flatten().map { it.name }
        assertTrue(names.none { name -> name.any { it in "~^|" } })
        File("build").mkdirs()
        File("build/rewards78.txt").writeText(words)
    }
}
