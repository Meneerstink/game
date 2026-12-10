package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.model.FollowerDetailsWidgets
import java.io.File

/** Redesigns 662 in place, retaining its chathead, menus and targeting hooks. */
object FollowerDetailsLayoutTool {
    private const val PANEL = 662
    private const val SPECIAL_SCRIPT = 606
    private const val OSRS_SCROLL_SPRITE = 2534
    private const val DEFAULT_SCROLL_SPRITE = 9574
    private const val FAMILIAR = 72
    private const val EVENT_COMPONENT = -2147483645
    private const val DISMISS_X = 120
    private const val RENEW_X = 150
    private const val BUTTON_Y = 191
    private const val FRAME_RIM = 0x3e3529
    private const val FRAME_INSIDE = 0x1b1712
    private val sources = (913..920).toSet() + setOf(1040, 1196, 1178, 1179, 1181, 1182, 1194, 1195, 1728, 1747, 2033, 1817, 1197)

    fun components(original: Map<Int, ByteArray>, scrollSprite: Int = DEFAULT_SCROLL_SPRITE): Map<Int, ByteArray> {
        val edited = linkedMapOf<Int, ByteArray>()

        fun put(
            id: Int, type: Int, x: Int, y: Int, w: Int, h: Int, parent: Int = -1,
            sprite: Int = -1, colour: Int = 0, tile: Boolean = false, stone: Boolean = false, hidden: Boolean = false,
            text: String = "", alignX: Int = 0,
        ) {
            edited[id] = OsrsInterfacePortTool.encode(
                OsrsInterfacePortTool.C(
                    id, type, x, y, w, h, parent, 0, 0, 0, 0, hidden,
                    sprite = sprite, tiling = tile, font = 494, text = text, alignX = alignX, alignY = 1, shadow = true,
                    colour = if (type == 4) 0xffb746 else colour, filled = type == 3,
                    onLoad = if (stone) listOf(92, EVENT_COMPONENT) else emptyList(),
                ),
            )
        }

        fun move(id: Int, x: Int, y: Int, w: Int, h: Int) {
            val current = original.getValue(id)
            check(InterfaceGeometryTool.modes(current).all { it == 0 }) { "Relative geometry on $PANEL:$id" }
            edited[id] = InterfaceGeometryTool.patch(current, InterfaceGeometryTool.Box(x, y, w, h))
        }

        fun hideLegacy(id: Int) {
            val current = original.getValue(id)
            edited[id] = current.copyOf().also {
                val flags = InterfaceGeometryTool.geometryOffset(current) + 14
                it[flags] = (it[flags].toInt() or 1).toByte()
            }
        }

        // Root art sits behind model 1 and the controls nested in 75.
        put(0, 5, 10, 0, 170, 261, sprite = 1040, tile = true)
        put(2, 3, 26, 29, 148, 92, colour = 0x292219)
        put(3, 3, 27, 30, 146, 90, colour = 0x221d15)
        move(4, 5, 20, 178, 114)
        for (id in 11..14) hideLegacy(id)
        // FOLLOWER-DETAILS-TAB/05 (owner photo 10-12): Dismiss and Renew each sit in a square frame. The unused legacy root
        // graphics 5-8 (no script or server reference) become those frames, drawn before layer 75 so they stay behind the icons.
        put(5, 3, DISMISS_X - 1, BUTTON_Y - 1, 27, 27, colour = FRAME_RIM)
        put(6, 3, DISMISS_X, BUTTON_Y, 25, 25, colour = FRAME_INSIDE)
        put(7, 3, RENEW_X - 1, BUTTON_Y - 1, 27, 27, colour = FRAME_RIM)
        put(8, 3, RENEW_X, BUTTON_Y, 25, 25, colour = FRAME_INSIDE)
        // FOLLOWER-DETAILS-TAB/03 (owner 10-12 'ja' on the advice): without a follower the tab says so instead of sitting empty.
        put(FollowerDetailsWidgets.NO_FOLLOWER, 4, 15, 100, 160, 40, text = "You don't have a follower.", alignX = 1, hidden = true)
        put(53, 5, 29, 1, 144, 20, sprite = 1196)
        move(54, 15, 1, 165, 20)

        put(55, 0, 26, 22, 32, 34, FAMILIAR, stone = true)
        for (id in 56..59) hideLegacy(id)
        move(74, 26, 22, 32, 34)
        move(60, 144, 22, 32, 34)
        put(61, 0, 0, 0, 32, 34, 60, stone = true)
        for (id in 62..64) hideLegacy(id)
        move(65, 0, 0, 32, 34)
        move(66, 34, 55, 31, 14)

        // Preserve the buttons' options, event masks and hover behaviour.
        move(49, 26, 94, 32, 32)
        move(50, 30, 98, 25, 25)
        move(67, 144, 94, 32, 32)
        move(68, 146, 100, 29, 21)
        move(51, DISMISS_X + 1, BUTTON_Y + 1, 22, 22)
        move(52, DISMISS_X, BUTTON_Y, 25, 25)
        move(69, RENEW_X + 1, BUTTON_Y + 1, 22, 22)
        move(70, RENEW_X, BUTTON_Y, 25, 25)
        // FOLLOWER-DETAILS-TAB/05 (owner 10-12 'Weghalen'): an OSRS pet neither grows nor gets hungry; the old 667 growth and
        // hunger icons of the pet column 71 floated beside Dismiss.
        hideLegacy(44)
        hideLegacy(47)

        // Keep the old scripts' targets present. Their successors use live values from the server.
        for (id in listOf(17, 18, 41, 56, 57, 58, 59)) move(id, 0, 0, 0, 0)
        move(42, 27, 193, 16, 20)

        val stats = FollowerDetailsWidgets.METRICS
        put(stats, 0, 0, 0, 190, 261, FAMILIAR, hidden = true)
        // Replace the timer widget so its half-minute CS2 hook cannot overwrite the server countdown.
        put(FollowerDetailsWidgets.TIME, 4, 40, 193, 66, 21, stats)
        put(FollowerDetailsWidgets.HP, 4, 43, 130, 128, 18, stats)
        put(FollowerDetailsWidgets.HP_FILL, 3, -FollowerDetailsWidgets.HP_WIDTH, 0, FollowerDetailsWidgets.HP_WIDTH, 4, 83, colour = 0xb9130b)
        put(FollowerDetailsWidgets.COMBAT_LEVEL, 4, 43, 160, 128, 18, stats)
        put(FollowerDetailsWidgets.SPECIAL_POINTS, 4, 157, 55, 29, 14, stats)
        put(80, 5, 27, 130, 15, 15, stats, sprite = 1197)
        put(81, 5, 27, 161, 15, 15, stats, sprite = 1182)
        put(82, 3, 27, 147, 148, 8, stats, colour = 0x211810)
        put(83, 0, 29, 149, FollowerDetailsWidgets.HP_WIDTH, 4, stats)
        put(84, 3, 27, 178, 148, 8, stats, colour = 0x211810)
        // FOLLOWER-DETAILS-TAB/01 (owner 10-12 'ja'): the blue bar under Combat lvl fills with the special-move points.
        put(85, 0, 29, 180, FollowerDetailsWidgets.SPECIAL_WIDTH, 4, stats)
        put(FollowerDetailsWidgets.SPECIAL_FILL, 3, -FollowerDetailsWidgets.SPECIAL_WIDTH, 0, FollowerDetailsWidgets.SPECIAL_WIDTH, 4, 85, colour = 0x1f8fd0)
        put(86, 5, 147, 58, 10, 10, stats, sprite = 1817)
        put(FollowerDetailsWidgets.SCROLL_ICON, 5, 28, 57, 12, 12, FAMILIAR, sprite = scrollSprite, hidden = true)
        return edited
    }

