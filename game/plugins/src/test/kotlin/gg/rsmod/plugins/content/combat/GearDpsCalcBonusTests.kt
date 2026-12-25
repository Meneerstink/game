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
            1359 to mapOf("attack_speed" to 5), // Rune axe
            2460 to mapOf("attack_speed" to 4), // Assorted flowers
            2472 to mapOf("attack_speed" to 4), // Mixed flowers
            3194 to mapOf("defence_slash" to 1, "defence_crush" to 2), // Steel halberd (3194)
            1259 to mapOf("defence_crush" to 0), // Adamant spear (p)
            5016 to mapOf("equip_type" to -1), // Bone spear
            5712 to mapOf("defence_crush" to 0), // Adamant spear (p+)
            5726 to mapOf("defence_crush" to 0), // Adamant spear (p++)
            6739 to mapOf("attack_speed" to 5), // Dragon axe
            6760 to mapOf("attack_speed" to 6), // Guthix mjolnir (6760)
            6762 to mapOf("attack_speed" to 6), // Saradomin mjolnir (6762)
            6764 to mapOf("attack_speed" to 6), // Zamorak mjolnir (6764)
            7439 to mapOf("melee_strength" to 26), // Spatula (7439)
            7539 to mapOf("defence_stab" to 5, "defence_slash" to 4), // Crab helmet (7539)
            8856 to mapOf("defence_ranged" to 7), // Defensive shield (8856)
            8880 to mapOf("attack_speed" to 5), // Dorgeshuun crossbow
            9181 to mapOf("attack_speed" to 6), // Mithril crossbow
            9341 to mapOf("ranged_strength" to 122), // Dragon bolts (21905)
            10336 to mapOf("attack_magic" to -10), // 3rd Age vambraces
            10368 to mapOf("prayer" to 1), // Zamorak bracers
            10370 to mapOf("prayer" to 1), // Zamorak d'hide body
            10376 to mapOf("prayer" to 1), // Guthix bracers
            10378 to mapOf("prayer" to 1), // Guthix d'hide body
            10384 to mapOf("prayer" to 1), // Saradomin bracers
            10386 to mapOf("prayer" to 1), // Saradomin d'hide body
            10858 to mapOf("attack_speed" to 6), // Shadow sword (10858)
            23916 to mapOf("defence_slash" to 1), // Viggora's chainmace (u) (22542)
            23918 to mapOf("defence_slash" to 1), // Viggora's chainmace (22542)
            23919 to mapOf("defence_slash" to 0), // Ursine chainmace (u) (27657)
            23921 to mapOf("defence_slash" to 0), // Ursine chainmace (27657)
            // GEAR-DIFF-REST-1812: salamanders have no ranged strength in OSRS (Flare); Scorch/Blaze get their own max hit.
            10146 to mapOf("ranged_strength" to 0, "melee_strength" to 31), // Orange salamander (10146)
            10147 to mapOf("ranged_strength" to 0, "melee_strength" to 49), // Red salamander (10147)
            10148 to mapOf("ranged_strength" to 0, "melee_strength" to 71), // Black salamander (10148)
            10149 to mapOf("ranged_strength" to 0, "melee_strength" to 22), // Swamp lizard (10149)
            10501 to mapOf("attack_ranged" to 0, "ranged_strength" to 0), // Snowball (10501)
            23926 to mapOf("attack_speed" to 5), // Thammaron's sceptre (a) (27785)
            23931 to mapOf("attack_speed" to 5), // Accursed sceptre (a) (27676)
            25710 to mapOf("attack_speed" to 5), // Western banner 2 (13142)
            24653 to mapOf("attack_stab" to 108, "attack_slash" to -2, "attack_crush" to 57, "melee_strength" to 67), // Keris partisan of amascut (30891)
        )

    private val byId by lazy {
        val items: JsonNode = ObjectMapper(YAMLFactory()).readTree(Paths.get("..", "..", "data", "cfg", "items.yml").toFile())
        items.associateBy { it.path("id").asInt() }
    }

    @Test
    fun `gear bonuses equal the OSRS dps-calc equipment dump`() {
        for ((id, fields) in expected) {
            val equipment = byId.getValue(id).path("equipment")
            for ((field, value) in fields) {
                assertEquals(value, equipment.path(field).asInt(), "item $id $field")
            }
        }
    }

    @Test
    fun `trimmed dragonhide has the same defence bonuses as the untrimmed pieces`() {
        val trimmedByBase = mapOf(
            1135 to listOf(7370, 7372), // Green bodies
            2499 to listOf(7374, 7376), // Blue bodies
            1099 to listOf(7378, 7380), // Green chaps
            2493 to listOf(7382, 7384), // Blue chaps
        )
        val bonuses = listOf("defence_stab", "defence_slash", "defence_crush", "defence_magic", "defence_ranged")
        for ((baseId, trimmedIds) in trimmedByBase) {
            val base = byId.getValue(baseId).path("equipment")
            for (trimmedId in trimmedIds) {
                val trimmed = byId.getValue(trimmedId).path("equipment")
                for (bonus in bonuses) {
                    assertEquals(base.path(bonus).intValue(), trimmed.path(bonus).intValue(), "item $trimmedId $bonus")
                }
            }
        }
    }

    @Test
    fun `poisoned spears and hastae keep their four tick attack speed`() {
        // Same OSRS IDs, with one shared speed per family in each Wiki equipment box.
        val poisonedVariants = listOf(
            1251, 1253, 1255, 1257, 1259, 1261, 1263, 4582,
            5704, 5706, 5708, 5710, 5712, 5714, 5716, 5718, 5720, 5722, 5724, 5726, 5728, 5730, 5734, 5736,
            11379, 11382, 11384, 11386, 11389, 11391, 11393, 11396, 11398,
            11400, 11403, 11405, 11407, 11410, 11412, 11414, 11417, 11419,
        )
        for (id in poisonedVariants) {
            assertEquals(4, byId.getValue(id).path("equipment").path("attack_speed").asInt(), "item $id attack speed")
        }
    }

    @Test
    fun `salamander Blaze max hit follows the OSRS dps-calc formula`() {
        val f = gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
        // dps-calc: trunc((magic * (factor + 64) + 320) / 640); at 99 Magic: lizard 19, orange 19, red 22, black 24.
        assertEquals(19, f.salamanderBlazeMaxHit(99, f.salamanderBlazeFactor(gg.rsmod.plugins.api.cfg.Items.SWAMP_LIZARD)!!))
        assertEquals(19, f.salamanderBlazeMaxHit(99, f.salamanderBlazeFactor(gg.rsmod.plugins.api.cfg.Items.ORANGE_SALAMANDER)!!))
        assertEquals(22, f.salamanderBlazeMaxHit(99, f.salamanderBlazeFactor(gg.rsmod.plugins.api.cfg.Items.RED_SALAMANDER)!!))
        assertEquals(24, f.salamanderBlazeMaxHit(99, f.salamanderBlazeFactor(gg.rsmod.plugins.api.cfg.Items.BLACK_SALAMANDER)!!))
    }
}
