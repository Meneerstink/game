package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/** Hides an individual legacy frame control in both caches. */
object LegacyFrameControlsCacheTool {
    private val controls =
        mapOf(
            // 550:14 handles column sizing. Only 550:15 draws the divider.
            "friends-divider" to listOf(550 to 15),
            "lobby" to listOf(182 to 2),
            "advisor" to listOf(548 to 184, 746 to 175),
        )

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size == 1 || (args.size == 2 && args[1] == "--apply")) {
            "Usage: LegacyFrameControlsCacheTool <friends-divider|lobby|advisor> [--apply]"
        }
        val components = requireNotNull(controls[args[0]]) { "Unknown frame control ${args[0]}" }
        val targets = LootKeyInterfaceImportTool.TARGETS
        val index = DeathsOfficeInterfaceImportTool.INDEX_INTERFACES
        val library = CacheLibrary(targets.first())
        val mutations =
            try {
                components.map { (group, component) ->
                    val current = requireNotNull(library.data(index, group, component)) { "Missing interface $group:$component" }
                    val patched = QuestListPart2CacheTool.hide(current)
                    val oldHash = CacheItemProbeTool.sha1(current)
                    println("interface $group:$component: hidden=${QuestListPart2CacheTool.isHidden(current)} -> true (sha1=$oldHash)")
                    CacheMutation(index, group, component, patched, "Hide ${args[0]} at $group:$component", expectedCurrentSha1 = oldHash)
                }
            } finally {
                library.close()
            }
        val transaction = CacheTransaction(targets, mutations)
        val plan = transaction.preflight()
        println(plan.joinToString("\n"))
        val errors = transaction.blockingErrors(plan)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if ("--apply" !in args) return
        val result = transaction.apply(plan)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        println("transaction=${result.transactionId} applied=${result.applied} verified=true journal=${result.journalDir}")
    }
}
