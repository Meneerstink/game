package gg.rsmod.game.tools.importer

import gg.rsmod.game.RspsPaths
import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import java.io.File

/**
 * The social tabs as OSRS has them.
 *
 * SPELER-20261211-2 (owner: 'friendlist moet aangepast worden naar die van osrs compleet'): interface 550 laid out like the OSRS
 * friends list 429 and ignore list 432 (openrs2 2686): title, the face button to the other list, the four sort arrows, the stone
 * frame, name left and world right in one row, the stone buttons Add / Del. The 667 clientscripts stay: 125 / 129 build the rows
 * into the same layers ([patchFriends] / [patchIgnores]), 4551-4553 initialise and swap the two lists. Kept on purpose: the second
 * title line and the world text 'DMM 345' with the star (owner 10-12). The sorting itself is client code (RspsFriendSort), reached
 * with the two opcodes [OP_STATE] / [OP_CLICK]: a client without them must not get this cache.
 *
 * SPELER-20261210-19 ('rank iconen in clanchat zijn low quality'): clientscript 1599 gave the 15x15 rank pictures 6224-6233, which
 * 1593 / 4559 squeeze into 9x9. The cache holds the same ranks drawn at 9x9 (1006-1012, the same pictures as OSRS mod_icons 34-40).
 *
 * Usage: `java [-Drsps.root=<copy> -Drsps.data=<copy>/game/game/data] -cp <game lib> gg.rsmod.game.tools.importer.FriendsListOsrsTool [--apply]`,
 * servers stopped. Running it again changes nothing.
 */
object FriendsListOsrsTool {
    const val INTERFACE_ID = 550
    const val INDEX_INTERFACES = 3
    const val INDEX_SPRITES = 8
    const val INDEX_SCRIPTS = 12
    private const val OLD_COUNT = 54

    /** OSRS sprites in this order on [SPRITE_BASE]: sort arrow, turned arrow, face to the ignore list, to the friends list, stone button. */
    val OSRS_SPRITES = listOf(1050, 1051, 1703, 1702, 293)
    const val SPRITE_BASE = 9575
    const val ARROW = SPRITE_BASE
    const val ARROW_TURNED = SPRITE_BASE + 1
    const val FACE_IGNORE = SPRITE_BASE + 2
    const val FACE_FRIENDS = SPRITE_BASE + 3
    const val STONE = SPRITE_BASE + 4

    const val SCRIPT_FRIENDS = 125
    const val SCRIPT_IGNORES = 129
    const val SCRIPT_FRIENDS_INIT = 4552
    const val SCRIPT_RANKS = 1599

    /** New clientscripts: draw one sort arrow (column, component) / click on a sort column. */
    const val SCRIPT_ARROW = 9811
    const val SCRIPT_SORT = 9812

    /** Client opcodes of RspsFriendSort. */
    const val OP_STATE = 3650
    const val OP_CLICK = 3651

    /** 15x15 rank picture -> the same rank at 9x9. */
    val RANKS = linkedMapOf(6226 to 1012, 6225 to 1011, 6224 to 1010, 6232 to 1009, 6233 to 1008, 6231 to 1007, 6227 to 1006)

    private const val WHITE = 0xFFFFFF

    // components of 550 the clientscripts use
    private const val FRIENDS = 9
    private const val IGNORES = 30
    private const val MESSAGE = 46

    // new components
    const val FRIEND_SORT = OLD_COUNT // +2 per column: click layer, arrow
    const val IGNORE_SORT = FRIEND_SORT + 8
    private const val FRIEND_RINGS = IGNORE_SORT + 4
    private const val IGNORE_RINGS = FRIEND_RINGS + 7
    private const val BUTTONS = IGNORE_RINGS + 7 // +2 per button: stone, label
    const val COUNT = BUTTONS + 8

    // layout (panel 190x261). OSRS: frame 2,20 186x205; 12 lower here for the second title line
    const val FRAME_X = 2
    const val FRAME_Y = 32
    const val FRAME_W = 186
    const val FRAME_H = 193
    const val LIST_X = 9
    const val LIST_Y = 49
    const val LIST_W = 156
    const val LIST_H = 170
    const val BAR_X = 166
    const val HEAD_Y = 38
    const val HEAD_H = 9

    /** 'Friends List' over star + 'DMM 345': the star is taller than a font line and covered the title at the default height. */
    const val TITLE_LINE = 17

