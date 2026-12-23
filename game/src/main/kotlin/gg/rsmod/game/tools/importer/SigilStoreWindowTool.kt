package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.OsrsInterfacePortTool.C

/**
 * SIGILS-WINKEL (owner 06-12 photo, 13-12 '5.000, voorraad 1'): the OSRS omnishop window (819 = our 1205, [Dmm2WindowPort]) copied to a
 * new interface with room for every sigil. Components 0..210 keep their number; the seven fixed product cards are hidden and replaced by
 * [TILES] card layers per view (normal and expanded), an orange selection frame per view and the 'Show all' filter list.
 * Usage: bash work/claude-scripts/kc_tool.sh SigilStoreWindowTool [--apply] (without --apply only the preflight).
 */
object SigilStoreWindowTool {
    const val SOURCE = 1205

    /**
     * QUEST-LAMP (22-12): 1289 was the first version (61 cards, 4 filters). The eight storyline lamps move every later component, so the
     * larger window has its own id: a server that still opens 1289 keeps working whatever cache it runs on.
     */
    const val INTERFACE_ID = 1291
    const val TILES = 69
    const val FILTERS = 5

    const val COMPACT_LAYER = 211
    const val EXPANDED_LAYER = 212

    /** Per compact card: the card layer, then its twelve parts (frame with the options, 9 borders, the item, the name). */
    const val COMPACT_FIRST = 213
    const val COMPACT_STRIDE = 13

    /** Per expanded card: the same without the name (source 7144: the expanded grid shows icons only). */
    const val EXPANDED_FIRST = COMPACT_FIRST + TILES * COMPACT_STRIDE
    const val EXPANDED_STRIDE = 12
    const val COMPACT_FRAME = EXPANDED_FIRST + TILES * EXPANDED_STRIDE
    const val EXPANDED_FRAME = COMPACT_FRAME + 1
    const val FILTER_LIST = EXPANDED_FRAME + 1
    const val FILTER_FIRST = FILTER_LIST + 4
    const val BUY_LABEL = FILTER_FIRST + FILTERS
    const val CLICK = 1
    const val ITEM = 11
    const val NAME = 12
    const val FILTER_ROW = 18
    private const val ORANGE = 0xff981f
    private const val HIDDEN_BYTE = 18

    /** Card geometry of [Dmm2WindowPort.cardLayout] (cache 7144) for any index: x, y, width, height. */
    fun card(expanded: Boolean, index: Int): Dmm2WindowPort.Rect {
        val grid = if (expanded) 437 else 231
        val columns = grid / (if (expanded) 54 else 110)
        val width = (grid - (columns + 1) * 3) / columns
        val height = if (expanded) 50 else 74
        return Dmm2WindowPort.Rect(index % columns * (width + 3) + 3, index / columns * (height + 3) + 3, width, height)
    }

    /** Scroll height of [count] cards. */
    fun gridHeight(expanded: Boolean, count: Int): Int = if (count <= 0) 0 else card(expanded, count - 1).let { it.y + it.h + 3 }

