package gg.rsmod.game.service.game

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Night run 26-12: weights of the original items as on the OSRS Wiki; weight-reducing gear made the player heavier. */
class ItemWeightTests {
    private val weights: Map<Int, Pair<Double, Double?>> by lazy {
        val file = listOf("../data/cfg/items.yml", "data/cfg/items.yml").map(::File).first { it.exists() }
        val out = HashMap<Int, Pair<Double, Double?>>()
        var id = -1
        file.forEachLine { line ->
            when {
                line.startsWith("- id: ") -> id = line.removePrefix("- id: ").trim().toInt()
                line.startsWith("  weight: ") -> out[id] = line.substringAfter(": ").trim().toDouble() to null
                line.startsWith("  equipped_weight: ") -> out[id] = out.getValue(id).first to line.substringAfter(": ").trim().toDouble()
            }
        }
        out
    }

    @Test
    fun `weight reducing gear makes the player lighter when worn`() {
        // Boots of lightness, Spotted cape, Spottier cape, Penance gloves.
        mapOf(88 to -4.535, 10069 to -2.267, 10071 to -4.535, 10553 to -4.535).forEach { (id, worn) ->
            assertEquals(worn, weights.getValue(id).second, "item $id")
        }
    }

    @Test
    fun `ordinary items have the OSRS weight`() {
        assertEquals(8.0, weights.getValue(837).first) // Crossbow
        assertEquals(3.175, weights.getValue(4718).first) // Dharok's greataxe
    }
}
