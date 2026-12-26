package gg.rsmod.game.service.game

import gg.rsmod.game.fs.def.NpcDef
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NpcExamineTests {
    private fun npc(id: Int, name: String, examine: String? = null) = NpcDef(id).apply { this.name = name; this.examine = examine }

    @Test
    fun `a named npc without examine takes the most common line of its name`() {
        val goblin = npc(4, "Goblin")
        val own = npc(5, "goblin", "My own line.")
        val nameless = npc(6, "")
        val stranger = npc(7, "Nobody else")
        NpcMetadataService.fillMissingExamines(
            listOf(npc(1, "Goblin", "An ugly green creature."), npc(2, "Goblin", "An ugly green creature."), npc(3, "Goblin", "A goblin child."), goblin, own, nameless, stranger),
        )
        assertEquals("An ugly green creature.", goblin.examine)
        assertEquals("My own line.", own.examine)
        assertNull(nameless.examine)
        assertNull(stranger.examine)
    }

    @Test
    fun `npcs in the world that answered nothing have a line now`() {
        val file = listOf("../data/cfg/npcs.yml", "data/cfg/npcs.yml").map(::File).first { it.exists() }
        val ids = file.readLines().filter { it.startsWith("- id: ") }.map { it.removePrefix("- id: ").trim().toInt() }.toSet()
        // Waterfiend, God Wars Hobgoblin, Ranged instructor, Cornelius.
        for (id in listOf(5361, 6275, 1861, 3569)) assertTrue(id in ids, "npc $id")
    }
}
