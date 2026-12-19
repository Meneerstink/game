package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp

/**
 * CLAN-OF-FC-WEG (owner 2026-12-10, mock screens/TANDWIEL-MENU/mock/tandwiel_v5.png 'akkoord'): the 667 Friends Chat tab 1109 laid
 * out like the OSRS Chat-channel tab (OSRS 7: title, status line, the member list in a stone frame, stone buttons Join / Setup at the
 * bottom), keeping the 667 LootShare bag and Kick/ban button. The list itself stays the 667 one: clientscript 1593 builds the rows
 * into layers 3 / 10 from their width, 9 is its scrollbar, 15/17 the 'not in a channel' text - those keep their behaviour and only
 * move into the frame.
 *
 * Draw order: the 667 client draws a parent's children right after the parent. Layer 18 (the LootShare/kick holder) becomes the whole
 * panel and gets every new component as a child, so they draw after the list (2..17) and before the Join/Setup click layers (23/29)
 * and the tooltip layer (35/36) - a tooltip is never covered by the new frame.
 *
 * Existing components keep their bytes except the box ([InterfaceGeometryTool.patch]), the status text's alignment ([patchAlign]),
 * the list background colour ([patchColour]) and the LootShare bag's parent ([patchParent]: into its stone [BAG]). New components
 * are appended from [FIRST_NEW]. No clientscript refers to 18 (checked: 1593/1596-1598/194/195/4213/2688 use 1, 3-11, 15, 27, 28, 36).
 *
 * CLANCHAT-HOVER-1812 (owner 18-12 23:45 'clanchat knoppen hebben ook geen hover highlight'): OSRS 7 gives the Join / Setup stones
 * onMouseRepeat 94 (stone pieces -> v2_stone_button_in 921-928) and onMouseLeave 92 (back to v2_stone_button 913-920), set up by
 * script 1658. Ours: the stone layers [HOVER_BUTTONS] get [StoneHover] ([encoded]); the LootShare bag stone gets the same look.
 * Written on a live cache by [StoneHoverTool].
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.FriendsChatTabOsrsTool [--apply] [--replace-from-journal=<tx>]`, servers stopped.
 */
object FriendsChatTabOsrsTool {
    const val INTERFACE_ID = 1109
    const val INDEX_INTERFACES = 3
    private const val ORANGE = 0xFF981F
    private const val GREEN = 0x00FF00
    const val RED = 0xFF3030

    // existing 1109 components
    const val STATUS = 1
    const val LIST_BACK = 2
    const val LIST = 3
    const val SCROLLBAR = 9
    const val NAMES = 10
    const val BAND_TOP = 13
    const val BAND_BOTTOM = 14
    const val HINT_LAYER = 15
    const val HINT = 17
    const val HOLDER = 18
    const val LOOTSHARE = 19
    const val KICK = 20
    const val JOIN_CLICK = 23
    const val JOIN_ICON = 28
    const val SETUP_CLICK = 29
    const val SETUP_ICON = 34

    /** The 667 round button pieces (clientscript 4525/4526, sprites 1800-1802) under Join / Settings: moved out of sight. */
    val JOIN_LIGHTS = intArrayOf(24, 25, 26)
    val SETUP_LIGHTS = intArrayOf(30, 31, 32)
    const val OLD_COUNT = 37

    // new components (children of [PANEL])
    const val FIRST_NEW = OLD_COUNT
    const val TITLE = FIRST_NEW
    const val LOOT_TEXT = FIRST_NEW + 1

    /** The OSRS list frame: 7 one-pixel rings, outside in (colours measured on the OSRS Wiki Chat-channel picture). */
    val RING_COLOURS = intArrayOf(0x7A7261, 0x4F4836, 0x575040, 0x5B5345, 0x625B4B, 0x312A1B, 0x474745)
    const val FIRST_RING = FIRST_NEW + 2

    /** A stone button: +0 layer, +1..+9 stone pieces, +10 label. */
    const val JOIN = FIRST_RING + 7
    const val SETUP = JOIN + 11
    const val LABEL = 10

