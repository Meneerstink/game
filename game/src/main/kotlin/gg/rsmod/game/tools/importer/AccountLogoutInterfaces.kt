package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.tools.importer.OsrsInterfacePortTool.C
import java.io.File

/**
 * TAB-SUMMONING-CLANCHAT (owner 2026-12-10, design ONTWERP_v4 'akkoord'): the two new bottom-row panes, written by [BottomTabRowTool]
 * in its transaction.
 *
 *  - [ACCOUNT] = OSRS interface 109 "Account Management" (openrs2 2686, decode tools/cache667/osrs_if3json.py in
 *    team/dossiers/INTERFACES-OSRS-GROOTTE/cache/interfaces.json), every component kept with its own id, modes and sprites (also the
 *    horizontal flips the generic port drops). OSRS fills the selection by script 2497; here the three sub-tab layers 2 / 10 / 18
 *    carry op 1 and the server shows the chosen tab ([AccountManagement]): the dark fills (sprites 6329 / 6330, transparency 110) on
 *    the other tabs, the light outline (2283 / 2284) on the chosen one, and one page (28 Account, 56 Community, 84 Useful Links).
 *    The Useful Links page gets three buttons (OSRS button 1701, 132x28, text 0xf7f0df) as extra components from [FIRST_EXTRA] on.
 *    OSRS hover script 45 (colour of a text) = our clientscript [PohTeleportInterfaceImportTool.COLOUR_SCRIPT].
 *    ACCOUNT-MGMT-HOVER-1812: OSRS 3205 gives the three sub-tabs a mouse-over on desktop (3263/3265/3266): an unchosen tab's dark fills
 *    turn into the lighter 6331 / 6332 under the mouse and back to 6329 / 6330 when it leaves; the chosen tab's fills are hidden, so
 *    the swap shows nothing there. Ours: [TAB_HOVER_SCRIPT] on the sub-tab layers.
 *  - [LOGOUT] = the classic logout panel of the design: three orange lines and a red button "Click here to logout" (OSRS 177 / 1049 /
 *    178: the tiled middle drawn last over the inner halves of the 36 px end pieces, so only their outer 18 px show - no seam).
 */
object AccountLogoutInterfaces {
    const val ACCOUNT = 1286
    const val LOGOUT = 1287
    const val OSRS_GROUP = 109

    // OSRS 109 components the server uses
    val SUBTABS = listOf(2, 10, 18)
    val PAGES = listOf(28, 56, 84)
    const val MEMBERSHIP_TEXT = 31
    const val INBOX_TEXT = 43
    const val NAME_TEXT = 50
    const val OPEN_STORE = 32
    const val BOND_POUCH = 37
    /** MEMBER-BENEFITS-2312: the Bond Pouch button is 'View Benefits' (OSRS script 2503); layer, both icons and the text. */
    val BENEFITS_PARTS = listOf(BOND_POUCH, 39, 40, 41)
    private const val BENEFITS_LABEL = "View Benefits"
    private const val BENEFITS_ICON = 2150
    const val VIEW_INBOX = 44
    const val NAME_CHANGER = 51
    const val VOTE_NOW = 60
    const val VIEW_POLL = 61
    const val VIEW_HISTORY = 67
    const val VIEW_NEWSPOST = 74
    const val VIEW_ARCHIVE = 79
    const val FIRST_EXTRA = 94
    val LINKS = listOf("Website", "Discord", "Vote")

    /** Useful Links button layer [i] (op 1 = its label). */
    fun link(i: Int) = FIRST_EXTRA + i * 3

    val CLICKABLE get() = SUBTABS + listOf(OPEN_STORE, BOND_POUCH, VIEW_INBOX, NAME_CHANGER, VOTE_NOW, VIEW_POLL, VIEW_HISTORY, VIEW_NEWSPOST, VIEW_ARCHIVE) +
        LINKS.indices.map { link(it) }

    /** Per sub-tab: its dark fills (left, middle, right) and its light outlines (checked against the OSRS sprites in [account]). */
    val TAB_FILLS = listOf(listOf(3, 5, 7), listOf(11, 13, 15), listOf(20, 22, 24))
    val TAB_OUTLINES = listOf(listOf(4, 6, 8), listOf(12, 14, 16), listOf(21, 23, 25))

