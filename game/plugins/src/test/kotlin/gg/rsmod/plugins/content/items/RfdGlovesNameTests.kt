package gg.rsmod.plugins.content.items

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** RFD-GLOVES-NAAM: the RFD gloves 7453-7462 carry their OSRS names (OSRS cache 2686 item defs), not 667's plain "Gloves". */
class RfdGlovesNameTests {
    private val osrs =
        listOf(
            "Hardleather gloves", "Bronze gloves", "Iron gloves", "Steel gloves", "Black gloves",
            "Mithril gloves", "Adamant gloves", "Rune gloves", "Dragon gloves", "Barrows gloves",
        )

    @Test
    fun `items yml names the ten RFD gloves like OSRS`() {
        val lines = File("../../data/cfg/items.yml").readLines()
        for ((k, want) in osrs.withIndex()) {
            val id = 7453 + k
            val at = lines.indexOfFirst { it.trim() == "- id: $id" }
            val name = lines[at + 1].substringAfter("name:").trim().trim('"')
            assertEquals(want, name, "item $id")
        }
    }
}
