package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.model.FollowerDetailsWidgets as W
import java.io.File

/**
 * FOLLOWER-DETAILS-TAB/08 - layout v3 of interface 662 (Follower Details), EXACTLY the owner's approved design v4
 * (register/naslag/GOEDGEKEURDE-ONTWERPEN.txt FOLLOWER-DETAILS-TAB A-E, register/bugs/FOLLOWER-DETAILS-TAB-notities/
 * ONTWERP-GOEDGEKEURD-1112.png):
 *  (A) top = the OLD 662 of 10-12 (before tx-20261210-213355): its original bytes ship in resources/follower662_old (the journal
 *      .orig files of that tx, 44/47 from tx-20261210-223725), so the tool gives the same result on an old, v1 or v2 cache;
 *  (B) the four buttons in the four corners of the box in the old corner style: Call (bottom left) and Take BoB (bottom right) are
 *      the top corners' sprites upside down, shorter (40x34 incl. the rim, inside 24 high, y 110-143);
 *  (C) below: heart + 'HP: x / y' + red bar, wolf + 'Combat lvl: n' + blue bar, hourglass + time, Dismiss and Renew as 31x31 stone
 *      buttons at (116,228) and (151,228);
 *  (D) all values in font 496 (b12), colour 0xffb746 with a shadow;
 *  (E) a dark layer (black, 60 %) per button, shown by the server when the follower cannot use it.
 * Every button keeps its own component (49 call, 51 dismiss, 67 take BoB, 69 renew, 74 special, 60 attack) with its options and hooks.
 */
object FollowerDetailsLayoutTool {
    private const val PANEL = 662
    private const val SPECIAL_SCRIPT = 606
    private const val TEXT = 0xffb746
    private const val BOLD = 496
    private const val DARK = 0x000000
    private const val DARK_ALPHA = 102 // 667 transparency 0 = solid; 102 = 60 % black over the button = 40 % of its brightness

    // the 'looo' part (design C)
    const val HP_Y = 167
    const val COMBAT_Y = 198
    const val TIME_Y = 231
    const val DISMISS_X = 116
    const val RENEW_X = 151
    const val BUTTON_Y = 228
    const val BUTTON = 31
    const val CORNER_Y = 110

    private val sources = setOf(297, 852, 853, 859, 1179, 1181, 1182, 1178, 1197, 1728, 1747)

    /** The OLD 662 component [id] (10-12 18:58), or null where the old tab equals every later cache. */
    fun old(id: Int): ByteArray? = javaClass.getResourceAsStream("/follower662_old/$id.bin")?.use { it.readBytes() }

    fun oldScript(): ByteArray = requireNotNull(javaClass.getResourceAsStream("/follower662_old/script606.bin")).use { it.readBytes() }

