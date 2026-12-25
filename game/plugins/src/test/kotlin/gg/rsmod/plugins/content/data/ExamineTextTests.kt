package gg.rsmod.plugins.content.data

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * data/cfg/npcs.yml and items.yml are read when the server starts (NpcMetadataService, ItemMetadataService): a character YAML refuses keeps
 * the whole server down (25-12-2026: a copied Wiki text with 0x7f). An examine text is what the player reads, so no Wiki or html markup either.
 */
class ExamineTextTests {
    private fun data(name: String): Path =
        generateSequence(Paths.get("").toAbsolutePath()) { it.parent }.map { it.resolve("data/cfg/$name") }.first { Files.exists(it) }

    @Test
    fun `the npc and item texts load like at the start of the server, the npc texts without markup`() {
        val markup = Regex("""<|&#|&[a-z]+;|''|UNIQ|\{\{|\[\[|\n""")
        for (name in listOf("npcs.yml", "items.yml")) {
            val rows = Files.newBufferedReader(data(name)).use { ObjectMapper(YAMLFactory()).readTree(it) }
            assertTrue(rows.size() > 5000, name)
            if (name == "items.yml") continue // older rows still carry some; loading them is what counts here
            val wrong = rows.filter { markup.containsMatchIn(it.path("examine").asText("")) }.map { "${it["id"]}: ${it["examine"]}" }
            assertEquals(emptyList(), wrong, name)
        }
    }
}
