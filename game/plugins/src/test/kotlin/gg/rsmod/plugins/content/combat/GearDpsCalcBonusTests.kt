package gg.rsmod.plugins.content.combat

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * GEAR-TRACE-COMPLEET/10: equipment bonuses taken over from the OSRS Wiki DPS calculator dump
 * (import-source/donors/github-1712/weirdgloop_osrs-dps-calc/cdn/json/equipment.json; OSRS id in the comment). Found with
 * work/claude-scripts/probes/gear_diff.py (items.yml next to the dump); only pieces with the same id or a unique OSRS name.
 */
class GearDpsCalcBonusTests {
    private val expected: Map<Int, Map<String, Int>> =
        mapOf(
            3194 to mapOf("defence_slash" to 1, "defence_crush" to 2), // Steel halberd (3194)
            6760 to mapOf("attack_speed" to 6), // Guthix mjolnir (6760)
            6762 to mapOf("attack_speed" to 6), // Saradomin mjolnir (6762)
            6764 to mapOf("attack_speed" to 6), // Zamorak mjolnir (6764)
            7439 to mapOf("melee_strength" to 26), // Spatula (7439)
            7539 to mapOf("defence_stab" to 5, "defence_slash" to 4), // Crab helmet (7539)
            8856 to mapOf("defence_ranged" to 7), // Defensive shield (8856)
            9341 to mapOf("ranged_strength" to 122), // Dragon bolts (21905)
            10858 to mapOf("attack_speed" to 6), // Shadow sword (10858)
            23918 to mapOf("defence_slash" to 1), // Viggora's chainmace (22542)
            23921 to mapOf("defence_slash" to 0), // Ursine chainmace (27657)
            24653 to mapOf("attack_stab" to 108, "attack_slash" to -2, "attack_crush" to 57, "melee_strength" to 67), // Keris partisan of amascut (30891)
        )

    @Test
    fun `gear bonuses equal the OSRS dps-calc equipment dump`() {
        val items: JsonNode = ObjectMapper(YAMLFactory()).readTree(Paths.get("..", "..", "data", "cfg", "items.yml").toFile())
        val byId = items.associateBy { it.path("id").asInt() }
        for ((id, fields) in expected) {
            val equipment = byId.getValue(id).path("equipment")
            for ((field, value) in fields) {
                assertEquals(value, equipment.path(field).asInt(), "item $id $field")
            }
        }
    }
}
