package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * SPELER-20261231-18/-19 (owner 'head trophy space kq head wordt niet herkend'): in rev 667 a head and its stuffed copy have the same name
 * ("Kq head" 7981 and 7988), so nobody could see which one the wall wants. The stuffed ten get their OSRS names and OSRS's "Unstuff"
 * (inventory option 4). Only the name and that option change; the Grand Exchange flag is GeFlagAddCacheTool's (`ge_flag_add.txt`).
 *
 * Usage: PohTrophyItemTool [plan|--apply] (the live train runs it bare and then with --apply).
 */
object PohTrophyItemTool {
    private val GAME_CACHE = RspsPaths.data("cache")
    private val FILE_SERVER_CACHE = RspsPaths.root("file-server/cache")
    private const val INDEX_ITEMS = 19
    private const val NAME = 2
    private const val OPTION_4 = 38

    /** Item -> (name now, OSRS name). */
    val NAMES: Map<Int, Pair<String, String>> =
        mapOf(
            7982 to ("Crawling hand" to "Stuffed crawling hand"),
            7983 to ("Cockatrice head" to "Stuffed cockatrice head"),
            7984 to ("Basilisk head" to "Stuffed basilisk head"),
            7985 to ("Kurask head" to "Stuffed kurask head"),
            7986 to ("Abyssal head" to "Stuffed abyssal head"),
            7987 to ("Kbd heads" to "Stuffed kbd heads"),
            7988 to ("Kq head" to "Stuffed kq head"),
            7990 to ("Big bass" to "Stuffed big bass"),
            7992 to ("Big swordfish" to "Stuffed big swordfish"),
            7994 to ("Big shark" to "Stuffed big shark"),
        )

    fun edited(bytes: ByteArray, name: String): ByteArray = ItemDefCodec.cloneWithOverrides(bytes, mapOf(NAME to name, OPTION_4 to "Unstuff"))

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args || "apply" in args
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(GAME_CACHE)
        try {
            NAMES.forEach { (item, names) ->
                val bytes = library.data(INDEX_ITEMS, item ushr 8, item and 0xFF) ?: error("item $item missing")
                val now = ItemDefCodec.readName(bytes)
                if (now == names.second) {
                    println("ALREADY_APPLIED item=$item")
                    return@forEach
                }
                check(now == names.first) { "item $item is named '$now', expected '${names.first}'" }
                val out = edited(bytes, names.second)
                check(ItemDefCodec.readName(out) == names.second) { "item $item: name not readable after the edit" }
                println("ITEM $item '$now' -> '${names.second}' ${ItemDefCodec.describeOpcodes(out)}")
                mutations += CacheMutation(INDEX_ITEMS, item ushr 8, item and 0xFF, out, "item $item: ${names.second} (OSRS name, Unstuff)", CacheItemProbeTool.sha1(bytes))
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO")
            return
        }
        val tx = CacheTransaction(listOf(GAME_CACHE, FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        preflight.forEach { println("PREFLIGHT $it") }
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (!apply) {
            println("PLAN_ONLY transaction=${tx.id} mutations=${mutations.size} (nothing written)")
            return
        }
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
    }
}
