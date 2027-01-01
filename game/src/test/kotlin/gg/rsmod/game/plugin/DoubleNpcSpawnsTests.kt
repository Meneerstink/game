package gg.rsmod.game.plugin

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.*

/** NPC-DUBBEL-0101: the bankers of 41 banks stood there twice, once from the spawn file and once from the bank list. */
class DoubleNpcSpawnsTests {
    private val repo = PluginRepository(mockk<World>(relaxed = true))

    private fun npc(id: Int, x: Int, z: Int, static: Boolean = false, height: Int = 0): Npc = mockk<Npc>(relaxed = true).also {
        every { it.id } returns id
        every { it.tile } returns Tile(x, z, height)
        every { it.static } returns static
    }

    @Test fun `the same npc on the same tile stands there once, the one that stays in place wins`() {
        val walking = npc(494, 2583, 3422)
        val behindTheBooth = npc(494, 2583, 3422, static = true)
        repo.npcSpawns += listOf(walking, npc(495, 2583, 3423), behindTheBooth)
        assertEquals(1, repo.dropDoubleNpcSpawns())
        assertEquals(2, repo.npcSpawns.size)
        assertTrue(behindTheBooth in repo.npcSpawns && walking !in repo.npcSpawns)
    }

    @Test fun `neighbours, another floor and another npc on the tile all stay`() {
        repo.npcSpawns += listOf(npc(494, 10, 10), npc(494, 10, 11), npc(494, 10, 10, height = 1), npc(495, 10, 10))
        assertEquals(0, repo.dropDoubleNpcSpawns())
        assertEquals(4, repo.npcSpawns.size)
    }

    @Test fun `a monster in a tree gets the free tile next to it as his post, every row of the table is a real move`() {
        val table = Paths.get("../data/cfg/npcs/spawn-free-tiles.tsv")
        val rows = Files.readAllLines(table).filter { !it.startsWith("#") }.map { it.split('\t') }
        assertTrue(rows.size > 100 && rows.map { it.take(4) }.toSet().size == rows.size)
        rows.forEach { r -> assertTrue(r[1] != r[4] || r[2] != r[5], r.toString()) }
        val guard = npc(9, 3008, 3324)
        val upstairs = npc(9, 3008, 3324, height = 1)
        repo.npcSpawns += listOf(guard, upstairs)
        assertEquals(1, repo.freeStuckNpcSpawns(table))
        val to = rows.single { it[0] == "9" && it[1] == "3008" && it[2] == "3324" }.let { Tile(it[4].toInt(), it[5].toInt(), 0) }
        verify { guard.tile = to }
        verify { guard.spawnTile = to }
        verify(exactly = 0) { upstairs.tile = any() }
    }
}
