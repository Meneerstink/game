package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/** Removes an individual legacy frame control (component and, where needed, the clientscript that brings it back) in both caches. */
object LegacyFrameControlsCacheTool {
    private val controls =
        mapOf(
            // 550:14 handles column sizing. Only 550:15 draws the divider.
            "friends-divider" to listOf(550 to 15),
            "lobby" to listOf(182 to 2),
            "advisor" to listOf(548 to 184, 746 to 175),
            "special-tooltip" to emptyList(),
        )

    private const val SCRIPT_INDEX = 12
    private const val PUSH = ClientScriptEditor.PUSH_CONSTANT_INT
    private const val SET_HIDE = 2003
    private const val PUSH_LOCAL = 33

    /** The advisor script of 548:184 / 746:175, called on every login and relayout. */
    internal const val ADVISOR_SCRIPT = 1886

    /** Draws the combat tab and hangs the 667 hover texts on it. */
    internal const val COMBAT_TAB_SCRIPT = 1143
    internal const val SPECIAL_LAYER = (884 shl 16) or 3
    internal const val SPECIAL_TEXT = "Select to perform a special attack."

    private val scripts: Map<String, Pair<Int, (ByteArray) -> ByteArray>> =
        mapOf(
            "advisor" to (ADVISOR_SCRIPT to ::hideAdvisor),
            "special-tooltip" to (COMBAT_TAB_SCRIPT to ::removeSpecialTooltip),
        )

    /** Script 1886 showed the button again below 125 quest points; both branches now hide it. */
    internal fun hideAdvisor(current: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(current)
        val writes = script.find(PUSH to null, PUSH_LOCAL to 0, SET_HIDE to null)
        check(writes.size == 2) { "script $ADVISOR_SCRIPT: expected 2 hide writes, found ${writes.size}" }
        writes.forEach { script.code[it].int = 1 }
        return script.encode()
    }

    /** The yellow 667 text on the special bar is drawn below the spell buttons; the client draws the OSRS text instead. */
    internal fun removeSpecialTooltip(current: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(current)
        val start = script.find(ClientScriptEditor.STRING_CONSTANT to SPECIAL_TEXT).singleOrNull() ?: return current
        val last = script.code.lastIndex
        check(script.code[last].opcode == ClientScriptEditor.RETURN) { "script $COMBAT_TAB_SCRIPT: unexpected tail" }
        val block = script.code.subList(start, last)
        check(block.size == 16 && block.count { it.opcode == PUSH && it.int == SPECIAL_LAYER } == 3) {
            "script $COMBAT_TAB_SCRIPT: unexpected special tooltip block $block"
        }
        block.clear()
        return script.encode()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size == 1 || (args.size == 2 && args[1] == "--apply")) {
            "Usage: LegacyFrameControlsCacheTool <${controls.keys.joinToString("|")}> [--apply]"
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
                } +
                    listOfNotNull(scripts[args[0]]).map { (id, patch) ->
                        val current = requireNotNull(library.data(SCRIPT_INDEX, id, 0)) { "Missing script $id" }
                        val oldHash = CacheItemProbeTool.sha1(current)
                        check(ClientScriptEditor.decode(current).encode().contentEquals(current)) { "script $id does not encode byte for byte" }
                        println("script $id: ${args[0]} (sha1=$oldHash)")
                        CacheMutation(SCRIPT_INDEX, id, 0, patch(current), "Script $id without ${args[0]}", expectedCurrentSha1 = oldHash)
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
