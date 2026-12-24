package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * Owner 24-12 ('de 667 task tab helemaal weg en op die plek de combat styles'): the Task System tab is gone from the top tab
 * row and Combat Styles sits on its spot (second place); the first place is an empty stone.
 *
 * The tab buttons stay paired with their panes (the client switches panes by button: scripts 8 / 121 / 1364 / 1387 / 2458 /
 * 2459 look a tab up by its slot), so Combat Styles keeps its own button, pane, icon, tooltip and key. Only where it is DRAWN
 * changes: the button, its selected-background, its yellow selected-frame and its icon swap places with the Task System
 * ones, and the Task System button and icon are hidden.
 *
 *  - Fixed 548 (absolute x): buttons 129 / 130, selected-backgrounds 120 / 121 (script 2459), icons 138 / 139 and the
 *    48 x 48 frame pairs 147 + 148 / 149 + 150 (sprites 1841 / 1840, script 1387).
 *  - Resizable 746 (x = gap to the right edge): buttons 39 / 40, backgrounds 55 / 56, icons 24 / 131; the frame pairs
 *    132 + 133 / 134 + 135 are absolute in their own layer 746:71.
 *  - Clientscript 722 lays the resizable rows out again at every window size (two rows under 996 px, one row above): the same
 *    swap in both layouts, by component operand; the icons keep their own height (the two differ 1 px), so their y swaps back.
 *    Without this the tab jumped back at the first resize (24-12 rb client: a server IF_SETPOSITION only held until then).
 *
 * The server mounts nothing in the Tasks pane any more (InterfaceDestination.ACHIEVEMENTS_TAB = -1).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.TaskTabRemovedTool [--apply]` (servers stopped; both caches, one
 * transaction, pinned on the current bytes; a re-run with everything in place changes nothing).
 */
object TaskTabRemovedTool {
    const val INDEX_INTERFACES = 3
    const val INDEX_SCRIPTS = 12
    const val SCRIPT_RESIZE = 722
    private const val IF_SETPOSITION = 2000

    /** One component: its x before and after (as its own x mode reads it) and whether it is hidden from now on. */
    data class Move(val iface: Int, val comp: Int, val oldX: Int, val newX: Int, val hidden: Boolean, val label: String, val xMode: Int = if (iface == 548) 0 else 2)

    val MOVES =
        listOf(
            Move(548, 129, 6, 36, false, "Combat Styles button"),
            Move(548, 130, 36, 6, true, "Task System button"),
            Move(548, 120, 6, 36, false, "Combat Styles selected-background"),
            Move(548, 121, 36, 6, false, "Task System selected-background"),
            Move(548, 138, 9, 39, false, "Combat Styles icon"),
            Move(548, 139, 40, 10, true, "Task System icon"),
            Move(746, 39, 450, 420, false, "Combat Styles button"),
            Move(746, 40, 420, 450, true, "Task System button"),
            Move(746, 55, 450, 420, false, "Combat Styles selected-background"),
            Move(746, 56, 420, 450, false, "Task System selected-background"),
            Move(746, 24, 454, 424, false, "Combat Styles icon"),
            Move(746, 131, 424, 454, true, "Task System icon"),
            // the yellow frame of the selected tab (24-12 rb client: it stayed on the empty first place)
            Move(548, 147, -3, 27, false, "Combat Styles selected-frame"),
            Move(548, 148, -3, 27, false, "Combat Styles selected-frame"),
            Move(548, 149, 27, -3, false, "Task System selected-frame"),
            Move(548, 150, 27, -3, false, "Task System selected-frame"),
            Move(746, 132, 0, 30, false, "Combat Styles selected-frame", xMode = 0),
            Move(746, 133, 0, 30, false, "Combat Styles selected-frame", xMode = 0),
            Move(746, 134, 30, 0, false, "Task System selected-frame", xMode = 0),
            Move(746, 135, 30, 0, false, "Task System selected-frame", xMode = 0),
        )

    private fun h(iface: Int, comp: Int) = iface shl 16 or comp

    /**
     * Clientscript 722 instruction -> (old operand, new operand), from the disassembly of 24-12 (tools/cache667/cs2dis.py 722).
     * Each if_setposition is `x, y, 2, 2, component, op2000`: the component operands of the two tabs swap; for the icons the y
     * (three instructions before the component) swaps back so each icon keeps its own height.
     */
    val SCRIPT_CHANGES: Map<Int, Pair<Int, Int>> =
        linkedMapOf(
            // two rows (window under 996 px)
            270 to (44 to 43), 273 to (h(746, 131) to h(746, 24)),
            276 to (43 to 44), 279 to (h(746, 24) to h(746, 131)),
            321 to (h(746, 56) to h(746, 55)), 327 to (h(746, 55) to h(746, 56)),
            369 to (h(746, 40) to h(746, 39)), 375 to (h(746, 39) to h(746, 40)),
            387 to (h(746, 133) to h(746, 135)), 393 to (h(746, 135) to h(746, 133)),
            435 to (h(746, 132) to h(746, 134)), 441 to (h(746, 134) to h(746, 132)),
            // one row
            529 to (7 to 6), 532 to (h(746, 131) to h(746, 24)),
            535 to (6 to 7), 538 to (h(746, 24) to h(746, 131)),
            580 to (h(746, 56) to h(746, 55)), 586 to (h(746, 55) to h(746, 56)),
            628 to (h(746, 40) to h(746, 39)), 634 to (h(746, 39) to h(746, 40)),
            646 to (h(746, 133) to h(746, 135)), 652 to (h(746, 135) to h(746, 133)),
            694 to (h(746, 132) to h(746, 134)), 700 to (h(746, 134) to h(746, 132)),
        )

    /** The instructions of [SCRIPT_CHANGES] that hold a component: each must feed an if_setposition. */
    val SCRIPT_COMPONENT_OPERANDS = listOf(273, 279, 321, 327, 369, 375, 387, 393, 435, 441, 532, 538, 580, 586, 628, 634, 646, 652, 694, 700)

    /** Raw if3 component bytes with the new x and the hidden flag; every other byte kept. Unchanged when already done. */
    fun patchComponent(bytes: ByteArray, move: Move): ByteArray {
        val what = "${move.iface}:${move.comp}"
        require(bytes[0].toInt() and 0xFF == 255) { "$what is not a legacy if3 component" }
        // 255, type, clientcode(2), x(2) @4, y(2) @6, w(2) @8, h(2) @10, wmode @12, hmode @13, xmode @14, ymode @15, parent(2), flags @18
        check(bytes[14].toInt() == move.xMode) { "$what x mode ${bytes[14]}, expected ${move.xMode}" }
        val x = (bytes[4].toInt() shl 8) or (bytes[5].toInt() and 0xFF)
        check(x == move.oldX || x == move.newX) { "$what x is $x, expected ${move.oldX}" }
        val flags = bytes[18].toInt()
        val nextFlags = if (move.hidden) flags or 1 else flags
        if (x == move.newX && flags == nextFlags) return bytes
        return bytes.copyOf().also {
            it[4] = (move.newX shr 8).toByte()
            it[5] = move.newX.toByte()
            it[18] = nextFlags.toByte()
        }
    }

    /** Clientscript 722 with [SCRIPT_CHANGES]; unchanged when already done (each old operand is checked). */
    fun patchResizeScript(current: ByteArray): ByteArray {
        val decoded = ProductionTabClientScriptPatchTool.decode(current)
        SCRIPT_COMPONENT_OPERANDS.forEach {
            check(decoded[it + 1].opcode == IF_SETPOSITION) { "clientscript $SCRIPT_RESIZE instruction ${it + 1} is not if_setposition: ${decoded[it + 1]}" }
        }
        return QuestTabIconScriptPatchTool.patchOperands(current, SCRIPT_RESIZE, SCRIPT_CHANGES)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        try {
            val sha = { b: ByteArray -> CacheItemProbeTool.sha1(b) }
            MOVES.forEach { move ->
                val now = library.data(INDEX_INTERFACES, move.iface, move.comp) ?: error("${move.iface}:${move.comp} missing")
                val next = patchComponent(now, move)
                if (!next.contentEquals(now)) {
                    mutations +=
                        CacheMutation(
                            INDEX_INTERFACES, move.iface, move.comp, next,
                            "${move.iface}:${move.comp} ${move.label} x ${move.oldX} -> ${move.newX}" + if (move.hidden) " + hidden" else "",
                            expectedCurrentSha1 = sha(now),
                        )
                }
            }
            val script = requireNotNull(library.data(INDEX_SCRIPTS, SCRIPT_RESIZE, 0)) { "clientscript $SCRIPT_RESIZE missing" }
            val patched = patchResizeScript(script)
            if (!patched.contentEquals(script)) {
                mutations += CacheMutation(INDEX_SCRIPTS, SCRIPT_RESIZE, 0, patched, "clientscript $SCRIPT_RESIZE: Combat Styles on the Task System spot", expectedCurrentSha1 = sha(script))
            }
        } finally {
            library.close()
        }
        mutations.forEach { println("PLAN ${it.label}") }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the task tab is already gone")
            return
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write ${mutations.size} changes")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
