package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File

/**
 * Lets the native fixed and resizable tab redraw use the active spellbook (667 varbit 357), with the original OSRS tab icons.
 *
 * TAB-ICOON-NORMAAL-SPELLBOOK-1812 + TAB-ICOON-DEADMAN-1812 (owner 18-12 'originele uit de donors met juiste formaat centrering
 * geen quality loss'): the 667 client draws a graphic SCALED into its component box, so every icon gets a box of exactly its
 * sprite size (1:1, no scaling):
 *  - Spellbook tab: OSRS 780 / 1583 / 1584 (sideicons_interface,6 / ancient / lunar, cache 2686) byte for byte into 17940..17942,
 *    and the icon box 548:145 / 746:30 becomes the OSRS 33x36 box, placed like the Deadman tab icon 548:141 / 746:26 (2 px left
 *    of its 30x37 button, top 0 / 1) four buttons (4 x 30 px) further.
 *  - Deadman tab (1171, the four tabs inside): the OSRS side_journal tab icons (Joshua-F osrs-dumps interface/side_journal.if3
 *    tab_icon_N): Deadman 3611 and Quests 835 byte for byte into [JOURNAL_SPRITE_BASE]..; the Diaries gem 9220 is already OSRS
 *    836. Each gets an 18x18 box centred on the old 26x24 icon area. Drops & Collection Log has no OSRS original and stays.
 *  - Friends 905, Clan Chat (friends chat) 904, Account 1709 and the Deadman tab 4815 are already the OSRS sprites pixel for pixel
 *    (probe work/claude-scripts/probes/tabicoon_gelijk.py, 18-12): untouched.
 *
 * Usage: `SpellbookTabIconCacheTool [--apply]` (servers stopped; both caches, one transaction pinned on the current bytes; a re-run
 * with everything in place is a no-op).
 */
object SpellbookTabIconCacheTool {
    const val STANDARD_SPRITE = 17940
    const val ANCIENT_SPRITE = 17941
    const val LUNAR_SPRITE = 17942
    const val FIXED_ICON = 145
    const val RESIZABLE_ICON = 30

    /** 667 sprite -> OSRS 2686 sprite, copied byte for byte. */
    val SPELLBOOK_SPRITES = linkedMapOf(STANDARD_SPRITE to 780, ANCIENT_SPRITE to 1583, LUNAR_SPRITE to 1584)

    /** Free in data/cache and file-server/cache on 18-12 (probe vrije_sprites.py: max 17971, 18200.. free). */
    const val JOURNAL_SPRITE_BASE = 18200
    const val DEADMAN_JOURNAL_SPRITE = JOURNAL_SPRITE_BASE
    const val QUESTS_JOURNAL_SPRITE = JOURNAL_SPRITE_BASE + 1
    const val DIARY_SPRITE = JOURNAL_SPRITE_BASE + 2 // OSRS 836; our 9220 has a bigger canvas and shrank in the 18x18 box
    val JOURNAL_SPRITES = linkedMapOf(DEADMAN_JOURNAL_SPRITE to 3611, QUESTS_JOURNAL_SPRITE to 835, DIARY_SPRITE to 836)

    /** OSRS tab icons are 33x36 (tab row) and 18x18 (journal tabs). */
    const val TAB_W = 33
    const val TAB_H = 36
    const val JOURNAL_ICON = 18

    /** The Deadman tab icon box (548:141 fixed x 94, 746:26 resizable right gap 359); the spellbook is 4 buttons further. */
    const val BUTTON_STRIDE = 30
    const val FIXED_DEADMAN_X = 94
    const val RESIZABLE_DEADMAN_X = 359

    private const val SPRITE_INDEX = 8
    private const val INTERFACE_INDEX = 3
    private const val OLD_SPRITE = 1824
    private const val SCRIPT = QuestTabIconScriptPatchTool.SCRIPT_ID
    private const val SCRIPT_INDEX = QuestTabIconScriptPatchTool.CLIENTSCRIPT_INDEX
    internal const val ICON_PROCEDURE = 9810
    private const val BOOK_VARBIT = 357
    private const val PUSH_VARBIT = 25
    private const val BRANCH_EQUALS = 8
    private const val INVOKE = 40
    private const val SET_GRAPHIC = 2105
    private const val PUSH = ClientScriptEditor.PUSH_CONSTANT_INT

    /** Journal tab icon box: centred in the tab width, on the old 26x24 icon area that starts at y 2. */
    fun journalIcon(comp: Int, tabWidth: Int, sprite: Int, label: String) =
        BottomTabRowTool.Icon(N108InterfaceImportTool.CONTAINER, comp, (tabWidth - JOURNAL_ICON) / 2, 2 + (24 - JOURNAL_ICON) / 2,
            JOURNAL_ICON, JOURNAL_ICON, { sprite }, label)