    /** Dark fill / light outline sprites of a sub-tab, OSRS ids. */
    val FILL_SPRITES = setOf(6329, 6330)
    val OUTLINE_SPRITES = setOf(2283, 2284)
    const val FILL_TRANSPARENCY = 110
    /** OSRS hover fill per normal fill (scripts 3265 / 3266). */
    val HOVER_SPRITES = mapOf(6329 to 6331, 6330 to 6332)
    /** Free 667 clientscript (19-12: 5465..5467 and 5469.. free, 5468 = DMM start location): TAB_HOVER_SCRIPT(left, middle, right, end, middle sprite). */
    const val TAB_HOVER_SCRIPT = 5469
    private const val LINK_TEXT = 0xf7f0df
    private const val LINK_HOVER = 0xc0c0c0

    // Logout panel
    const val LOGOUT_BUTTON = 2
    private const val ORANGE = 0xff981f
    private const val WHITE = 0xffffff

    val SOURCE_JSON get() = File(RspsPaths.root("team/dossiers/INTERFACES-OSRS-GROOTTE/cache/interfaces.json"))

    /** The OSRS sprites 109 uses (imported by [BottomTabRowTool]). */
    fun osrsSprites(node: JsonNode = group()): List<Int> =
        node.fieldNames().asSequence().map { node[it] }.filter { it["type"].asInt() == 5 }.map { it["sprite"].asInt() }.filter { it >= 0 }
            .distinct().toList()

    fun group(): JsonNode = ObjectMapper().readTree(SOURCE_JSON)[OSRS_GROUP.toString()] ?: error("OSRS group $OSRS_GROUP missing from $SOURCE_JSON")

    private fun hash(iface: Int, comp: Int) = iface shl 16 or comp

