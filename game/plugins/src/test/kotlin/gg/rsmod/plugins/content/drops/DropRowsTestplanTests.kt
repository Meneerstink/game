package gg.rsmod.plugins.content.drops

import com.google.gson.JsonParser
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * TESTPLAN-3012: the OSRS Mugger, Pirate and Thief left two sets of Bones (the Wiki lists the row twice, once for free players) and the Wolf left
 * Bones next to its Wolf bones. OSRS Wiki: "Bones 1, Always" and for the Wolf only "Wolf bones 1, Always".
 */
class DropRowsTestplanTests {
    @Test
    fun `no monster has the same guaranteed row twice`() {
        val double =
            listOf("drop-tables.json", "osrs-drop-tables.json").flatMap { file ->
                JsonParser().parse(File("../../data/cfg/npcs/$file").readText()).asJsonArray.map { it.asJsonObject }
                    .filter { row -> row["guaranteed"]?.asJsonArray?.map { it.toString() }?.let { it.size != it.toSet().size } == true }
                    .map { "$file ${it["id"].asInt} ${it["name"].asString}" }
            }
        assertEquals(emptyList(), double)
    }

    @Test
    fun `the level 11 wolf leaves wolf bones only`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/animals/wolf_lvl_11.plugin.kts").readText()
        assertFalse("Items.BONES" in source)
    }

    /** OSRS Wiki Zombie, members' worlds: 10 coins 10/128 at level 24 and 11/128 at level 13; the free players' 40/128 and 36/128 were in the table. */
    @Test
    fun `a zombie gives 10 coins at the members' rate`() {
        val rows = JsonParser().parse(File("../../data/cfg/npcs/drop-tables.json").readText()).asJsonArray.map { it.asJsonObject }
        for ((npc, slots) in listOf(76 to 7812, 5314 to 7812, 4393 to 7812, 5293 to 8594)) {
            val main = rows.single { it["id"].asInt == npc }["main"].asJsonArray.map { it.asJsonObject }
            assertEquals(slots, main.single { it["item"].asInt == 995 && it["min"].asInt == 10 }["slots"].asInt, "zombie $npc")
            assertEquals(true, main.sumOf { it["slots"].asInt } in 90_000..100_000, "zombie $npc")
        }
    }
}
