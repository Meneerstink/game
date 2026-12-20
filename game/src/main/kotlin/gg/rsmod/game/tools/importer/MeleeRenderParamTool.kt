package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * OSRS-ONTBREKEND-2012/01: the stand / walk / run set (item param 644) of the imported OSRS melee weapons whose OSRS stance is their own:
 * Saradomin's blessed sword = the godsword set DH_SWORD_UPDATE_* (BAS 2215, as the Saradomin sword in OSRS), Abyssal bludgeon =
 * ABYSSAL_BLUDGEON_READY / _WALK / _RUN (BAS 2577) and Soulreaper axe = HUMAN_2H_AXE_READY / _WALK / _RUN (BAS 2578), both built by
 * OsrsBasImportTool (tx-20261220-072203).
 *
 * Usage: `plan|apply` (servers stopped for apply).
 */
object MeleeRenderParamTool {
    private val GAME_CACHE = RspsPaths.data("cache")
    private val FILE_SERVER_CACHE = RspsPaths.root("file-server/cache")
    private const val INDEX_ITEMS = 19
    const val RENDER_PARAM = 644

    /** Local item id -> (expected name, render set). */
    val RENDERS: Map<Int, Pair<String, Int>> =
        linkedMapOf(
            26038 to ("Sara's blessed sword (full)" to 2215),
            26039 to ("Saradomin's blessed sword" to 2215),
            26058 to ("Abyssal bludgeon" to 2577),
            26070 to ("Soulreaper axe" to 2578),
        )

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = args.firstOrNull() ?: "plan"
        require(mode == "plan" || mode == "apply") { "Usage: plan|apply" }
        val library = CacheLibrary(GAME_CACHE)
        val mutations = ArrayList<CacheMutation>()
        try {
            RENDERS.forEach { (id, wanted) ->
                val (name, render) = wanted
                val bytes = library.data(INDEX_ITEMS, id ushr 8, id and 0xFF) ?: error("item $id missing")
                check(name in String(bytes, Charsets.ISO_8859_1)) { "item $id does not carry the name '$name'" }
                val edited = ItemDefCodec.cloneWithOverrides(bytes, emptyMap(), intParams = mapOf(RENDER_PARAM to render))
                if (edited.contentEquals(bytes)) {
                    println("SAME $id $name already $RENDER_PARAM=$render")
                    return@forEach
                }
                println("ITEM $id $name: $RENDER_PARAM=$render")
                mutations += CacheMutation(INDEX_ITEMS, id ushr 8, id and 0xFF, edited, "item $id: render set $render (OSRS-ONTBREKEND-2012/01)", CacheItemProbeTool.sha1(bytes))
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
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (mode == "plan") {
            println("PLAN_ONLY transaction=${tx.id} (nothing written)")
            return
        }
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK")
    }
}
