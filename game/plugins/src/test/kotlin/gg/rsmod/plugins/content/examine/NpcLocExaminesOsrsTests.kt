package gg.rsmod.plugins.content.examine

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * HERC-NPC-LOC-EXAMINES (nachtrun 20-12): npc and object examines taken from the OSRS examines (donor Joshua-F/osrs-examines
 * npcs.csv + locs.csv, matched on the name through the OSRS 2686 cache; work/claude-scripts/probes/examine_npcloc_diff.py).
 */
class NpcLocExaminesOsrsTests {
    private fun examines(file: String): Map<Int, String?> {
        @Suppress("UNCHECKED_CAST")
        val rows = ObjectMapper(YAMLFactory()).readValue(File("../../data/cfg/$file"), List::class.java) as List<Map<String, Any?>>
        assertTrue(rows.size > 1000, "$file parses")
        return rows.associate { (it["id"] as Number).toInt() to it["examine"] as String? }
    }

    @Test
    fun `npc examines are the OSRS ones`() {
        val npcs = examines("npcs.yml")
        assertEquals("A graceful elf.", npcs[404]) // Eluned (was 'I can see fish swimming in the water.')
        assertEquals("A servant to the Duke of Lumbridge.", npcs[0]) // Hans
        assertEquals("Even the gods fear her.", npcs[13450]) // Nex
    }

    @Test
    fun `object examines are the OSRS ones`() {
        val locs = examines("objs.yml")
        assertEquals("It keeps greedy goblins away from the food.", locs[2200]) // Kitchen gate
        assertEquals("A home for rats.", locs[10346]) // Rat hole
    }

    // Audit 25-12: a 0x7f from a wiki strip marker in npcs.yml stopped the server at boot; wiki markup is no examine text either.
    @Test
    fun `no config file has a control character or wiki markup in its texts`() {
        val markup = Regex("UNIQ--|<(span|sup|br|ref)\\b|&bull;|\\\\n\\*")
        val wrong = listOf("npcs.yml", "items.yml", "objs.yml").flatMap { file ->
            File("../../data/cfg/$file").readLines().mapIndexedNotNull { i, line ->
                if (line.any { it.code < 32 && it != '\t' || it.code in 127..159 } || line.startsWith("  examine:") && markup.containsMatchIn(line)) "$file:${i + 1}" else null
            }
        }
        assertEquals(emptyList(), wrong)
    }
}
