package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.AllSettingsData.BUTTON
import gg.rsmod.game.tools.importer.AllSettingsData.COLOUR
import gg.rsmod.game.tools.importer.AllSettingsData.DROPDOWN
import gg.rsmod.game.tools.importer.AllSettingsData.HEADER
import gg.rsmod.game.tools.importer.AllSettingsData.INPUT
import gg.rsmod.game.tools.importer.AllSettingsData.INTERFACE_ID
import gg.rsmod.game.tools.importer.AllSettingsData.KEYBIND
import gg.rsmod.game.tools.importer.AllSettingsData.Row
import gg.rsmod.game.tools.importer.AllSettingsData.SLIDER
import gg.rsmod.game.tools.importer.AllSettingsData.TEXT
import gg.rsmod.game.tools.importer.AllSettingsData.TOGGLE
import gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool.Cs2
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.EVENT_COM
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.EVENT_MOUSE_X
import java.io.File

/**
 * SETTINGS-OSRS-ALLSETTINGS (owner 11-12 "precies OSRS", "Het OSRS-venster", "a en b ... bouw je ze exact na"): the OSRS All Settings
 * window (OSRS interface 134 `settings`, 512x334) as 667 interface [INTERFACE_ID], rows from [AllSettingsData].
 *
 * OSRS builds the window with clientscripts the 667 client cannot run (osrs-dumps script/): [proc,settings_window_setup] 3828
 * (steelborder "Settings", close, the "Less info" / "Hide locked" v2 stone buttons 80x21 at 7,7 / 90,7), [proc,searchbar_create] 3870
 * (ge_textbackdrop), [proc,settings_create_tabs] 3837 + settings_tab_selected/not_selected 3838/3839 (categories: settings_tabs pieces,
 * p12 orange text that turns white under the mouse, op "Select <col=ff981f>Name"), [proc,settings_populate_settings] 3840 (rows from
 * y 5, stripes black trans 220/200 alternating, 10 px before every header but the first) and the row builders
 * settings_create_toggle 3846 / drop_down 3850 / slider / button / input_setting / colour_input, header_create 3868, text_create.
 * Here the same components are STATIC (every row exists once, in its category's layer); [AllSettingsData.LAYOUT_SCRIPT] stacks the
 * shown rows of a category again after the server hides some (Hide locked) - the OSRS re-populate. Positions, sizes, fonts, colours
 * and sprites are the OSRS ones; text heights use the 667 font metrics (index 13) the way paraheight does (lines * 14).
 *
 * Usage: `bash work/claude-scripts/kc_tool.sh "AllSettingsInterfaceImportTool+AllSettingsData+ControlsSettingsInterfaceImportTool+DeathsOfficeInterfaceImportTool" [--apply]
 * [--replace-from-journal=<tx>]` with the servers stopped.
 */
object AllSettingsInterfaceImportTool {
    private const val INDEX_INTERFACES = 3
    private const val INDEX_SPRITES = 8
    private const val INDEX_CLIENTSCRIPTS = 12
    private const val INDEX_FONTMETRICS = 13

    private const val LAYER = 0
    private const val RECT = 3
    private const val TEXT_TYPE = 4
    private const val GRAPHIC = 5

    const val ORANGE = 0xFF981F
    const val WHITE = 0xFFFFFF
    const val GREY = 0x9F9F9F
    private const val THIN_OUTER = 0x0E0E0C
    private const val THIN_INNER = 0x474745

    /** Width of the settings column ([AllSettingsData.SETTINGS]): content 498 - 101 (OSRS settings: width minus 101). */
    const val WIDTH = 397

    // OSRS sprite groups reused from earlier imports (DeathsOfficeInterfaceImportTool / the side panel)
    private val TRADEBACKING get() = LootKeyInterfaceImportTool.sprite(297)
    private val TRADEBACKING_DARK get() = DeathsOfficeInterfaceImportTool.sprite(897)
    private val TRADEBACKING_LIGHT get() = DeathsOfficeInterfaceImportTool.sprite(1040)
    private val STONE = 913
    private val STONE_IN = 921

    /** Slider kinds and opcodes: the side panel's ([ControlsSettingsInterfaceImportTool], client RspsMasterVolume / 6001-6120). */
    /** OSRS names of the four volume sliders (kinds 0..3), the text the slider script writes with the percentage. */
    private val VOLUME_NAMES = listOf("Master volume", "Music volume", "Sound effects volume", "Area sounds volume")
    private val KIND = mapOf(319 to 0, 30 to 1, 31 to 2, 32 to 3, 15 to 4, 14 to 5)
    private val KIND_MAX = mapOf(0 to 100, 1 to 255, 2 to 127, 3 to 127, 4 to 3, 5 to 100)
    private val GET = mapOf(0 to 7951, 1 to 6119, 2 to 6118, 3 to 6120, 4 to 6101, 5 to 7953)
    private val SET = mapOf(0 to 7950, 1 to 6019, 2 to 6018, 3 to 6020, 4 to 6001, 5 to 7952)

    // ---- clientscript opcodes (this client's ClientScriptOpCode; IF_ = CC_ + 1000, component popped last) ----
    private const val BRANCH_NOT = 7
    private const val BRANCH_EQUALS = 8
    private const val BRANCH_LESS_THAN = 9
    private const val BRANCH_GREATER_THAN = 10
    private const val BRANCH_GREATER_OR_EQUALS = 32
    private const val ADD = 4000
    private const val SUB = 4001
    private const val MULTIPLY = 4002
    private const val DIVIDE = 4003
    private const val MIN = 4016
    private const val MAX = 4017
    private const val IF_SETPOSITION = 2000
    private const val IF_SETSIZE = 2001
    private const val IF_SETHIDE = 2003
    private const val IF_SETSCROLLPOS = 2100
    private const val IF_SETCOLOUR = 2101
    private const val IF_SETTRANS = 2103
    private const val IF_SETGRAPHIC = 2105
    private const val IF_SETTEXT = 2112
    private const val JOIN_STRING = 37
    private const val TOSTRING = 4106
    private const val IF_SETSCROLLSIZE = 2120
    private const val IF_GETX = 2500
    private const val IF_GETY = 2501
    private const val IF_GETWIDTH = 2502
    private const val IF_GETHEIGHT = 2503
    private const val IF_GETHIDE = 2504
    private const val IF_GETLAYER = 2505
    private const val IF_GETSCROLLY = 2601
    private const val IF_GETTEXT = 2602
    private const val IF_GETTRANS = 2609
    private const val WHEEL_SET = 7954
    private const val WHEEL_GET = 7955
    private const val SCROLLBAR_SCRIPT = 30
    private const val INFO_WIDTH = 208
    private const val INFO_TEXT_WIDTH = INFO_WIDTH - 16

    private fun packed(component: Int) = (INTERFACE_ID shl 16) or component

    // ---- text metrics (667 FontMetrics glyph widths; paraheight = lines * 14) ----
    class Metrics(private val widths: ByteArray) {
        fun width(text: String): Int {
            var w = 0
            var i = 0
            while (i < text.length) {
                if (text[i] == '<') {
                    val end = text.indexOf('>', i)
                    if (end > 0) {
                        i = end + 1
                        continue
                    }
                }
                w += widths[text[i].code and 0xFF].toInt() and 0xFF
                i++
            }
            return w
        }

        /** Lines of [text] wrapped at [lineWidth] (words split at spaces, "<br>" breaks), like FontMetrics.splitLines. */
        fun lines(text: String, lineWidth: Int): Int {
            if (text.isEmpty()) return 0
            var count = 0
            for (para in text.split("<br>")) {
                var line = ""
                count++
                for (word in para.split(' ')) {
                    val next = if (line.isEmpty()) word else "$line $word"
                    if (line.isNotEmpty() && width(next) > lineWidth) {
                        count++
                        line = word
                    } else {
                        line = next
                    }
                }
            }
            return count
        }

        fun height(text: String, lineWidth: Int) = lines(text, lineWidth) * 14
    }

    class Fonts(val p12: Int, val b12: Int, val p12m: Metrics, val b12m: Metrics, val p11: Int = p12)

    // ---- builder ----
    class B(val fonts: Fonts) {
        val list = mutableListOf<Comp>()

