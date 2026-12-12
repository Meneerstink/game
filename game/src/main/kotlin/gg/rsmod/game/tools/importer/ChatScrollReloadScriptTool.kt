package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins

/**
 * RAIDBERICHT-ALLEEN-FRIENDS-TAB (12-12): after a switch between fixed and resizable the chat stayed scrolled up, so new lines (the raid
 * messages that were reported) were only seen in a tab with few lines, such as Friends.
 *
 * Clientscript 84 draws the lines and keeps the place: scroll = varc 7 (last scroll) + new height - varc 8 (last height of all lines).
 * Clientscript 1362 (onload of chatbox 137) starts varc 7 again at the height of the visible part, but left varc 8 at the height of the
 * old chatbox. That only works at the first load after a login, when varc 8 is 0; later the result was one page from the top.
 * Now 1362 starts both again, so a loaded chatbox shows its last line.
 *
 * Applied transactionally to both caches; `--apply` writes, without it only the preflight.
 */
object ChatScrollReloadScriptTool {
    const val INDEX_SCRIPTS = 12
    const val ONLOAD_SCRIPT = 1362
    const val SCROLL_VARC = 7
    const val HEIGHT_VARC = 8

    private const val PUSH_INT = 0
    private const val POP_VARC = 43
    private const val IF_GETHEIGHT = 2503

    @JvmStatic
    fun main(args: Array<String>) {
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val data =
            try {
                requireNotNull(library.data(INDEX_SCRIPTS, ONLOAD_SCRIPT, 0)) { "Missing clientscript $ONLOAD_SCRIPT" }
            } finally {
                library.close()
            }
        val patched = patch(data)
        if (patched.contentEquals(data)) {
            println("NOTHING TO DO")
            return
        }
        val mutation =
            CacheMutation(
                INDEX_SCRIPTS, ONLOAD_SCRIPT, 0, patched, "clientscript $ONLOAD_SCRIPT: a reloaded chatbox starts at its last line",
                expectedCurrentSha1 = CacheItemProbeTool.sha1(data),
            )
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = listOf(mutation))
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if ("--apply" !in args) {
            println("DRY RUN: pass --apply to write clientscript $ONLOAD_SCRIPT")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }

    /** [data] with varc 8 = 0 right after varc 7 is set; unchanged when it already does. */
    fun patch(data: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(data)
        if (script.find(POP_VARC to SCROLL_VARC, PUSH_INT to 0, POP_VARC to HEIGHT_VARC).isNotEmpty()) return data
        val at = script.find(IF_GETHEIGHT to null, POP_VARC to SCROLL_VARC)
        check(at.size == 1) { "clientscript $ONLOAD_SCRIPT: expected one start of the chat scroll, found ${at.size}" }
        script.insert(at.single() + 2, listOf(Ins(PUSH_INT, 0), Ins(POP_VARC, HEIGHT_VARC)))
        return script.encode()
    }
}
