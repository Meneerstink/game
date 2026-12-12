package gg.rsmod.plugins.content.mechanics.worldedit

import com.google.gson.Gson
import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.testutil.RealMapWorld
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NpcServiceSceneryTests {
    private data class EditFile(val edits: List<WorldEdits.Edit>)

    @Test
    fun `Varrock reward tent removal clears its tile`() {
        assertRemoval(11448, Tile(3206, 3433, 0))
    }

    @Test
    fun `Falador photo booth removal clears its tile`() {
        assertRemoval(46396, Tile(2928, 3323, 0))
    }

    private fun assertRemoval(id: Int, tile: Tile) {
        val edits = File("../../data/world_edits.json").reader().use {
            Gson().fromJson(it, EditFile::class.java).edits
        }
        val edit = edits.single { it.op == "remove" && it.id == id && it.tile == tile }
        val world = RealMapWorld.newWorld()
        try {
            val obj = WorldEdits.objectsAt(world, tile).single { it.id == id }
            assertTrue(obj.type == edit.type && obj.rot == edit.rot, "The edit describes the cache object")

            world.remove(obj)

            assertFalse(WorldEdits.objectsAt(world, tile).any { it.id == id })
            assertFalse(world.collision.isClipped(tile), "The removed object should no longer obstruct its tile")
        } finally {
            world.filestore.close()
        }
    }
}