    /** 606 builds both special targets. Change only the size of the panel child. */
    fun specialScript(original: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(original)
        check(script.code.take(5).map { it.int } == listOf((PANEL shl 16) or 74, 5, 0, 0, 32))
        check(script.code[5].opcode == 0 && script.code[5].int in setOf(34, 36))
        script.code[5].int = 34
        return script.encode()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.all { it == "--apply" || it.startsWith("--scroll-sprite=") }) {
            "Usage: FollowerDetailsLayoutTool [--scroll-sprite=<free 667 sprite id>] [--apply]"
        }
        val scrollSprite = args.singleOrNull { it.startsWith("--scroll-sprite=") }
            ?.substringAfter('=')?.toInt() ?: DEFAULT_SCROLL_SPRITE
        require(scrollSprite >= DEFAULT_SCROLL_SPRITE)
        val scroll = ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use {
            requireNotNull(it.file(8, OSRS_SCROLL_SPRITE, 0)) { "Missing OSRS scroll sprite" }
        }
        val targets = OsrsItemImportTool.TARGETS
        val cache = CacheLibrary(targets.first())
        val changes = try {
            // Every existing file, so a re-run pins 76-88 (added by the first apply) instead of conflicting on them.
            val original = cache.index(3).archive(PANEL)!!.fileIds().associateWith { requireNotNull(cache.data(3, PANEL, it)) }
            targets.forEach { path ->
                val target = CacheLibrary(path)
                try {
                    sources.forEach { check(target.data(8, it, 0) != null) { "Missing sprite $it in $path" } }
                } finally {
                    target.close()
                }
            }
            val edits = components(original, scrollSprite).map { (id, bytes) ->
                CacheMutation(3, PANEL, id, bytes, "Follower Details $PANEL:$id", original[id]?.let(CacheItemProbeTool::sha1))
            }
            val script = requireNotNull(cache.data(12, SPECIAL_SCRIPT, 0))
            edits + listOf(
                CacheMutation(12, SPECIAL_SCRIPT, 0, specialScript(script), "Follower Details special target", CacheItemProbeTool.sha1(script)),
                CacheMutation(8, scrollSprite, 0, scroll, "Follower Details scroll counter (OSRS $OSRS_SCROLL_SPRITE)"),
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