        fun add(c: Comp) {
            require(list.none { it.id == c.id }) { "duplicate component ${c.id}" }
            list += c
        }

        fun layer(
            id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, hidden: Boolean = false, ops: List<String> = emptyList(),
            over: List<Int> = emptyList(), leave: List<Int> = emptyList(), onLoad: List<Int> = emptyList(),
            onClick: List<Int> = emptyList(), onClickRepeat: List<Int> = emptyList(), rw: Int = 0, rh: Int = 0,
            repeat: List<Int> = emptyList(),
        ) = add(
            Comp(
                id, LAYER, x, y, w, h, parent, resizeX = rw, resizeY = rh, hidden = hidden, ops = ops, onMouseOver = over, onMouseLeave = leave,
                onLoad = onLoad, onClick = onClick, onClickRepeat = onClickRepeat,
                onMouseRepeat = repeat,
            ),
        )

        fun graphic(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, sprite: Int, tiling: Boolean = false, rw: Int = 0, rh: Int = 0, hidden: Boolean = false) =
            add(Comp(id, GRAPHIC, x, y, w, h, parent, resizeX = rw, resizeY = rh, graphic = sprite, tiling = tiling, hidden = hidden))

        fun text(
            id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, font: Int, text: String, colour: Int, alignX: Int, alignY: Int = 1,
            lineHeight: Int = 14, rw: Int = 0, rh: Int = 0, hidden: Boolean = false,
        ) = add(
            Comp(
                id, TEXT_TYPE, x, y, w, h, parent, resizeX = rw, resizeY = rh, font = font, text = text, colour = colour, alignX = alignX,
                alignY = alignY, lineHeight = lineHeight, hidden = hidden,
            ),
        )

        fun rect(
            id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, colour: Int, filled: Boolean, trans: Int = 0, hidden: Boolean = false,
            ops: List<String> = emptyList(), over: List<Int> = emptyList(), leave: List<Int> = emptyList(), rw: Int = 0, rh: Int = 0,
        ) = add(
            Comp(
                id, RECT, x, y, w, h, parent, resizeX = rw, resizeY = rh, colour = colour, filled = filled, transparency = trans, hidden = hidden,
                ops = ops, onMouseOver = over, onMouseLeave = leave,
            ),
        )

        /** OSRS [proc,thinbox]: two unfilled rectangles 0x0e0e0c / 0x474745 (the inner one 1 px in), sized with the parent. */
        fun thinbox(first: Int, parent: Int) {
            rect(first, 0, 0, 0, 0, parent, THIN_OUTER, false, rw = 1, rh = 1)
            rect(first + 1, 1, 1, 2, 2, parent, THIN_INNER, false, rw = 1, rh = 1)
        }

        /** OSRS v2 stone button 9-slice ([proc,v2_stone_button_filled] / settings_create_button): [back] + pieces [piece]..+7. */
        fun stone(first: Int, w: Int, h: Int, parent: Int, piece: Int, back: Int, inset: Int) {
            graphic(first, inset, inset, w - inset * 2, h - inset * 2, parent, back, tiling = true)
            fun s(n: Int, x: Int, y: Int, sw: Int, sh: Int) = graphic(first + 1 + n, x, y, sw, sh, parent, DeathsOfficeInterfaceImportTool.sprite(piece + n), tiling = true)
            s(0, 0, 0, 9, 9)
            s(1, w - 9, 0, 9, 9)
            s(2, 0, h - 9, 9, 9)
            s(3, w - 9, h - 9, 9, 9)
            s(4, 0, 9, 9, h - 18)
            s(5, 9, 0, w - 18, 9)
            s(6, w - 9, 9, 9, h - 18)
            s(7, 9, h - 9, w - 18, 9)
        }

        /** A v2 stone button with its mouse-over 'in' copy: [AllSettingsData.V2_COUNT] components from [first]. */
        fun v2Button(first: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, label: String, op: String, locked: Boolean = false, inset: Int = 1) {
            val inLayer = first + AllSettingsData.V2_IN
            val textId = first + AllSettingsData.V2_TEXT
            val hover = if (locked) emptyList() else listOf(QuestGuideInterfaceImportTool.HOVER_SCRIPT, packed(inLayer), 0, packed(textId), if (locked) GREY else ORANGE)
            val unhover = if (locked) emptyList() else listOf(QuestGuideInterfaceImportTool.HOVER_SCRIPT, packed(inLayer), 1, packed(textId), if (locked) GREY else ORANGE)
            layer(first, x, y, w, h, parent, ops = listOf(op), over = hover, leave = unhover)
            stone(first + 1, w, h, first, STONE, TRADEBACKING, inset)
            layer(inLayer, 0, 0, w, h, first, hidden = !locked)
            stone(inLayer + 1, w, h, inLayer, STONE_IN, TRADEBACKING_DARK, inset)
            text(textId, 5, 0, w - 10, h, first, fonts.p12, label, if (locked) GREY else ORANGE, 1, lineHeight = 0)
        }

        fun done(count: Int): List<Comp> {
            require(list.size == count) { "expected $count components, built ${list.size}" }
            require(list.map { it.id }.sorted() == (0 until count).toList()) { "component ids must be 0..${count - 1}" }
            return list.sortedBy { it.id }
        }
    }

