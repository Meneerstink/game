package gg.rsmod.plugins.content.mechanics.worldedit

import com.google.gson.Gson
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.plugins.testutil.RealMapWorld
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NpcServiceSceneryTests {
    private data class EditFile(val edits: List<WorldEdits.Edit>)

    @Test
    fun `Varrock reward tent removal clears its tile`() {
        assertRemoval(11448, Tile(3206, 3433, 0)) { world, tile ->
            assertFalse(world.collision.isClipped(tile), "Varrock square should be open where the tent stood")
        }
    }

    @Test
    fun `Falador photo booth removal opens its tile while keeping adjacent clipping`() {
        assertRemoval(46396, Tile(2928, 3323, 0)) { world, tile ->
            val blocked = Direction.NESW.filter { world.collision.isBlocked(tile, it, projectile = false) }
            assertTrue(blocked.isNotEmpty(), "Keep the adjacent scenery's collision")
            assertTrue(blocked.size < Direction.NESW.size, "Remove the booth's full-tile collision: $blocked")
        }
    }

    private fun assertRemoval(id: Int, tile: Tile, assertCollision: (World, Tile) -> Unit) {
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
            assertCollision(world, tile)
        } finally {
            world.filestore.close()
        }
    }
}