    fun components(current: Map<Int, ByteArray>): Map<Int, ByteArray> {
        val base = (0..75).associateWith { id -> old(id) ?: current.getValue(id) }
        val edited = linkedMapOf<Int, ByteArray>()
        // Every old component goes back first; the edits below overwrite some of them.
        base.forEach { (id, bytes) -> if (current[id]?.contentEquals(bytes) != true) edited[id] = bytes }

        fun put(
            id: Int, type: Int, x: Int, y: Int, w: Int, h: Int, parent: Int,
            sprite: Int = -1, colour: Int = 0, tile: Boolean = false, hidden: Boolean = false, flipV: Boolean = false, flipH: Boolean = false,
            text: String = "", alignX: Int = 0, alignY: Int = 1, opacity: Int = 0,
        ) {
            edited[id] = OsrsInterfacePortTool.encode(
                OsrsInterfacePortTool.C(
                    id, type, x, y, w, h, parent, 0, 0, 0, 0, hidden,
                    sprite = sprite, tiling = tile, font = BOLD, text = text, alignX = alignX, alignY = alignY, shadow = true,
                    colour = if (type == 4) TEXT else colour, filled = type == 3, opacity = opacity, flipV = flipV, flipH = flipH,
                ),
            )
        }

        fun bytes(id: Int) = edited[id] ?: base.getValue(id)

        fun move(id: Int, x: Int, y: Int, w: Int, h: Int) {
            val b = bytes(id)
            check(InterfaceGeometryTool.modes(b).all { it == 0 }) { "Relative geometry on $PANEL:$id" }
            edited[id] = InterfaceGeometryTool.patch(b, InterfaceGeometryTool.Box(x, y, w, h))
        }

        fun hide(id: Int) {
            val b = bytes(id).copyOf()
            val flags = InterfaceGeometryTool.geometryOffset(b) + 14
            b[flags] = (b[flags].toInt() or 1).toByte()
            edited[id] = b
        }

        fun dark(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int) =
            put(id, 3, x, y, w, h, parent, colour = DARK, opacity = DARK_ALPHA, hidden = true)

        /**
         * One bottom corner = the matching top corner's pieces upside down (bg 297, vertical line 852, the bevel corner 859, the
         * join 853 to the box border) and the button icon, as children [first]..[first]+4 of the corner layer [layer].
         */
        fun corner(layer: Int, first: Int, bgX: Int, lineX: Int, pieceX: Int, joinX: Int, icon: Int, iconX: Int, iconY: Int, iconW: Int, iconH: Int, mirror: Boolean = false) {
            put(first, 5, bgX, CORNER_Y + 4, 32, 25, layer, sprite = 297, tile = true)
            put(first + 1, 5, lineX, CORNER_Y, 32, 32, layer, sprite = 852, flipV = true, flipH = mirror)
            put(first + 2, 5, pieceX, CORNER_Y + 2, 32, 32, layer, sprite = 859, flipV = true, flipH = mirror)
            put(first + 3, 5, joinX, CORNER_Y - 14, 32, 32, layer, sprite = 853, flipV = true, flipH = mirror)
            put(first + 4, 5, iconX, iconY, iconW, iconH, layer, sprite = icon)
        }

        // The old tab's right column (hourglass 6.00, points 98/99, divider) and the pet icons give way to the 'looo' part.
        for (id in listOf(13, 14, 18, 41, 44, 47)) hide(id)

        // (D) the scroll count under the special icon: same hooks (onInvTransmit), bold font.
        edited[66] = text(InterfaceGeometryTool.patch(bytes(66), InterfaceGeometryTool.Box(7, 59, 32, 15)), BOLD, TEXT)
        // (E) special (74 + its icon) and attack (60) corners: dark layers over their inside.
        dark(W.DARK_SPECIAL, 8, 28, 32, 46, W.FAMILIAR_LAYER)
        dark(W.DARK_ATTACK, 34, 28, 32, 46, 60)

        // (B) Call: the button 49 (options) = the inside of the corner; 50 = the corner art, drawn after 49 so its bg covers the
        // stone rim script 92 draws on 49 (the design has only the corner lines there).
        move(49, 8, CORNER_Y + 4, 32, 25)
        put(W.CALL_CORNER, 0, 0, 0, 190, 261, 75)
        corner(W.CALL_CORNER, first = 89, bgX = 8, lineX = 26, pieceX = 11, joinX = -8, icon = 1179, iconX = 12, iconY = 114, iconW = 25, iconH = 25)
        dark(W.DARK_CALL, 8, 114, 32, 25, W.CALL_CORNER)
        // Take BoB: 67 in the corner, 68 = the art (the attack corner's pieces, container 60 sits at x 113).
        move(67, 147, CORNER_Y + 4, 32, 25)
        put(W.BOB_CORNER, 0, 0, 0, 190, 261, W.FAMILIAR_LAYER)
        corner(W.BOB_CORNER, first = 95, bgX = 147, lineX = 129, pieceX = 144, joinX = 163, icon = 1728, iconX = 148, iconY = 116, iconW = 29, iconH = 21, mirror = true)
        dark(W.DARK_BOB, 147, 114, 32, 25, W.BOB_CORNER)

        // (C) Dismiss (51/52 under 75) and Renew (69/70 under 72): 31x31 stone buttons (hook 92 draws the frame to the layer's size).
        move(51, DISMISS_X, BUTTON_Y, BUTTON, BUTTON)
        move(52, DISMISS_X + 3, BUTTON_Y + 3, 25, 25)
        move(69, RENEW_X, BUTTON_Y, BUTTON, BUTTON)
        move(70, RENEW_X + 3, BUTTON_Y + 3, 25, 25)
        dark(W.DARK_DISMISS, DISMISS_X + 4, BUTTON_Y + 4, BUTTON - 8, BUTTON - 8, 75)
        dark(W.DARK_RENEW, RENEW_X + 4, BUTTON_Y + 4, BUTTON - 8, BUTTON - 8, W.FAMILIAR_LAYER)

        // The values: a layer the server shows with a follower and without one (then N/A).
        put(W.METRICS, 0, 0, 0, 190, 261, W.FAMILIAR_LAYER, hidden = true)
        put(80, 5, 27, HP_Y + 2, 15, 15, W.METRICS, sprite = 1197)
        put(W.HP, 4, 45, HP_Y, 130, 20, W.METRICS)
        put(82, 3, 27, HP_Y + 19, 148, 8, W.METRICS, colour = 0x211810)
        put(83, 0, 29, HP_Y + 21, W.HP_WIDTH, 4, W.METRICS)
        put(W.HP_FILL, 3, -W.HP_WIDTH, 0, W.HP_WIDTH, 4, 83, colour = 0xb9130b)
        put(81, 5, 27, COMBAT_Y + 2, 15, 15, W.METRICS, sprite = 1182)
        put(W.COMBAT_LEVEL, 4, 45, COMBAT_Y, 130, 20, W.METRICS)
        put(84, 3, 27, COMBAT_Y + 19, 148, 8, W.METRICS, colour = 0x211810)
        put(85, 0, 29, COMBAT_Y + 21, W.SPECIAL_WIDTH, 4, W.METRICS)
        put(W.SPECIAL_FILL, 3, -W.SPECIAL_WIDTH, 0, W.SPECIAL_WIDTH, 4, 85, colour = 0x1f8fd0)
        // The hourglass keeps its tooltip hook; the time is a plain text (the old 43 ran a half-minute CS2 countdown over it).
        move(42, 28, TIME_Y + 2, 16, 20)
        put(W.TIME, 4, 47, TIME_Y, 66, 24, W.METRICS)
        put(W.SPECIAL_POINTS, 4, 0, 0, 0, 0, W.METRICS, hidden = true)
        put(87, 3, 0, 0, 0, 0, W.METRICS, hidden = true)
        return edited
    }