    // ---- the window ----
    fun build(fonts: Fonts, compact: Boolean = false): List<Comp> {
        val d = AllSettingsData
        val b = B(fonts)
        // frame 0..13 (steelborder "Settings", close button 13) - the same builder as every steelborder window here
        val frame = DeathsOfficeInterfaceImportTool.Builder(LootKeyInterfaceImportTool.Fonts(0, fonts.p12, fonts.b12, 0))
        frame.frame(512, 334, "Settings")
        frame.list.forEach { b.add(it) }
        val window = DeathsOfficeInterfaceImportTool.WINDOW
        b.v2Button(d.LESS_INFO, 7, 7, 80, 21, window, "<col=ffffff>Less <col=ff981f>info", "Toggle", inset = 1)
        b.v2Button(d.HIDE_LOCKED, 90, 7, 80, 21, window, "<col=ffffff>Hide<col=ff981f> locked", "Toggle", inset = 1)
        // content: y 7 from the bottom, 14 / 43 smaller than the window (OSRS 134:8)
        b.layer(d.CONTENT, 7, 36, 498, 291, window)
        // search bar (134:10-13, [proc,searchbar_create])
        b.layer(d.SEARCH, 84, 0, 414, 35, d.CONTENT)
        b.text(d.SEARCH_TITLE, 0, 0, 60, 35, d.SEARCH, fonts.p12, "Search:", ORANGE, 1, lineHeight = 0)
        b.layer(d.SEARCH_BAR, 60, 5, 338, 25, d.SEARCH, ops = listOf("Search"))
        b.graphic(d.SEARCH_BAR + 1, 4, 0, 330, 25, d.SEARCH_BAR, d.sprite(1124), tiling = true)
        b.graphic(d.SEARCH_BAR + 2, 0, 0, 4, 25, d.SEARCH_BAR, d.sprite(1123), tiling = true)
        b.graphic(d.SEARCH_BAR + 3, 334, 0, 4, 25, d.SEARCH_BAR, d.sprite(1125), tiling = true)
        b.text(d.SEARCH_TEXT, 65, 9, 328, 17, d.SEARCH, fonts.p12, "", ORANGE, 0, lineHeight = 0)
        // frames (thinbox) and the two columns
        b.layer(d.CATEGORY_FRAME, 0, 0, 85, 291, d.CONTENT)
        b.thinbox(d.CATEGORY_FRAME + 1, d.CATEGORY_FRAME)
        b.layer(d.SETTINGS_FRAME, 84, 35, 399, 256, d.CONTENT)
        b.thinbox(d.SETTINGS_FRAME + 1, d.SETTINGS_FRAME)
        b.layer(d.CATEGORY_LIST, 0, 0, 86, 291, d.CONTENT)
        b.layer(d.SETTINGS, 85, 35, WIDTH, 256, d.CONTENT)
        b.layer(d.SCROLLBAR, 482, 35, 16, 256, d.CONTENT, onLoad = listOf(SCROLLBAR_SCRIPT, EVENT_COM, packed(d.SETTINGS)))
        // category tabs (settings_tab_selected / not_selected): y 4 + 26n, 18 high, the shown one reaches the right edge
        d.CATEGORIES.forEachIndexed { i, name ->
            val t = d.tab(i)
            val y = 4 + 26 * i
            val shown = i == 0
            fun piece(id: Int, x: Int, py: Int, w: Int, h: Int, osrs: Int, hidden: Boolean) = b.graphic(id, x, py, w, h, d.CATEGORY_LIST, d.sprite(osrs), tiling = true, hidden = hidden)
            val s = intArrayOf(1004, 1005, 1006, 1007, 1008, 1009, 1010, 1011)
            piece(t + 0, 4, y, 4, 4, s[0], !shown)
            piece(t + 1, 82, y, 4, 4, s[1], !shown)
            piece(t + 2, 4, y + 22, 4, 4, s[2], !shown)
            piece(t + 3, 82, y + 22, 4, 4, s[3], !shown)
            piece(t + 4, 8, y, 74, 4, s[4], !shown)
            piece(t + 5, 8, y + 22, 74, 4, s[5], !shown)
            piece(t + 6, 4, y + 4, 4, 18, s[6], !shown)
            piece(t + 7, 82, y + 4, 4, 18, s[7], !shown)
            piece(t + 8, 8, y + 4, 74, 18, s[7], !shown)
            val o = intArrayOf(1012, 1013, 1014, 2834, 2835, 2836, 2837, 2838, 2839)
            val n = t + d.TAB_OTHER
            piece(n + 0, 4, y, 4, 4, o[0], shown)
            piece(n + 1, 78, y, 4, 4, o[1], shown)
            piece(n + 2, 4, y + 22, 4, 4, o[2], shown)
            piece(n + 3, 78, y + 22, 4, 4, o[3], shown)
            piece(n + 4, 8, y, 70, 4, o[4], shown)
            piece(n + 5, 8, y + 22, 70, 4, o[5], shown)
            piece(n + 6, 4, y + 4, 4, 18, o[6], shown)
            piece(n + 7, 78, y + 4, 4, 18, o[7], shown)
            piece(n + 8, 8, y + 4, 70, 18, o[8], shown)
            b.text(t + d.TAB_TEXT, 8, y + 4, 70, 18, d.CATEGORY_LIST, fonts.p12, name, ORANGE, 1)
            b.layer(
                t + d.TAB_CLICK, 0, y, 86, 26, d.CATEGORY_LIST, hidden = shown, ops = listOf("Select <col=ff981f>$name"),
                over = listOf(d.SET_COLOUR_SCRIPT, packed(t + d.TAB_TEXT), WHITE), leave = listOf(d.SET_COLOUR_SCRIPT, packed(t + d.TAB_TEXT), ORANGE),
            )
        }
        d.CATEGORIES.indices.forEach { b.layer(d.categoryLayer(it), 0, 0, WIDTH, 256, d.SETTINGS, hidden = it != 0) }
        // rows
        var category = -1
        var y = 5
        var stripe = 220
        var firstInCategory = true
        var group: AllSettingsData.Slot? = null
        var groupHeight = 0
        fun endGroup() {
            val g = group ?: return
            val holder = b.list.indexOfFirst { it.id == g.holder }
            val c = b.list[holder]
            b.list[holder] = c.copy(height = groupHeight)
            y += groupHeight
            stripe = if (stripe == 220) 200 else 220
            group = null
        }
        for (slot in d.SLOTS) {
            val row = slot.row
            if (row.category != category) {
                endGroup()
                category = row.category
                y = 5
                stripe = 220
                firstInCategory = true
            }
            val parent = d.categoryLayer(category)
            val locked = d.locked(row)
            if (d.grouped(row)) {
                if (group == null || group!!.holder != slot.holder) {
                    endGroup()
                    b.layer(slot.holder, 0, y, WIDTH, 0, parent)
                    b.rect(slot.holder + 1, 0, 0, 0, 0, slot.holder, 0, true, trans = stripe, hidden = true)
                    b.rect(slot.holder + 2, 0, 0, 0, 0, slot.holder, 0, true, trans = stripe, hidden = true)
                    group = slot
                    groupHeight = 0
                }
                if (row.type == KEYBIND) {
                    b.keybind(slot.first, 5 + slot.column * 132, slot.holder, row, stripe)
                    groupHeight = maxOf(groupHeight, 44)
                    if (slot.column == 2) endGroup()
                    firstInCategory = false
                    continue
                }
                val h = maxOf(fonts.p12m.height(row.name, 132 - 10), 22) + 10
                val rowHeight = row.extra % 1000
                val off = if (rowHeight > h) (rowHeight - h) / 2 else 5
                b.v2ButtonAt(slot.first, 5 + slot.column * 132, off, 122, h, slot.holder, row.name, locked)
                groupHeight = maxOf(groupHeight, off * 2 + h)
                if (slot.column == 2) endGroup()
                firstInCategory = false
                continue
            }
            endGroup()
            val h = b.row(slot, y, stripe, parent, locked, firstInCategory, compact)
            y += h
            stripe = if (stripe == 220) 200 else 220
            firstInCategory = false
        }
        endGroup()
        // the dropdown panel (dropdown_container 134:23-30): a close layer over the view, the panel with tradebacking_light, the options
        b.rect(d.DROPDOWN_CLOSE, 0, 0, WIDTH, 256, d.SETTINGS, 0, true, trans = 255, hidden = true, ops = listOf("Close dropdown"))
        val panel = d.DROPDOWN_PANEL
        b.layer(panel, 0, 0, 100, 50, d.SETTINGS, hidden = true)
        b.graphic(panel + 1, 0, 0, 0, 0, panel, TRADEBACKING_LIGHT, tiling = true, rw = 1, rh = 1)
        b.layer(d.DROPDOWN_LIST, 2, 2, 20, 4, panel, rw = 1, rh = 1)
        b.layer(d.DROPDOWN_SCROLLBAR, 0, 2, 16, 4, panel, rh = 1, hidden = true)
        for (i in 0 until d.DROPDOWN_OPTIONS) {
            val o = d.dropdownOption(i)
            val list = d.DROPDOWN_LIST
            b.rect(o, 0, 20 * i, 0, 20, list, 0, true, trans = d.dropdownTrans(i), rw = 1)
            b.text(o + 1, 0, 20 * i, 0, 20, list, fonts.p12, "", ORANGE, 1, rw = 1)
            b.layer(
                o + 2, 0, 20 * i, 0, 20, list, ops = listOf("Select"), rw = 1,
                over = listOf(d.SET_TRANS_SCRIPT, packed(o), 240), leave = listOf(d.SET_TRANS_SCRIPT, packed(o), d.dropdownTrans(i)),
            )
        }
        b.thinbox(d.dropdownOption(d.DROPDOWN_OPTIONS), panel)
        val popup = d.INFO_POPUP
        b.layer(popup, 0, 0, INFO_WIDTH, 0, d.CONTENT, hidden = true)
        b.rect(popup + 1, 0, 0, 0, 0, popup, 0x25231d, true, rw = 1, rh = 1)
        b.rect(popup + 2, 0, 0, 0, 0, popup, 0xc49953, false, rw = 1, rh = 1)
        b.text(d.INFO_TEXT, 8, 0, INFO_TEXT_WIDTH, 0, popup, fonts.p12, "", 0xf1dfbc, 0, rh = 1)
        b.text(d.SEARCH_NOTE, 10, 0, WIDTH - 20, 256, d.SETTINGS, fonts.p12, "", ORANGE, 1, 0, hidden = true)
        b.picker(window)
        return b.done(d.COUNT)
    }

