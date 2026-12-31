package gg.rsmod.plugins.content.n11

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SNELPLAN 31-12 blok F, groups 6-8: monster figures, the missing spawns, conversations and the Grand Exchange flags. */
class SnelplanF3112MonsterTests {
    private val cfg = "../../data/cfg/"
    private val content = "src/main/kotlin/gg/rsmod/plugins/content/"

    private fun rows(path: String): Map<Int, JsonObject> =
        (File(cfg + path).reader().use { JsonParser().parse(it) } as JsonArray).map { it.asJsonObject }.associateBy { it["id"].asInt }

    @Test
    fun `monster lifepoints and aggression follow the wiki`() {
        val defs = rows("npcs/combat-defs.json")
        val life = mapOf(13459 to 1200, 13457 to 1300, 7492 to 400, 7496 to 400, 1183 to 1050, 7610 to 1220, 7611 to 1220, 7612 to 1220)
        assertEquals(life, life.keys.associateWith { defs.getValue(it)["lifepoints"].asInt })
        val aggressive = (7492..7496) + (6753..6756) + (6764..6768) + (7622..7625) + listOf(6772, 7613, 7921, 9611, 14072)
        assertEquals(emptyList(), aggressive.filterNot { defs.getValue(it)["aggressive"].asBoolean })
        assertTrue("LIVING_ROCK_STRIKER) 3160 else 2000" in File(content + "npcs/definitions/other/living_rock_protector.plugin.kts").readText())
    }

    @Test
    fun `monster maximum hits follow the wiki`() {
        val attacks = rows("npcs/npc-attacks.json")
        val max = mapOf(13456 to 402, 7914 to 12, 7923 to 27, 9609 to 27, 7916 to 21, 1183 to 116, 6380 to 127, 6780 to 212, 6781 to 104, 8813 to 164, 15 to 39)
        val now = max.keys.associateWith { id -> attacks.getValue(id)["attacks"].asJsonArray.flatMap { it.asJsonObject["hits"].asJsonArray }.maxOf { it.asJsonObject["max"].asInt } }
        assertEquals(max, now)
    }

    @Test
    fun `no tile of the missing spawns is used twice`() {
        val text = File(content + "areas/spawns/spawns_osrs_missing.plugin.kts").readText().substringAfter("// SNELPLAN 31-12")
        val tiles = Regex("""(\d{4}), (\d{4}), (\d)(?=[,)])""").findAll(text).map { it.value }.toList()
        assertEquals(92, tiles.size)
        assertEquals(tiles.size, tiles.toSet().size)
    }

    @Test
    fun `npcs that only greeted now hold their own conversation`() {
        val rows = File(cfg + "npcs/transcript-dialogue.json").reader().use { JsonParser().parse(it).asJsonObject }
        for (id in listOf(69, 206, 2372, 3402, 8544, 678, 1065, 1076, 1822, 1881, 1926, 3241, 5498, 7747, 7751, 9362, 14081, 14112, 14120, 15417, 15700, 15794)) {
            assertTrue(rows["$id"]!!.asJsonObject["nodes"].asJsonArray.size() > 0, "$id")
        }
        // Purchases take the money the npc asks for.
        assertTrue("[995,25],[1931,1]" in rows["2321"].toString() && "[995,12]" in rows["7911"].toString() && "[995,2]" in rows["661"].toString())
        fun dead(nodes: JsonArray): Boolean =
            nodes.map { it.asJsonObject }.any { n ->
                when (n["t"].asString) {
                    "opt" -> n["o"].asJsonArray.any { it.asJsonArray[1].asJsonArray.size() == 0 || dead(it.asJsonArray[1].asJsonArray) }
                    "rnd" -> n["o"].asJsonArray.any { dead(it.asJsonArray) }
                    "cond" -> n["b"].asJsonArray.any { dead(it.asJsonArray[2].asJsonArray) }
                    else -> false
                }
            }
        assertEquals(emptyList(), listOf(661, 2321, 2684, 5922, 7911, 14081, 15726).filter { dead(rows["$it"]!!.asJsonObject["nodes"].asJsonArray) })
    }

    @Test
    fun `the cavalier mask and the ham shirt get the Grand Exchange flag`() {
        val ids = File(cfg + "ge/ge_flag_add.txt").readLines().map { it.trim() }
        assertTrue("11277" in ids && "11274" in ids)
    }
}
