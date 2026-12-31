package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream

/**
 * Player-owned house (`content/areas/poh`): the menus of the rev-667 Construction locs. HUIS-LEEG-3112 (owner 31-12 'magic tree in poh geen
 * remove optie', 'fern plant poh geen remove optie'): the fixed rooms of 2026-09 used these locs, so this tool had taken Construction's
 * "Remove" (op 34) off ~36 of them. Those rooms are gone and only players build the pieces now, so every one gets "Remove" back; the posh
 * fountain 13480 stops posing as the rejuvenation pool. The exit portal 13405 keeps only "Enter" (a house never goes without one).
 *
 * The client (LocType.decode / MiniMenu) only hides an option that is null; the option's own bytes `[opcode, text, 0]` are added or cut
 * out, and the full re-decode ([Rev667LocType]) must show only the intended option/name change with identical models, size and animation.
 *
 * Usage: `./gradlew :game:runPohObjectOptionTool --args="plan|apply"` (A7 CacheTransaction on both caches); the live train runs it
 * bare and then with `--apply`.
 */
object PohObjectOptionTool {
    const val LOC_INDEX = 16

    class Edit(val id: Int, val remove: List<Pair<Int, String>>, val append: List<Pair<Int, String>>, val expectName: String?, val expectOptions: List<String?>)