    /**
     * ALLSETTINGS-BUGS-2212/08: the OSRS colour picker (interface 288, scripts 4185-4190 / 4499-4509): a black fader and a 400x260
     * steelborder window with the current and the new colour, the custom input (hex and red / green / blue), the palette of enum 3760 in
     * 26x26 squares and Cancel / Save. The server writes the title, the colours and the values (AllSettings.openPicker).
     */
    private fun B.picker(window: Int) {
        val d = AllSettingsData
        add(Comp(d.PICKER, LAYER, 0, 0, 512, 334, window, hidden = true, noClickThrough = true))
        rect(d.PICKER + 1, 0, 0, 512, 334, d.PICKER, 0, true, trans = 128)
        add(Comp(d.PICKER_WINDOW, LAYER, 56, 37, 400, 260, d.PICKER, noClickThrough = true))
        val frame = DeathsOfficeInterfaceImportTool.Builder(LootKeyInterfaceImportTool.Fonts(0, fonts.p12, fonts.b12, 0))
        frame.frame(400, 260, "Colour picker")
        frame.list.filter { it.id >= 2 }.forEach { add(it.copy(id = d.PICKER_FRAME + it.id - 2, parent = d.PICKER_WINDOW)) }
        val body = d.PICKER_BODY
        layer(body, 10, 40, 380, 180, d.PICKER_WINDOW)
        thinbox(body + 1, body)
        fun colour(first: Int, x: Int, label: String) {
            text(first, x, 2, 99, 16, body, fonts.p12, label, ORANGE, 1, lineHeight = 0)
            rect(first + 1, x + 27, 22, 45, 45, body, 0, true)
            rect(first + 2, x + 27, 22, 45, 45, body, THIN_OUTER, false)
            text(first + 3, x, 70, 99, 16, body, fonts.p12, "", WHITE, 1, lineHeight = 0)
        }
        colour(d.PICKER_CURRENT, 18, "Current colour")
        colour(d.PICKER_NEW, 137, "New colour")
        text(d.PICKER_INPUT, 260, 2, 113, 16, body, fonts.p12, "Custom input", ORANGE, 1, lineHeight = 0)
        fun field(i: Int, x: Int, y: Int, w: Int, label: String) {
            val f = d.pickerField(i)
            text(f, x - 4, y - 13, w + 8, 12, body, fonts.p11, label, ORANGE, 1, lineHeight = 0)
            graphic(f + 1, x, y, w, 18, body, TRADEBACKING_DARK, tiling = true)
            rect(f + 2, x, y, w, 18, body, THIN_OUTER, false)
            rect(f + 3, x + 1, y + 1, w - 2, 16, body, THIN_INNER, false)
            text(f + d.PICKER_FIELD_VALUE, x, y, w, 18, body, fonts.p12, "", WHITE, 1, lineHeight = 0)
            rect(
                f + d.PICKER_FIELD_CLICK, x, y, w, 18, body, 0, true, trans = 255, ops = listOf("Enter <col=ff981f>$label"),
                over = listOf(d.SET_TRANS_SCRIPT, packed(f + d.PICKER_FIELD_CLICK), 220), leave = listOf(d.SET_TRANS_SCRIPT, packed(f + d.PICKER_FIELD_CLICK), 255),
            )
        }
        field(0, 280, 33, 80, "Hexadecimal")
        field(1, 267, 67, 32, "Red")
        field(2, 304, 67, 32, "Green")
        field(3, 341, 67, 32, "Blue")
        for (i in 0 until d.PICKER_SQUARES) {
            val x = 15 + i % 13 * 27
            val y = 97 + i / 13 * 27
            rect(d.pickerSquare(i), x, y, 26, 26, body, d.PICKER_COLOURS.getOrElse(i) { 0 }, true, ops = listOf("Select"))
            rect(d.pickerSquare(i) + 1, x, y, 26, 26, body, THIN_OUTER, false)
        }
        v2Button(d.PICKER_CANCEL, 110, 224, 80, 26, d.PICKER_WINDOW, "Cancel", "Cancel")
        v2Button(d.PICKER_SAVE, 210, 224, 80, 26, d.PICKER_WINDOW, "<col=0dc10d>Save", "Save")
    }

    /**
     * settings_create_keybind_entry: a 122x44 entry at [x] - stripe, pre_eoc_stones,0 with the tab icon (33x36 at 5,4), the key box
     * (tradebacking + thinbox, parawidth("None") + 26 wide, 20 high at 48,12) with scrollbar_v2,1 and the key text, the click rect.
     */
    private fun B.keybind(first: Int, x: Int, parent: Int, row: Row, stripe: Int) {
        val d = AllSettingsData
        val textWidth = fonts.p12m.width(row.wide)
        val box = textWidth + 26
        val icon = KeybindingInterfaceImportTool.ROWS.first { it.first == d.KEYBIND_TAB.getValue(row.osrs) }.third
        layer(first, x, 0, 122, 44, parent)
        rect(first + 1, 0, 0, 122, 44, first, 0, true, trans = stripe)
        graphic(first + 2, 5, 4, 33, 36, first, KeybindingInterfaceImportTool.sprite(1180))
        graphic(first + 3, 5, 4, 33, 36, first, icon)
        graphic(first + 4, 48, 12, box, 20, first, TRADEBACKING, tiling = true)
        rect(first + 5, 48, 12, box, 20, first, THIN_OUTER, false)
        rect(first + 6, 49, 13, box - 2, 18, first, THIN_INNER, false)
        graphic(first + d.KB_ARROW, 48 + textWidth + 8, 14, 16, 16, first, d.sprite(788))
        text(first + d.KB_TEXT, 50, 14, textWidth + 6, 16, first, fonts.p12, row.wide, ORANGE, 1, lineHeight = 0)
        rect(
            first + d.KB_CLICK, 48, 12, box, 20, first, 0, true, trans = 255, ops = listOf("Select"),
            over = listOf(d.SET_TRANS_SCRIPT, packed(first + d.KB_CLICK), 220), leave = listOf(d.SET_TRANS_SCRIPT, packed(first + d.KB_CLICK), 255),
        )
    }

    /** settings_create_button: tradebacking + v2_stone_button (locked: tradebacking_dark + v2_stone_button_in), p12 centred. */
    private fun B.v2ButtonAt(first: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, label: String, locked: Boolean) =
        v2Button(first, x, y, w, h, parent, label, "Select", locked, inset = 0)

