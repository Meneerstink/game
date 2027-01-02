package gg.rsmod.plugins.content.npcs

import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** SPELER-20270102-36: monsters that exist only in 667 and are aggressive on the RuneScape Wiki; their source table had no flag for them. */
class LumbridgeCatacombsAggressionTests {
    @Test
    fun `the monsters of the Lumbridge Catacombs and the Vyrewatch guard attack by themselves`() {
        val ids = setOf(7913, 7914, 7915, 7922, 9607, 9608, 9609, 14100) + (7916..7920) + (7923..7928)
        val found = ObjectMapper().readTree(File("../../data/cfg/npcs/combat-defs.json")).filter { it["id"].asInt() in ids }
        assertEquals(ids, found.map { it["id"].asInt() }.toSet())
        assertEquals(emptyList(), found.filter { !it["aggressive"].asBoolean() }.map { it["name"].asText() })
    }
}
