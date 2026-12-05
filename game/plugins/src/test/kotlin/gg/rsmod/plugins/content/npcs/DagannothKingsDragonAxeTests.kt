package gg.rsmod.plugins.content.npcs

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * N297/08 (GPT-B T4 FAIL 05-12 17:00: Collection Log Dagannoth Kings shows 9 of 10, Dragon hatchet missing): OSRS Wiki - every
 * Dagannoth King drops the Dragon axe at 1/128 (781 of 100,000 slots). Our item 6739 'Dragon hatchet' was in none of the three tables.
 */
class DagannothKingsDragonAxeTests {
    @Test
    fun `each Dagannoth King drops the Dragon hatchet at 1 in 128`() {
        val lines = File("../../data/cfg/npcs/drop-tables.json").readLines()
        for (king in listOf("Dagannoth Supreme", "Dagannoth Prime", "Dagannoth Rex")) {
            val row = lines.single { it.contains("\"name\":\"$king\"") }
            val main = row.substringAfter("\"main\":[").substringBefore("]")
            assertTrue(main.contains("{\"item\":6739,\"min\":1,\"max\":1,\"noted\":false,\"slots\":781}"), "$king main table lacks the Dragon hatchet 6739 at 781 slots")
        }
    }
}