    /** The world column: 'DMM 345' with its star. A name is cut with '...' where it starts. */
    const val WORLD_W = 66
    const val NAME_W = LIST_W - WORLD_W

    const val NO_FRIENDS = "You may add friends by using the button below, or by right-clicking on a message from them and selecting to add them as a friend."
    const val NO_IGNORES = "You may ignore users by using the button below, or by right-clicking on a message from them and selecting to add them to your ignore list."

    /** Column (RspsFriendSort.COLUMNS) -> x, width, option. */
    private val FRIEND_COLUMNS = listOf(Triple(9, 52, "Sort by name"), Triple(61, 52, "Sort by last world change"), Triple(113, 52, "Sort by world"), Triple(166, 16, "Legacy sort"))
    private val IGNORE_COLUMNS = listOf(Triple(9, 156, "Sort by name"), Triple(166, 16, "Legacy sort"))

    private fun uid(component: Int) = (INTERFACE_ID shl 16) or component

    /** Every component of 550 except the tab background 7, which stays as it is. */
    fun build(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)

        fun fill(
            id: Int,
            parent: Int,
        ) = b.add(Comp(id, TYPE_LAYER, 0, 0, 0, 0, parent, resizeX = 1, resizeY = 1))

        fun panel(
            id: Int,
            hidden: Boolean,
            init: Int,
            title: Int,
            text: String,
        ) {
            b.add(Comp(id, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1, hidden = hidden, onLoad = listOf(init)))
            if (id == FRIENDS) {
                b.text(title, 0, 0, 190, 2 * TITLE_LINE, id, fonts.b12, text, lineHeight = TITLE_LINE)
            } else {
                // FRIENDS-IGNORE-ACHTERGROND-1812 (owner 18-12: switching to the ignore list changes the look): on the friends
                // title's first line, so 'Ignore List' does not drop 8 px; OSRS 429 / 432 put both titles at the same place.
                b.text(title, 0, 0, 190, TITLE_LINE, id, fonts.b12, text)
            }
        }

        fun rings(
            first: Int,
            parent: Int,
        ) = FriendsChatTabOsrsTool.RING_COLOURS.forEachIndexed { k, colour ->
            b.rect(first + k, FRAME_X + k, FRAME_Y + k, FRAME_W - 2 * k, FRAME_H - 2 * k, parent, colour)
        }

        fun face(
            id: Int,
            parent: Int,
            sprite: Int,
            option: String,
            toIgnores: Int,
        ) = b.add(Comp(id, TYPE_GRAPHIC, 171, 1, 17, 18, parent, graphic = sprite, ops = listOf(option), onOp = listOf(4553, toIgnores)))

        fun sort(
            first: Int,
            parent: Int,
            columns: List<Triple<Int, Int, String>>,
            firstColumn: Int,
        ) = columns.forEachIndexed { k, (x, w, option) ->
            b.add(Comp(first + 2 * k, TYPE_LAYER, x, HEAD_Y, w, HEAD_H, parent, ops = listOf(option), onOp = listOf(SCRIPT_SORT, firstColumn + k)))
            b.graphic(first + 2 * k + 1, (w - 7) / 2, 2, 7, 5, first + 2 * k, ARROW, transparency = 100)
        }

        /** The click layer keeps its 667 id and clientscript (103 / 104 / 105 / 1419: the name question). */
        fun button(
            click: Int,
            parent: Int,
            x: Int,
            new: Int,
            option: String,
            label: String,
            script: Int,
        ) {
            b.add(Comp(click, TYPE_LAYER, x, 225, 72, 36, parent, ops = listOf(option), onOp = listOf(script)))
            b.graphic(new, 0, 0, 72, 36, click, STONE)
            b.text(new + 1, 0, 0, 72, 36, click, fonts.p11, label)
        }

        b.rect(8, LIST_X, FRAME_Y + 7, FRAME_W - 14, FRAME_H - 14, -1, FriendsChatTabOsrsTool.LIST_COLOUR, filled = true)

