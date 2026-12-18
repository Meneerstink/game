package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.io.File
import javax.imageio.ImageIO

/**
 * DMM-TAB-BENDE-1812 (owner 18-12 20:08 'Ja, bouwen en testen'; 'correcte formaat correcte centering alles zoveel mogelijk uit de
 * donors'): the four tabs of the Deadman tab (1171), the Quest List filter button's mouse-over (1173) and the Deadman tab icon's
 * tooltip. Writes ONLY:
 *  - six sprites from data/art/dmm-journal (made by work/claude-scripts/probes/dmmtab_sprites.py out of the OSRS 2686 sprites):
 *    [TAB_OFF] / [TAB_HOVER] / [TAB_ON] = the side_journal tabs_short pieces of one state as one 34 x 21 sprite (6319 / 6320 /
 *    6319 hflip over the backing 6321 or the mouse-over backing 6323 at trans 200; selected 6317 / 6318), [SKULL_ICON] the skull
 *    of the Deadman tab icon (OSRS 4815) in 18 x 18, [BOOK_ICON] the Drops & Collection Log book in 18 x 18, [COG_HOVER] the OSRS
 *    filter button pressed-in (921-928 + 897 + cog 2410, 48 x 30);
 *  - interface 1171 exactly as [N108InterfaceImportTool.container];
 *  - 1173 [N108InterfaceImportTool.QP.FILTER] (its mouse-over hooks) and the new [N108InterfaceImportTool.QP.COG_HOVER];
 *  - clientscript 1766: op1 of the Deadman tab button 548:132 / 746:42 'Quest Journals' -> 'Deadman' (the tab shows the skull).
 *
 * Usage: `DeadmanJournalTabsCacheTool [--apply]` - both caches, one transaction pinned on the current bytes; a re-run with
 * everything in place is a no-op.
 */
object DeadmanJournalTabsCacheTool {
    /** Free in both caches on 18-12 (SpellbookTabIconCacheTool took 18200..18202; checked again by [main]: empty or ours). */
    /** 18203..18205 were the 34 px transparent-style tabs of release 20261218-212201 (owner: 'de 4 vakjes zijn kleiner gemaakt'); unused now. */
    const val OLD_TAB_FIRST = 18203
    const val SKULL_ICON = 18206
    const val BOOK_ICON = 18207
    const val COG_HOVER = 18208

    /**
     * Owner 18-12 ~21:45 (OSRS DeadmanApocalypse-Tab.png, 'laten we 4 vakjes behouden'): the OSRS opaque side_journal tabs over the
     * full width (46 / 45 wide as before), made by work/claude-scripts/probes/dmmtab_opaque.py from tabs_short 2277/2278 (selected,
     * the pane colour, no bottom line), 2279/2280 (unselected, dark with a light outline) and 2281/2282 (mouse-over).
     */
    const val TAB_OFF_46 = 18209
    const val TAB_HOVER_46 = 18210
    const val TAB_ON_46 = 18211
    const val TAB_OFF_45 = 18212
    const val TAB_HOVER_45 = 18213
    const val TAB_ON_45 = 18214

    /**
     * Owner 18-12 23:3x ('te veel lege ruimte' above the tabs): the quest-tab pane (data/art/n108/qt_pane.png) with the 5 empty rows
     * 22..26 above the box frame taken out (rows 0-21 + 27-257 + 5x row 257 + 258-260), so the frame sits right under the tabs.
     */
    const val PANE = 18215
    const val PANE_W = 190
    const val PANE_H = 261

    fun tabOff(w: Int) = if (w == 46) TAB_OFF_46 else TAB_OFF_45
    fun tabHover(w: Int) = if (w == 46) TAB_HOVER_46 else TAB_HOVER_45
    fun tabOn(w: Int) = if (w == 46) TAB_ON_46 else TAB_ON_45

