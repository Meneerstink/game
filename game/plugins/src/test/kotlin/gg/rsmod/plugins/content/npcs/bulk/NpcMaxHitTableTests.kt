package gg.rsmod.plugins.content.npcs.bulk

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Night run 31-12: the strength bonuses of combat-defs.json were solved for a formula without OSRS's +9 on an npc's level, while the server
 * adds it. Most monsters hit 1 too high, level 1 ones ten times (Torcher 115 for 12, A Doubt 503 for 8). Source: OSRS Wiki infobox max hit.
 */
class NpcMaxHitTableTests {
    private fun rows(file: String): List<JsonObject> =
        File("../../data/cfg/npcs/$file").reader().use { JsonParser().parse(it).asJsonArray.map { row -> row.asJsonObject } }

    private fun formula(row: JsonObject): Int? {
        val bonuses = row.get("bonuses")?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val ranged = when (row.get("style").asString.uppercase()) { "RANGED" -> true; "MAGIC" -> return null; else -> false }
        val bonus = bonuses.get(if (ranged) "ranged_strength_bonus" else "strength_bonus")?.asInt ?: 0
        if (bonus == 0) return null
        return floor(0.5 + (row.get(if (ranged) "ranged" else "strength").asInt + 9) * (bonus + 64) / 640.0).toInt()
    }

    @Test
    fun `a monster with a strength bonus hits as high as its row says`() {
        val rows = rows("combat-defs.json").filter { formula(it) != null && it.get("max_hit").asInt > 0 }
        assertTrue(rows.size > 500, "${rows.size} rows have a bonus")
        val wrong = rows.filter { formula(it) != it.get("max_hit").asInt }.map { "${it.get("id")} ${it.get("name")}: ${formula(it)} for ${it.get("max_hit")}" }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun `monsters that fight with magic have an attack of their own`() {
        // Without one the shared magic combat has no spell to cast and the monster never hurts anybody (39 of the 45 cave horrors).
        val attacks = rows("npc-attacks.json").associateBy { it.get("id").asInt }
        for (id in listOf(4353, 4354, 4355, 4356, 4357)) assertEquals(90, highest(attacks.getValue(id)), "cave horror $id")
        assertEquals(50, highest(attacks.getValue(15612))); assertEquals(50, highest(attacks.getValue(15613))) // Dark wizards of Kourend
        assertEquals(70, highest(attacks.getValue(15968))) // Necromancer of Kourend
    }

    private fun highest(row: JsonObject): Int =
        row.getAsJsonArray("attacks").flatMap { it.asJsonObject.getAsJsonArray("hits") }
            .filter { it.asJsonObject.get("offense").asString != "damage" } // a share of the player's own hitpoints, set by onHitRoll
            .maxOf { it.asJsonObject.get("max").asInt }
}
