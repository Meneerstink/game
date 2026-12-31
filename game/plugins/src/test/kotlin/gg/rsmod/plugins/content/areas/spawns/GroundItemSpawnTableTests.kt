package gg.rsmod.plugins.content.areas.spawns

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** TESTPLAN-3012: the fixed ground items, read from the scripts themselves (source: ItemSpawnLine of the OSRS Wiki item pages). */
class GroundItemSpawnTableTests {
    private data class Row(val item: String, val amount: Int, val x: Int, val z: Int, val height: Int, val respawn: Int)

    private val line = Regex("""spawn_item\(item = Items\.(\w+), amount = (\d+), x = (\d+), z = (\d+)(?:, height = (\d))?, respawnCycles = (\d+)\)""")

    private val rows: List<Row> =
        File("src/main/kotlin/gg/rsmod/plugins/content").walkTopDown().filter { it.name.endsWith(".kts") }.flatMap { file ->
            line.findAll(file.readText()).map { m ->
                val (item, amount, x, z, height, respawn) = m.destructured
                Row(item, amount.toInt(), x.toInt(), z.toInt(), height.toIntOrNull() ?: 0, respawn.toInt())
            }
        }.toList()

    private fun at(item: String, x: Int, z: Int, height: Int = 0) = rows.single { it.item == item && it.x == x && it.z == z && it.height == height }

    @Test fun `no item lies twice on one tile and every one comes back`() {
        assertTrue(rows.size > 1500, "read ${rows.size} rows")
        assertEquals(emptyList(), rows.groupBy { listOf(it.item, it.x, it.z, it.height) }.filterValues { it.size > 1 }.keys.toList())
        assertEquals(emptyList(), rows.filter { it.respawn <= 0 || it.amount <= 0 })
    }

    @Test fun `the Wilderness spawns of the Wiki are there with their own respawn time`() {
        assertEquals(200, at("BLOOD_RUNE", 3283, 3819).respawn)
        assertEquals(50, at("WINE_OF_ZAMORAK", 2950, 3824).respawn)
        assertEquals(50, at("WINE_OF_ZAMORAK", 2931, 3515).respawn)
        assertEquals(500, at("GOLD_ORE", 3283, 3936, height = 3).respawn)
        assertEquals(2000, at("STEEL_PLATELEGS", 3184, 3733).respawn)
        assertEquals(2, at("BODY_RUNE", 3232, 3574).amount)
    }

    @Test fun `items of an upper floor lie on that floor`() {
        assertEquals(1, at("BLACK_SCIMITAR", 2572, 3284, height = 1).height)
        assertEquals(0, at("PIE_DISH", 3142, 3447).height)
        assertEquals(0, rows.count { it.item == "BLACK_SCIMITAR" && it.height == 0 && it.x == 2572 })
    }
}