    /** The LootShare bag (19) moves into a 32x32 stone: +0 layer, +1..+9 stone pieces. */
    const val BAG = SETUP + 11
    /**
     * The holder of every new component: a root layer over the whole panel. Not 18: the 667 clientscripts 1600/1632 (LootShare/kick
     * state) move 1109:18 to x 134/148 with if_setposition, so 18 only keeps the kick button (testclient 10-12: everything on 18 was
     * pushed off the right edge).
     */
    const val PANEL = BAG + 10

    /**
     * The layer of the LootShare bag (19), after the bag's stone: the 667 client draws siblings in component order, so 19 inside
     * [BAG] was covered by the stone pieces (testclient 10-12: an empty third button). This layer comes after [BAG] under [PANEL].
     */
    const val BAG_TOP = PANEL + 1
    const val COUNT = BAG_TOP + 1

    /** 1109:18 after the scripts move it to x 148 (kick shown): the kick button (20) sits at x 164 like in the mock. */
    const val KICK_HOLDER_X = 148

    // layout (panel 190x261; mock v5): list inside the frame 5..184 x 55..222, buttons 32 high 3 above the bottom
    const val FRAME_X = 5
    const val FRAME_Y = 55
    const val FRAME_W = 180
    const val FRAME_H = 168

    /** Line 3 under 'Talking in' / 'Owner' (testclient 10-12: on line 2 it ran into 'Owner: <name>'). */
    const val LOOT_Y = 41
    const val INNER_X = FRAME_X + 7
    const val INNER_Y = FRAME_Y + 7
    const val INNER_W = FRAME_W - 14
    const val INNER_H = FRAME_H - 14
    const val BAR_W = 16
    const val BUTTON_Y = 226
    const val BUTTON_H = 32
    const val JOIN_X = 5
    const val SETUP_X = 79
    const val BAG_X = 153
    const val BUTTON_W = 70

    /** OSRS list background (the Wiki picture), for the 667 list rectangle 2. */
    const val LIST_COLOUR = 0x30241A

    /** New box per existing component: x, y, w, h (null = keep). Widths of wmode-1 components are 'parent width minus w'. */
    val GEOMETRY: Map<Int, InterfaceGeometryTool.Box> =
        linkedMapOf(
            // status 'Talking in: ... / Owner: ...' (xmode 1 = centred, so x 0 = 6..184), left/top aligned by [patched]
            STATUS to InterfaceGeometryTool.Box(0, 17, 178, 25),
            LIST_BACK to InterfaceGeometryTool.Box(INNER_X, INNER_Y, 190 - INNER_W, INNER_H),
            LIST to InterfaceGeometryTool.Box(INNER_X, INNER_Y, 190 - (INNER_W - BAR_W), INNER_H),
            SCROLLBAR to InterfaceGeometryTool.Box(INNER_X + INNER_W - BAR_W, INNER_Y, BAR_W, INNER_H),
            // the 667 names column started 31 into the list and ended 25 before the scrollbar: the same inside the frame
            NAMES to InterfaceGeometryTool.Box(INNER_X + 31, INNER_Y, 190 - (INNER_W - BAR_W - 31 - 25), INNER_H),
            BAND_TOP to InterfaceGeometryTool.Box(1000, null, null, null),
            BAND_BOTTOM to InterfaceGeometryTool.Box(1000, null, null, null),
            HINT_LAYER to InterfaceGeometryTool.Box(INNER_X, INNER_Y, INNER_W - BAR_W, INNER_H),
            HINT to InterfaceGeometryTool.Box(8, null, 16, null),
            HOLDER to InterfaceGeometryTool.Box(KICK_HOLDER_X, 0, 190 - KICK_HOLDER_X, 24),
            LOOTSHARE to InterfaceGeometryTool.Box(3, 3, null, null),
            KICK to InterfaceGeometryTool.Box(164 - KICK_HOLDER_X, 0, null, null),
            // ymode 2 = from the bottom: 261 - 32 - 3 = 226
            JOIN_CLICK to InterfaceGeometryTool.Box(JOIN_X, 3, BUTTON_W, BUTTON_H),
            JOIN_LIGHTS[0] to InterfaceGeometryTool.Box(1000, null, null, null),
            JOIN_LIGHTS[1] to InterfaceGeometryTool.Box(1000, null, null, null),
            JOIN_LIGHTS[2] to InterfaceGeometryTool.Box(1000, null, null, null),
            JOIN_ICON to InterfaceGeometryTool.Box(1000, null, null, null),
            SETUP_CLICK to InterfaceGeometryTool.Box(SETUP_X, 3, BUTTON_W, BUTTON_H),
            SETUP_LIGHTS[0] to InterfaceGeometryTool.Box(1000, null, null, null),
            SETUP_LIGHTS[1] to InterfaceGeometryTool.Box(1000, null, null, null),
            SETUP_LIGHTS[2] to InterfaceGeometryTool.Box(1000, null, null, null),
            SETUP_ICON to InterfaceGeometryTool.Box(1000, null, null, null),
        )

