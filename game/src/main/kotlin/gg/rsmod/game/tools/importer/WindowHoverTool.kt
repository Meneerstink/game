package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * The mouse-overs the owner missed on 24-12 (SPELER-20261224-40 / -41 / -43 / -47 / -48, SPELER-20261225-4), all in place on the
 * components the cache holds, so it runs AFTER the tools that build those windows (a window tool that is run again drops the hooks
 * of its own window: run this one again, it only adds what is missing).
 *
 *  - every close cross without a mouse-over whose OSRS "in" picture is known ([CROSS]); clientscript [SET_GRAPHIC] as in 1207-1239;
 *  - the crosses of our own windows drawn with 8752 (the pixels of 8209 without its 1 px margin) become 8209, one pixel up and left;
 *  - Chat-channel Setup 1283 (OSRS 94:9 / 12 / 15 / 18): script 97 -> 208 = the light stone (929-936 over 1040), 93 -> 134 back;
 *  - Items Kept on Death 1164 (OSRS script 3453): the toggle's text turns white under the mouse and back to orange;
 *  - the Settings category buttons 1259 with "View": the pressed-in stone of [StoneHover], as in the All Settings window;
 *  - the logout button 1287 (OSRS 182:12): its text turns red (0xff0000) under the mouse.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.WindowHoverTool [--apply]` (servers stopped; both caches).
 */
object WindowHoverTool {
    /** SCRIPT(component, sprite) / SCRIPT(component, colour): if_setgraphic / if_setcolour. */
    const val SET_GRAPHIC = 44
    const val SET_COLOUR = 45

    /** Hook argument: the component itself. */
    const val EVENT_COM = -2147483645

    /** Cross -> the same cross under the mouse (OSRS 535 -> 536, 539 -> 540, 541 -> 542, 831 -> 832; bytes compared with cache 2686). */
    val CROSS: Map<Int, Int> =
        mapOf(
            8209 to 8210, 8840 to 8839, 8933 to 8932, 9019 to 9020, 9303 to 9302,
            7924 to 9009, 8891 to 9009, 9008 to 9009, 9243 to 9009, 9380 to 9009,
            7940 to 9040, 9421 to 9040,
            9221 to 9222, 9347 to 9222,
        )
    const val BARE_CROSS = 8752
    const val PADDED_CROSS = 8209

    const val CHAT_SETUP = 1283
    /** Button layer -> the backing, followed by its 8 frame pieces. */
    val CHAT_BUTTONS = mapOf(9 to 51, 12 to 60, 15 to 69, 18 to 78, 87 to 88, 98 to 99, 109 to 110)
    private const val STONE_LIGHT = 929
    private const val BACKING_LIGHT = 1040

    const val QUEST_SETTINGS = 1259
    const val WHITE = 0xffffff
    const val RED = 0xff0000

    /** The fixed head of a legacy component and, for a picture, its sprite. */
    private const val OFFSET_SPRITE = 19
    private const val GRAPHIC_BODY = 19
    private const val OFFSET_COLOUR_FROM_TEXT = 4

    private fun int4(b: ByteArray, at: Int) = (0 until 4).fold(0) { v, i -> (v shl 8) or (b[at + i].toInt() and 0xFF) }

    private fun int2(b: ByteArray, at: Int) = (((b[at].toInt() and 0xFF) shl 8) or (b[at + 1].toInt() and 0xFF)).toShort().toInt()

    private fun type(b: ByteArray) = b[1].toInt()

    fun legacy(b: ByteArray) = b.size > 24 && b[0].toInt() == -1 && b[1].toInt() in 0..9

    fun sprite(b: ByteArray) = int4(b, OFFSET_SPRITE)

    /** The colour of a legacy text component: font (2), text, line height + 2 alignments + shadow, colour. */
    fun textColour(b: ByteArray): Int {
        var at = OFFSET_SPRITE + 2
        while (b[at].toInt() != 0) at++
        return int4(b, at + 1 + OFFSET_COLOUR_FROM_TEXT) and 0xffffff
    }

    /** The options of a legacy component whose event block starts at [at] (events, no key bindings, base name, options). */
    private fun options(b: ByteArray, at: Int): List<String> {
        var p = at + 3
        if (b[p++].toInt() != 0) return emptyList()
        fun text(): String {
            val start = p
            while (b[p].toInt() != 0) p++
            return String(b, start, p++ - start, Charsets.ISO_8859_1)
        }
        text()
        val count = b[p++].toInt() and 0xF
        return List(count) { text() }
    }

    /** Whether [b] is a picture that closes its window and has no hooks at all (they are the last 25 empty bytes). */
    fun isBareCross(b: ByteArray): Boolean =
        legacy(b) && type(b) == 5 && (sprite(b) in CROSS || sprite(b) == BARE_CROSS) &&
            options(b, OFFSET_SPRITE + GRAPHIC_BODY) == listOf("Close") && (1..25).all { b[b.size - it].toInt() == 0 }

    fun cross(b: ByteArray): ByteArray {
        val bare = sprite(b) == BARE_CROSS
        val out = if (bare) PADDED_CROSS else sprite(b)
        val base =
            if (!bare) {
                b
            } else {
                GeHistoryInterfaceImportTool.relocate(b, x = int2(b, 4) - 1, y = int2(b, 6) - 1, width = 26, height = 23).also {
                    for (i in 0 until 4) it[OFFSET_SPRITE + i] = (out ushr (24 - 8 * i)).toByte()
                }
            }
        return GeHistoryInterfaceImportTool.withHoverHooks(base, listOf(SET_GRAPHIC, EVENT_COM, CROSS.getValue(out)), listOf(SET_GRAPHIC, EVENT_COM, out))
    }

    /** The hook that draws the backing and 8 pieces from component [backing] on in the OSRS sprites [stone] / [back]. */
    fun chatButton(backing: Int, stone: Int, back: Int): List<Int> =
        listOf(StoneHover.SCRIPT) + (0 until StoneHover.PIECES).map { (CHAT_SETUP shl 16) or (backing + it) } +
            DeathsOfficeInterfaceImportTool.sprite(back) + (0 until 8).map { DeathsOfficeInterfaceImportTool.sprite(stone + it) }

    /** Component -> (mouse over, mouse leave) for the buttons; [current] reads a component, a text goes back to its own colour. */
    fun buttons(current: (Int, Int) -> ByteArray): Map<Pair<Int, Int>, Pair<List<Int>, List<Int>>> {
        val out = LinkedHashMap<Pair<Int, Int>, Pair<List<Int>, List<Int>>>()
        CHAT_BUTTONS.forEach { (layer, backing) ->
            out[CHAT_SETUP to layer] =
                chatButton(backing, STONE_LIGHT, BACKING_LIGHT) to chatButton(backing, StoneHover.STONE_OUT, StoneHover.BACKING_OUT)
        }
        fun text(iface: Int, component: Int, over: Int) {
            out[iface to component] = listOf(SET_COLOUR, EVENT_COM, over) to listOf(SET_COLOUR, EVENT_COM, textColour(current(iface, component)))
        }
        val kept = DeathsOfficeInterfaceImportTool.Kept
        for (i in 0 until 4) for (look in listOf(kept.LOOK_ON, kept.LOOK_OFF)) {
            text(DeathsOfficeInterfaceImportTool.KEPT, kept.TOGGLE_FIRST + i * kept.TOGGLE_STRIDE + look + 11, WHITE)
        }
        text(AccountLogoutInterfaces.LOGOUT, 6, RED)
        val quest = QuestListSettingsInterfaceImportTool
        quest.CATEGORIES.indices.filter { quest.CATEGORIES[it] in quest.CLICKABLE_CATEGORIES && it != quest.SELECTED_CATEGORY }.map(quest::category).forEach { button ->
            out[QUEST_SETTINGS to button] =
                StoneHover.hook(QUEST_SETTINGS, button, StoneHover.STONE_IN) to StoneHover.hook(QUEST_SETTINGS, button, StoneHover.STONE_OUT)
        }
        return out
    }

    fun mutations(library: CacheLibrary): List<CacheMutation> {
        val out = ArrayList<CacheMutation>()
        fun read(iface: Int, component: Int) = library.data(3, iface, component) ?: error("$iface:$component missing")
        fun put(iface: Int, component: Int, now: ByteArray, bytes: ByteArray, label: String) {
            out += CacheMutation(3, iface, component, bytes, "$iface:$component $label", expectedCurrentSha1 = CacheItemProbeTool.sha1(now))
        }
        for (script in listOf(SET_GRAPHIC, SET_COLOUR, StoneHover.SCRIPT)) checkNotNull(library.data(12, script, 0)) { "clientscript $script missing" }
        (CROSS.values + PADDED_CROSS).forEach { checkNotNull(library.data(8, it, 0)) { "sprite $it missing" } }
        val interfaces = library.index(3)
        for (iface in interfaces.archiveIds().filter { it >= FIRST_OWN_WINDOW }) {
            val files = interfaces.archive(iface)?.fileIds() ?: continue
            for (component in files) {
                val now = library.data(3, iface, component) ?: continue
                if (isBareCross(now)) put(iface, component, now, cross(now), "close cross")
            }
        }
        buttons(::read).forEach { (key, hook) ->
            val now = read(key.first, key.second)
            if ((1..25).all { now[now.size - it].toInt() == 0 }) {
                put(key.first, key.second, now, GeHistoryInterfaceImportTool.withHoverHooks(now, hook.first, hook.second), "button")
            } else {
                println("SKIP ${key.first}:${key.second}: has hooks already")
            }
        }
        return out
    }

    /** The windows below are 2011's own (their crosses work or were never asked about). */
    const val FIRST_OWN_WINDOW = 1130

    @JvmStatic
    fun main(args: Array<String>) {
        val targets = LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets[0])
        val mutations = try { mutations(library) } finally { library.close() }
        println("PLAN ${mutations.size}: " + mutations.joinToString { it.label })
        if (mutations.isEmpty()) return
        val transaction = CacheTransaction(targets = targets, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        check(errors.isEmpty()) { errors.take(20).joinToString("\n") }
        println("PREFLIGHT ${plan.groupingBy { it.outcome }.eachCount()}")
        if ("--apply" !in args) return println("DRY RUN")
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
