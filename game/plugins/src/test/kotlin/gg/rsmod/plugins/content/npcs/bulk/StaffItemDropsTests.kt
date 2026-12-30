package gg.rsmod.plugins.content.npcs.bulk

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Audit 30-12: the Leech dropped a Rotten potato (5733), the tool of Jagex moderators. No monster drops one in RuneScape. */
class StaffItemDropsTests {
    @Test
    fun `no monster drops a rotten potato`() {
        val file = listOf("../../data", "../data", "data").map { File(it, "cfg/npcs/drop-tables.json") }.first { it.exists() }
        assertEquals(emptyList<String>(), file.readLines().filter { "\"item\":5733," in it }.map { it.take(60) })
    }
}