    private fun headerEnd(data: ByteArray): Int = InterfaceGeometryTool.geometryOffset(data) + 8 + 4 + 2 + 1

    private fun type(data: ByteArray): Int = data[1].toInt() and 0x7F

    /**
     * A text component with other alignment. Layout after the shared header ([DeathsOfficeInterfaceImportTool.encode]): font u2,
     * text (0-terminated), line height u1, alignX u1, alignY u1, ...
     */
    fun patchAlign(
        data: ByteArray,
        alignX: Int,
        alignY: Int,
    ): ByteArray {
        require(type(data) == 4) { "not a text component" }
        val out = data.copyOf()
        var end = headerEnd(out) + 2
        while (out[end].toInt() != 0) end++
        out[end + 2] = alignX.toByte()
        out[end + 3] = alignY.toByte()
        return out
    }

    fun readText(data: ByteArray): String {
        require(type(data) == 4) { "not a text component" }
        val start = headerEnd(data) + 2
        var end = start
        while (data[end].toInt() != 0) end++
        return String(data, start, end - start, Charsets.ISO_8859_1)
    }

    /** Another parent (u2 right after the four mode bytes). */
    fun patchParent(
        data: ByteArray,
        parent: Int,
    ): ByteArray {
        val out = data.copyOf()
        val at = InterfaceGeometryTool.geometryOffset(out) + 8 + 4
        out[at] = (parent shr 8).toByte()
        out[at + 1] = parent.toByte()
        return out
    }

    fun parentOf(data: ByteArray): Int {
        val at = InterfaceGeometryTool.geometryOffset(data) + 8 + 4
        return ((data[at].toInt() and 0xFF) shl 8) or (data[at + 1].toInt() and 0xFF)
    }

    /** A rectangle with another colour (p4 right after the header). */
    fun patchColour(
        data: ByteArray,
        colour: Int,
    ): ByteArray {
        require(type(data) == 3) { "not a rectangle" }
        val out = data.copyOf()
        val at = headerEnd(out)
        for (i in 0 until 4) out[at + i] = (colour shr (24 - 8 * i)).toByte()
        return out
    }

    /** Every existing component this tool changes. */
    val PATCHED: List<Int> = (GEOMETRY.keys + LIST_BACK).distinct().sorted()

    /** The existing component [comp] after this tool. Idempotent: running it on its own output changes nothing. */
    fun patched(
        comp: Int,
        data: ByteArray,
    ): ByteArray {
        var out = GEOMETRY[comp]?.let { InterfaceGeometryTool.patch(data, it) } ?: data
        when (comp) {
            STATUS -> out = patchAlign(out, alignX = 1, alignY = 0) // centred: TAB-SUMMONING-CLANCHAT design v4 (10-12)
            LIST_BACK -> out = patchColour(out, LIST_COLOUR)
            LOOTSHARE -> out = patchParent(out, BAG_TOP)
        }
        return out
    }

    /** CLANCHAT-HOVER-1812: the stone layers with a mouse-over ([StoneHover]). */
    val HOVER_BUTTONS = listOf(JOIN, SETUP, BAG)

    /** The cache bytes of [c]: the stone layers get their hover hooks. */
    fun encoded(c: Comp): ByteArray = StoneHover.encoded(c, INTERFACE_ID, HOVER_BUTTONS)

    private fun Builder.stone(
        base: Int,
        x: Int,
        label: String,
        colour: Int,
    ) {
        layer(base, x, BUTTON_Y, BUTTON_W, BUTTON_H, PANEL)
        stoneButton(base + 1, BUTTON_W, BUTTON_H, base, 913)
        text(base + LABEL, 0, 0, BUTTON_W, BUTTON_H, base, fonts.p12, label, colour = colour)
    }