        // friends
        panel(FRIENDS, hidden = false, init = 123, title = 19, text = "Friends List")
        b.layer(11, LIST_X, LIST_Y, LIST_W, LIST_H, FRIENDS)
        b.layer(12, BAR_X, LIST_Y, 16, LIST_H, FRIENDS)
        listOf(0, 6, 53).forEach { fill(it, 11) } // stripes, names, previous-name icons
        listOf(1, 5).forEach { b.add(Comp(it, TYPE_LAYER, 0, 0, WORLD_W, 0, 11, resizeY = 1, reposX = 2)) } // world icon / text
        face(49, FRIENDS, FACE_IGNORE, "View Ignore List", 1)
        sort(FRIEND_SORT, FRIENDS, FRIEND_COLUMNS, 0)
        rings(FRIEND_RINGS, FRIENDS)
        button(23, FRIENDS, 18, BUTTONS, "Add Friend", "Add Friend", 103)
        button(28, FRIENDS, 100, BUTTONS + 2, "Delete Friend", "Del Friend", 104)

        // ignores
        panel(IGNORES, hidden = true, init = 127, title = 32, text = "Ignore List")
        b.layer(3, LIST_X, LIST_Y, LIST_W, LIST_H, IGNORES)
        b.layer(31, BAR_X, LIST_Y, 16, LIST_H, IGNORES)
        listOf(2, 4).forEach { fill(it, 3) }
        face(47, IGNORES, FACE_FRIENDS, "View Friends List", 0)
        sort(IGNORE_SORT, IGNORES, IGNORE_COLUMNS, FRIEND_COLUMNS.size)
        rings(IGNORE_RINGS, IGNORES)
        button(39, IGNORES, 18, BUTTONS + 4, "Add Name", "Add Name", 105)
        button(44, IGNORES, 100, BUTTONS + 6, "Delete Name", "Del Name", 1419)

        b.text(MESSAGE, LIST_X + 2, FRAME_Y + 12, LIST_W - 4, 96, -1, fonts.p12, "", colour = WHITE)
        b.layer(51, 0, 0, 190, 261, -1) // tooltip
        b.layer(52, 0, 0, 1, 1, 51)

        // Not on the OSRS list: the divider, the bands, the 'n / 200' counters and the 667 round buttons. The scripts still name some.
        listOf(18, 35).forEach { b.text(it, 1000, 0, 100, 15, -1, fonts.p11, "") }
        GONE.forEach { b.layer(it, 1000, 0, 1, 1, -1) }

