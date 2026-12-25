package gg.rsmod.game.tools.importer

import kotlin.test.*

class OsrsUnderwaterMapToolTests {
    private class Tile(val depth: Int, val overlay: Int, val underlay: Int)

    /** Reads the bytes as the client does: one level, x outer, z inner. */
    private fun decode(bytes: ByteArray): Array<Array<Tile>> {
        var at = 0
        val tiles =
            Array(64) {
                Array(64) {
                    var depth = 0
                    var overlay = 0
                    var underlay = 0
                    while (true) {
                        val code = bytes[at++].toInt() and 0xFF
                        if (code == 0) break
                        if (code == 1) {
                            depth = bytes[at++].toInt() and 0xFF
                            break
                        }
                        if (code <= 49) overlay = bytes[at++].toInt() and 0xFF else if (code > 81) underlay = code - 81
                    }
                    Tile(depth, overlay, underlay)
                }
            }
        assertEquals(bytes.size, at, "every byte belongs to a tile")
        return tiles
    }

    @Test fun `a pond gets a bank, deeper steps and a hidden rest`() {
        val tiles = decode(OsrsUnderwaterMapTool.underwater { x, z -> x in 10..29 && z in 10..29 })
        assertEquals(OsrsUnderwaterMapTool.BED_UNDERLAY, tiles[10][10].underlay)
        assertEquals(0, tiles[10][10].overlay)
        assertEquals(OsrsUnderwaterMapTool.HIDDEN_OVERLAY, tiles[9][10].overlay)
        assertEquals(0, tiles[9][10].depth)
        assertEquals(listOf(2, 6, 10, 14, 16, 16), (10..15).map { tiles[it][20].depth })
        assertEquals(listOf(16, 14, 10, 6, 2, 0), (26..31).map { tiles[it][20].depth })
    }

    @Test fun `water runs on across the square border and into squares without a map`() {
        val sea = decode(OsrsUnderwaterMapTool.underwater { x, _ -> if (x < 0) null else true })
        assertTrue(sea.all { row -> row.all { it.depth == 16 && it.overlay == 0 } })
        val shore = decode(OsrsUnderwaterMapTool.underwater { x, _ -> x < 64 })
        assertEquals(listOf(16, 14, 10, 6), (60..63).map { shore[it][30].depth })
    }
}