    /** One row (not a button) at [y] in [parent]; returns its height. Children follow the OSRS row builders (see the class doc). */
    private fun B.row(slot: AllSettingsData.Slot, y: Int, stripe: Int, parent: Int, locked: Boolean, first: Boolean, compact: Boolean): Int {
        val d = AllSettingsData
        val row = slot.row
        val id = slot.holder
        val nameColour = if (locked) GREY else ORANGE
        val p12 = fonts.p12m
        val desc = if (row.type == TOGGLE) d.TOGGLE_DESC else d.ROW_DESC
        val infoHeight = p12.height(row.description, INFO_TEXT_WIDTH) + 10
        fun holder(h: Int, ops: List<String> = emptyList(), hover: Boolean = false) {
            val over = if (hover) listOf(d.HOVER_TRANS_SCRIPT, packed(id + 1), packed(id + 2), 1) else emptyList()
            val leave = if (hover) listOf(d.HOVER_TRANS_SCRIPT, packed(id + 1), packed(id + 2), 0) else emptyList()
            val hasInfo = row.type != HEADER && row.type != TEXT && row.description.isNotEmpty()
            val args = listOf(d.ROW_INFO_SCRIPT, packed(id), packed(id + desc), infoHeight, if (hover) 1 else 0)
            layer(id, 0, y, WIDTH, h, parent, ops = ops, over = over,
                leave = if (hasInfo) args + 0 else leave, repeat = if (hasInfo) args + 1 else emptyList())
        }
        fun stripe(x: Int, sy: Int, w: Int, h: Int) {
            rect(id + 1, x, sy, w, h, id, 0, true, trans = stripe)
            rect(id + 2, 0, 0, 1, 1, id, 0, true, trans = stripe, hidden = true)
        }
        val b12 = fonts.b12m
        fun descriptionHeight(width: Int) = if (compact) 0 else p12.height(row.description, width)
        when (row.type) {
            HEADER -> {
                val gap = if (first) 0 else 10
                val th = b12.height(row.name, WIDTH - 20)
                holder(gap + th + 10)
                stripe(5, gap, WIDTH - 10, th + 10)
                text(id + 3, 10, gap + 6, WIDTH - 20, th, id, fonts.b12, row.name, WHITE, 1)
                return gap + th + 10
            }
            TEXT -> {
                val th = p12.height(row.name, WIDTH - 20)
                holder(th + 10)
                stripe(5, 0, WIDTH - 10, th + 10)
                text(id + 3, 10, 6, WIDTH - 20, th, id, fonts.p12, row.name, GREY, 0)
                return th + 10
            }
            TOGGLE -> {
                val nh = b12.height(row.name, WIDTH - 45)
                val dh = descriptionHeight(WIDTH - 45)
                val h = nh + 12 + dh
                holder(h, listOf("Toggle"), hover = !locked)
                stripe(5, 0, WIDTH - 10, h)
                text(id + 3, 10, 6, WIDTH - 45, nh, id, fonts.b12, row.name, nameColour, 0)
                graphic(id + d.TOGGLE_BOX, WIDTH - 10 - 18, h / 2 - 9, 18, 18, id, d.toggleSprite(false, locked))
                text(id + d.TOGGLE_DESC, 10, nh + 6, WIDTH - 45, dh, id, fonts.p12, row.description, GREY, 0, hidden = compact)
                return h
            }
            DROPDOWN, INPUT -> {
                val valueWidth = if (row.type == DROPDOWN) p12.width(row.wide) + 14 else p12.width("2,147,483,647 coins")
                val box = if (row.type == DROPDOWN) valueWidth + 20 else valueWidth + 10
                val nh = b12.height(row.name, WIDTH - (box + 25))
                val dh = descriptionHeight(WIDTH - (box + 25))
                val h = maxOf(nh + 12 + dh, if (compact && row.type == INPUT) 30 else 0)
                holder(h)
                stripe(5, 0, WIDTH - 10, h)
                text(id + 3, 10, 6, WIDTH - (box + 25), nh, id, fonts.b12, row.name, nameColour, 0)
                text(id + 4, 10, nh + 6, WIDTH - (box + 25), dh, id, fonts.p12, row.description, GREY, 0, hidden = compact)
                val bx = WIDTH - 10 - box
                val by = h / 2 - 10
                graphic(id + 5, bx, by, box, 20, id, TRADEBACKING, tiling = true)
                rect(id + 6, bx, by, box, 20, id, THIN_OUTER, false)
                rect(id + 7, bx + 1, by + 1, box - 2, 18, id, THIN_INNER, false)
                if (row.type == DROPDOWN) {
                    graphic(id + d.DROPDOWN_ARROW, WIDTH - 12 - 16, h / 2 - 8, 16, 16, id, d.sprite(788))
                    text(id + d.DROPDOWN_VALUE, WIDTH - 28 - valueWidth, h / 2 - 8, valueWidth, 16, id, fonts.p12, "", nameColour, 1, lineHeight = 0)
                    rect(
                        id + d.DROPDOWN_CLICK, bx, by, box, 20, id, 0, true, trans = 255, ops = listOf("Select"),
                        over = if (locked) emptyList() else listOf(d.SET_TRANS_SCRIPT, packed(id + d.DROPDOWN_CLICK), 220),
                        leave = if (locked) emptyList() else listOf(d.SET_TRANS_SCRIPT, packed(id + d.DROPDOWN_CLICK), 255),
                    )
                } else {
                    text(id + d.INPUT_VALUE, WIDTH - 12 - (valueWidth + 6), h / 2 - 8, valueWidth + 6, 16, id, fonts.p12, "", nameColour, 1, lineHeight = 0)
                    rect(id + d.INPUT_CLICK, bx, by, box, 25, id, 0, true, trans = 255, ops = listOf("Select"))
                }
                return h
            }
            COLOUR -> {
                val nh = b12.height(row.name, WIDTH - 75)
                val dh = descriptionHeight(WIDTH - 75)
                val h = nh + 12 + dh
                holder(h)
                stripe(5, 0, WIDTH - 10, h)
                text(id + 3, 10, 6, WIDTH - 75, nh, id, fonts.b12, row.name, nameColour, 0)
                text(id + 4, 10, nh + 6, WIDTH - 75, dh, id, fonts.p12, row.description, GREY, 0, hidden = compact)
                rect(id + d.COLOUR_SWATCH, WIDTH - 60, h / 2 - 10, 50, 20, id, row.extra, true)
                rect(id + d.COLOUR_OUTLINE, WIDTH - 60, h / 2 - 10, 50, 20, id, WHITE, false, hidden = true)
                rect(id + d.COLOUR_CLICK, WIDTH - 60, h / 2 - 10, 50, 20, id, 0, true, trans = 255, ops = listOf("Select"))
                return h
            }
            SLIDER -> {
                val nh = b12.height(row.name, WIDTH - 20)
                val dh = descriptionHeight(WIDTH - 20)
                val h = nh + dh + 34
                holder(h)
                stripe(5, 0, WIDTH - 10, h)
                text(id + 3, 5, 6, WIDTH - 10, nh, id, fonts.b12, row.name, nameColour, 1)
                text(id + 4, 5, nh + 6, WIDTH - 10, dh, id, fonts.p12, row.description, GREY, 1, hidden = compact)
                val ty = dh + nh + 12
                val x0 = WIDTH / 2 - 19 * 16 / 2
                for (i in 0 until 19) {
                    val sprite =
                        when (i) {
                            0 -> ControlsSettingsInterfaceImportTool.panelSprite(2852)
                            1 -> ControlsSettingsInterfaceImportTool.panelSprite(2853)
                            17 -> d.sprite(2856)
                            18 -> ControlsSettingsInterfaceImportTool.panelSprite(2857)
                            else -> d.sprite(2855)
                        }
                    graphic(id + d.SLIDER_TRACK + i, x0 + 16 * i, ty, 16, 16, id, sprite)
                }
                val notches = d.sliderNotches(row)
                for (k in 1..notches) {
                    graphic(id + d.SLIDER_TRACK + 19 + k - 1, x0 + 16 + k * 256 / (notches + 1), ty, 16, 16, id, d.sprite(2863))
                }
                val kind = KIND.getValue(row.osrs)
                val container = id + d.sliderContainer(row)
                val bobble = container + 1
                val args = { mouse: Int -> listOf(d.SLIDER_SCRIPT, kind, KIND_MAX.getValue(kind), mouse, -1, packed(bobble), packed(id + 3)) }
                layer(container, x0, ty, 19 * 16, 16, id, onLoad = args(-1), onClick = args(EVENT_MOUSE_X), onClickRepeat = args(EVENT_MOUSE_X))
                // settings_create_slider: settings_slider,8 (green) for a draggable slider (param 1108: volumes, zoom), else 6 (brightness)
                val bobbleSprite = if (kind == 4) d.sprite(2858) else ControlsSettingsInterfaceImportTool.panelSprite(2860)
                graphic(bobble, 16, 0, 16, 16, container, bobbleSprite)
                return h
            }
            else -> error("row type ${row.type}")
        }
    }

    // ---- clientscripts ----
    /**
     * [AllSettingsData.LAYOUT_SCRIPT](layer 0, first 1, last 2, alternate 3, scroll 4, scrollbar 5); locals c 6, y 7, t 8.
     * For every component c in first..last whose layer is [layer] and that is shown: IF_SETPOSITION(x, y); y += height; with
     * [alternate] its stripe (c + 1) and marker (c + 2) get trans t, t = 420 - t (220 / 200). Then the layer's height = y + 5 and,
     * when [scroll] >= 0, its scroll height, scroll position 0 and its scrollbar (script 30) - the OSRS re-populate after a filter.
     */
    fun layoutScript(): ByteArray {
        val c = Cs2()
        c.load(1).store(6).push(5).store(7).push(220).store(8)
        c.label("loop").load(6).load(2).jump(BRANCH_GREATER_THAN, "end")
        c.load(6).op(IF_GETLAYER).load(0).jump(BRANCH_NOT, "next")
        c.load(6).op(IF_GETHIDE).push(1).jump(BRANCH_EQUALS, "next")
        c.load(6).op(IF_GETX).load(7).push(0).push(0).load(6).op(IF_SETPOSITION)
        c.load(7).load(6).op(IF_GETHEIGHT).op(ADD).store(7)
        c.load(3).push(1).jump(BRANCH_NOT, "next")
        c.load(8).load(6).push(1).op(ADD).op(IF_SETTRANS)
        c.load(8).load(6).push(2).op(ADD).op(IF_SETTRANS)
        c.push(420).load(8).op(SUB).store(8)
        c.label("next").load(6).push(1).op(ADD).store(6).goto("loop")
        c.label("end").load(7).push(5).op(ADD).store(7)
        c.load(0).op(IF_GETWIDTH).load(7).push(0).push(0).load(0).op(IF_SETSIZE)
        c.load(4).push(0).jump(BRANCH_LESS_THAN, "ret")
        c.push(0).load(7).load(4).op(IF_SETSCROLLSIZE)
        c.push(0).push(0).load(4).op(IF_SETSCROLLPOS)
        c.load(5).load(4).gosub(SCROLLBAR_SCRIPT)
        c.label("ret").ret()
        return c.encode(intArgs = 6, intLocals = 9)
    }