    /** Interface [ACCOUNT]; [sprite] maps an OSRS sprite id to its local id. */
    fun account(fonts: LootKeyInterfaceImportTool.Fonts, sprite: (Int) -> Int, node: JsonNode = group(), tabHover: Boolean = true,
                benefits: Boolean = true): List<C> {
        val font = mapOf(494 to fonts.p11, 495 to fonts.p12, 496 to fonts.b12, 497 to fonts.q8)
        val ids = node.fieldNames().asSequence().map { it.toInt() }.sorted().toList()
        require(ids == (0 until FIRST_EXTRA).toList()) { "OSRS 109 has ${ids.size} components, expected $FIRST_EXTRA" }
        fun i(n: JsonNode, k: String) = if (n.has(k) && !n[k].isNull) n[k].asInt() else 0
        val out = ArrayList<C>()
        for (id in ids) {
            val n = node[id.toString()]
            val type = i(n, "type")
            val parent = i(n, "parent").let { if (it == 65535) -1 else it }
            var hidden = i(n, "hidden") != 0
            var ops = n["actions"]?.map { if (it.isNull) "" else it.asText() }?.dropLastWhile { it.isEmpty() } ?: emptyList()
            if (id in SUBTABS) ops = listOf(listOf("Account", "Community", "Useful Links")[SUBTABS.indexOf(id)])
            if (ops == listOf("*")) ops = emptyList()
            if (benefits && id == BOND_POUCH) ops = listOf(BENEFITS_LABEL)
            if (id in PAGES) hidden = id != PAGES[0]
            val hover = n["events"]?.get("onMouseOver")?.takeIf { it.size() == 3 && it[0].asInt() == 45 }?.let { listOf(it[2].asInt()) }
            val leave = n["events"]?.get("onMouseLeave")?.takeIf { it.size() == 3 && it[0].asInt() == 45 }?.let { listOf(it[2].asInt()) }
            val common = arrayOf(i(n, "x"), i(n, "y"), i(n, "width"), i(n, "height"))
            out +=
                when (type) {
                    0 -> {
                        val fills = SUBTABS.indexOf(id).takeIf { it >= 0 && tabHover }?.let { t -> TAB_FILLS[t].map { hash(ACCOUNT, it) } }
                        C(id, 0, common[0], common[1], common[2], common[3], parent, i(n, "widthMode"), i(n, "heightMode"), i(n, "xMode"), i(n, "yMode"),
                            hidden, i(n, "scrollWidth"), i(n, "scrollHeight"), i(n, "noClickThrough") != 0, ops = ops,
                            mouseOver = fills?.let { listOf(TAB_HOVER_SCRIPT) + it + listOf(sprite(HOVER_SPRITES.getValue(6329)), sprite(HOVER_SPRITES.getValue(6330))) }.orEmpty(),
                            mouseLeave = fills?.let { listOf(TAB_HOVER_SCRIPT) + it + listOf(sprite(6329), sprite(6330)) }.orEmpty())
                    }
                    5 -> {
                        val osrs = i(n, "sprite")
                        val tab = parent in SUBTABS
                        if (tab) {
                            val t = SUBTABS.indexOf(parent)
                            check((osrs in FILL_SPRITES) == (id in TAB_FILLS[t]) && (osrs in OUTLINE_SPRITES) == (id in TAB_OUTLINES[t])) {
                                "109:$id sprite $osrs does not match TAB_FILLS / TAB_OUTLINES"
                            }
                        }
                        if (tab && osrs in FILL_SPRITES) hidden = parent == SUBTABS[0]
                        if (tab && osrs in OUTLINE_SPRITES) hidden = parent != SUBTABS[0]
                        require(i(n, "angle") == 0 && i(n, "flipV") == 0 && i(n, "shadow") == 0 && i(n, "border") == 0) { "109:$id graphic extras" }
                        C(id, 5, common[0], common[1], common[2], common[3], parent, i(n, "widthMode"), i(n, "heightMode"), i(n, "xMode"), i(n, "yMode"),
                            hidden, ops = ops, sprite = if (benefits && id in BENEFITS_PARTS) MemberBenefitsInterfaceTool.OSRS_SPRITES.getValue(BENEFITS_ICON) else sprite(osrs), tiling = i(n, "tiling") != 0,
                            opacity = if (tab && osrs in FILL_SPRITES) FILL_TRANSPARENCY else i(n, "opacity"), flipH = i(n, "flipH") != 0)
                    }
                    4 -> {
                        val text = when (id) {
                            MEMBERSHIP_TEXT -> "Membership: None"
                            INBOX_TEXT -> "Inbox: 0 unread messages"
                            in BENEFITS_PARTS -> if (benefits) BENEFITS_LABEL else n["text"]?.asText().orEmpty()
                            else -> n["text"]?.asText().orEmpty()
                        }
                        C(id, 4, common[0], common[1], common[2], common[3], parent, i(n, "widthMode"), i(n, "heightMode"), i(n, "xMode"), i(n, "yMode"),
                            hidden, ops = ops, font = font[i(n, "font")] ?: error("109:$id font ${i(n, "font")}"), text = text,
                            lineHeight = i(n, "lineHeight"), alignX = i(n, "alignX"), alignY = i(n, "alignY"), shadow = i(n, "textShadow") != 0,
                            colour = i(n, "colour"), opacity = i(n, "opacity"),
                            mouseOver = hover?.let { listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, hash(ACCOUNT, id)) + it }.orEmpty(),
                            mouseLeave = leave?.let { listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, hash(ACCOUNT, id)) + it }.orEmpty())
                    }
                    else -> error("109:$id type $type not supported")
                }
        }
        // Useful Links (page 84 starts 32 px down; the design puts the buttons at 82 + 38 i from the top of the pane)
        LINKS.forEachIndexed { i, label ->
            val layer = link(i)
            out += C(layer, 0, 0, 50 + i * 38, 132, 28, PAGES[2], 0, 0, 1, 0, false, ops = listOf(label))
            out += C(layer + 1, 5, 0, 0, 132, 28, layer, 0, 0, 0, 0, false, sprite = sprite(1701))
            out += C(layer + 2, 4, 0, 0, 0, 0, layer, 1, 1, 1, 1, false, font = fonts.p12, text = label, alignX = 1, alignY = 1, shadow = true,
                colour = LINK_TEXT,
                mouseOver = listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, hash(ACCOUNT, layer + 2), LINK_HOVER),
                mouseLeave = listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, hash(ACCOUNT, layer + 2), LINK_TEXT))
        }
        return out
    }

    /** Interface [LOGOUT]. */
    fun logout(fonts: LootKeyInterfaceImportTool.Fonts): List<C> {
        val w = 150
        return listOf(
            C(0, 0, 0, 0, 0, 0, -1, 1, 1, 0, 0, false),
            C(1, 4, 0, 66, 0, 50, 0, 1, 0, 1, 0, false, font = fonts.p12, lineHeight = 15, alignX = 1, alignY = 0, shadow = true, colour = ORANGE,
                text = "When you have finished playing<br>78legacy, always use the<br>button below to logout safely."),
            C(LOGOUT_BUTTON, 0, 0, 128, w, 36, 0, 0, 0, 1, 0, false, ops = listOf("Logout")),
            C(3, 5, 0, 0, 36, 36, LOGOUT_BUTTON, 0, 0, 0, 0, false, sprite = BottomTabRowTool.LOGOUT_BUTTON_LEFT),
            C(4, 5, w - 36, 0, 36, 36, LOGOUT_BUTTON, 0, 0, 0, 0, false, sprite = BottomTabRowTool.LOGOUT_BUTTON_RIGHT),
            C(5, 5, 18, 0, w - 36, 36, LOGOUT_BUTTON, 0, 0, 0, 0, false, sprite = BottomTabRowTool.LOGOUT_BUTTON_MIDDLE, tiling = true),
            C(6, 4, 0, 0, 0, 0, LOGOUT_BUTTON, 1, 1, 1, 1, false, font = fonts.b12, text = "Click here to logout", alignX = 1, alignY = 1,
                shadow = true, colour = WHITE),
        )
    }

    /** [TAB_HOVER_SCRIPT]: IF_SETGRAPHIC(arg 3 / 4 / 3 on components arg 0 / 1 / 2), like the native setgraphic script 44. */
    fun tabHoverScript(): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun u16(v: Int) {
            out.write(v ushr 8 and 0xFF)
            out.write(v and 0xFF)
        }
        fun i32(v: Int) {
            u16(v ushr 16)
            u16(v and 0xFFFF)
        }
        var count = 0
        fun op(opcode: Int, operand: Int, byteOperand: Boolean = false) {
            u16(opcode)
            if (byteOperand) out.write(operand and 0xFF) else i32(operand)
            count++
        }
        val pushLocal = 33
        out.write(0) // no name
        listOf(0 to 3, 1 to 4, 2 to 3).forEach { (component, sprite) ->
            op(pushLocal, sprite)
            op(pushLocal, component)
            op(SETGRAPHIC, 0, byteOperand = true)
        }
        op(21, 0, byteOperand = true) // return
        i32(count)
        u16(5) // int locals
        u16(0)
        u16(0)
        u16(5) // int arguments
        u16(0)
        u16(0)
        out.write(0) // switch table count
        u16(1) // switch section length (the count byte)
        return out.toByteArray()
    }

    /** 667 IF_SETGRAPHIC (the opcode of the native script 44). */
    const val SETGRAPHIC = 2105

    /** Mutations for both interfaces: each file pinned on what is there (absent, or this tool's earlier bytes). */
    fun mutations(library: CacheLibrary, sprite: (Int) -> Int): List<CacheMutation> {
        val fonts = LootKeyInterfaceImportTool.fonts(library)
        val out = ArrayList<CacheMutation>()
        val script = tabHoverScript()
        val haveScript = library.data(BottomTabRowTool.INDEX_SCRIPTS, TAB_HOVER_SCRIPT, 0)
        check(haveScript == null || haveScript.contentEquals(script)) { "clientscript $TAB_HOVER_SCRIPT is already something else - pick a free one" }
        if (haveScript == null) out += CacheMutation(BottomTabRowTool.INDEX_SCRIPTS, TAB_HOVER_SCRIPT, 0, script, "clientscript $TAB_HOVER_SCRIPT: account sub-tab hover", expectedCurrentSha1 = null)
        listOf(ACCOUNT to account(fonts, sprite), LOGOUT to logout(fonts)).forEach { (iface, comps) ->
            val have = library.index(BottomTabRowTool.INDEX_INTERFACES).archive(iface)?.fileIds()?.toList().orEmpty()
            check(have.isEmpty() || have.size == comps.size) { "interface $iface already holds ${have.size} other components" }
            comps.forEach { c ->
                val bytes = OsrsInterfacePortTool.encode(c, iface)
                val current = library.data(BottomTabRowTool.INDEX_INTERFACES, iface, c.id)
                if (current == null || !current.contentEquals(bytes)) {
                    out += CacheMutation(BottomTabRowTool.INDEX_INTERFACES, iface, c.id, bytes, "interface $iface:${c.id} type=${c.type}",
                        expectedCurrentSha1 = current?.let { CacheItemProbeTool.sha1(it) })
                }
            }
        }
        return out
    }
}
