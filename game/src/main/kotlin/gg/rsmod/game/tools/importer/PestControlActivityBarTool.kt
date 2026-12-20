package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp

/**
 * PC-ACTIVITEITSBALK-CACHE: the OSRS Pest Control activity bar in the 667 game overlay (interface 408).
 *
 * OSRS (Joshua-F osrs-dumps rev 243, pest_status_overlay.if3 408:10-12 + [clientscript,pest_activity_init] / [proc,pest_activity_update]):
 * a 145 x 9 container under the four portals, a black filled rectangle (transparency 100), a 0x009f00 outline and a 0x009f00 fill
 * inside a 141 x 5 layer whose width is activity / 50 of that layer. At 0 activity the outline turns red and only a 10 x 1 red line
 * shows in the middle. OSRS builds the outline and fill with cc_create; the 667 overlay has no bar at all, so this tool APPENDS
 * fixed components 29..35 (the 29 existing components 0..28 stay byte-for-byte as they are). The server (PestControlHandler.sendActivity)
 * slides the fill inside its clipping layer with IF_SETPOSITION and swaps green / red with IF_SETHIDE.
 *
 * Dry run by default; `--apply` writes both production caches through [CacheTransaction] (stop the test server and file server first).
 */
object PestControlActivityBarTool {
    const val INTERFACE_ID = 408
    private const val INDEX_INTERFACES = 3
    private const val EXISTING = 29

    const val BAR = 29
    const val BACKGROUND = 30
    const val FILL_CLIP = 31
    const val FILL = 32
    const val EMPTY_LINE = 33
    const val OUTLINE_GREEN = 34
    const val OUTLINE_RED = 35

    const val X = 352
    const val Y = 78
    const val W = 145
    const val H = 9
    const val FILL_W = W - 4
    const val FILL_H = H - 4

    const val GREEN = 0x009f00
    const val RED = 0xff0000

    fun components(): List<Comp> =
        listOf(
            Comp(BAR, 0, X, Y, W, H, -1),
            Comp(BACKGROUND, 3, 0, 0, W, H, BAR, colour = 0x000000, filled = true, transparency = 100),
            Comp(FILL_CLIP, 0, 2, 2, FILL_W, FILL_H, BAR),
            // starts empty: shifted fully left out of its clipping layer
            Comp(FILL, 3, -FILL_W, 0, FILL_W, FILL_H, FILL_CLIP, colour = GREEN, filled = true),
            Comp(EMPTY_LINE, 3, (W - 10) / 2, H / 2, 10, 1, BAR, colour = RED, filled = true),
            Comp(OUTLINE_GREEN, 3, 0, 0, W, H, BAR, colour = GREEN, hidden = true),
            Comp(OUTLINE_RED, 3, 0, 0, W, H, BAR, colour = RED),
        )

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val current: Map<Int, ByteArray>
        try {
            val files = library.index(INDEX_INTERFACES).archive(INTERFACE_ID)?.fileIds()?.toList() ?: error("interface $INTERFACE_ID missing")
            current = files.associateWith { f -> library.data(INDEX_INTERFACES, INTERFACE_ID, f) ?: error("$INTERFACE_ID:$f unreadable") }
        } finally {
            library.close()
        }
        require((0 until EXISTING).all { it in current }) { "interface $INTERFACE_ID lacks one of its components 0..${EXISTING - 1}: ${current.keys}" }
        require(current.keys.all { it < EXISTING || it in BAR..OUTLINE_RED }) { "interface $INTERFACE_ID has unexpected components: ${current.keys}" }
        val mutations =
            components().map { c ->
                CacheMutation(
                    INDEX_INTERFACES,
                    INTERFACE_ID,
                    c.id,
                    DeathsOfficeInterfaceImportTool.encode(c),
                    "interface $INTERFACE_ID:${c.id} type=${c.type} (PC activity bar)",
                    expectedCurrentSha1 = current[c.id]?.let(CacheItemProbeTool::sha1),
                )
            }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID components $BAR..$OUTLINE_RED")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        if (problems.isEmpty()) {
            println("VERIFY_OK transaction=${transaction.id}")
        } else {
            problems.forEach { println("  VERIFY_PROBLEM: $it") }
            error("verify failed")
        }
    }
}
