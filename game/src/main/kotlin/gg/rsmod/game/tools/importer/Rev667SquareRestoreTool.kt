package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.io.File

/**
 * Puts a map square's tile file (`m<x>_<z>`) and loc file (`l<x>_<z>`) back to the bytes of the original rev-667 cache
 * (reference/openrs2_667, read only), through a [CacheTransaction] on both caches. For squares an OSRS region import replaced although
 * our 667 map has content there. First use: 13123 = the south part of the Pollnivneach Slayer Dungeon, which the 'tob-area' import
 * (2026-11-05) overwrote with a Theatre of Blood room (POLLNIVNEACH-TOB-VAK-2312).
 *
 * Usage: `./gradlew :game:runRev667SquareRestoreTool --args="<square> plan|apply"`
 */
object Rev667SquareRestoreTool {
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size == 2 && args[1] in setOf("plan", "apply")) { "Usage: <square> plan|apply" }
        val square = args[0].toInt()
        val mode = args[1]
        val key = Rev667RegionProbeTool.loadKeys(File(FeroxImportTool.XTEAS_FILE))[square]
        val mapName = OsrsRegionImportTool.mapName(square)
        val locName = OsrsRegionImportTool.locName(square)
        val (originalMap, originalLocs) = readSquare(NpcPristineRestoreTool.PRISTINE_CACHE, mapName, locName, key)
        val (currentMap, currentLocs) = readSquare(FeroxImportTool.GAME_CACHE, mapName, locName, key)
        val mutations = listOf(Triple(currentMap, originalMap, null as IntArray?), Triple(currentLocs, originalLocs, key)).mapNotNull { (current, original, xtea) ->
            println("GROUP ${current.group} current=${current.bytes.size}b rev667=${original.bytes.size}b same=${original.bytes.contentEquals(current.bytes)}")
            if (original.bytes.contentEquals(current.bytes)) null
            else CacheMutation(FeroxImportTool.MAP_INDEX, current.group, 0, original.bytes, "square $square group ${current.group} back to rev 667",
                CacheItemProbeTool.sha1(current.bytes), xtea = xtea)
        }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val tx = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        preflight.forEach { println("PREFLIGHT $it") }
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (mode == "plan") return println("PLAN_ONLY transaction=${tx.id} (nothing written)")
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
    }

    private class MapFile(val group: Int, val bytes: ByteArray)

    private fun readSquare(cache: String, mapName: String, locName: String, key: IntArray?): Pair<MapFile, MapFile> {
        val library = CacheLibrary(cache)
        try {
            val maps = library.index(FeroxImportTool.MAP_INDEX)
            val map = maps.archive(mapName) ?: error("$mapName missing in $cache")
            val locs = maps.archive(locName, key) ?: error("$locName missing or unreadable in $cache")
            return MapFile(map.id, map.file(0)!!.data!!) to MapFile(locs.id, locs.file(0)!!.data!!)
        } finally {
            library.close()
        }
    }
}
