package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * Feet on stairs, floors and steep banks the way Jagex did it (owner 2026-12-28 "akkoord neem uitgebreid de tijd").
 *
 * The rev-667 client puts a player at the height of the ground under his middle, and lifts him straight up by loc opcode 167 of
 * the ground decoration (type 22) on his tile. Where a stair or floor has no opcode 167, or one that is far above what is drawn,
 * his feet are in the step or above it. `locs` fills in that value; `tiles` changes single corner heights of the terrain.
 * The client reads both, the server does not: nothing walks differently.
 *
 * Table for `locs`:  id <tab> value now (0 = none) <tab> new value, in client units (512 = one tile).
 * Table for `tiles`: x <tab> z <tab> height byte now <tab> new height byte (level 0; height = byte * 32 units; -1 = derived, never written).
 *
 * Table for `states`: id <tab> states now <tab> new states: a changing object (opcode 77) whose last form also stands for the higher values.
 *   The flour bin of Zanaris (52548) knew only 0 and 1 and vanished with more flour in it; the bins of the other mills go up to 30.
 *
 * Usage: `GroundHeightTool locs|tiles|states <table.tsv> [--apply]`
 */
object GroundHeightTool {
    private const val STAND_HEIGHT = 167
    private const val STATES = 77

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size in 2..3 && args[0] in listOf("locs", "tiles", "states")) { "Usage: locs|tiles|states <table.tsv> [--apply]" }
        val rows = File(args[1]).readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line -> line.split('\t').map { it.trim() } }
        val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
        val mutations =
            try {
                when (args[0]) {
                    "locs" -> locs(library, rows)
                    "tiles" -> tiles(library, rows)
                    else -> states(library, rows)
                }
            } finally {
                library.close()
            }
        println("${args[0].uppercase()} rows=${rows.size} mutations=${mutations.size}")
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val tx = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        println("PREFLIGHT transaction=${tx.id} outcomes=${preflight.groupingBy { it.outcome }.eachCount()}")
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if ("--apply" !in args) return println("DRY_RUN transaction=${tx.id} (nothing written)")
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK")
    }

    private fun locs(library: CacheLibrary, rows: List<List<String>>): List<CacheMutation> =
        rows.mapNotNull { (id, now, wanted) ->
            val loc = id.toInt()
            val data = library.data(FeroxImportTool.LOC_INDEX, loc ushr 8, loc and 0xFF) ?: error("loc $loc missing")
            val current = standHeight(loc, data)
            if (current == wanted.toInt()) return@mapNotNull null
            check(current == now.toInt()) { "loc $loc stands at $current, the table expected $now" }
            val bytes = withStandHeight(loc, data, wanted.toInt())
            CacheMutation(FeroxImportTool.LOC_INDEX, loc ushr 8, loc and 0xFF, bytes, "loc $loc stand height $now -> $wanted", CacheItemProbeTool.sha1(data))
        }

    private fun states(library: CacheLibrary, rows: List<List<String>>): List<CacheMutation> =
        rows.mapNotNull { (id, now, wanted) ->
            val loc = id.toInt()
            val data = library.data(FeroxImportTool.LOC_INDEX, loc ushr 8, loc and 0xFF) ?: error("loc $loc missing")
            val at = RoyalHallLocTool.opcodePosition(loc, data, STATES)
            check(at >= 0) { "loc $loc has no states" }
            val current = (data[at + 5].toInt() and 0xFF) + 1
            if (current == wanted.toInt()) return@mapNotNull null
            check(current == now.toInt()) { "loc $loc has $current states, the table expected $now" }
            val bytes = withStates(loc, data, wanted.toInt())
            CacheMutation(FeroxImportTool.LOC_INDEX, loc ushr 8, loc and 0xFF, bytes, "loc $loc states $now -> $wanted", CacheItemProbeTool.sha1(data))
        }

    /** [def] whose opcode 77 has [count] states: the last one is repeated; every other byte stays as it is. */
    internal fun withStates(id: Int, def: ByteArray, count: Int): ByteArray {
        val at = RoyalHallLocTool.opcodePosition(id, def, STATES)
        val now = (def[at + 5].toInt() and 0xFF) + 1
        require(count in now..256) { "loc $id: $count states" }
        val end = at + 6 + now * 2
        val last = def.copyOfRange(end - 2, end)
        val out = (0 until count - now).fold(def.copyOf(end)) { a, _ -> a + last } + def.copyOfRange(end, def.size)
        out[at + 5] = (count - 1).toByte()
        Rev667LocType.decode(id, out)
        return out
    }

    private fun tiles(library: CacheLibrary, rows: List<List<String>>): List<CacheMutation> =
        rows.groupBy { it[0].toInt() shr 6 to (it[1].toInt() shr 6) }.mapNotNull { (square, changes) ->
            val name = "m${square.first}_${square.second}"
            val archive = library.index(Rev667RegionProbeTool.MAP_INDEX).archive(name) ?: error("$name missing")
            val bytes = archive.file(0)?.data ?: error("$name file 0 missing")
            val map = Rev667TileCodec.decode(bytes)
            check(Rev667TileCodec.encode(map).contentEquals(bytes)) { "$name does not round-trip byte-exact; refusing to edit" }
            changes.forEach { (x, z, now, wanted) ->
                val tile = map.tiles[0][x.toInt() and 63][z.toInt() and 63]
                check(tile.height == now.toInt() || tile.height == wanted.toInt()) { "$x,$z has height ${tile.height}, the table expected $now" }
                require(wanted.toInt() in 0..255 && wanted.toInt() != 1) { "$x,$z: $wanted is not a height the client can read (1 means 0)" }
                tile.height = wanted.toInt()
            }
            val edited = Rev667TileCodec.encode(map)
            if (edited.contentEquals(bytes)) return@mapNotNull null
            CacheMutation(Rev667RegionProbeTool.MAP_INDEX, archive.id, 0, edited, "$name: ${changes.size} corner heights", CacheItemProbeTool.sha1(bytes))
        }

    /** The value of opcode 167, 0 when the definition has none. */
    internal fun standHeight(id: Int, def: ByteArray): Int {
        val at = RoyalHallLocTool.opcodePosition(id, def, STAND_HEIGHT)
        return if (at < 0) 0 else ((def[at + 1].toInt() and 0xFF) shl 8) or (def[at + 2].toInt() and 0xFF)
    }

    /** [def] with opcode 167 set to [value]; every other byte stays as it is. */
    internal fun withStandHeight(id: Int, def: ByteArray, value: Int): ByteArray {
        require(value in 0..512) { "loc $id: stand height $value" }
        val operand = byteArrayOf((value shr 8).toByte(), value.toByte())
        val at = RoyalHallLocTool.opcodePosition(id, def, STAND_HEIGHT)
        val out =
            if (at >= 0) {
                def.copyOf().also {
                    it[at + 1] = operand[0]
                    it[at + 2] = operand[1]
                }
            } else {
                check(def.isNotEmpty() && def.last() == 0.toByte()) { "loc $id does not end with the opcode-0 terminator" }
                def.copyOf(def.size - 1) + byteArrayOf(STAND_HEIGHT.toByte()) + operand + byteArrayOf(0)
            }
        Rev667LocType.decode(id, out) // walks every opcode: throws on a malformed definition
        check(standHeight(id, out) == value) { "loc $id: stand height not readable after the edit" }
        return out
    }
}