    fun build(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.layer(PANEL, 0, 0, 190, 261, -1)
        b.text(TITLE, 0, 1, 190, 16, PANEL, fonts.b12, "Clan Chat") // TAB-SUMMONING-CLANCHAT (10-12): renamed
        // the status (1) has 'Talking in' on line 1 and 'Owner' on line 2; the LootShare state is line 3 (plugins write it)
        b.text(LOOT_TEXT, 6, LOOT_Y, 178, 12, PANEL, fonts.p11, "", colour = RED, alignX = 1, alignY = 0)
        RING_COLOURS.forEachIndexed { k, colour ->
            b.rect(FIRST_RING + k, FRAME_X + k, FRAME_Y + k, FRAME_W - 2 * k, FRAME_H - 2 * k, PANEL, colour)
        }
        b.stone(JOIN, JOIN_X, "Join", GREEN)
        b.stone(SETUP, SETUP_X, "Setup", ORANGE)
        b.layer(BAG, BAG_X, BUTTON_Y, 32, 32, PANEL)
        b.stoneButton(BAG + 1, 32, 32, BAG, 913)
        b.layer(BAG_TOP, BAG_X, BUTTON_Y, 32, 32, PANEL)
        require(b.list.map { it.id }.sorted() == (FIRST_NEW until COUNT).toList()) { "new ids must be $FIRST_NEW..${COUNT - 1}" }
        return b.list.sortedBy { it.id }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val previous = args.firstOrNull { it.startsWith("--replace-from-journal=") }?.substringAfter('=')?.let(LootKeyInterfaceImportTool::journalIntendedSha1s) ?: emptyMap()
        val fonts: LootKeyInterfaceImportTool.Fonts
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val other = CacheLibrary(OsrsItemImportTool.TARGETS[1])
        try {
            fonts = LootKeyInterfaceImportTool.fonts(library)
            val last = library.index(INDEX_INTERFACES).archive(INTERFACE_ID)?.fileIds()?.maxOrNull() ?: -1
            if (previous.isEmpty()) require(last + 1 == OLD_COUNT) { "1109 ends at component $last, the tool appends from $OLD_COUNT" }
            println("TEXT 1109:$HINT = ${readText(library.data(INDEX_INTERFACES, INTERFACE_ID, HINT)!!)}")
            PATCHED.forEach { comp ->
                val key = "idx${INDEX_INTERFACES}_grp${INTERFACE_ID}_file$comp"
                val now = library.data(INDEX_INTERFACES, INTERFACE_ID, comp) ?: error("1109:$comp missing")
                check(now.contentEquals(other.data(INDEX_INTERFACES, INTERFACE_ID, comp))) { "the caches differ at 1109:$comp" }
                val bytes = patched(comp, now)
                println("COMP 1109:$comp ${InterfaceGeometryTool.read(now).joinToString(",")} -> ${InterfaceGeometryTool.read(bytes).joinToString(",")}")
                mutations += CacheMutation(INDEX_INTERFACES, INTERFACE_ID, comp, bytes, "1109:$comp osrs chat-channel layout", previous[key] ?: CacheItemProbeTool.sha1(now))
            }
        } finally {
            library.close()
            other.close()
        }
        build(fonts).forEach { c ->
            mutations +=
                CacheMutation(
                    INDEX_INTERFACES, INTERFACE_ID, c.id, encoded(c), "interface $INTERFACE_ID:${c.id} type=${c.type}",
                    expectedCurrentSha1 = previous["idx${INDEX_INTERFACES}_grp${INTERFACE_ID}_file${c.id}"],
                )
        }
        mutations += CacheMutation(BottomTabRowTool.INDEX_SCRIPTS, StoneHover.SCRIPT, 0, StoneHover.script(), "clientscript ${StoneHover.SCRIPT} (stone hover)",
            expectedCurrentSha1 = previous["idx${BottomTabRowTool.INDEX_SCRIPTS}_grp${StoneHover.SCRIPT}_file0"])
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write the Friends Chat tab $INTERFACE_ID")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
