package gg.rsmod.plugins.content.npcs.definitions.undeads

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * AUDIT-2612: Ankou level 75, 82 (4381, 4382) and 95 (15450, Catacombs) share the OSRS Wiki table 'Ankou#Regular' (x/100, dropsline
 * 26-12-2026), stored as data rows out of 100,000. The scripts only add the charms. Clue scroll (hard) 1/512 = clue/npc-sources.json.
 */
class AnkouDropsOsrsTests {
    private fun rows(file: String): JsonArray = JsonParser().parse(File("../../data/cfg/npcs/$file").readText()).asJsonArray

    private fun row(file: String, npc: Int): JsonObject = rows(file).map { it.asJsonObject }.single { it["id"].asInt == npc }

    @Test
    fun `level 75, 82 and 95 roll the OSRS regular table`() {
        val tables = listOf(4381, 4382).map { row("drop-tables.json", it) } + row("osrs-drop-tables.json", 15450)
        for (table in tables) {
            val main = table["main"].asJsonArray.map { it.asJsonObject }
            assertTrue(main.sumOf { it["slots"].asInt } in 90_000..100_000, "slots of ${table["id"]}")
            val got = main.map { "${it["item"].asInt} ${it["min"].asInt}-${it["max"].asInt} ${it["slots"].asInt}" }.toSet()
            listOf(
                "560 10-10 10000", // death rune
                "565 11-11 6000", // blood rune
                "565 5-5 3000",
                "563 2-2 7000", // law rune
                "890 5-14 4000", // adamant arrow
                "7936 15-15 5000", // pure essence, noted
                "447 3-7 2000", // mithril ore, noted
                "995 8-8 33000",
                "995 5-204 10000",
                "9008 1-1 3000", // left skull half
                "581 1-1 1000", // black robe
            ).forEach { assertTrue(it in got, "${table["id"]}: $it") }
        }
    }

    @Test
    fun `level 86 has dark fishing bait in place of the small coins, robe and skull half`() {
        val main = row("drop-tables.json", 4383)["main"].asJsonArray.map { it.asJsonObject }
        val got = main.map { "${it["item"].asInt} ${it["min"].asInt}-${it["max"].asInt} ${it["slots"].asInt}" }.toSet()
        listOf("25854 60-60 38000", "563 2-2 3000", "995 5-204 10000").forEach { assertTrue(it in got, it) }
        listOf(581, 9008).forEach { id -> assertTrue(main.none { it["item"].asInt == id }, "$id") }
        assertTrue(main.sumOf { it["slots"].asInt } <= 100_000)
    }

    @Test
    fun `the scripts only add charms`() {
        for (file in listOf("ankou_lvl_75.plugin.kts", "ankou_lvl_82.plugin.kts", "ankou_lvl_86.plugin.kts")) {
            val text = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/undeads/$file").readText()
            assertTrue("DropTableFactory.registerExtras(extras, *ids)" in text, file)
            assertFalse("main {" in text, file)
            assertEquals(4, Regex("""obj\(Items\.\w+_CHARM""").findAll(text).count(), file)
        }
    }
}