    /** A text component's font and colour, in place (its hooks stay). 667 TYPE_TEXT: font g2, text, 4 bytes, colour g4. */
    fun text(bytes: ByteArray, font: Int, colour: Int): ByteArray {
        val out = bytes.copyOf()
        require(out[1].toInt() and 0x7F == 4) { "not a text component" }
        val font0 = InterfaceGeometryTool.geometryOffset(out) + 15
        out[font0] = (font shr 8).toByte(); out[font0 + 1] = font.toByte()
        var p = font0 + 2
        while (out[p].toInt() != 0) p++
        val c = p + 1 + 4
        for (i in 0 until 4) out[c + i] = (colour ushr (24 - 8 * i)).toByte()
        return out
    }

    /** 606 builds both special targets; the v3 tab is the old one again, so the old script (panel child 36 high) comes back. */
    fun specialScript(): ByteArray = oldScript()

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.all { it == "--apply" || it.startsWith("--dump=") }) { "Usage: FollowerDetailsLayoutTool [--dump=<dir>] [--apply]" }
        val targets = OsrsItemImportTool.TARGETS
        val cache = CacheLibrary(targets.first())
        val changes = try {
            val current = cache.index(3).archive(PANEL)!!.fileIds().associateWith { requireNotNull(cache.data(3, PANEL, it)) }
            targets.forEach { path ->
                val target = CacheLibrary(path)
                try {
                    sources.forEach { check(target.data(8, it, 0) != null) { "Missing sprite $it in $path" } }
                } finally {
                    target.close()
                }
            }
            val wanted = components(current)
            args.firstOrNull { it.startsWith("--dump=") }?.substringAfter('=')?.let { dir ->
                File(dir).mkdirs()
                (current + wanted).forEach { (id, b) -> File(dir, "$id.bin").writeBytes(b) }
                println("DUMPED ${current.size + (wanted.keys - current.keys).size} files to $dir")
            }
            val edits = wanted.filter { (id, b) -> current[id]?.contentEquals(b) != true }.map { (id, bytes) ->
                CacheMutation(3, PANEL, id, bytes, "Follower Details v3 $PANEL:$id", current[id]?.let(CacheItemProbeTool::sha1))
            }
            val script = requireNotNull(cache.data(12, SPECIAL_SCRIPT, 0))
            edits + if (script.contentEquals(specialScript())) emptyList() else listOf(
                CacheMutation(12, SPECIAL_SCRIPT, 0, specialScript(), "Follower Details special target (old)", CacheItemProbeTool.sha1(script)),
            )
        } finally {
            cache.close()
        }
        val transaction = CacheTransaction(targets, changes)
        val preflight = transaction.preflight()
        preflight.forEach { println(it) }
        val errors = transaction.blockingErrors(preflight)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if ("--apply" !in args) {
            println("DRY_RUN_OK ${changes.size} changes, no cache writes")
            return
        }
        val result = transaction.apply(preflight)
        check(transaction.verify().isEmpty()) { "verify failed: ${transaction.journalDir}" }
        println("APPLIED ${result.applied} skipped=${result.skipped} journal=${transaction.journalDir}")
    }
}