    val EDITS =
        listOf(
            Edit(13480, listOf(2 to "Rejuvenation pool", 30 to "Drink"), listOf(34 to "Remove"), "Ornamental fountain", listOf(null, null, null, null, "Remove")),
            Edit(13405, listOf(31 to "Lock", 34 to "Remove"), emptyList(), null, listOf("Enter", null, null, null, null)),
            // The cape hanger's OSRS placeholder option "hidden" showed as a menu line that did nothing.
            Edit(71380, listOf(30 to "hidden"), emptyList(), null, listOf(null, null, null, null, "Remove")),
            Edit(13199, emptyList(), listOf(34 to "Remove"), null, listOf("Pray", null, null, null, "Remove")),
            Edit(13523, emptyList(), listOf(34 to "Remove"), null, listOf("Rub", null, null, null, "Remove")),
            // Chapel finish: opulent rug corner/end and the basic-wood stained-glass window.
            Edit(13594, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13595, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13255, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            // Chapel statue and icon, portal chamber marble Varrock/Falador/Camelot portals.
            Edit(13282, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13175, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            // 13629: VarrockPortalToggleTool added op 2 "Toggle" after this cleanup, so that is its finished menu now. With the
            // old expectation this tool (and its test) threw "option run op34 'Remove' not found" on today's cache.
            Edit(13629, emptyList(), listOf(34 to "Remove"), null, listOf("Enter", "Toggle", null, null, "Remove")),
            Edit(13631, emptyList(), listOf(34 to "Remove"), null, listOf("Enter", null, null, null, "Remove")),
            Edit(13632, emptyList(), listOf(34 to "Remove"), null, listOf("Enter", null, null, null, "Remove")),
            // 13596 is the opulent rug's CENTRE piece, which the Grand Exchange gambling pit lays between its edge
            // and corner pieces; the corner and end were already cleaned up above.
            Edit(13596, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            // 2026-09-21 Superior Garden: its hedge and gazebo.
            Edit(13476, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13477, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            // 2026-09-21 Superior Garden room: its trees and ferns.
            Edit(13417, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13424, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13427, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13433, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            // 2026-09-21 costume room: the six containers keep their Open/Search and lose Construction's Remove.
            Edit(18771, emptyList(), listOf(34 to "Remove"), null, listOf("Search", null, null, null, "Remove")),
            Edit(18782, emptyList(), listOf(34 to "Remove"), null, listOf("Open", null, null, null, "Remove")),
            Edit(18796, emptyList(), listOf(34 to "Remove"), null, listOf("Open", null, null, null, "Remove")),
            Edit(18802, emptyList(), listOf(34 to "Remove"), null, listOf("Open", null, null, null, "Remove")),
            Edit(18776, emptyList(), listOf(34 to "Remove"), null, listOf("Open", null, null, null, "Remove")),
            Edit(18808, emptyList(), listOf(34 to "Remove"), null, listOf("Open", null, null, null, "Remove")),
            // 2026-09-21 study.
            Edit(13648, emptyList(), listOf(34 to "Remove"), null, listOf("Study", null, null, null, "Remove")),
            Edit(13652, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13661, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13664, emptyList(), listOf(34 to "Remove"), null, listOf("Study", null, null, null, "Remove")),
            Edit(13658, emptyList(), listOf(34 to "Remove"), null, listOf("Observe", null, null, null, "Remove")),
            Edit(13599, emptyList(), listOf(34 to "Remove"), null, listOf("Search", null, null, null, "Remove")),
            // 2026-09-21 house: lit marble incense burner, armour repair stand, jewellery box, teleport nexus and the
            // stained-glass window of each of the five other house styles.
            Edit(13213, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13715, emptyList(), listOf(34 to "Remove"), null, listOf("Repair", null, null, null, "Remove")),
            Edit(40173, emptyList(), listOf(30 to "Teleport"), null, listOf("Teleport", null, null, null, null)),
            Edit(13639, emptyList(), listOf(34 to "Remove"), null, listOf("Direct-portal", "Scry", null, null, "Remove")),
            Edit(13228, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13237, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13246, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13219, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            Edit(13264, emptyList(), listOf(34 to "Remove"), null, listOf(null, null, null, null, "Remove")),
            // N506 (bug 20261101-000426, OSRS jewellery box): the Ornate Jewellery Box repeats the last destination from its menu
            // (JewelleryBoxRecent, bound in poh_furniture.plugin.kts only while the cache has this option).
            Edit(62926, emptyList(), listOf(34 to "Remove"), null, listOf(null, "Teleport Menu", "Last-destination", null, "Remove")),
            // RUNELITE-GELIJK-1212/20 (owner 17-12 "Ja, zoals OSRS"): the Portal Nexus gets OSRS 33410's op3 "Configuration"
            // (OSRS dump.loc poh_nexus_portal_3: op1 Teleport, op2 Teleport Menu, op3 Configuration), which sets the left-click
            // teleport (OSRS varbit poh_nexus_left_click; PohNexusLeftClick, bound only while the cache has this option).
            Edit(62925, emptyList(), listOf(34 to "Remove"), null, listOf("Teleport", "Teleport Menu", "Configuration", null, "Remove")),
            // SPELER-20261224-9 (owner "collapse entrance doet niks"): the Corporeal Beast cave entrance (37749, shown by the varbit
            // wrapper 38815 at 3209,3780) keeps rev-667's Summer's End option "Collapse"; its collapsed form 37750 has no option to
            // clear it again and OSRS's cave has only the way in.
            Edit(37749, listOf(31 to "Collapse"), emptyList(), null, listOf("Go-through", null, null, null, null)),
        )

    private val HABITATS = 44500..44827

    /**
     * CONSTRUCTION-3112 (owner 31-12 'construction volledig afmaken'): the pieces that came with the imports, not with the 2006 Construction
     * locs, never had "Remove": the obelisks, the pools and altars, the nexus and the ornate jewellery box (with their left-click children)
     * the spiritual fairy tree and the menagerie's habitats (OSRS has Remove on every habitat tile). They only get the option added; name and other options stay as they are.
     */
    val ADD_REMOVE: List<Int> = listOf(5787, 14826) + (62920..62927) + (73007..73070) + (71658..71680) + HABITATS

    fun isApplied(edit: Edit, def: Rev667LocType): Boolean =
        def.options.toList() == edit.expectOptions && (edit.expectName == null || def.name == edit.expectName)

    /** The [ADD_REMOVE] edit for the loc as it is now. */
    fun addRemove(id: Int, def: Rev667LocType): Edit {
        val now = def.options.toList()
        check(now[4] == null || now[4] == "Remove") { "loc $id: op5 is '${now[4]}'" }
        return Edit(id, emptyList(), listOf(34 to "Remove"), null, now.take(4) + "Remove")
    }

    private fun run(opcode: Int, text: String): ByteArray = byteArrayOf(opcode.toByte()) + text.toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0)

    private fun indexOf(data: ByteArray, pattern: ByteArray, from: Int = 0): Int {
        outer@ for (i in from..data.size - pattern.size) {
            for (j in pattern.indices) if (data[i + j] != pattern[j]) continue@outer
            return i
        }
        return -1
    }

    fun mutate(edit: Edit, current: ByteArray): ByteArray {
        check(current.last() == 0.toByte()) { "loc ${edit.id} does not end with the opcode-0 terminator" }
        var data = current
        edit.remove.forEach { (opcode, text) ->
            val pattern = run(opcode, text)
            val at = indexOf(data, pattern)
            check(at >= 0) { "loc ${edit.id}: option run op$opcode '$text' not found" }
            check(indexOf(data, pattern, at + 1) < 0) { "loc ${edit.id}: option run op$opcode '$text' is not unique; refusing" }
            data = data.copyOfRange(0, at) + data.copyOfRange(at + pattern.size, data.size)
        }
        val out = ByteArrayOutputStream()
        out.write(data, 0, data.size - 1)
        edit.append.forEach { (opcode, text) -> out.write(run(opcode, text)) }
        out.write(0)
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        // zetlive runs a cache tool bare (the dry run) and then with --apply.
        val mode = if ("--apply" in args) "apply" else args.firstOrNull { !it.startsWith("--") } ?: "plan"
        require(mode == "plan" || mode == "apply") { "Usage: plan|apply (or nothing | --apply)" }
        val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
        val mutations =
            try {
                (EDITS + ADD_REMOVE.filter { id -> EDITS.none { it.id == id } }.map { id -> addRemove(id, Rev667LocType.decode(id, library.data(LOC_INDEX, id ushr 8, id and 0xFF) ?: error("loc $id absent"))) }).filter { edit ->
                    val current = library.data(LOC_INDEX, edit.id ushr 8, edit.id and 0xFF) ?: error("loc ${edit.id} absent")
                    val applied = isApplied(edit, Rev667LocType.decode(edit.id, current))
                    if (applied) println("ALREADY_APPLIED loc=${edit.id}")
                    !applied
                }.map { edit ->
                    val group = edit.id ushr 8
                    val file = edit.id and 0xFF
                    val current = library.data(LOC_INDEX, group, file) ?: error("loc ${edit.id} absent")
                    val before = Rev667LocType.decode(edit.id, current)
                    println("CURRENT loc=${edit.id} bytes=${current.size} sha1=${CacheItemProbeTool.sha1(current)} name='${before.name}' options=${before.options.toList()}")
                    val updated = mutate(edit, current)
                    val after = Rev667LocType.decode(edit.id, updated)
                    check(after.options.toList() == edit.expectOptions) { "loc ${edit.id}: re-decoded options ${after.options.toList()}" }
                    check(after.name == (edit.expectName ?: before.name)) { "loc ${edit.id}: re-decoded name '${after.name}'" }
                    check(after.allModels == before.allModels && after.sizeX == before.sizeX && after.sizeZ == before.sizeZ && after.animation == before.animation) {
                        "loc ${edit.id}: non-option fields changed"
                    }
                    println("INTENDED loc=${edit.id} bytes=${updated.size} sha1=${CacheItemProbeTool.sha1(updated)} name='${after.name}' options=${after.options.toList()}")
                    CacheMutation(LOC_INDEX, group, file, updated, "POH loc ${edit.id} menu cleanup", CacheItemProbeTool.sha1(current))
                }
            } finally {
                library.close()
            }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO")
            return
        }
        val tx = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        preflight.forEach { println("PREFLIGHT $it") }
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
        println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
    }
}
