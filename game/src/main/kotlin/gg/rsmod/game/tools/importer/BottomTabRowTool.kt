package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * TAB-SUMMONING-CLANCHAT (owner 2026-12-10, design screens/TAB-SUMMONING-CLANCHAT/ONTWERP_v4.png 'akkoord'): the bottom tab row
 * becomes Summoning, Friends List, Clan Chat, Account Management, Logout, Settings, Emotes, Music (Notes removed).
 *
 * The tab buttons stay paired with their panes (548:99..106 <-> 221/213..219, 746:47..54 <-> 107/99..105; the client switches
 * panes by button), so nothing moves: each button gets the new icon and tooltip, and the server mounts the new content in its pane
 * (InterfaceDestination: Account in the old clan pane 215/101, Logout in the old options pane 216/102, Settings/Emotes/Music one
 * pane to the right, Notes gone).
 *
 *  - Sprites: OSRS 904 (clan chat faces), 905 (friends smiley), 907 (logout door), 1709 (account man), 1238 (Deadman world star)
 *    and the logout button pieces 177 / 1049 / 178, byte for byte from openrs2 2686 into [SPRITE_BASE]... (max sprite id 9549 on
 *    10-12). The Summoning icon is our own 667 sprite 1182 (the old RS Summoning tab icon; owner's picture ZMK0wuY, measured
 *    screens/TAB-SUMMONING-CLANCHAT/zoek_wolf.py: mean difference 2.8).
 *  - Clientscript 1766 redraws the tab icons (cc_setgraphic) and sets the Emotes/Music op1 at runtime: [SCRIPT_CHANGES]. The
 *    blocks are conditional (varcs 240..245, 824), so the components' own graphics are set as well.
 *  - Icon components 548:107..114 / 746:31..38: new box for the new sprite. Fixed boxes are from the top left of the row layer;
 *    resizable boxes from the right and bottom (xmode/ymode 2, checked). OSRS icons 33x36 sit like the quest skull
 *    (QuestTabInterfaceImportTool: 2 px left of the 30x37 button, top 0); the 667 icons keep their own offset in the button.
 *  - Tooltips: op1 of the buttons 548:101..106 / 746:49..54.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.BottomTabRowTool [--apply]` (servers stopped; both caches, one
 * transaction, pinned on the current bytes; a re-run with everything in place changes nothing).
 */
object BottomTabRowTool {
    const val INDEX_INTERFACES = 3
    const val INDEX_SPRITES = 8
    const val INDEX_SCRIPTS = 12
    const val SCRIPT_ICONS = 1766
    private const val CC_SETGRAPHIC = 2105

    const val SPRITE_BASE = 9550
    /**
     * Tab icons + logout button, then the sprites of OSRS 109 (AccountLogoutInterfaces) in their JSON order - FIXED here, because
     * the server reads these ids at start (keybinding rows, Sprites.DMM_STAR_GROUP) and the dossier JSON only exists on the
     * build laptop (10-12: rb test server refused to start). [main] checks the list against the JSON before it writes anything.
     */
    val OWN_SPRITES = listOf(904, 905, 907, 1709, 1238, 177, 1049, 178)
    val OSRS_SPRITES: List<Int> = OWN_SPRITES + listOf(6329, 2283, 6330, 2284, 2410, 2411, 2412, 1701, 1704, 1705, 1706, 1707, 2413, 2414, 2415, 2416)

    /** The 109 sprite list as the JSON gives it, for the check in [main]. */
    fun osrsSpritesFromJson(): List<Int> = OWN_SPRITES + AccountLogoutInterfaces.osrsSprites().filter { it !in OWN_SPRITES }

    /** ACCOUNT-MGMT-HOVER-1812: the OSRS hover fills of the 109 sub-tabs (not in the 109 JSON: script 3265 sets them); free 19-12 (18200..18215 taken). */
    val HOVER_SPRITE_IDS = mapOf(6331 to 18216, 6332 to 18217)

    fun sprite(osrsId: Int): Int {
        HOVER_SPRITE_IDS[osrsId]?.let { return it }
        val i = OSRS_SPRITES.indexOf(osrsId)
        require(i >= 0) { "OSRS sprite $osrsId is not part of the tab row import" }
        return SPRITE_BASE + i
    }

    val CLAN_CHAT_ICON get() = sprite(904)
    val FRIENDS_ICON get() = sprite(905)
    val LOGOUT_ICON get() = sprite(907)
    val ACCOUNT_ICON get() = sprite(1709)
    val DMM_STAR get() = sprite(1238)
    val LOGOUT_BUTTON_LEFT get() = sprite(177)
    val LOGOUT_BUTTON_MIDDLE get() = sprite(1049)
    val LOGOUT_BUTTON_RIGHT get() = sprite(178)
    const val SUMMONING_ICON = 1182
    const val SETTINGS_ICON = 1829
    const val EMOTES_ICON = 1830
    const val MUSIC_ICON = 1831

    /** One icon component: its new box (x, y as the component's own modes read them) and sprite. */
    data class Icon(val iface: Int, val comp: Int, val x: Int, val y: Int, val w: Int, val h: Int, val sprite: () -> Int, val label: String)

    val ICONS =
        listOf(
            Icon(548, 107, 5, 8, 25, 25, { SUMMONING_ICON }, "Summoning"),
            Icon(548, 108, 31, 0, 33, 36, { FRIENDS_ICON }, "Friends List"),
            Icon(548, 109, 61, 0, 33, 36, { CLAN_CHAT_ICON }, "Clan Chat"),
            Icon(548, 110, 91, 0, 33, 36, { ACCOUNT_ICON }, "Account Management"),
            Icon(548, 111, 121, 0, 33, 36, { LOGOUT_ICON }, "Logout"),
            Icon(548, 112, 157, 9, 22, 22, { SETTINGS_ICON }, "Settings"),
            Icon(548, 113, 187, 9, 22, 22, { EMOTES_ICON }, "Emotes"),
            Icon(548, 114, 216, 8, 22, 22, { MUSIC_ICON }, "Music"),
            // resizable: x = gap to the right edge, y = gap to the bottom edge (buttons 30x37 at right gaps 210,180,...,0)
            Icon(746, 31, 213, 5, 25, 25, { SUMMONING_ICON }, "Summoning"),
            Icon(746, 32, 179, 1, 33, 36, { FRIENDS_ICON }, "Friends List"),
            Icon(746, 33, 149, 1, 33, 36, { CLAN_CHAT_ICON }, "Clan Chat"),
            Icon(746, 34, 119, 1, 33, 36, { ACCOUNT_ICON }, "Account Management"),
            Icon(746, 35, 89, 1, 33, 36, { LOGOUT_ICON }, "Logout"),
            Icon(746, 36, 65, 7, 22, 22, { SETTINGS_ICON }, "Settings"),
            Icon(746, 37, 34, 6, 22, 22, { EMOTES_ICON }, "Emotes"),
            Icon(746, 38, 5, 8, 22, 22, { MUSIC_ICON }, "Music"),
        )

    /** Tab button -> (old op1, new op1). */
    val TOOLTIPS =
        listOf(101 to 49, 102 to 50, 103 to 51, 104 to 52, 105 to 53, 106 to 54).zip(
            listOf(
                "Friends Chat" to "Clan Chat",
                "Clan Chat" to "Account Management",
                "Options" to "Logout",
                "Emotes" to "Options",
                "Music Player" to "Emotes",
                "Notes" to "Music Player",
            ),
        ).flatMap { (buttons, text) -> listOf(Triple(548, buttons.first, text), Triple(746, buttons.second, text)) }

    private fun hash(iface: Int, comp: Int) = iface shl 16 or comp

    /** Raw if3 component bytes with a new box and graphic; every other byte (modes, parent, flags, ops, hooks) kept. */
    fun patchIcon(bytes: ByteArray, icon: Icon, expectModes: Pair<Int, Int>): ByteArray {
        require(bytes[0].toInt() and 0xFF == 255) { "${icon.iface}:${icon.comp} is not a legacy if3 component" }
        require(bytes[1].toInt() == 5) { "${icon.iface}:${icon.comp} is not a graphic (type ${bytes[1]})" }
        // 255, type, clientcode(2), x(2) @4, y(2) @6, w(2) @8, h(2) @10, wmode @12, hmode @13, xmode @14, ymode @15, parent(2), flags @18,
        // graphic(4) @19
        val modes = bytes[14].toInt() to bytes[15].toInt()
        check(modes == expectModes) { "${icon.iface}:${icon.comp} x/y modes $modes, expected $expectModes" }
        check(bytes[12].toInt() == 0 && bytes[13].toInt() == 0) { "${icon.iface}:${icon.comp} has a relative size mode" }
        val out = bytes.copyOf()
        fun p2(at: Int, v: Int) {
            out[at] = (v shr 8).toByte()
            out[at + 1] = v.toByte()
        }
        p2(4, icon.x)
        p2(6, icon.y)
        p2(8, icon.w)
        p2(10, icon.h)
        val g = icon.sprite()
        out[19] = (g shr 24).toByte()
        out[20] = (g shr 16).toByte()
        out[21] = (g shr 8).toByte()
        out[22] = g.toByte()
        return out
    }

    private fun h(iface: Int, comp: Int) = hash(iface, comp)

    /**
     * Clientscript 1766 instruction -> (old operand, new operand), from the disassembly of 10-12 (tools/cache667/cs2dis.py 1766).
     * Summoning/Friends/Friends Chat/Clan blocks get the new sprite; the Settings, Emotes and Music blocks (each with its
     * alternative-mode sprite and its runtime op1 text 'Emotes'/'Special Attacks', 'Music Player'/'Face Direction') move one
     * button to the right by their component operands, so every branch moves with them; the Notes block becomes the Logout icon
     * on the old Settings icon. Every other byte stays.
     */
    val SCRIPT_CHANGES: Map<Int, Pair<Int, () -> Int>>
        get() =
            linkedMapOf(
                460 to (1200 to { SUMMONING_ICON }), 463 to (1200 to { SUMMONING_ICON }),
                477 to (6238 to { FRIENDS_ICON }), 480 to (6238 to { FRIENDS_ICON }),
                486 to (6237 to { CLAN_CHAT_ICON }), 489 to (6237 to { CLAN_CHAT_ICON }),
                495 to (1828 to { ACCOUNT_ICON }), 498 to (1828 to { ACCOUNT_ICON }),
                // Settings 1829: icon 111 -> 112
                505 to (h(548, 111) to { h(548, 112) }), 508 to (h(746, 35) to { h(746, 36) }),
                // Emotes 1830 / 3247 and their op1 texts: icon 112 -> 113, button 104 -> 105
                514 to (h(548, 112) to { h(548, 113) }), 517 to (h(746, 36) to { h(746, 37) }),
                521 to (h(548, 104) to { h(548, 105) }), 525 to (h(746, 52) to { h(746, 53) }),
                532 to (h(548, 112) to { h(548, 113) }), 535 to (h(746, 36) to { h(746, 37) }),
                539 to (h(548, 104) to { h(548, 105) }), 543 to (h(746, 52) to { h(746, 53) }),
                // Music 1831 / 7707 and their op1 texts: icon 113 -> 114, button 105 -> 106
                549 to (h(548, 113) to { h(548, 114) }), 552 to (h(746, 37) to { h(746, 38) }),
                556 to (h(548, 105) to { h(548, 106) }), 560 to (h(746, 53) to { h(746, 54) }),
                567 to (h(548, 113) to { h(548, 114) }), 570 to (h(746, 37) to { h(746, 38) }),
                574 to (h(548, 105) to { h(548, 106) }), 578 to (h(746, 53) to { h(746, 54) }),
                // Notes 1832 on icon 114 -> Logout door on icon 111
                583 to (1832 to { LOGOUT_ICON }), 584 to (h(548, 114) to { h(548, 111) }),
                586 to (1832 to { LOGOUT_ICON }), 587 to (h(746, 38) to { h(746, 35) }),
            )

    /** Clientscript 1766 with [SCRIPT_CHANGES]; unchanged when already done (each old operand is checked). */
    fun patchIconScript(current: ByteArray): ByteArray {
        val changes = SCRIPT_CHANGES.mapValues { (_, v) -> v.first to v.second() }
        val decoded = ProductionTabClientScriptPatchTool.decode(current)
        changes.forEach { (i, v) ->
            if (decoded[i].intOperand != v.second) println("PLAN cs$SCRIPT_ICONS [$i] ${v.first} -> ${v.second}")
        }
        // the cc_setgraphic / if_setop calls the operands feed must still be where the disassembly had them
        listOf(462, 465, 479, 482, 488, 491, 497, 500, 506, 509, 515, 518, 533, 536, 550, 553, 568, 571, 585, 588).forEach {
            check(decoded[it].opcode == CC_SETGRAPHIC) { "clientscript $SCRIPT_ICONS instruction $it is not cc_setgraphic: ${decoded[it]}" }
        }
        return QuestTabIconScriptPatchTool.patchOperands(current, SCRIPT_ICONS, changes)
    }

    /** The op section `<count> <op1>\0 ...` of a button with op1 replaced. */
    fun patchTooltip(bytes: ByteArray, iface: Int, comp: Int, old: String, new: String): ByteArray {
        val ops = InterfaceHookProbeTool.componentOps(bytes)
        if (ops.firstOrNull() == new) return bytes
        check(ops.firstOrNull() == old && ops.none { it == null }) { "$iface:$comp op1 is '${ops.firstOrNull()}', expected '$old' (ops=$ops)" }
        val section = { list: List<String?> -> byteArrayOf(list.size.toByte()) + list.joinToString("") { "$it\u0000" }.toByteArray(Charsets.ISO_8859_1) }
        val oldSection = section(ops)
        val at = indexOfUnique(bytes, oldSection, "$iface:$comp")
        val next = bytes.copyOfRange(0, at) + section(listOf(new) + ops.drop(1)) + bytes.copyOfRange(at + oldSection.size, bytes.size)
        val nextOps = InterfaceHookProbeTool.componentOps(next)
        check(nextOps == listOf(new) + ops.drop(1)) { "$iface:$comp ops after patch $nextOps" }
        return next
    }

    // ------------------------------------------------------------------ Friends Chat -> Clan Chat (owner: 'Clan Chat' everywhere)

    const val OLD_NAME = "Friends Chat"
    const val NEW_NAME = "Clan Chat"

    /**
     * Components whose texts / tooltips say "Friends Chat" (scan of every interface, 10-12): the tab 1109 (hint 17, Join tooltip
     * 27, Setup tooltip 33, title 37), the old setup window 1108:11 (used when the OSRS setup port is missing) and the chat colour
     * setting 982:71. Not renamed (owner to decide): the chatbox filter button 751:8 (next to its own "Clan" filter), the quick-chat
     * menu 137:54, Clan Wars 589 and the lobby 906.
     */
    val RENAMED_COMPONENTS = listOf(1109 to 17, 1109 to 27, 1109 to 33, 1109 to 37, 1108 to 11, 982 to 71)

    /** Clientscripts with "Friends Chat" in a string (scan of every script, 10-12): messages, the join prompt, the input prefix and
     * the "Not in Friends Chat" rank of the setup lists (667 copies 196 / 1895 and our 94 port's 5449). */
    val RENAMED_SCRIPTS = listOf(73, 196, 1049, 1050, 1558, 1633, 1892, 1895, 4555, 4559, 5447, 5449)

    /** 1109 status ('Talking in' / 'Owner') and the LootShare line under it, centred like the design. */
    val CENTRED_TEXTS = listOf(FriendsChatTabOsrsTool.STATUS, FriendsChatTabOsrsTool.LOOT_TEXT)

    /**
     * Friends List 550: the draggable name/world divider 550:14 (default x 74 inside the list layer 550:13; script 125 takes the
     * world column width from it, varc 1036 = a dragged position). 14 px to the left so the star + 'DMM 345' fit (design v4;
     * 10-12 testclient: at 74 the label was cut to '...').
     */
    const val FRIENDS_LIST = 550
    val FRIENDS_DIVIDER = 14 to (74 to 60)

    /** [bytes] (a legacy if3 component) with its x changed from [old] to [new]; unchanged when x is already [new]. */
    fun patchX(bytes: ByteArray, label: String, old: Int, new: Int): ByteArray {
        require(bytes[0].toInt() and 0xFF == 255) { "$label is not a legacy if3 component" }
        val x = ((bytes[4].toInt() and 0xFF) shl 8) or (bytes[5].toInt() and 0xFF)
        if (x == new) return bytes
        check(x == old) { "$label x is $x, expected $old" }
        check(bytes[14].toInt() == 0) { "$label has x mode ${bytes[14]}, expected absolute" }
        return bytes.copyOf().also {
            it[4] = (new shr 8).toByte()
            it[5] = new.toByte()
        }
    }

    /** Keybinding window 1181, row 9 (OSRS Account Management; it was the Friends Chat): its name and icon. */
    const val KEYBIND_INTERFACE = 1181
    const val KEYBIND_ROW_ICON = 81
    const val KEYBIND_ROW_CLICK = 86

    /** Every "Friends Chat" in [bytes] (text, name and op strings of one component) replaced; the component must still decode. */
    fun renameComponent(bytes: ByteArray, what: String): ByteArray {
        val old = OLD_NAME.toByteArray(Charsets.ISO_8859_1)
        val hits = (0..bytes.size - old.size).filter { i -> old.indices.all { bytes[i + it] == old[it] } }
        if (hits.isEmpty()) return bytes
        val out = java.io.ByteArrayOutputStream(bytes.size)
        var cursor = 0
        hits.forEach { at ->
            out.write(bytes, cursor, at - cursor)
            out.write(NEW_NAME.toByteArray(Charsets.ISO_8859_1))
            cursor = at + old.size
        }
        out.write(bytes, cursor, bytes.size - cursor)
        val next = out.toByteArray()
        InterfaceHookProbeTool.componentOps(next) // throws when the component no longer decodes
        check(next.size == bytes.size - hits.size * (old.size - NEW_NAME.length)) { "$what: size after rename" }
        return next
    }

    /** Clientscript [bytes] with "Friends Chat" -> "Clan Chat" in every string operand; every other instruction identical. */
    fun renameScript(bytes: ByteArray, scriptId: Int): ByteArray {
        val decoded = ProductionTabClientScriptPatchTool.decode(bytes)
        val hits = decoded.filter { it.opcode == 3 && it.stringOperand!!.contains(OLD_NAME) }
        if (hits.isEmpty()) return bytes
        val out = java.io.ByteArrayOutputStream(bytes.size)
        var cursor = 0
        hits.forEach { ins ->
            out.write(bytes, cursor, ins.start + 2 - cursor)
            out.write(ins.stringOperand!!.replace(OLD_NAME, NEW_NAME).toByteArray(Charsets.ISO_8859_1))
            out.write(0)
            cursor = ins.end
        }
        out.write(bytes, cursor, bytes.size - cursor)
        val next = out.toByteArray()
        val after = ProductionTabClientScriptPatchTool.decode(next)
        check(after.size == decoded.size) { "clientscript $scriptId: instruction count changed" }
        decoded.indices.forEach { i ->
            val want = decoded[i].stringOperand?.replace(OLD_NAME, NEW_NAME)
            check(after[i].opcode == decoded[i].opcode && after[i].intOperand == decoded[i].intOperand && after[i].stringOperand == want) {
                "clientscript $scriptId instruction $i differs after the rename"
            }
        }
        return next
    }

    /** Keybinding row 9 -> Account Management: the click area's name and the icon (1828, the 667 Friends Chat icon, before). */
    fun patchKeybindRow(comp: Int, bytes: ByteArray): ByteArray =
        when (comp) {
            KEYBIND_ROW_CLICK ->
                if (bytes.indexOfText("Account Management\u0000") >= 0) bytes
                else PestControlRewardsInterfaceImportTool.replaceString(bytes, OLD_NAME, "Account Management")
            KEYBIND_ROW_ICON -> {
                require(bytes[0].toInt() and 0xFF == 255 && bytes[1].toInt() == 5) { "1181:$comp is not a graphic" }
                val g = ((bytes[19].toInt() and 0xFF) shl 24) or ((bytes[20].toInt() and 0xFF) shl 16) or ((bytes[21].toInt() and 0xFF) shl 8) or
                    (bytes[22].toInt() and 0xFF)
                check(g == 1828 || g == ACCOUNT_ICON) { "1181:$comp graphic $g, expected 1828" }
                val out = bytes.copyOf()
                val v = ACCOUNT_ICON
                out[19] = (v shr 24).toByte(); out[20] = (v shr 16).toByte(); out[21] = (v shr 8).toByte(); out[22] = v.toByte()
                out
            }
            else -> error("1181:$comp")
        }

    private fun ByteArray.indexOfText(s: String): Int {
        val n = s.toByteArray(Charsets.ISO_8859_1)
        return (0..size - n.size).firstOrNull { i -> n.indices.all { this[i + it] == n[it] } } ?: -1
    }

    private fun indexOfUnique(data: ByteArray, needle: ByteArray, what: String): Int {
        val hits = (0..data.size - needle.size).filter { i -> needle.indices.all { data[i + it] == needle[it] } }
        check(hits.size == 1) { "$what: op section found ${hits.size} times" }
        return hits.single()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        try {
            val sha = { b: ByteArray? -> b?.let { CacheItemProbeTool.sha1(it) } }
            check(osrsSpritesFromJson() == OSRS_SPRITES) { "OSRS_SPRITES differs from the 109 JSON: ${osrsSpritesFromJson()} - fix the list (ids already in the cache must keep their place)" }
            ModernCacheReader(File(LootKeyInterfaceImportTool.SOURCE_CACHE)).use { source ->
                (OSRS_SPRITES.mapIndexed { i, osrsId -> osrsId to SPRITE_BASE + i } + HOVER_SPRITE_IDS.toList()).forEach { (osrsId, id) ->
                    val bytes = source.file(INDEX_SPRITES, osrsId, 0) ?: error("OSRS sprite $osrsId missing")
                    val have = library.data(INDEX_SPRITES, id, 0)
                    check(have == null || have.contentEquals(bytes)) { "sprite $id is already something else - pick a new SPRITE_BASE" }
                    if (have == null) mutations += CacheMutation(INDEX_SPRITES, id, 0, bytes, "sprite osrs:$osrsId -> 667:$id", expectedCurrentSha1 = null)
                }
            }
            check(library.data(INDEX_SPRITES, SUMMONING_ICON, 0) != null) { "667 sprite $SUMMONING_ICON missing" }
            val script = requireNotNull(library.data(INDEX_SCRIPTS, SCRIPT_ICONS, 0)) { "clientscript $SCRIPT_ICONS missing" }
            val patchedScript = patchIconScript(script)
            if (!patchedScript.contentEquals(script)) {
                mutations += CacheMutation(INDEX_SCRIPTS, SCRIPT_ICONS, 0, patchedScript, "clientscript $SCRIPT_ICONS: bottom tab row icons", expectedCurrentSha1 = sha(script))
            }
            ICONS.forEach { icon ->
                val bytes = library.data(INDEX_INTERFACES, icon.iface, icon.comp) ?: error("${icon.iface}:${icon.comp} missing")
                val next = patchIcon(bytes, icon, if (icon.iface == 548) 0 to 0 else 2 to 2)
                if (!next.contentEquals(bytes)) {
                    mutations += CacheMutation(INDEX_INTERFACES, icon.iface, icon.comp, next, "${icon.iface}:${icon.comp} icon ${icon.label}", expectedCurrentSha1 = sha(bytes))
                }
            }
            TOOLTIPS.forEach { (iface, comp, text) ->
                val bytes = library.data(INDEX_INTERFACES, iface, comp) ?: error("$iface:$comp missing")
                val next = patchTooltip(bytes, iface, comp, text.first, text.second)
                if (!next.contentEquals(bytes)) {
                    mutations += CacheMutation(INDEX_INTERFACES, iface, comp, next, "$iface:$comp tooltip '${text.first}' -> '${text.second}'", expectedCurrentSha1 = sha(bytes))
                }
            }
            val add = { index: Int, group: Int, file: Int, next: ByteArray, now: ByteArray, label: String ->
                if (!next.contentEquals(now)) mutations += CacheMutation(index, group, file, next, label, expectedCurrentSha1 = sha(now))
            }
            RENAMED_COMPONENTS.forEach { (iface, comp) ->
                val now = library.data(INDEX_INTERFACES, iface, comp) ?: error("$iface:$comp missing")
                add(INDEX_INTERFACES, iface, comp, renameComponent(now, "$iface:$comp"), now, "$iface:$comp '$OLD_NAME' -> '$NEW_NAME'")
            }
            RENAMED_SCRIPTS.forEach { id ->
                val now = library.data(INDEX_SCRIPTS, id, 0) ?: error("clientscript $id missing")
                // 5449 = the setup list: renamed AND its rank text moved into the Rank column, as one mutation of the group
                val renamed = renameScript(now, id)
                val setup = id == SetupRankColumn.SCRIPT
                val next = if (setup) SetupRankColumn.patch(renamed, LootKeyInterfaceImportTool.fonts(library).p12) else renamed
                add(INDEX_SCRIPTS, id, 0, next, now, "clientscript $id '$OLD_NAME' -> '$NEW_NAME'" + if (setup) " + rank column" else "")
            }
            CENTRED_TEXTS.forEach { comp ->
                val now = library.data(INDEX_INTERFACES, FriendsChatTabOsrsTool.INTERFACE_ID, comp) ?: error("1109:$comp missing")
                add(INDEX_INTERFACES, FriendsChatTabOsrsTool.INTERFACE_ID, comp, FriendsChatTabOsrsTool.patchAlign(now, alignX = 1, alignY = 0), now,
                    "1109:$comp centred")
            }
            listOf(KEYBIND_ROW_ICON, KEYBIND_ROW_CLICK).forEach { comp ->
                val now = library.data(INDEX_INTERFACES, KEYBIND_INTERFACE, comp) ?: error("1181:$comp missing")
                add(INDEX_INTERFACES, KEYBIND_INTERFACE, comp, patchKeybindRow(comp, now), now, "1181:$comp keybinding row Account Management")
            }
            FRIENDS_DIVIDER.let { (comp, x) ->
                val now = library.data(INDEX_INTERFACES, FRIENDS_LIST, comp) ?: error("$FRIENDS_LIST:$comp missing")
                add(INDEX_INTERFACES, FRIENDS_LIST, comp, patchX(now, "$FRIENDS_LIST:$comp", x.first, x.second), now,
                    "$FRIENDS_LIST:$comp friends list divider x ${x.first} -> ${x.second} (world column 14 px wider)")
            }
            mutations += AccountLogoutInterfaces.mutations(library) { sprite(it) }
            mutations += DmmWorldLabels.mutations(library, DMM_STAR)
        } finally {
            library.close()
        }
        mutations.forEach { println("PLAN ${it.label}") }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the tab row is already in place")
            return
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write ${mutations.size} changes")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