    /** Icon component -> new box and sprite, with the x/y modes the component must have. */
    val ICONS: List<Pair<BottomTabRowTool.Icon, Pair<Int, Int>>> by lazy {
        val q = N108InterfaceImportTool.Q
        listOf(
            BottomTabRowTool.Icon(548, FIXED_ICON, FIXED_DEADMAN_X + 4 * BUTTON_STRIDE, 0, TAB_W, TAB_H, { STANDARD_SPRITE }, "Magic (fixed)") to (0 to 0),
            BottomTabRowTool.Icon(746, RESIZABLE_ICON, RESIZABLE_DEADMAN_X - 4 * BUTTON_STRIDE, 1, TAB_W, TAB_H, { STANDARD_SPRITE }, "Magic (resizable)") to (2 to 2),
            journalIcon(q.tab(0) + 3, q.TAB_W[0], DEADMAN_JOURNAL_SPRITE, "Deadman (journal)") to (0 to 0),
            journalIcon(q.tab(2) + 3, q.TAB_W[2], QUESTS_JOURNAL_SPRITE, "Quests (journal)") to (0 to 0),
            journalIcon(q.tab(3) + 3, q.TAB_W[3], DIARY_SPRITE, "Achievement Diaries (journal)") to (0 to 0),
        )
    }

    fun patch(current: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(current)
        val components = listOf((548 shl 16) or FIXED_ICON, (746 shl 16) or RESIZABLE_ICON)
        for (component in components) {
            val positions = script.find(PUSH to OLD_SPRITE, PUSH to component, SET_GRAPHIC to null)
            if (positions.isEmpty()) {
                check(script.find(INVOKE to ICON_PROCEDURE, PUSH to component, SET_GRAPHIC to null).size == 1) {
                    "No spellbook icon assignment to ${component ushr 16}:${component and 0xffff} in script $SCRIPT"
                }
                continue
            }
            val original = script.code[positions.single()]
            original.opcode = INVOKE
            original.int = ICON_PROCEDURE
        }
        return script.encode()
    }

    /** A zero-argument 667 subroutine that leaves exactly one sprite ID on the int stack. */
    internal fun iconProcedure(): ByteArray {
        val instructions = listOf(
            PUSH_VARBIT to BOOK_VARBIT, PUSH to 1, BRANCH_EQUALS to 5,
            PUSH_VARBIT to BOOK_VARBIT, PUSH to 2, BRANCH_EQUALS to 4,
            PUSH to STANDARD_SPRITE, ClientScriptEditor.RETURN to 0,
            PUSH to ANCIENT_SPRITE, ClientScriptEditor.RETURN to 0,
            PUSH to LUNAR_SPRITE, ClientScriptEditor.RETURN to 0,
        )
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeByte(0) // unnamed script
            for ((opcode, operand) in instructions) {
                out.writeShort(opcode)
                if (opcode == ClientScriptEditor.RETURN) out.writeByte(operand) else out.writeInt(operand)
            }
            out.writeInt(instructions.size)
            repeat(6) { out.writeShort(0) } // local and argument counts
            out.writeShort(0) // no switch tables
        }
        return bytes.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.all { it == "--apply" }) { "Usage: SpellbookTabIconCacheTool [--apply]" }
        val targets = LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets.first())
        val mutations = mutableListOf<CacheMutation>()
        try {
            val sha = { b: ByteArray? -> b?.let { CacheItemProbeTool.sha1(it) } }
            ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { source ->
                (SPELLBOOK_SPRITES + JOURNAL_SPRITES).forEach { (id, donor) ->
                    val bytes = requireNotNull(source.file(SPRITE_INDEX, donor, 0)) { "OSRS sprite $donor missing" }
                    val now = library.data(SPRITE_INDEX, id, 0)
                    if (now == null || !now.contentEquals(bytes)) {
                        mutations += CacheMutation(SPRITE_INDEX, id, 0, bytes, "sprite osrs:$donor -> 667:$id (byte for byte)", expectedCurrentSha1 = sha(now))
                    }
                }
            }
            ICONS.forEach { (icon, modes) ->
                val now = library.data(INTERFACE_INDEX, icon.iface, icon.comp) ?: error("${icon.iface}:${icon.comp} missing")
                val next = BottomTabRowTool.patchIcon(now, icon, modes)
                if (!next.contentEquals(now)) {
                    mutations += CacheMutation(INTERFACE_INDEX, icon.iface, icon.comp, next,
                        "${icon.iface}:${icon.comp} ${icon.label} box ${icon.w}x${icon.h} at ${icon.x},${icon.y}", expectedCurrentSha1 = sha(now))
                }
            }
            val script = requireNotNull(library.data(SCRIPT_INDEX, SCRIPT, 0)) { "Missing fixed/resizable tab redraw $SCRIPT" }
            val patched = patch(script)
            if (!patched.contentEquals(script)) {
                mutations += CacheMutation(SCRIPT_INDEX, SCRIPT, 0, patched, "Magic tab icon follows varbit $BOOK_VARBIT", expectedCurrentSha1 = sha(script))
            }
            val procedure = library.data(SCRIPT_INDEX, ICON_PROCEDURE, 0)
            val wanted = iconProcedure()
            if (procedure == null || !procedure.contentEquals(wanted)) {
                mutations += CacheMutation(SCRIPT_INDEX, ICON_PROCEDURE, 0, wanted, "Active magic tab icon by spellbook", expectedCurrentSha1 = sha(procedure))
            }
        } finally {
            library.close()
        }
        mutations.forEach { println("PLAN ${it.label}") }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the tab icons are already in place")
            return
        }
        val transaction = CacheTransaction(targets, mutations)
        val plan = transaction.preflight()
        println(plan.joinToString("\n"))
        val errors = transaction.blockingErrors(plan)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if ("--apply" !in args) {
            println("DRY RUN: pass --apply to write ${mutations.size} changes")
            return
        }
        val result = transaction.apply(plan)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        println("transaction=${result.transactionId} applied=${result.applied} verified=true journal=${result.journalDir}")
    }
}
