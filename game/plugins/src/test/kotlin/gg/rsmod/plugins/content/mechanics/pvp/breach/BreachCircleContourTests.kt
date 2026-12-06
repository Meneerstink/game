package gg.rsmod.plugins.content.mechanics.pvp.breach

import com.displee.cache.CacheLibrary
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * BREACH-CIRKEL-HALF (owner 03-12 + 06-12 'de rode cirkel waar de breachmonster uit terecht komen laat nog op sommige plekken een
 * halve cirkel zien'): both red breach discs - the Breach spawner 62747 and the Boss Spawn 62748 every monster lands on - carry rev-667
 * loc opcode 21 (contoured ground), so on sloped ground they follow the terrain instead of sinking half under it (LocContourPatchTool:
 * 62747 tx-20261203-210121, 62748 tx-20261206-153636). Both caches (the server's and the file server's the client downloads).
 */
class BreachCircleContourTests {
    private fun ops(cache: String, id: Int): List<Int> {
        val lib = CacheLibrary(Paths.get("..", "..", "..", "..", cache).toFile().toString())
        try {
            val b = lib.data(16, id ushr 8, id and 0xFF) ?: error("loc $id missing in $cache")
            // The discs are short definitions; opcode 21 has no operand and comes last, right before the 0 terminator.
            return listOf(b[b.size - 2].toInt() and 0xFF, b.last().toInt() and 0xFF)
        } finally {
            lib.close()
        }
    }

    @Test
    fun `both breach discs follow the ground in both caches`() {
        for (cache in listOf("game/game/data/cache", "file-server/cache")) {
            for (id in listOf(BreachIds.BREACH_LOC, BreachIds.BOSS_SPAWN_LOC)) {
                assertTrue(ops(cache, id) == listOf(21, 0), "loc $id in $cache must end with opcode 21 (contoured ground) + 0")
            }
        }
    }
}
