package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/** SPELER-20261212-13: restore Summoning to the first bottom button and Clan Chat to the third. */
object SummoningClanTabSwapTool {
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.isEmpty() || args.contentEquals(arrayOf("--apply"))) { "Usage: SummoningClanTabSwapTool [--apply]" }
        val targets = LootKeyInterfaceImportTool.TARGETS
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(targets.first())
        try {
            fun patch(index: Int, group: Int, file: Int, update: (ByteArray) -> ByteArray) {
                val old = requireNotNull(library.data(index, group, file)) { "Missing $index:$group:$file" }
                val next = update(old)
                if (!old.contentEquals(next)) {
                    val oldSha = CacheItemProbeTool.sha1(old)
                    println("$index:$group:$file $oldSha -> ${CacheItemProbeTool.sha1(next)}")
                    mutations += CacheMutation(index, group, file, next, "Summoning and Clan Chat $index:$group:$file", oldSha)
                }
            }

            ClanAccountPolishTool.TAB_SCRIPTS.keys.forEach { id ->
                patch(12, id, 0) { ClanAccountPolishTool.patchTabScript(it, id, clanFirst = false) }
            }
            patch(12, ClanAccountPolishTool.ICON_SCRIPT, 0) { ClanAccountPolishTool.patchIconScript(it, clanFirst = false) }
            val components = ClanAccountPolishTool.SWAPPED_ICONS.map { it.iface to it.comp }.toSet()
            BottomTabRowTool.ICONS.filter { (it.iface to it.comp) in components }.forEach { icon ->
                patch(3, icon.iface, icon.comp) {
                    BottomTabRowTool.patchIcon(it, icon, if (icon.iface == 548) 0 to 0 else 2 to 2)
                }
            }
            ClanAccountPolishTool.TAB10_BUTTONS.forEach { (group, comp) ->
                patch(3, group, comp) {
                    BottomTabRowTool.patchTooltip(it, group, comp, ClanAccountPolishTool.FOLLOWER_DETAILS, BottomTabRowTool.NEW_NAME)
                }
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) return
        val transaction = CacheTransaction(targets, mutations)
        val preflight = transaction.preflight()
        val errors = transaction.blockingErrors(preflight)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        println("PREFLIGHT mutations=${mutations.size} outcomes=${preflight.groupingBy { it.outcome }.eachCount()}")
        if (args.isEmpty()) return
        val result = transaction.apply(preflight)
        val errorsAfterWrite = transaction.verify()
        check(errorsAfterWrite.isEmpty()) { errorsAfterWrite.joinToString("\n") }
        println("transaction=${result.transactionId} applied=${result.applied} verified=true")
    }
}