    /** [AllSettingsData.HOVER_TRANS_SCRIPT](target 0, marker 1, over 2): over -> trans 240, else the marker's trans. */
    fun hoverTransScript(): ByteArray {
        val c = Cs2()
        c.load(2).push(1).jump(BRANCH_NOT, "leave")
        c.push(240).load(0).op(IF_SETTRANS).ret()
        c.label("leave").load(1).op(IF_GETTRANS).load(0).op(IF_SETTRANS).ret()
        return c.encode(intArgs = 3, intLocals = 3)
    }

    /** [AllSettingsData.SET_TRANS_SCRIPT](target 0, trans 1). */
    fun setTransScript(): ByteArray = Cs2().load(1).load(0).op(IF_SETTRANS).ret().encode(intArgs = 2, intLocals = 2)

    /** [AllSettingsData.SET_COLOUR_SCRIPT](target 0, colour 1) - the OSRS cc_colour_swapper. */
    fun setColourScript(): ByteArray = Cs2().load(1).load(0).op(IF_SETCOLOUR).ret().encode(intArgs = 2, intLocals = 2)

    /**
     * [AllSettingsData.SLIDER_SCRIPT](kind 0, max 1, mousex 2, value 3, bobble 4, name 5); locals v 6, set 7. Volume sliders also write
     * their name with the percentage, as OSRS settings_master_volume_set_position: "<name> - <0..100>%". The OSRS 19-piece track
     * (settings_create_slider): the bobble moves 16..272 in the 304 px container; v = value (>= 0) | round((mousex - 24) * max / 256)
     * (mousex >= 0) | the client's current value; clamped 0..max; set when it came from the value or the mouse.
     */
    fun sliderScript(): ByteArray {
        val c = Cs2()
        c.push(0).store(7)
        c.load(3).push(0).jump(BRANCH_GREATER_OR_EQUALS, "value")
        c.load(2).push(0).jump(BRANCH_GREATER_OR_EQUALS, "mouse")
        GET.forEach { (kind, op) ->
            c.load(0).push(kind).jump(BRANCH_NOT, "get-n$kind")
            c.op(op)
            if (kind == 4) c.push(1).op(SUB)
            c.goto("got")
            c.label("get-n$kind")
        }
        c.push(0)
        c.label("got").store(6).goto("clamp")
        c.label("value").load(3).store(6).push(1).store(7).goto("clamp")
        c.label("mouse").load(2).push(24).op(SUB).load(1).op(MULTIPLY).push(128).op(ADD).push(256).op(DIVIDE).store(6).push(1).store(7)
        c.label("clamp").load(6).load(1).op(MIN).push(0).op(MAX).store(6)
        c.load(7).push(1).jump(BRANCH_NOT, "draw")
        SET.forEach { (kind, op) ->
            c.load(0).push(kind).jump(BRANCH_NOT, "set-n$kind")
            c.load(6)
            if (kind == 4) c.push(1).op(ADD)
            c.op(op).goto("draw")
            c.label("set-n$kind")
        }
        c.label("draw")
        c.load(6).push(256).op(MULTIPLY).load(1).op(DIVIDE).push(16).op(ADD).push(0).push(0).push(0).load(4).op(IF_SETPOSITION)
        VOLUME_NAMES.forEachIndexed { kind, name ->
            c.load(0).push(kind).jump(BRANCH_NOT, "name-n$kind")
            c.str("$name - ").load(6).push(100).op(MULTIPLY).load(1).op(DIVIDE).op(TOSTRING).str("%").op(JOIN_STRING, 3).load(5).op(IF_SETTEXT).ret()
            c.label("name-n$kind")
        }
        c.ret()
        return c.encode(intArgs = 6, intLocals = 8)
    }

    /** [AllSettingsData.WHEEL_BOX_SCRIPT](toggle 0, box 1, offSprite 2, onSprite 3); local on 4: scroll-wheel zoom (client 7954/7955). */
    fun wheelBoxScript(): ByteArray {
        val c = Cs2()
        c.op(WHEEL_GET).store(4)
        c.load(0).push(1).jump(BRANCH_NOT, "draw")
        c.push(1).load(4).op(SUB).store(4)
        c.load(4).op(WHEEL_SET)
        c.label("draw").load(4).push(1).jump(BRANCH_EQUALS, "on")
        c.load(2).load(1).op(IF_SETGRAPHIC).ret()
        c.label("on").load(3).load(1).op(IF_SETGRAPHIC).ret()
        return c.encode(intArgs = 4, intLocals = 5)
    }

    /** The dropdown scrollbar's x = panel width - this (16 px bar + 2 px border), right of the list (x 2, panel width - 20). */
    const val SCROLLBAR_RIGHT = 18

    /**
     * [AllSettingsData.DROPDOWN_SCRIPT](holder 0, mid 1, click 2, panel 3, close 4, settings 5, list 6, scrollbar 7, options 8); locals
     * x 9, y 10, w 11, h 12, listH 13 (OSRS setting_show_dropdown): the panel as wide as the box ([click], inside [mid] when that is
     * not -1, inside [holder]), 20 px per option up to 120 px (+4) with the list scrolling past that, under the box - or above it when
     * it would leave the view - and the close layer over the visible part of the settings column.
     */
    fun dropdownScript(): ByteArray {
        val c = Cs2()
        c.load(2).op(IF_GETX).store(9)
        // On the search page the category layers lie under each other (STACK_SCRIPT): the layer's own y counts too.
        c.load(0).op(IF_GETY).load(2).op(IF_GETY).op(ADD).push(20).op(ADD).load(0).op(IF_GETLAYER).op(IF_GETY).op(ADD).store(10)
        c.load(1).push(-1).jump(BRANCH_EQUALS, "nomid")
        c.load(9).load(1).op(IF_GETX).op(ADD).store(9)
        c.load(10).load(1).op(IF_GETY).op(ADD).store(10)
        c.label("nomid").load(2).op(IF_GETWIDTH).store(11)
        c.load(8).push(20).op(MULTIPLY).store(13)
        c.load(13).push(120).op(MIN).push(4).op(ADD).store(12)
        c.load(10).load(12).op(ADD).load(5).op(IF_GETSCROLLY).load(5).op(IF_GETHEIGHT).op(ADD).jump(BRANCH_GREATER_THAN, "above").goto("place")
        c.label("above").load(10).push(20).op(SUB).load(12).op(SUB).store(10)
        c.label("place").load(11).load(12).push(0).push(0).load(3).op(IF_SETSIZE)
        c.load(9).load(10).push(0).push(0).load(3).op(IF_SETPOSITION)
        c.push(0).load(5).op(IF_GETSCROLLY).push(0).push(0).load(4).op(IF_SETPOSITION)
        c.push(0).push(0).load(6).op(IF_SETSCROLLPOS)
        c.load(13).push(120).jump(BRANCH_GREATER_THAN, "scroll")
        c.push(0).push(0).load(6).op(IF_SETSCROLLSIZE)
        c.push(1).load(7).op(IF_SETHIDE).goto("show")
        c.label("scroll").push(0).load(13).load(6).op(IF_SETSCROLLSIZE)
        // SETTINGS-KEYBIND-DROPDOWN-1812: the scrollbar sits at the panel's right edge (OSRS setting_show_dropdown), not over the text.
        c.load(11).push(SCROLLBAR_RIGHT).op(SUB).push(2).push(0).push(0).load(7).op(IF_SETPOSITION)
        c.push(0).load(7).op(IF_SETHIDE)
        c.load(7).load(6).gosub(SCROLLBAR_SCRIPT)
        c.label("show").push(0).load(4).op(IF_SETHIDE)
        c.push(0).load(3).op(IF_SETHIDE)
        c.ret()
        return c.encode(intArgs = 9, intLocals = 14)
    }