        require(b.list.map { it.id }.sorted() == (0 until COUNT).toList() - 7) { "550 must be complete except 7" }
        return b.list.sortedBy { it.id }
    }

    private val GONE = listOf(10, 13, 14, 15, 16, 17, 20, 21, 22, 24, 25, 26, 27, 29, 33, 34, 36, 37, 38, 40, 41, 42, 43, 45, 48, 50)
    private const val TYPE_LAYER = 0
    private const val TYPE_GRAPHIC = 5

    // ---- clientscripts

    private const val PUSH_INT = 0
    private const val PUSH_STRING = 3
    private const val BRANCH = 6
    private const val BRANCH_EQUALS = 8
    private const val BRANCH_GREATER_THAN = 10
    private const val RETURN = 21
    private const val PUSH_LOCAL = 33
    private const val POP_LOCAL = 34
    private const val GOSUB = 40
    private const val POP_VARC = 43
    private const val IF_SETHIDE = 2003
    private const val IF_GETHIDE = 2504
    private const val IF_SETTRANS = 2103
    private const val IF_SETGRAPHIC = 2105
    private const val IF_SETTEXT = 2112
    private const val SOUND_SYNTH = 3200

    /** The font of the 667 rows. */
    private const val ROW_FONT = 3793
    private const val ROW_COLOUR = 10787197

    private fun push(v: Int) = Ins(PUSH_INT, v)

    private fun push(v: String) = Ins(PUSH_STRING, string = v)

    private fun local(v: Int) = Ins(PUSH_LOCAL, v)

    /** Replaces instruction [index], which must be [opcode] [operand]; jumps to it land on the new one. */
    private fun ClientScriptEditor.set(
        index: Int,
        opcode: Int,
        operand: Any,
        new: Ins,
    ) {
        val old = code[index]
        check(old.opcode == opcode && (old.string ?: old.int) == operand) { "instruction $index is $old, expected $opcode $operand" }
        code[index] = new
        retarget(old, new)
    }

    private fun ClientScriptEditor.setAll(
        opcode: Int,
        operand: Any,
        times: Int,
        new: () -> Ins,
    ) {
        val at = find(opcode to operand)
        check(at.size == times) { "$opcode $operand found ${at.size} times, expected $times" }
        at.forEach { set(it, opcode, operand, new()) }
    }

    /** [from] until [until] becomes [new]; nothing outside may jump into it except to its first instruction. */
    private fun ClientScriptEditor.replaceRange(
        from: Int,
        until: Int,
        new: List<Ins>,
    ) {
        val old = code.subList(from, until).toList()
        code.forEachIndexed { i, ins ->
            if (i !in from until until) check(old.drop(1).none { it === ins.target }) { "instruction $i jumps into $from until $until" }
        }
        repeat(until - from) { code.removeAt(from) }
        insert(from, new)
        retarget(old[0], new[0])
    }

    /** Draws the sort arrows before the rest of the script. */
    private fun ClientScriptEditor.drawArrows(
        firstColumn: Int,
        first: Int,
        count: Int,
    ) = insert(0, (0 until count).flatMap { k -> listOf(push(firstColumn + k), push(uid(first + 2 * k + 1)), Ins(GOSUB, SCRIPT_ARROW)) })

    /** An empty list shows [text] instead of clearing the message component: settext("") + sethide(1), six instructions from [at]. */
    private fun ClientScriptEditor.emptyText(
        at: Int,
        countLocal: Int,
        message: () -> Ins,
        text: String,
    ) {
        check(code[at].string == "" && code[at + 2].opcode == IF_SETTEXT && code[at + 5].opcode == IF_SETHIDE) { "no message clearing at $at" }
        val clear = code[at]
        val after = code[at + 6]
        val show = push(text)
        insert(
            at,
            listOf(
                local(countLocal), push(0), Ins(BRANCH_EQUALS, target = show), Ins(BRANCH, target = clear),
                show, message(), Ins(IF_SETTEXT), push(0), message(), Ins(IF_SETHIDE), Ins(BRANCH, target = after),
            ),
        )
    }

    private fun ClientScriptEditor.patchedAlready() = find(GOSUB to SCRIPT_ARROW).isNotEmpty()

    /** 125: the friend rows. Indices are those of the untouched script, highest first. */
    fun patchFriends(
        data: ByteArray,
        p12: Int,
    ): ByteArray {
        val s = ClientScriptEditor.decode(data)
        if (s.patchedAlready()) return data
        s.set(621, PUSH_INT, 5, push(0))
        s.set(598, PUSH_INT, 16777060, push(0xFFFF00)) // another world
        s.set(595, PUSH_INT, 3979038, push(0x0DC10D)) // own world
        s.set(588, PUSH_INT, 14507070, push(0xFF0000)) // Offline
        s.set(580, PUSH_INT, 0, push(1)) // world: right, centred
        worldAlign(s)
        s.set(569, PUSH_INT, 2, push(0))
        s.set(269, PUSH_INT, 0, push(1)) // name: left, centred
        s.set(264, PUSH_STRING, "<col=ffffff>", push("<col=ff9040>"))
        check(s.code[163].int == 5) { "125: first row moved" } // stays 5 px down: the star is taller than a row, at 0 its top was cut off
        // local 16 = name width, local 17 = world width: they came from the draggable divider
        check(s.code[134].toString() == "$POP_LOCAL 16" && s.code[140].toString() == "$POP_LOCAL 17") { "125: widths moved" }
        s.replaceRange(127, 141, listOf(push(NAME_W), Ins(POP_LOCAL, 16), push(WORLD_W), Ins(POP_LOCAL, 17)))
        s.emptyText(105, countLocal = 13, message = { local(8) }, text = NO_FRIENDS)
        check(s.code[42].toString() == "$POP_VARC 1036") { "125: divider varc moved" } // now the sort mode (RspsFriendSort)
        s.replaceRange(22, 49, listOf(push(0), Ins(POP_LOCAL, 12)))
        s.setAll(PUSH_INT, ROW_COLOUR, 2) { push(WHITE) }
        s.setAll(PUSH_INT, ROW_FONT, 7) { push(p12) }
        s.setAll(PUSH_STRING, "Quick Message", 2) { push("") }
        s.setAll(PUSH_STRING, "Loading Friends List.", 1) { push("Loading friends list") }
        s.setAll(PUSH_STRING, "Please wait.", 2) { push("Please wait...") }
        s.drawArrows(0, FRIEND_SORT, FRIEND_COLUMNS.size)
        return s.encode()
    }

    /**
     * 'Offline' is right aligned like OSRS. A world starts at the left of its column: the font does not count the star (<img=4>) in the
     * width, so right aligned the last letters of 'DMM 345' fell outside the column. Local 20 = the friend's world, 0 = offline.
     */
    private fun worldAlign(s: ClientScriptEditor) {
        check(s.code[585].toString() == "$PUSH_LOCAL 20" && s.code[579].int == 0) { "125: world align moved" }
        val right = push(2)
        s.replaceRange(
            579, 580,
            listOf(local(20), push(0), Ins(BRANCH_EQUALS, target = right), push(0), Ins(BRANCH, target = s.code[580]), right),
        )
    }

    /** 129: the ignore rows. */
    fun patchIgnores(
        data: ByteArray,
        p12: Int,
    ): ByteArray {
        val s = ClientScriptEditor.decode(data)
        if (s.patchedAlready()) return data
        listOf(262, 222).forEach { s.set(it, PUSH_INT, 0, push(-1)) } // row % 2 == 0: the dark stripe, now never
        s.set(150, PUSH_STRING, "Remove", push("Delete"))
        s.set(145, PUSH_STRING, "<col=ffffff>", push("<col=ff9040>"))
        s.set(130, PUSH_INT, 0, push(1))
        s.set(113, PUSH_INT, 168, push(LIST_W))
        s.emptyText(29, countLocal = 0, message = { push(uid(MESSAGE)) }, text = NO_IGNORES)
        s.setAll(PUSH_INT, ROW_COLOUR, 1) { push(WHITE) }
        s.setAll(PUSH_INT, ROW_FONT, 2) { push(p12) }
        s.setAll(PUSH_STRING, "Loading Ignore List.", 1) { push("Loading ignore list") }
        s.setAll(PUSH_STRING, "Please wait.", 1) { push("Please wait...") }
        s.drawArrows(FRIEND_COLUMNS.size, IGNORE_SORT, IGNORE_COLUMNS.size)
        return s.encode()
    }

    /**
     * FRIENDS-LEEG-IGNORETEKST-1912: 125 and 129 share the message component (46). On opening, 123 runs 125 and then 127 runs 129, so
     * an empty friends list showed the ignore text (and a friends update while the ignore list is open the friends text). Each row
     * script now stops at once while its own panel is hidden; 4553 runs it again (via 4551 / 4552) when its panel is shown.
     */
    fun onlyWhenShown(
        data: ByteArray,
        panel: Int,
    ): ByteArray {
        val s = ClientScriptEditor.decode(data)
        if (s.code.take(5).any { it.opcode == IF_GETHIDE }) return data
        val first = s.code[0]
        s.insert(0, listOf(push(uid(panel)), Ins(IF_GETHIDE), push(0), Ins(BRANCH_EQUALS, target = first), Ins(RETURN)))
        return s.encode()
    }

    fun patchFriendsShown(data: ByteArray): ByteArray = onlyWhenShown(data, FRIENDS)

    fun patchIgnoresShown(data: ByteArray): ByteArray = onlyWhenShown(data, IGNORES)

    /** 4552 drew dark stripes behind 200 friend rows: none on the OSRS list. */
    fun patchFriendsInit(data: ByteArray): ByteArray {
        val s = ClientScriptEditor.decode(data)
        if (s.find(PUSH_INT to 200).isEmpty()) return data
        s.setAll(PUSH_INT, 200, 1) { push(0) }
        return s.encode()
    }

    fun patchRanks(data: ByteArray): ByteArray {
        val s = ClientScriptEditor.decode(data)
        if (RANKS.keys.all { s.find(PUSH_INT to it).isEmpty() }) return data
        RANKS.forEach { (big, small) -> s.setAll(PUSH_INT, big, 1) { push(small) } }
        return s.encode()
    }

    /** A new script in the shape of [template] (one without switch tables). */
    private fun script(
        template: ByteArray,
        intArgs: Int,
        intLocals: Int,
        code: List<Ins>,
    ): ByteArray {
        val s = ClientScriptEditor.decode(template)
        check(s.switchTables().isEmpty()) { "the template has switch tables" }
        s.code.clear()
        s.code.addAll(code)
        s.intArgs = intArgs
        s.intLocals = intLocals
        s.stringArgs = 0
        s.stringLocals = 0
        s.longArgs = 0
        s.longLocals = 0
        return s.encode()
    }

    /** (column, arrow component): OSRS script 1669 - turned for the second mode, see-through while another column sorts. */
    fun arrowScript(template: ByteArray): ByteArray {
        val turned = push(ARROW_TURNED)
        val graphic = local(1)
        val off = push(100)
        val trans = local(1)
        return script(
            template, intArgs = 2, intLocals = 3,
            listOf(
                local(0), Ins(OP_STATE), Ins(POP_LOCAL, 2),
                local(2), push(2), Ins(BRANCH_EQUALS, target = turned), push(ARROW), Ins(BRANCH, target = graphic), turned, graphic, Ins(IF_SETGRAPHIC),
                local(2), push(0), Ins(BRANCH_EQUALS, target = off), push(0), Ins(BRANCH, target = trans), off, trans, Ins(IF_SETTRANS),
                Ins(RETURN),
            ),
        )
    }

    /** (column): OSRS script 1670 - the click sound, the new order, the list again. */
    fun sortScript(template: ByteArray): ByteArray {
        val ignores = Ins(GOSUB, SCRIPT_IGNORES)
        return script(
            template, intArgs = 1, intLocals = 1,
            listOf(
                push(2266), push(1), push(0), Ins(SOUND_SYNTH),
                local(0), Ins(OP_CLICK),
                local(0), push(FRIEND_COLUMNS.size - 1), Ins(BRANCH_GREATER_THAN, target = ignores),
                push(0), Ins(GOSUB, SCRIPT_FRIENDS), Ins(RETURN),
                ignores, Ins(RETURN),
            ),
        )
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val other = CacheLibrary(OsrsItemImportTool.TARGETS[1])
        val osrs = ModernCacheReader(File(OSRS_CACHE))

        fun now(
            index: Int,
            group: Int,
            file: Int,
        ): ByteArray? =
            library.data(index, group, file).also {
                val second = other.data(index, group, file)
                check((it == null && second == null) || (it != null && second != null && it.contentEquals(second))) { "the caches differ at $index/$group/$file" }
            }

        fun put(
            index: Int,
            group: Int,
            file: Int,
            bytes: ByteArray,
            what: String,
        ) {
            val old = now(index, group, file)
            if (old != null && old.contentEquals(bytes)) return
            mutations += CacheMutation(index, group, file, bytes, what, expectedCurrentSha1 = old?.let { CacheItemProbeTool.sha1(it) })
        }

        fun putNew(
            index: Int,
            group: Int,
            bytes: ByteArray,
            what: String,
        ) {
            val old = now(index, group, 0)
            check(old == null || old.contentEquals(bytes)) { "$index/$group is already something else" }
            put(index, group, 0, bytes, what)
        }
        try {
            val fonts = LootKeyInterfaceImportTool.fonts(library)
            OSRS_SPRITES.forEachIndexed { i, id -> putNew(INDEX_SPRITES, SPRITE_BASE + i, osrs.file(INDEX_SPRITES, id, 0) ?: error("OSRS sprite $id missing"), "sprite osrs:$id") }
            build(fonts).forEach { put(INDEX_INTERFACES, INTERFACE_ID, it.id, DeathsOfficeInterfaceImportTool.encode(it), "osrs friends list 550:${it.id}") }
            val template = now(INDEX_SCRIPTS, 123, 0)!!
            putNew(INDEX_SCRIPTS, SCRIPT_ARROW, arrowScript(template), "clientscript friends list sort arrow")
            putNew(INDEX_SCRIPTS, SCRIPT_SORT, sortScript(template), "clientscript friends list sort click")

            fun patch(
                id: Int,
                change: (ByteArray) -> ByteArray,
            ) = put(INDEX_SCRIPTS, id, 0, change(now(INDEX_SCRIPTS, id, 0)!!), "clientscript $id")
            patch(SCRIPT_FRIENDS) { patchFriendsShown(patchFriends(it, fonts.p12)) }
            patch(SCRIPT_IGNORES) { patchIgnoresShown(patchIgnores(it, fonts.p12)) }
            patch(SCRIPT_FRIENDS_INIT, ::patchFriendsInit)
            patch(SCRIPT_RANKS, ::patchRanks)
        } finally {
            library.close()
            other.close()
            osrs.close()
        }
        println("TARGETS ${OsrsItemImportTool.TARGETS}")
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the friends list and the rank icons are in both caches")
            return
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }

    private val OSRS_CACHE = RspsPaths.root("import-source/openrs2-2686/cache")
}