    /** The whole new group from the bytes of [SOURCE] (file id -> bytes). */
    fun build(source: List<ByteArray>): List<ByteArray> {
        check(source.size == Dmm2WindowPort.INFO_FRAME_CLOSE + 1) { "source has ${source.size} components" }
        val out = source.map(::ownIds).toMutableList()
        val cards = Dmm2WindowPort.REWARD_FIRST until Dmm2WindowPort.REWARD_INFO_TITLE
        cards.forEach { out[it][HIDDEN_BYTE] = 1 }
        // The filter works here (the reward store's enum is empty): full arrow, orange clickable label.
        out[Dmm2WindowPort.FILTER_ARROW][26] = 0
        val font = u16(source[Dmm2WindowPort.FILTER_LABEL], 19)
        out[Dmm2WindowPort.FILTER_LABEL] = encode(C(Dmm2WindowPort.FILTER_LABEL, 4, 2, 2, 4, 0, 13, 1, 1, 0, 0, false, font = font,
            text = "Show all", lineHeight = 16, alignX = 1, alignY = 1, shadow = true, colour = ORANGE, ops = listOf("Select")))

        fun layer(parent: Int, r: Dmm2WindowPort.Rect, hidden: Boolean) {
            out += encode(C(out.size, 0, r.x, r.y, r.w, r.h, parent, 0, 0, 0, 0, hidden))
        }
        layer(38, Dmm2WindowPort.Rect(0, 0, 231, gridHeight(false, TILES)), false)
        layer(38, Dmm2WindowPort.Rect(0, 0, 437, gridHeight(true, TILES)), true)
        for (expanded in listOf(false, true)) {
            check(out.size == if (expanded) EXPANDED_FIRST else COMPACT_FIRST)
            // Card 0 sits at (3,3) in the source; inside its own layer every part moves back to (0,0).
            val parts = Dmm2WindowPort.cardLayout(expanded, 0).take(if (expanded) 11 else 12)
            repeat(TILES) { index ->
                val parent = out.size
                layer(if (expanded) EXPANDED_LAYER else COMPACT_LAYER, card(expanded, index), false)
                parts.forEachIndexed { part, r ->
                    out += source[Dmm2WindowPort.REWARD_FIRST + part].clone().also {
                        // Owner photo: one closed line around a card. The outline (part 0) takes the whole card; the nine-slice edge
                        // sprites (parts 2..9) draw dashes over it in this client, so they stay hidden.
                        val box = if (part == 0) card(expanded, 0) else r
                        p16(it, 4, box.x - 3); p16(it, 6, box.y - 3); p16(it, 8, box.w); p16(it, 10, box.h); p16(it, 16, parent)
                        if (part in 2..9) it[HIDDEN_BYTE] = 1
                    }
                }
            }
        }
        for (expanded in listOf(false, true)) {
            val first = card(expanded, 0)
            out += encode(C(out.size, 3, first.x, first.y, first.w, first.h, if (expanded) EXPANDED_LAYER else COMPACT_LAYER,
                0, 0, 0, 0, true, colour = ORANGE))
        }
        // The filter list drops over the cards: same parent as their frame (8), later id = drawn on top, clicks do not fall through.
        check(out.size == FILTER_LIST)
        out += encode(C(out.size, 0, 6, 26, 224, FILTERS * FILTER_ROW + 4, 8, 0, 0, 0, 0, true, noClickThrough = true))
        out += encode(C(out.size, 3, 0, 0, 0, 0, FILTER_LIST, 1, 1, 0, 0, false, colour = 0x3e3529, filled = true))
        out += encode(C(out.size, 3, 0, 0, 0, 0, FILTER_LIST, 1, 1, 0, 0, false, colour = 0x0e0e0c))
        out += encode(C(out.size, 3, 1, 1, 2, 2, FILTER_LIST, 1, 1, 0, 0, false, colour = 0x474745))
        check(out.size == FILTER_FIRST)
        repeat(FILTERS) { row ->
            out += encode(C(out.size, 4, 2, 2 + row * FILTER_ROW, 4, FILTER_ROW, FILTER_LIST, 1, 0, 0, 0, false, font = font, text = "",
                lineHeight = 16, alignX = 1, alignY = 1, shadow = true, colour = ORANGE, ops = listOf("Select")))
        }
        // OSRS draws 'Buy' above the button from a script in holder 25 (owner photo); last id, so no other component moves.
        check(out.size == BUY_LABEL)
        out += encode(C(out.size, 4, 0, 4, 0, 18, 24, 1, 0, 0, 0, false, font = font, text = "Buy", lineHeight = 16,
            alignX = 1, alignY = 1, shadow = true, colour = ORANGE))
        return out
    }

    private fun encode(c: C) = OsrsInterfacePortTool.encode(c, INTERFACE_ID)

    private fun u16(b: ByteArray, at: Int) = (b[at].toInt() and 0xff shl 8) or (b[at + 1].toInt() and 0xff)

    private fun p16(b: ByteArray, at: Int, value: Int) {
        b[at] = (value shr 8).toByte()
        b[at + 1] = value.toByte()
    }

    /** Hook arguments that point at a component of [SOURCE] point at the same component of the copy. */
    fun ownIds(source: ByteArray): ByteArray {
        val out = source.clone()
        var at = HIDDEN_BYTE
        while (at + 3 < out.size) {
            if (u16(out, at) == SOURCE && u16(out, at + 2) <= Dmm2WindowPort.INFO_FRAME_CLOSE) {
                p16(out, at, INTERFACE_ID)
                at += 4
            } else {
                at++
            }
        }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.isEmpty() || args.contentEquals(arrayOf("--apply"))) { "Usage: SigilStoreWindowTool [--apply]" }
        val targets = LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets.first())
        val mutations = try {
            val source = (0..Dmm2WindowPort.INFO_FRAME_CLOSE).map { requireNotNull(library.data(3, SOURCE, it)) { "Missing $SOURCE:$it" } }
            println("hooks moved to the copy: ${source.count { !ownIds(it).contentEquals(it) }} components")
            // The window is made by this tool only, so an earlier version of it in the cache may be replaced.
            build(source).mapIndexed { file, bytes ->
                CacheMutation(3, INTERFACE_ID, file, bytes, "sigil store $INTERFACE_ID:$file",
                    expectedCurrentSha1 = library.data(3, INTERFACE_ID, file)?.let(CacheItemProbeTool::sha1))
            }
        } finally {
            library.close()
        }
        val transaction = CacheTransaction(targets, mutations)
        val preflight = transaction.preflight()
        val errors = transaction.blockingErrors(preflight)
        check(errors.isEmpty()) { errors.take(20).joinToString("\n") }
        println("PREFLIGHT mutations=${mutations.size} outcomes=${preflight.groupingBy { it.outcome }.eachCount()}")
        if (args.isEmpty()) return
        val result = transaction.apply(preflight)
        val errorsAfterWrite = transaction.verify()
        check(errorsAfterWrite.isEmpty()) { errorsAfterWrite.take(20).joinToString("\n") }
        println("transaction=${result.transactionId} applied=${result.applied} verified=true")
    }
}