    /** Applies the component differences between the two layouts. The existing list script positions row holders afterward. */
    private fun infoModeScript(full: List<Comp>, compact: List<Comp>): ByteArray {
        val d = AllSettingsData
        val holders = d.SLOTS.map { it.holder }.toSet()
        val c = Cs2()
        c.push(1).push(packed(d.INFO_POPUP)).op(IF_SETHIDE)
        c.load(0).push(0).jump(BRANCH_EQUALS, "full")
        fun apply(from: List<Comp>, to: List<Comp>) {
            from.zip(to).forEach { (old, new) ->
                val target = packed(new.id)
                if (old.hidden != new.hidden) c.push(if (new.hidden) 1 else 0).push(target).op(IF_SETHIDE)
                if (old.width != new.width || old.height != new.height) {
                    c.push(new.width).push(new.height).push(new.resizeX).push(new.resizeY).push(target).op(IF_SETSIZE)
                }
                if (new.id !in holders && (old.x != new.x || old.y != new.y)) {
                    c.push(new.x).push(new.y).push(0).push(0).push(target).op(IF_SETPOSITION)
                }
            }
            c.ret()
        }
        apply(full, compact)
        c.label("full")
        apply(compact, full)
        return c.encode(intArgs = 1, intLocals = 1)
    }

    /** Shows a description below the hovered row, or above it when it would run off the list. */
    private fun rowInfoScript(): ByteArray {
        val d = AllSettingsData
        val popup = packed(d.INFO_POPUP)
        val settings = packed(d.SETTINGS)
        val c = Cs2()
        c.load(4).push(0).jump(BRANCH_EQUALS, "leave")
        c.load(1).op(IF_GETHIDE).push(0).jump(BRANCH_EQUALS, "return")
        c.push(packed(d.DROPDOWN_PANEL)).op(IF_GETHIDE).push(0).jump(BRANCH_EQUALS, "return")
        // Local 5 is the row's visible y in the content layer.
        c.load(0).op(IF_GETY).load(0).op(IF_GETLAYER).op(IF_GETY).op(ADD).push(settings).op(IF_GETY).op(ADD).push(settings).op(IF_GETSCROLLY).op(SUB).store(5)
        c.load(5).load(0).op(IF_GETHEIGHT).op(ADD).push(2).op(ADD).store(6)
        c.load(6).load(2).op(ADD).push(settings).op(IF_GETY).push(settings).op(IF_GETHEIGHT).op(ADD)
            .jump(BRANCH_GREATER_THAN, "above").goto("show")
        c.label("above").load(5).load(2).op(SUB).push(2).op(SUB).push(0).op(MAX).store(6)
        c.label("show").push(96).load(6).push(0).push(0).push(popup).op(IF_SETPOSITION)
        c.push(INFO_WIDTH).load(2).push(0).push(0).push(popup).op(IF_SETSIZE)
        c.load(1).op(IF_GETTEXT).push(packed(d.INFO_TEXT)).op(IF_SETTEXT)
        c.push(0).push(popup).op(IF_SETHIDE).ret()
        c.label("leave").push(1).push(popup).op(IF_SETHIDE)
        c.load(3).push(0).jump(BRANCH_EQUALS, "return")
        c.load(0).push(1).op(ADD).load(0).push(2).op(ADD).push(0).gosub(d.HOVER_TRANS_SCRIPT)
        c.label("return").ret()
        return c.encode(intArgs = 5, intLocals = 7)
    }

    /**
     * [AllSettingsData.STACK_SCRIPT](first 0, last 1, settings 2, scrollbar 3); locals c 4, y 5: the shown category layers first..last under
     * each other from y 0 (one of them: the chosen category; more: the search page), then the scroll height, position 0 and scrollbar.
     */
    fun stackScript(): ByteArray {
        val c = Cs2()
        c.load(0).store(4).push(0).store(5)
        c.label("loop").load(4).load(1).jump(BRANCH_GREATER_THAN, "end")
        c.load(4).op(IF_GETHIDE).push(1).jump(BRANCH_EQUALS, "next")
        c.push(0).load(5).push(0).push(0).load(4).op(IF_SETPOSITION)
        c.load(5).load(4).op(IF_GETHEIGHT).op(ADD).store(5)
        c.label("next").load(4).push(1).op(ADD).store(4).goto("loop")
        c.label("end").push(0).load(5).load(2).op(IF_SETSCROLLSIZE)
        c.push(0).push(0).load(2).op(IF_SETSCROLLPOS)
        c.load(3).load(2).gosub(SCROLLBAR_SCRIPT).ret()
        return c.encode(intArgs = 4, intLocals = 6)
    }

    /** [AllSettingsData.FULLSCREEN_BOX_SCRIPT](toggle 0, box 1, offSprite 2, onSprite 3): enters / leaves full screen and draws the box. */
    fun fullscreenBoxScript(): ByteArray {
        val t = ControlsSettingsInterfaceImportTool
        val c = Cs2()
        c.load(0).push(1).jump(BRANCH_NOT, "draw")
        c.op(t.GETWINDOWMODE).push(t.FULLSCREEN_MODE).jump(BRANCH_EQUALS, "leave")
        c.push(0).push(0).op(t.FULLSCREEN_ENTER).store(4).goto("draw")
        c.label("leave").op(t.FULLSCREEN_EXIT)
        c.label("draw").op(t.GETWINDOWMODE).push(t.FULLSCREEN_MODE).jump(BRANCH_EQUALS, "on")
        c.load(2).load(1).op(IF_SETGRAPHIC).ret()
        c.label("on").load(3).load(1).op(IF_SETGRAPHIC).ret()
        return c.encode(intArgs = 4, intLocals = 5)
    }

    fun scripts(fonts: Fonts): Map<Int, ByteArray> {
        val d = AllSettingsData
        return linkedMapOf(
            d.LAYOUT_SCRIPT to layoutScript(),
            d.HOVER_TRANS_SCRIPT to hoverTransScript(),
            d.SET_TRANS_SCRIPT to setTransScript(),
            d.SET_COLOUR_SCRIPT to setColourScript(),
            d.SLIDER_SCRIPT to sliderScript(),
            d.WHEEL_BOX_SCRIPT to wheelBoxScript(),
            d.DROPDOWN_SCRIPT to dropdownScript(),
            d.INFO_MODE_SCRIPT to infoModeScript(build(fonts), build(fonts, compact = true)),
            d.ROW_INFO_SCRIPT to rowInfoScript(),
            d.STACK_SCRIPT to stackScript(),
            d.FULLSCREEN_BOX_SCRIPT to fullscreenBoxScript(),
            // the side panel's layout script learns full screen (give its journal to --replace-from-journal too)
            ControlsSettingsInterfaceImportTool.LAYOUT_SCRIPT to ControlsSettingsInterfaceImportTool.layoutScript(),
        )
    }

    fun fonts(library: CacheLibrary): Fonts {
        val f = LootKeyInterfaceImportTool.fonts(library)
        fun metrics(id: Int): Metrics {
            val data = library.data(INDEX_FONTMETRICS, id, 0) ?: error("font metrics $id missing")
            require(data[0].toInt() == 0) { "font metrics $id: unknown format ${data[0]}" }
            return Metrics(data.copyOfRange(2, 258))
        }
        return Fonts(f.p12, f.b12, metrics(f.p12), metrics(f.b12), f.p11)
    }

    const val COLLECTION_NOTIFICATION = 1296
    const val COLLECTION_FIXED_CHILD = 241
    const val COLLECTION_RESIZE_CHILD = 246
    const val COLLECTION_TITLE = 4
    const val COLLECTION_BODY = 8

    // OSRS cache 2686, notification_display (660). The parent panes supply the centre alignment.
    private fun collectionNotification(fonts: Fonts): List<Comp> = listOf(
        Comp(0, 0, 0, 0, 178, 100, -1),
        Comp(1, 0, 0, 0, 178, 100, 0),
        Comp(2, 0, 0, 0, 178, 100, 1),
        Comp(3, 0, 0, 0, 178, 100, 1),
        Comp(COLLECTION_TITLE, 4, 5, 0, 152, 20, 6, font = fonts.b12, colour = 0xff981f),
        Comp(5, 5, 0, 0, 178, 100, 2, graphic = TRADEBACKING_DARK),
        Comp(6, 0, 8, 8, 162, 20, 2),
        Comp(7, 0, 8, 28, 162, 64, 2),
        Comp(COLLECTION_BODY, 4, 5, 0, 152, 64, 7, font = fonts.p12, colour = 0xff981f, lineHeight = 12),
    )