    val SPRITES = linkedMapOf(
        SKULL_ICON to "dmm_ic_skull", BOOK_ICON to "dmm_ic_book", COG_HOVER to "ql_cog_hover",
        TAB_OFF_46 to "dmm_tab_off_46", TAB_HOVER_46 to "dmm_tab_hover_46", TAB_ON_46 to "dmm_tab_on_46",
        TAB_OFF_45 to "dmm_tab_off_45", TAB_HOVER_45 to "dmm_tab_hover_45", TAB_ON_45 to "dmm_tab_on_45",
        PANE to "dmm_pane",
    )

    /** Expected sizes (the component boxes are exactly these: the 667 client scales a graphic into its box). */
    val SIZES = mapOf(
        SKULL_ICON to (18 to 18), BOOK_ICON to (18 to 18), COG_HOVER to (48 to 30),
        TAB_OFF_46 to (46 to 21), TAB_HOVER_46 to (46 to 21), TAB_ON_46 to (46 to 21),
        TAB_OFF_45 to (45 to 21), TAB_HOVER_45 to (45 to 21), TAB_ON_45 to (45 to 21),
        PANE to (PANE_W to PANE_H),
    )

    val ART_DIR get() = RspsPaths.data("art/dmm-journal")

    private const val SPRITE_INDEX = 8
    private const val INTERFACE_INDEX = 3
    private const val SCRIPT_INDEX = 12
    private const val TAB_SCRIPT = 1766
    private const val PUSH_STRING = 3
    private const val PUSH_INT = 0
    private const val IF_SETOP = 2300
    const val OLD_TOOLTIP = "Quest Journals"
    const val NEW_TOOLTIP = "Deadman"
    val TOOLTIP_COMPONENTS = listOf((548 shl 16) or 132, (746 shl 16) or 42)

    /** Native IF_SETGRAPHIC (component, sprite), same check as N108InterfaceImportTool.patchCollectionLog. */
    private const val SETGRAPHIC_SCRIPT = 44
    private const val SETGRAPHIC_SCRIPT_SHA1 = "31fa82b591efec6f85896573068371868d9dfd39"

    fun image(id: Int) = ImageIO.read(File("$ART_DIR/${SPRITES.getValue(id)}.png")) ?: error("missing $ART_DIR/${SPRITES.getValue(id)}.png")

