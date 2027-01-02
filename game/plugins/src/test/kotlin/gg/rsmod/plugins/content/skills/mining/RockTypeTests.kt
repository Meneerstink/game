package gg.rsmod.plugins.content.skills.mining

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.summoning.SkillingPets
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AUDIT 25-12: every ore rock of the map gives the ore the OSRS Wiki lists on its tile, and the gem rocks can be mined. */
class RockTypeTests {
    private fun type(rock: Int) = RockType.values.filter { rock in it.objectIds }

    @Test
    fun `a rock belongs to one ore and empties`() {
        assertEquals(emptyList(), RockType.objects.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
        val file = listOf("../../data/cfg/objs.yml", "data/cfg/objs.yml").map(::File).first { it.exists() }
        val empties = Regex("- id: (\\d+)\\r?\\n(?:  (?!depleted).*\\r?\\n)*  depleted: (\\d+)").findAll(file.readText()).associate { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
        val forever = RockType.values.filter { it.respawnDelay == -1 }.flatMap { it.objectIds.toList() }
        // 2-1-2027: sandstone and granite had an empty form but no time, so a mined rock was gone until the next restart.
        assertEquals(emptyList(), RockType.values.filter { rock -> rock.respawnDelay < 1 && rock.objectIds.any { it in empties } })
        assertEquals(listOf(9, 9), listOf(RockType.SANDSTONE, RockType.GRANITE).map { it.respawnDelay })
        val ores = RockType.values.filter { it != RockType.CONCENTRATED_COAL && it != RockType.CONCENTRATED_GOLD }.flatMap { it.objectIds.toList() }
        assertEquals(emptyList(), (ores - forever.toSet()).filter { it !in empties })
        assertTrue(empties.filterKeys { it in RockType.objects }.values.none { it in RockType.objects }, "an empty rock gives nothing")
    }

    @Test
    fun `mines that gave nothing or the wrong ore`() {
        listOf(
            21287 to RockType.COAL, // Neitiznot
            14856 to RockType.IRON, // Wilderness
            2609 to RockType.GOLD, // Crandor
            11186 to RockType.SILVER, 11187 to RockType.SILVER, 11188 to RockType.SILVER, // Crafting Guild: gave tin
            9711 to RockType.CLAY, 9713 to RockType.CLAY, // Rimmington: gave tin
            11194 to RockType.GEM, 11179 to RockType.GEM, 17004 to RockType.GEM, // Shilo Village, its cellar, Lunar Isle
        ).forEach { (rock, ore) -> assertEquals(listOf(ore), type(rock), "$rock") }
    }

    @Test
    fun `gem rocks give the seven gems with the Wiki weights`() {
        assertEquals(RockType.Gem.TOTAL, RockType.Gem.values().sumOf { it.weight })
        val rolled = (0 until RockType.Gem.TOTAL).groupingBy { RockType.Gem.of(it).item }.eachCount()
        assertEquals(60, rolled[Items.UNCUT_OPAL])
        assertEquals(15, rolled[Items.UNCUT_RED_TOPAZ])
        assertEquals(4, rolled[Items.UNCUT_DIAMOND])
        assertEquals(40, RockType.GEM.level)
        assertEquals(65.0, RockType.GEM.experience)
        assertEquals(211_886, SkillingPets.MINING[RockType.GEM])
    }
}