    private fun collectionNotificationMutations(fonts: Fonts, previous: Map<String, String>): List<CacheMutation> {
        val fixed = Comp(COLLECTION_FIXED_CHILD, 0, 0, 10, 178, 100, 2, reposX = 1)
        val resized = Comp(COLLECTION_RESIZE_CHILD, 0, 0, 10, 178, 100, -1, reposX = 1)
        val components = collectionNotification(fonts).map { COLLECTION_NOTIFICATION to it } + listOf(548 to fixed, 746 to resized)
        return components.map { (id, component) ->
            CacheMutation(
                INDEX_INTERFACES, id, component.id, DeathsOfficeInterfaceImportTool.encode(component),
                "interface $id:${component.id} (Collection Log notification)",
                expectedCurrentSha1 = previous["idx${INDEX_INTERFACES}_grp${id}_file${component.id}"],
            )
        }
    }

    const val COMBAT_LEVEL_VARC = 1000
    private const val COMBAT_LEVEL_SCRIPT = 1131

    private fun preciseCombatLevelScript(current: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(current)
        // The combat tab already reruns this script when varc 1000 changes.
        // Negative values carry hundredths. Nonnegative values retain the original +level behaviour.
        val stock = script.code.first()
        if (stock.opcode == 42 && script.code.getOrNull(2)?.opcode == BRANCH_GREATER_OR_EQUALS &&
            script.code.getOrNull(10)?.string == "."
        ) return current
        require(script.code.size == 23 && script.intArgs == 1 && stock.opcode == 42 && stock.int == COMBAT_LEVEL_VARC) {
            "Unexpected combat-level CS2 $COMBAT_LEVEL_SCRIPT"
        }
        val int = ClientScriptEditor.PUSH_CONSTANT_INT
        val string = ClientScriptEditor.STRING_CONSTANT
        val loadVarc = 42
        val subtract = 4001
        val modulo = 4011
        val noPadding = ClientScriptEditor.Ins(string, string = "")
        val getFraction = ClientScriptEditor.Ins(int, 0)
        script.insert(0, listOf(
            ClientScriptEditor.Ins(loadVarc, COMBAT_LEVEL_VARC),
            ClientScriptEditor.Ins(int, 0),
            ClientScriptEditor.Ins(BRANCH_GREATER_OR_EQUALS, target = stock),
            ClientScriptEditor.Ins(string, string = "Combat Lvl: "),
            ClientScriptEditor.Ins(int, 0),
            ClientScriptEditor.Ins(loadVarc, COMBAT_LEVEL_VARC),
            ClientScriptEditor.Ins(subtract),
            ClientScriptEditor.Ins(int, 100),
            ClientScriptEditor.Ins(DIVIDE),
            ClientScriptEditor.Ins(TOSTRING),
            ClientScriptEditor.Ins(string, string = "."),
            ClientScriptEditor.Ins(int, 0),
            ClientScriptEditor.Ins(loadVarc, COMBAT_LEVEL_VARC),
            ClientScriptEditor.Ins(subtract),
            ClientScriptEditor.Ins(int, 100),
            ClientScriptEditor.Ins(modulo),
            ClientScriptEditor.Ins(int, 10),
            ClientScriptEditor.Ins(BRANCH_GREATER_OR_EQUALS, target = noPadding),
            ClientScriptEditor.Ins(string, string = "0"),
            ClientScriptEditor.Ins(ClientScriptEditor.BRANCH, target = getFraction),
            noPadding,
            getFraction,
            ClientScriptEditor.Ins(loadVarc, COMBAT_LEVEL_VARC),
            ClientScriptEditor.Ins(subtract),
            ClientScriptEditor.Ins(int, 100),
            ClientScriptEditor.Ins(modulo),
            ClientScriptEditor.Ins(TOSTRING),
            ClientScriptEditor.Ins(JOIN_STRING, 5),
            ClientScriptEditor.Ins(33, 0),
            ClientScriptEditor.Ins(IF_SETTEXT),
            ClientScriptEditor.Ins(ClientScriptEditor.RETURN),
        ))
        return script.encode()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val layoutOnly = "--layout-only" in args
        val previous = args.filter { it.startsWith("--replace-from-journal=") }
            .flatMap { it.substringAfter('=').split(',') }
            .map(LootKeyInterfaceImportTool::journalIntendedSha1s)
            .fold(emptyMap<String, String>()) { a, b -> a + b }
        val mutations = mutableListOf<CacheMutation>()
        val check = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val comps: List<Comp>
        try {
            val fonts = fonts(check)
            if (layoutOnly) {
                require(check.index(INDEX_INTERFACES).archive(INTERFACE_ID) != null) { "layout-only requires an existing All Settings interface" }
            } else {
                mutations += collectionNotificationMutations(fonts, previous)
                val source = ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE))
                try {
                    AllSettingsData.OSRS_SPRITES.forEachIndexed { i, osrs ->
                        val id = AllSettingsData.SPRITE_FIRST + i
                        val key = "idx${INDEX_SPRITES}_grp${id}_file0"
                        require(check.index(INDEX_SPRITES).archive(id) == null || key in previous) { "sprite $id already exists" }
                        val bytes = source.file(INDEX_SPRITES, osrs, 0) ?: error("OSRS sprite $osrs missing")
                        mutations += CacheMutation(INDEX_SPRITES, id, 0, bytes, "sprite osrs:$osrs -> 667:$id", expectedCurrentSha1 = previous[key])
                    }
                } finally {
                    source.close()
                }
            }
            scripts(fonts).forEach { (id, bytes) ->
                val key = "idx${INDEX_CLIENTSCRIPTS}_grp${id}_file0"
                require(check.index(INDEX_CLIENTSCRIPTS).archive(id) == null || key in previous) { "clientscript $id already exists" }
                mutations += CacheMutation(INDEX_CLIENTSCRIPTS, id, 0, bytes, "clientscript $id (all settings)", expectedCurrentSha1 = previous[key])
            }
            val combatScript = requireNotNull(check.data(INDEX_CLIENTSCRIPTS, COMBAT_LEVEL_SCRIPT, 0))
            mutations += CacheMutation(
                INDEX_CLIENTSCRIPTS, COMBAT_LEVEL_SCRIPT, 0, preciseCombatLevelScript(combatScript),
                "clientscript $COMBAT_LEVEL_SCRIPT (precise combat level)",
                expectedCurrentSha1 = CacheItemProbeTool.sha1(combatScript),
            )
            val existing = check.index(INDEX_INTERFACES).archive(INTERFACE_ID)
            require(existing == null || previous.keys.any { it.startsWith("idx${INDEX_INTERFACES}_grp${INTERFACE_ID}_") }) { "interface $INTERFACE_ID already exists" }
            val built = build(fonts)
            // Rows taken out (eigenaar 11-12 'mogen eruit'): the components past the new count stay as empty hidden layers, so the
            // transaction only replaces files (a shorter window never leaves an old row behind).
            val stale = existing?.fileIds()?.filter { it >= built.size }?.sorted() ?: emptyList()
            val pad = DeathsOfficeInterfaceImportTool.Builder(LootKeyInterfaceImportTool.Fonts(0, 0, 0, 0))
            stale.forEach { pad.layer(it, 0, 0, 0, 0, 0, hidden = true) }
            comps = built + pad.list
        } finally {
            check.close()
        }
        comps.forEach { c ->
            mutations += CacheMutation(
                INDEX_INTERFACES, INTERFACE_ID, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $INTERFACE_ID:${c.id} type=${c.type}",
                expectedCurrentSha1 = previous["idx${INDEX_INTERFACES}_grp${INTERFACE_ID}_file${c.id}"],
            )
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("ALLSETTINGS components=${comps.size} rows=${AllSettingsData.ROWS.size} rowsEnd=${AllSettingsData.ROWS_END}")
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID, its sprites and scripts")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