    /** Clientscript 1766 with the two 'Quest Journals' set-op texts of the Deadman tab button replaced; unchanged when done. */
    fun patchTooltip(current: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(current)
        var changed = false
        for (component in TOOLTIP_COMPONENTS) {
            val done = script.find(PUSH_STRING to NEW_TOOLTIP, PUSH_INT to component, IF_SETOP to null)
            val todo = script.find(PUSH_STRING to OLD_TOOLTIP, PUSH_INT to component, IF_SETOP to null)
            check(done.size + todo.size == 1) { "clientscript $TAB_SCRIPT: ${component ushr 16}:${component and 0xffff} set-op found ${done.size}+${todo.size} times" }
            todo.forEach { at ->
                val old = script.code[at]
                val next = ClientScriptEditor.Ins(PUSH_STRING, string = NEW_TOOLTIP)
                script.code[at] = next
                script.retarget(old, next)
                changed = true
            }
        }
        return if (changed) script.encode() else current
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.all { it == "--apply" }) { "Usage: DeadmanJournalTabsCacheTool [--apply]" }
        val targets = LootKeyInterfaceImportTool.TARGETS
        val sha = { b: ByteArray? -> b?.let { CacheItemProbeTool.sha1(it) } }
        // The two hover scripts must be what this layout expects in both caches.
        targets.forEach { path ->
            val cache = CacheLibrary(path)
            try {
                check(sha(cache.data(SCRIPT_INDEX, SETGRAPHIC_SCRIPT, 0)) == SETGRAPHIC_SCRIPT_SHA1) { "clientscript $SETGRAPHIC_SCRIPT is not IF_SETGRAPHIC in $path" }
                check(sha(cache.data(SCRIPT_INDEX, QuestGuideInterfaceImportTool.HOVER_SCRIPT, 0)) == CacheItemProbeTool.sha1(QuestGuideInterfaceImportTool.hoverScript())) {
                    "clientscript ${QuestGuideInterfaceImportTool.HOVER_SCRIPT} is not the hover script in $path"
                }
            } finally {
                cache.close()
            }
        }
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(targets.first())
        try {
            SPRITES.forEach { (id, name) ->
                val img = image(id)
                check(img.width to img.height == SIZES.getValue(id)) { "$name is ${img.width}x${img.height}, expected ${SIZES.getValue(id)}" }
                val bytes = StoreArtTool.encode(img)
                val now = library.data(SPRITE_INDEX, id, 0)
                if (now == null || !now.contentEquals(bytes)) {
                    check(now == null) { "sprite $id is already something else - pick new ids" }
                    mutations += CacheMutation(SPRITE_INDEX, id, 0, bytes, "sprite $name -> $id", expectedCurrentSha1 = sha(now))
                }
            }
            val fonts = LootKeyInterfaceImportTool.fonts(library)
            val container = N108InterfaceImportTool.CONTAINER
            val comps = N108InterfaceImportTool.container(fonts)
            comps.forEach { c ->
                val now = library.data(INTERFACE_INDEX, container, c.id)
                val next = DeathsOfficeInterfaceImportTool.encode(c)
                if (now == null || !now.contentEquals(next)) {
                    mutations += CacheMutation(INTERFACE_INDEX, container, c.id, next, "interface $container:${c.id} type=${c.type}", expectedCurrentSha1 = sha(now))
                }
            }
            val files = library.index(INTERFACE_INDEX).archive(container)?.fileIds()?.toList() ?: emptyList()
            files.filter { it >= comps.size }.forEach { f ->
                mutations += CacheMutation(INTERFACE_INDEX, container, f, null, "interface $container:$f (old layout)", expectedCurrentSha1 = sha(library.data(INTERFACE_INDEX, container, f)))
            }
            val quests = N108InterfaceImportTool.QUESTS
            val filter = N108InterfaceImportTool.filterButton()
            val filterNow = requireNotNull(library.data(INTERFACE_INDEX, quests, filter.id)) { "$quests:${filter.id} missing" }
            val filterNext = DeathsOfficeInterfaceImportTool.encode(filter)
            val filterOld = DeathsOfficeInterfaceImportTool.encode(filter.copy(onMouseOver = emptyList(), onMouseLeave = emptyList()))
            check(filterNow.contentEquals(filterOld) || filterNow.contentEquals(filterNext)) { "$quests:${filter.id} differs from the supported filter button" }
            if (!filterNow.contentEquals(filterNext)) {
                mutations += CacheMutation(INTERFACE_INDEX, quests, filter.id, filterNext, "interface $quests:${filter.id} filter mouse-over", expectedCurrentSha1 = sha(filterNow))
            }
            val cog = N108InterfaceImportTool.cogHover()
            val cogNow = library.data(INTERFACE_INDEX, quests, cog.id)
            val cogNext = DeathsOfficeInterfaceImportTool.encode(cog)
            check(cogNow == null || cogNow.contentEquals(cogNext)) { "$quests:${cog.id} is already something else" }
            if (cogNow == null) {
                mutations += CacheMutation(INTERFACE_INDEX, quests, cog.id, cogNext, "interface $quests:${cog.id} filter pressed-in", expectedCurrentSha1 = null)
            }
            val script = requireNotNull(library.data(SCRIPT_INDEX, TAB_SCRIPT, 0)) { "clientscript $TAB_SCRIPT missing" }
            val patched = patchTooltip(script)
            if (!patched.contentEquals(script)) {
                mutations += CacheMutation(SCRIPT_INDEX, TAB_SCRIPT, 0, patched, "clientscript $TAB_SCRIPT Deadman tab tooltip '$NEW_TOOLTIP'", expectedCurrentSha1 = sha(script))
            }
        } finally {
            library.close()
        }
        mutations.forEach { println("PLAN ${it.label}") }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the Deadman tab is already in place")
            return
        }
        val transaction = CacheTransaction(targets, mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if ("--apply" !in args) {
            println("DRY RUN: pass --apply to write ${mutations.size} changes")
            return
        }
        val result = transaction.apply(plan)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        println("VERIFY_OK transaction=${result.transactionId} applied=${result.applied} journal=${result.journalDir}")
    }
}
