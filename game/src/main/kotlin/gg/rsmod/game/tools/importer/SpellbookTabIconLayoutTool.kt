package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * SPELLBOOK-ICOON-FULLSCREEN-1912 (owner 19-12: 'in full screen valt de spellbook icon buiten de vak'; same in resizable,
 * Schermafbeelding 2026-12-19 194639): [SpellbookTabIconCacheTool] made the magic tab icon 746:30 the OSRS 33 x 36 box, but
 * clientscript 722 - which lays the resizable / fullscreen tab strip out in one row or two and moves every icon with
 * cc_setposition (xmode 2, ymode 2 = from the right and bottom) - still used the positions of the old 22 x 22 icon. The book
 * stood 5 px left and 5 px high of its tab (measured on both photos: about 4.3 / 4.8 game px) and ran over the tab's edge.
 *
 * The same correction [QuestTabIconScriptPatchTool] made for the Deadman icon 746:26 (one row 364,6 -> 359,1; two rows
 * 124,43 -> 119,38): the icon box is centred on its tab button exactly like the Deadman icon on its button.
 *
 *   two rows: magic button 746:46 at (0, 37)   -> icon [233] 4 -> -1, [234] 42 -> 38   (Deadman: button 120,37 icon 119,38)
 *   one row:  magic button 746:46 at (240, 0)  -> icon [492] 244 -> 239, [493] 6 -> 1  (Deadman: button 360,0 icon 359,1)
 *
 * The sprites (17940/17941/17942 = OSRS 780/1583/1584) have a transparent 4 px border on the right of their 33 x 36 canvas,
 * so x = -1 (1 px past the strip) cuts nothing. Fixed mode (548:145) has no such script and was already right.
 *
 * Only those four operands change (same instruction count and length). Applied transactionally to both caches.
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.SpellbookTabIconLayoutTool [--apply]` (servers stopped).
 */
object SpellbookTabIconLayoutTool {
    private const val CLIENTSCRIPT_INDEX = QuestTabIconScriptPatchTool.CLIENTSCRIPT_INDEX
    const val LAYOUT_SCRIPT_ID = QuestTabIconScriptPatchTool.LAYOUT_SCRIPT_ID
    const val ICON = (746 shl 16) or SpellbookTabIconCacheTool.RESIZABLE_ICON

    /** Script 722 instruction -> (old operand, new operand): the 746:30 positions for the 33x36 book. */
    val LAYOUT_POSITIONS = mapOf(233 to (4 to -1), 234 to (42 to 38), 492 to (244 to 239), 493 to (6 to 1))

    fun patch(current: ByteArray): ByteArray = QuestTabIconScriptPatchTool.patchOperands(current, LAYOUT_SCRIPT_ID, LAYOUT_POSITIONS)

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val layout =
            try {
                requireNotNull(library.data(CLIENTSCRIPT_INDEX, LAYOUT_SCRIPT_ID, 0)) { "Missing clientscript $LAYOUT_SCRIPT_ID" }
            } finally {
                library.close()
            }
        val patched = patch(layout)
        if (patched.contentEquals(layout)) {
            println("ALREADY_DONE: clientscript $LAYOUT_SCRIPT_ID already centres 746:30")
            return
        }
        val mutations =
            listOf(
                CacheMutation(
                    CLIENTSCRIPT_INDEX,
                    LAYOUT_SCRIPT_ID,
                    0,
                    patched,
                    "clientscript $LAYOUT_SCRIPT_ID: resizable/fullscreen magic tab icon 746:30 centred for the 33x36 book",
                    expectedCurrentSha1 = CacheItemProbeTool.sha1(layout),
                ),
            )
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write clientscript $LAYOUT_SCRIPT_ID")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
