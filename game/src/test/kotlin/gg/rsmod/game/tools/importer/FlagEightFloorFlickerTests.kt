package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.*

/** ZAND-FLIKKER-TOA-2012: the level-0 floor under a level-1 flag-8 floor (OSRS paints level 1 over it) is removed, nothing else. */
class FlagEightFloorFlickerTests {
    private val hidden = setOf(42)

    private fun sample(): Rev667TileMap {
        val map = Rev667TileMap()
        map.trailing = byteArrayOf(0, 1, 2, 127)
        for (p in 0..3) for (x in 0..63) for (z in 0..63) map.tiles[p][x][z].apply {
            if (p == 1) height = z % 2 // explicit 0 and 1 both mean: on the level below
            if (p == 0) { underlayId = 55; overlayId = 7; overlayShape = 2; overlayRotation = 1; flags = 1; height = (x + z) % 200 }
        }
        // Row 0: level-1 flag-8 floors that cover the whole tile -> level 0 removed.
        map.tiles[1][0][0].apply { flags = 8; underlayId = 60 }
        map.tiles[1][0][1].apply { flags = 8 or 2; overlayId = 9 }
        map.tiles[1][0][2].apply { flags = 8; overlayId = 9; overlayShape = 5; underlayId = 60 }
        map.tiles[1][0][4].apply { flags = 8; overlayId = 42; overlayShape = 3; overlayRotation = 2; underlayId = 60 }
        map.tiles[0][0][4].apply { overlayId = 42; overlayShape = 3; overlayRotation = 2 } // same masked shape: paints the same area
        // Row 1: kept.
        map.tiles[1][1][6].apply { flags = 8; overlayId = 42; overlayShape = 3; overlayRotation = 1; underlayId = 60 }
        map.tiles[0][1][6].apply { overlayId = 42; overlayShape = 3; overlayRotation = 2 } // other rotation: lower paints more
        map.tiles[1][0][3].apply { flags = 8; overlayId = 42; underlayId = 60 } // full hidden overlay: nothing painted
        map.tiles[1][1][0].apply { flags = 8; overlayId = 42 } // hidden overlay only: the level-0 floor shows through
        map.tiles[1][1][1].apply { flags = 8; overlayId = 9; overlayShape = 5 } // shaped overlay, rest of the tile open
        map.tiles[1][1][2].apply { underlayId = 60 } // no flag 8: drawn on level 1 itself
        map.tiles[1][1][3].apply { flags = 8 } // empty level-1 tile
        map.tiles[1][1][4].apply { flags = 8; underlayId = 60; height = -1 } // no height byte: 960 higher, no z-fight
        map.tiles[1][1][5].apply { flags = 8; underlayId = 60; height = 4 } // raised: visible from the side in OSRS too
        map.tiles[0][2][0].apply { underlayId = 0; overlayId = 0 }
        map.tiles[1][2][0].apply { flags = 8; underlayId = 60 } // nothing under it to remove
        return map
    }

    @Test fun `only fully covered level-0 floors under flag-8 go and every other byte stays`() {
        val original = sample()
        val bytes = Rev667TileCodec.encode(original)
        val (patched, count) = requireNotNull(FlagEightFloorFlickerTool.patch(bytes, hidden))
        assertEquals(4, count)
        val expected = Rev667TileCodec.decode(bytes)
        for (z in listOf(0, 1, 2, 4)) expected.tiles[0][0][z].apply { underlayId = 0; overlayId = 0; overlayShape = 0; overlayRotation = 0 }
        assertContentEquals(Rev667TileCodec.encode(expected), patched)
        val after = Rev667TileCodec.decode(patched)
        assertEquals(1, after.tiles[0][0][0].flags, "collision flags stay")
        assertEquals(1, after.tiles[0][0][1].height, "height stays")
        assertNull(FlagEightFloorFlickerTool.patch(patched, hidden), "second run changes nothing")
    }

    @Test fun `whole-tile rule follows hidden overlays and shapes`() {
        fun tile(u: Int, o: Int, s: Int) = Rev667Tile().apply { underlayId = u; overlayId = o; overlayShape = s }
        assertTrue(FlagEightFloorFlickerTool.coversWholeTile(tile(5, 0, 0), hidden))
        assertTrue(FlagEightFloorFlickerTool.coversWholeTile(tile(0, 9, 0), hidden))
        assertTrue(FlagEightFloorFlickerTool.coversWholeTile(tile(5, 9, 4), hidden))
        assertFalse(FlagEightFloorFlickerTool.coversWholeTile(tile(0, 9, 4), hidden))
        assertFalse(FlagEightFloorFlickerTool.coversWholeTile(tile(5, 42, 0), hidden))
        assertFalse(FlagEightFloorFlickerTool.coversWholeTile(tile(0, 42, 0), hidden))
        assertFalse(FlagEightFloorFlickerTool.coversWholeTile(tile(0, 0, 0), hidden))
        assertFalse(FlagEightFloorFlickerTool.drawsSomething(tile(0, 42, 0), hidden))
        assertFalse(FlagEightFloorFlickerTool.drawsSomething(tile(0, -5, 0), setOf(251)), "map ids are read as unsigned bytes")
        assertFalse(FlagEightFloorFlickerTool.coversWholeTile(tile(0, -5, 0), setOf(251)))
    }

    @Test fun `real ToA lobby has no flicker floor left after the patch and keeps every upper level`() {
        val library = CacheLibrary(RspsPaths.data("cache"), false, null)
        try {
            val hiddenReal = FlagEightFloorFlickerTool.hiddenOverlays(library)
            assertTrue(hiddenReal.isNotEmpty(), "the client's invisible ff00ff overlays exist")
            val bytes = requireNotNull(library.index(Rev667RegionProbeTool.MAP_INDEX).archive("m52_142", null)?.file(0)?.data)
            val before = Rev667TileCodec.decode(bytes)
            val patched = FlagEightFloorFlickerTool.patch(bytes, hiddenReal)?.first ?: bytes
            val after = Rev667TileCodec.decode(patched)
            assertTrue(FlagEightFloorFlickerTool.plan(after, hiddenReal).isEmpty())
            assertNull(FlagEightFloorFlickerTool.patch(patched, hiddenReal))
            for (p in 0..3) for (x in 0..63) for (z in 0..63) {
                val b = before.tiles[p][x][z]
                val a = after.tiles[p][x][z]
                assertEquals(b.flags, a.flags)
                assertEquals(b.height, a.height)
                if (p > 0) assertEquals(listOf(b.underlayId, b.overlayId, b.overlayShape, b.overlayRotation),
                    listOf(a.underlayId, a.overlayId, a.overlayShape, a.overlayRotation))
            }
            assertContentEquals(before.trailing, after.trailing)
        } finally {
            library.close()
        }
    }
}
