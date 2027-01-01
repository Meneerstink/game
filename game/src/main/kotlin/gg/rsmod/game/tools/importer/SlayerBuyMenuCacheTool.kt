package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * HANDIG-0101 (owner 2027-01-01): the Herb sack and the Ash sanctifier are in the two free places of the Slayer Rewards' Buy tab. Their
 * right-click menus (Info, Buy 1, Examine) are baked in the interface, so the pictures of those places are written again; every other part of
 * the window stays as it is. Places that already have their menu are skipped.
 * Usage: SlayerBuyMenuCacheTool [--apply] (bare = plan; --apply only with the servers on 50015/50016 stopped, as zetlive.sh does).
 */
object SlayerBuyMenuCacheTool {
    private val T = SlayerRewardsInterfaceImportTool

    /** The places whose bytes in [current] (component id to bytes) are still those of an empty place. */
    fun mutations(current: (Int) -> ByteArray?): List<CacheMutation> =
        T.BUY.mapIndexedNotNull { slot, item ->
            val wanted = T.buyPicture(slot, item)
            val bytes = DeathsOfficeInterfaceImportTool.encode(wanted)
            val now = current(wanted.id) ?: error("interface ${T.INTERFACE_ID}:${wanted.id} missing")
            if (now.contentEquals(bytes)) return@mapIndexedNotNull null
            check(now.contentEquals(DeathsOfficeInterfaceImportTool.encode(T.buyPicture(slot, null)))) {
                "interface ${T.INTERFACE_ID}:${wanted.id} is neither the empty place nor ${item.name}"
            }
            CacheMutation(DeathsOfficeInterfaceImportTool.INDEX_INTERFACES, T.INTERFACE_ID, wanted.id, bytes, "Slayer Rewards Buy: ${item.name}", CacheItemProbeTool.sha1(now))
        }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations =
            try {
                mutations { library.data(DeathsOfficeInterfaceImportTool.INDEX_INTERFACES, T.INTERFACE_ID, it) }
            } finally {
                library.close()
            }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO every Buy place has its menu")
        mutations.forEach { println("PLAN ${it.label}") }
        val tx = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = tx.preflight()
        val blocking = tx.blockingErrors(plan)
        blocking.forEach { println("BLOCKING: $it") }
        check(blocking.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) return println("PLAN_ONLY transaction=${tx.id} mutations=${mutations.size} (nothing written)")
        val result = tx.apply(plan)
        val problems = tx.verify()
        check(problems.isEmpty()) { "verify failed: $problems (journal ${tx.journalDir})" }
        println("VERIFY_OK transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
    }
}
