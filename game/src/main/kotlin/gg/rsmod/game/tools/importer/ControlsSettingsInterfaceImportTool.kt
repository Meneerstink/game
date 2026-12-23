package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * CONTROLS-SETTINGS (owner 2026-11-28/29, design v3) + SETTINGS-OSRS-ALLSETTINGS (owner 2026-12-11 'stap voor stap nemen we alles over
 * ... grootte interfaces ui als je muis erop houdt hovert sortering alles', klikvraag: precies OSRS): the OSRS settings side panel
 * (OSRS 116 `settings_side`, osrs-dumps settings_side.if3 + scripts settings_side_*) as the 667 Settings tab, a revision-667 if3
 * interface of 190x261 (the size of the old tab 261):
 *
 *  - three OSRS tabs at the top (settings_tab / audio_tab / display_tab, 60 wide at x 2 / centre / right): each built from the
 *    `tabs_tall` pieces (20x26 left, middle, right = left mirrored) over a backing (tabs_tall 12/13, trans 200); the shown tab has
 *    tabs_tall 8/9 and no backing, the others 10/11 + backing; mouse over a not-shown tab = the lighter backing 14/15 (OSRS proc
 *    settings_side_tab_highlight, only for a not-shown tab: the hover layer lives inside the backing, which the shown tab hides).
 *    Icons: acc_man_icons,7 (gear) 22x22, options_icons_small,6 (speaker) 17x18, acc_man_icons,14 (monitor) 22x22. The dark line
 *    under the tabs (OSRS script2597) runs left and right of the shown tab. The SERVER switches tabs (ControlsSettings.showTab):
 *    Controls / Audio / Display content in the same panel, header "Controls Settings" / "Audio Settings" / "Display Settings";
 *  - Controls: "PK Skull Prevention", "Player 'Attack' options:" / "NPC 'Attack' options:" dropdowns, Accept Aid / Run / House
 *    Options / Key Bindings (OSRS has Bond Pouch there; no bonds here);
 *  - Audio (OSRS 116 audio): Master / Music / Sound Effects / Area Sounds rows - mute icon (op Mute / Unmute, stop_outlined when 0)
 *    and a slider (settings_slider track + bobble); a click or drag on the slider sets the volume CLIENT-side like OSRS
 *    ([SLIDER_SCRIPT]); Master is the client's RspsMasterVolume;
 *  - Display (OSRS 116 display): Brightness slider (667 brightness 1..4), Zoom slider (camera zoom) with the mouse icon that switches
 *    scroll-wheel zoom (op Disable / Enable), "Game client layout:" dropdown (Fixed / Resizable - Classic layout);
 *  - "All Settings" (OSRS 116:32 settings_open, 140x30 at the bottom, every tab): opens the All Settings window
 *    (AllSettingsInterfaceImportTool, OSRS 134 settings).
 *
 * The dropdown lists are hidden layers drawn last so they cover the rows below; the server shows and hides them.
 * The tool also appends a "Back" button to 261 ([BACK], top right) - kept for the old tab.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool [--apply] [--replace-from-journal=<tx>]
 * [--sprites-from-journal=<tx>]` with the servers stopped.
 */
object ControlsSettingsInterfaceImportTool {
    const val INTERFACE_ID = 1258
    const val INDEX_INTERFACES = 3
    const val INDEX_CLIENTSCRIPTS = 12

    private const val TYPE_TEXT = 4
    private const val TYPE_GRAPHIC = 5

    const val WIDTH = 190
    const val HEIGHT = 261
    private const val ORANGE = 0xFF981F
    private const val WHITE = 0xFFFFFF
    private const val BOX_FILL = 0x2E281D
    private const val BOX_LINE = 0x544834
    private const val TAB_LINE = 0x28251E // OSRS script2597, fixed mode

    /** 667 sprites already in the cache (old tab 261 and the run orb 750). */
    const val STONE = 761
    const val STONE_ON = 762 // 29-11 CONTROLS-OVERLAP: 4584 was the 667 profanity-filter button (bubble + red no-sign), not a red stone
    const val ICON_ACCEPT_AID = 665
    const val ICON_HOUSE = 676 // 29-11: 667 House Options icon of tab 261:13 (7909 = the green adventurer icon)
    const val ICON_RUN = 1199

    private fun kb(osrsId: Int) = KeybindingInterfaceImportTool.sprite(osrsId)

    val ICON_KEYS get() = kb(1161)

    /**
     * 29-11 (testclient + OSRS-foto eigenaar): OSRS script 5523 settings_side_skull_prevention_toggle uses radio_buttons,5 (off, red
     * cross) / radio_buttons,6 (on, green tick) = OSRS sprites 8383 / 8384. This tool imports them itself: 667 id = [SPRITE_FIRST] + index.
     */
    const val INDEX_SPRITES = 8
    const val SPRITE_FIRST = 9288
    val OSRS_SPRITES = intArrayOf(8383, 8384)
    const val CHECK_OFF = SPRITE_FIRST
    const val CHECK_ON = SPRITE_FIRST + 1

    /**
     * SETTINGS-OSRS-ALLSETTINGS 11-12: the OSRS side-panel sprites (osrs-dumps graphic.sym), imported as-is; 667 id = [PANEL_SPRITE_FIRST]
     * + index (first free sprite group after the cache's 9923, counted 11-12).
     */
    const val PANEL_SPRITE_FIRST = 9924
    val PANEL_OSRS_SPRITES =
        intArrayOf(
            6325, 6326, // 0-1 tabs_tall,8/9 (shown tab: side, middle)
            6327, 6328, // 2-3 tabs_tall,10/11 (other tab)
            6329, 6330, // 4-5 tabs_tall,12/13 (backing)
            6331, 6332, // 6-7 tabs_tall,14/15 (backing under the mouse)
            2410, 911, 2932, // 8-10 acc_man_icons,7 / options_icons_small,6 / acc_man_icons,14 (tab icons)
            2852, 2853, 2854, 2857, 2860, 2861, 2862, // 11-17 settings_slider,0/1/2/5/8/9/10
            1661, 660, 661, 673, // 18-21 options_icons,58/1/2/14 (master, music, sound effects, area sounds)
            659, 1162, // 22-23 options_icons,0/33 (brightness, mouse zoom)
            7426, 1201, // 24-25 stop_outlined, slider_bobble
        )

    fun panelSprite(osrsId: Int): Int {
        val index = PANEL_OSRS_SPRITES.indexOf(osrsId)
        require(index >= 0) { "OSRS sprite $osrsId is not part of the panel import" }
        return PANEL_SPRITE_FIRST + index
    }

    private val TAB_SHOWN_SIDE get() = panelSprite(6325)
    private val TAB_SHOWN_MIDDLE get() = panelSprite(6326)
    private val TAB_SIDE get() = panelSprite(6327)
    private val TAB_MIDDLE get() = panelSprite(6328)
    private val SLIDER_BOBBLE get() = panelSprite(2860)
    private val STOP get() = panelSprite(7426)

    /** settings_slider track: nine 16px pieces (OSRS 116 zoom1..zoom9: 0, 1, 9, 10, 2, 9, 10, 2, 5). */
    private val TRACK get() = listOf(2852, 2853, 2861, 2862, 2854, 2861, 2862, 2854, 2857).map(::panelSprite)

    // ---- clientscripts (first free after 5450, counted 11-12) ----
    /** (kind, max, mousex, value, bobble, stop, icon): set (value >= 0, else from the mouse if mousex >= 0) or read a slider, draw it. */
    const val SLIDER_SCRIPT = 5451

    /** (kind, max, bobble, stop, icon): the mute icon - mute (remember the volume) or unmute (back to it), then [SLIDER_SCRIPT]. */
    const val MUTE_SCRIPT = 5452

    /** (toggle, stop, icon): the Display tab's mouse icon - scroll-wheel zoom on/off (toggle 1) or just draw it (toggle 0). */
    const val WHEEL_SCRIPT = 5453

    /** (mode, text): SETWINDOWMODE(mode) when mode > 0, then the layout dropdown's text from GETWINDOWMODE. */
    const val LAYOUT_SCRIPT = 5454

    /** (a, b, trans): IF_SETTRANS on two components - the OSRS mute-icon hover (cc_settrans 100 / 0). */
    const val TRANS_SCRIPT = 5455
    val SCRIPTS get() = listOf(SLIDER_SCRIPT, MUTE_SCRIPT, WHEEL_SCRIPT, LAYOUT_SCRIPT, TRANS_SCRIPT)

    /** Slider kinds: what [SLIDER_SCRIPT] reads and sets (client ClientScriptOpCode / RspsMasterVolume). */
    const val KIND_MASTER = 0
    const val KIND_MUSIC = 1
    const val KIND_SOUND = 2
    const val KIND_AREA = 3
    const val KIND_BRIGHTNESS = 4
    const val KIND_ZOOM = 5

    // ---- components ----
    /**
     * A tab: +0 layer (op), +1 backing layer (hidden for the shown tab), +2..+4 backing pieces, +5 hover layer (hidden), +6..+8 hover
     * pieces, +9..+11 tab pieces (server: shown / other sprites), +12 icon, +13 empty text (the hover script's colour target),
     * +14 / +15 the dark line left / right of the tab (root children, shown for the shown tab).
     */
    const val TAB_FIRST = 1
    const val TAB_STRIDE = 16
    const val TAB_BACKING = 1
    const val TAB_HOVER = 5
    const val TAB_PIECES = 9
    const val TAB_LINE_LEFT = 14
    const val TAB_LINE_RIGHT = 15
    val TAB_OPS = listOf("Controls", "Audio", "Display")
    val TAB_HEADERS = listOf("Controls Settings", "Audio Settings", "Display Settings")
    val TAB_X = listOf(2, 65, 128)

    fun tab(i: Int) = TAB_FIRST + i * TAB_STRIDE

    fun tabShownSprites(shown: Boolean) = if (shown) listOf(TAB_SHOWN_SIDE, TAB_SHOWN_MIDDLE, TAB_SHOWN_SIDE) else listOf(TAB_SIDE, TAB_MIDDLE, TAB_SIDE)

    val HEADER = tab(3)
    val BOX_BACK = HEADER + 1
    val BOX_OUTER = HEADER + 2
    val BOX_INNER = HEADER + 3

    /** The Controls content (hidden on the other tabs). */
    val MAIN = HEADER + 4

    /** Skull row: +0 layer (op), +1 label, +2 checkbox. */
    val SKULL = MAIN + 1
    val SKULL_CHECK get() = SKULL + 2

    /** Dropdown row: +0 label, +1 box layer (op Select), +2 fill, +3 outline, +4 value text, +5 arrow. */
    val PLAYER_ROW = SKULL + 3
    val NPC_ROW = PLAYER_ROW + 6
    const val ROW_BOX = 1
    const val ROW_VALUE = 4

    /** Button: +0 layer (op), +1 stone, +2 red stone (on, hidden), +3 icon, +4 text (run energy). */
    val BUTTON_FIRST = NPC_ROW + 6
    const val BUTTON_STRIDE = 5
    val BUTTON_OPS = listOf("Toggle Accept Aid", "Toggle Run", "View House Options", "Key Bindings")

    fun button(i: Int) = BUTTON_FIRST + i * BUTTON_STRIDE

    const val BUTTON_ON = 2
    const val BUTTON_TEXT = 4
    val ACCEPT_AID get() = button(0)
    val RUN get() = button(1)
    val HOUSE get() = button(2)
    val KEYS get() = button(3)

    /** All Settings (OSRS 116:32): +0 layer (op), +1..+9 stone pieces, +10 label. Every tab. */
    val ALL_SETTINGS = button(4)

    /** ALLSETTINGS-HOVER-1912 (owner 19-12 'de all settings knop moet ook hoveren'): OSRS 116:32 gets the stone mouse-over ([StoneHover]). */
    fun encoded(c: Comp, interfaceId: Int = INTERFACE_ID): ByteArray =
        if (interfaceId == INTERFACE_ID) StoneHover.encoded(c, INTERFACE_ID, listOf(ALL_SETTINGS)) else DeathsOfficeInterfaceImportTool.encode(c)

    /** Dropdown list: +0 layer (hidden), +1 fill, +2 outline, then per option +0 layer (op Select) +1 text. */
    val PLAYER_LIST = ALL_SETTINGS + 11
    val NPC_LIST get() = PLAYER_LIST + LIST_SIZE
    const val OPTION_H = 16
    val OPTIONS = listOf("Depends on combat levels", "Always right-click", "Left-click where available", "Hidden")
    val LIST_SIZE get() = 3 + OPTIONS.size * 2

    fun option(list: Int, i: Int) = list + 3 + i * 2

    /**
     * Audio content: +0 layer (hidden), then four slider rows of [SLIDER_STRIDE]: +0 holder, +1 icon layer (op Mute), +2 icon,
     * +3 stop (muted), +4 track layer, +5..+13 track pieces, +14 bobble container (click / drag), +15 bobble.
     */
    val AUDIO get() = NPC_LIST + LIST_SIZE
    const val SLIDER_STRIDE = 16
    const val SLIDER_ICON = 1
    const val SLIDER_STOP = 3
    const val SLIDER_CONTAINER = 14
    const val SLIDER_BOBBLE_OFFSET = 15
    val AUDIO_ROWS = listOf(KIND_MASTER, KIND_MUSIC, KIND_SOUND, KIND_AREA)
    val AUDIO_NAMES = listOf("Master Volume", "Music Volume", "Sound Effects Volume", "Area Sounds Volume")
    val AUDIO_MAX = listOf(100, 255, 127, 127)

    fun audioRow(i: Int) = AUDIO + 1 + i * SLIDER_STRIDE

    /**
     * Display content: +0 layer (hidden), brightness row ([SLIDER_STRIDE], no mute op), zoom row ([SLIDER_STRIDE]: the icon layer is
     * the mouse-wheel switch), layout row (+0 label, +1 box layer (op Select), +2 fill, +3 outline, +4 value text, +5 arrow), layout list.
     */
    val DISPLAY get() = audioRow(AUDIO_ROWS.size)
    val BRIGHTNESS get() = DISPLAY + 1
    val ZOOM get() = BRIGHTNESS + SLIDER_STRIDE
    val LAYOUT_ROW get() = ZOOM + SLIDER_STRIDE
    val LAYOUT_OPTIONS = listOf("Fixed - Classic layout", "Resizable - Classic layout")
    val LAYOUT_LIST get() = LAYOUT_ROW + 6

    fun layoutOption(i: Int) = LAYOUT_LIST + 3 + i * 2

    /** Steelbox left, right, then corners top-left / top-right / bottom-left / bottom-right (after the Display list). */
    val STEEL_FIRST get() = LAYOUT_LIST + 3 + LAYOUT_OPTIONS.size * 2
    val COUNT get() = STEEL_FIRST + 6

    // 667 sprite ids (= OSRS ids, same pixels): tradebacking, steelborder2,0 / miscgraphics,3 (top / bottom), miscgraphics,2 /
    // steelborder2,1 (left / right), steelborder,0-3 (corners)
    private const val STEEL_FILL = 297
    private const val STEEL_TOP = 314
    private const val STEEL_BOTTOM = 173
    private const val STEEL_LEFT = 172
    private const val STEEL_RIGHT = 315
    private val STEEL_CORNERS = listOf(310, 311, 312, 313)

    // layout
    const val BOX_X = 3
    const val BOX_Y = 49 // OSRS 116 middle: 184x176, 36 above the bottom
    const val BOX_W = 184
    const val BOX_H = 176
    const val ROW_X = 9
    const val ROW_W = 172

    /** OSRS 116 main / audio / display: the box minus 6 on every side. */
    const val CONTENT_X = BOX_X + 6
    const val CONTENT_Y = BOX_Y + 6
    const val CONTENT_W = BOX_W - 12
    const val CONTENT_H = BOX_H - 12

    // 10-12: the three rows spread evenly between the box top (+6) and the button row (mock v5 B)
    const val SKULL_Y = 64
    const val PLAYER_Y = 92
    const val NPC_Y = 134
    const val DROP_H = 20

    /** OSRS 116: a 168-wide row of four 40px buttons 2 apart, centred in the box, 10 above its bottom edge. */
    const val BUTTON_Y = 175
    const val BUTTON_X = 12
    const val BUTTON_STEP = 42
    const val LIST_H = 4 * OPTION_H + 4
    internal const val ALL_SETTINGS_Y = 228

    /** Open below the selector if there is room above All Settings, otherwise above the selector. */
    fun listY(rowY: Int): Int {
        val selectorTop = rowY + 17
        val selectorBottom = selectorTop + DROP_H
        return if (selectorBottom + LIST_H <= ALL_SETTINGS_Y) selectorBottom else selectorTop - LIST_H
    }

    // ---- the Back button appended to the 667 tab 261 (components 0..25 exist: 0..22 cache, 23..25 KeybindingInterfaceImportTool) ----
    const val OLD_TAB = 261
    const val BACK = 26
    const val BACK_LABEL = 27

    private fun packed(component: Int) = (INTERFACE_ID shl 16) or component

    private fun hover(component: Int): Pair<List<Int>, List<Int>> =
        listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, component, WHITE) to listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, component, ORANGE)

    private fun Builder.dropdownRow(base: Int, y: Int, label: String, value: String, parent: Int, onLoad: List<Int> = emptyList()) {
        val f = fonts
        text(base, ROW_X, y, ROW_W, 16, parent, f.p12, label, alignX = 0)
        val box = base + ROW_BOX
        val (over, leave) = hover(packed(base + ROW_VALUE))
        add(Comp(box, 0, ROW_X, y + 17, ROW_W, DROP_H, parent, ops = listOf("Select"), opBase = label.removeSuffix(":"), onMouseOver = over, onMouseLeave = leave))
        rect(base + 2, 1, 1, ROW_W - 2, DROP_H - 2, box, BOX_FILL, filled = true)
        rect(base + 3, 0, 0, ROW_W, DROP_H, box, BOX_LINE)
        // 29-11 CONTROLS-OVERLAP (owner photo): p12 ran into the arrow - smaller font, centred between the left edge and the arrow (OSRS)
        add(Comp(base + ROW_VALUE, TYPE_TEXT, 2, 0, ROW_W - 22, DROP_H, box, font = f.p11, text = value, colour = ORANGE, onLoad = onLoad))
        add(Comp(base + 5, TYPE_GRAPHIC, ROW_W - 18, 2, 16, 16, box, graphic = kb(316), vflip = true))
    }

    private fun Builder.list(base: Int, y: Int, label: String, options: List<String>, parent: Int, firstOption: (Int) -> Int) {
        val h = options.size * OPTION_H + 4
        layer(base, ROW_X, y, ROW_W, h, parent, hidden = true)
        rect(base + 1, 0, 0, ROW_W, h, base, BOX_FILL, filled = true)
        rect(base + 2, 0, 0, ROW_W, h, base, BOX_LINE)
        options.forEachIndexed { i, name ->
            val o = firstOption(i)
            val (over, leave) = hover(packed(o + 1))
            add(Comp(o, 0, 2, 2 + i * OPTION_H, ROW_W - 4, OPTION_H, base, ops = listOf("Select"), opBase = "$label: $name", onMouseOver = over, onMouseLeave = leave))
            text(o + 1, 4, 0, ROW_W - 8, OPTION_H, o, fonts.p12, name, alignX = 0)
        }
    }

    /**
     * A slider row (OSRS 116 master_holder etc.): a 36-wide icon column and the settings_slider track (144 wide, right-aligned,
     * vertically centred) with the bobble (16x16) in a 112-wide container 16 from the right. A click or drag on the container runs
     * [SLIDER_SCRIPT] with the mouse x; its onLoad draws the current value.
     */
    private fun Builder.slider(base: Int, y: Int, h: Int, parent: Int, kind: Int, max: Int, iconSprite: Int, iconOps: List<String>, mute: Boolean, bobbleSprite: Int) {
        layer(base, 0, y, CONTENT_W, h, parent)
        val icon = base + SLIDER_ICON
        val stop = base + SLIDER_STOP
        val container = base + SLIDER_CONTAINER
        val bobble = base + SLIDER_BOBBLE_OFFSET
        // the zoom row's stop icon is the scroll-wheel switch ([WHEEL_SCRIPT]), not "volume 0"
        val stopArg = if (mute) packed(stop) else -1
        val iconArg = if (mute) packed(icon) else -1
        val iconHook =
            when {
                mute -> listOf(MUTE_SCRIPT, kind, max, packed(bobble), packed(stop), packed(icon))
                kind == KIND_ZOOM -> listOf(WHEEL_SCRIPT, 1, packed(stop), packed(icon))
                else -> emptyList()
            }
        add(
            Comp(
                icon, 0, 0, 0, 36, h, base, ops = iconOps,
                onMouseOver = if (iconHook.isEmpty()) emptyList() else listOf(TRANS_SCRIPT, packed(base + 2), packed(stop), 100),
                onMouseLeave = if (iconHook.isEmpty()) emptyList() else listOf(TRANS_SCRIPT, packed(base + 2), packed(stop), 0),
                onClick = iconHook,
                onLoad = if (kind == KIND_ZOOM) listOf(WHEEL_SCRIPT, 0, packed(stop), packed(icon)) else emptyList(),
            ),
        )
        graphic(base + 2, 2, (h - 32) / 2, 32, 32, icon, iconSprite)
        add(Comp(stop, TYPE_GRAPHIC, 1, (h - 34) / 2, 34, 34, icon, hidden = true, graphic = STOP))
        val trackY = (h - 16) / 2
        layer(base + 4, CONTENT_W - 144, trackY, 144, 16, base)
        TRACK.forEachIndexed { i, sprite -> graphic(base + 5 + i, i * 16, 0, 16, 16, base + 4, sprite) }
        val mouse = listOf(SLIDER_SCRIPT, kind, max, DeathsOfficeInterfaceImportTool.EVENT_MOUSE_X, -1, packed(bobble), stopArg, iconArg)
        add(
            Comp(
                container, 0, CONTENT_W - 16 - 112, trackY, 112, 16, base,
                onLoad = listOf(SLIDER_SCRIPT, kind, max, -1, -1, packed(bobble), stopArg, iconArg),
                onClick = mouse, onClickRepeat = mouse,
            ),
        )
        graphic(bobble, 48, 0, 16, 16, container, bobbleSprite)
    }

    fun build(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.layer(0, 0, 0, WIDTH, HEIGHT, -1)
        val icons = listOf(Triple(panelSprite(2410), 22, 22), Triple(panelSprite(911), 17, 18), Triple(panelSprite(2932), 22, 22))
        TAB_OPS.forEachIndexed { i, op ->
            val t = tab(i)
            val shown = i == 0
            b.add(
                Comp(
                    t, 0, TAB_X[i], 0, 60, 30, 0, ops = listOf(op),
                    onMouseOver = listOf(QuestGuideInterfaceImportTool.HOVER_SCRIPT, packed(t + TAB_HOVER), 0, packed(t + 13), 0),
                    onMouseLeave = listOf(QuestGuideInterfaceImportTool.HOVER_SCRIPT, packed(t + TAB_HOVER), 1, packed(t + 13), 0),
                ),
            )
            b.layer(t + TAB_BACKING, 0, 0, 60, 30, t, hidden = shown)
            listOf(panelSprite(6329), panelSprite(6330), panelSprite(6329)).forEachIndexed { p, s ->
                b.add(Comp(t + 2 + p, TYPE_GRAPHIC, p * 20, 3, 20, 26, t + TAB_BACKING, graphic = s, transparency = 200, hflip = p == 2))
            }
            b.layer(t + TAB_HOVER, 0, 0, 60, 30, t + TAB_BACKING, hidden = true)
            listOf(panelSprite(6331), panelSprite(6332), panelSprite(6331)).forEachIndexed { p, s ->
                b.add(Comp(t + 6 + p, TYPE_GRAPHIC, p * 20, 3, 20, 26, t + TAB_HOVER, graphic = s, transparency = 200, hflip = p == 2))
            }
            tabShownSprites(shown).forEachIndexed { p, s ->
                b.add(Comp(t + TAB_PIECES + p, TYPE_GRAPHIC, p * 20, 3, 20, 26, t, graphic = s, hflip = p == 2))
            }
            val (sprite, w, h) = icons[i]
            // OSRS: tab_icon_1 3 above the bottom, tab_icon_2 / 3 centred
            b.graphic(t + 12, (60 - w) / 2, if (i == 0) 30 - 3 - h else (30 - h) / 2, w, h, t, sprite)
            b.text(t + 13, 0, 0, 0, 0, t, fonts.p11, "")
            b.rect(t + TAB_LINE_LEFT, 0, 28, TAB_X[i], 1, 0, TAB_LINE, filled = true, hidden = !shown)
            b.rect(t + TAB_LINE_RIGHT, TAB_X[i] + 60, 28, WIDTH - TAB_X[i] - 60, 1, 0, TAB_LINE, filled = true, hidden = !shown)
        }
        b.text(HEADER, 0, 30, WIDTH, 19, 0, fonts.b12, TAB_HEADERS[0])
        // SETTINGS-OSRS-ALLSETTINGS/12 (grafische controle naast OSRS): OSRS 116 middle onload = [proc,steelbox] - tradebacking fill
        // (minus 2) + steelborder corners 25x30 + steelborder2 / miscgraphics edges (36 canvas, -15 outside, size minus 60 / 50).
        // The 667 cache has these sprites at the same ids, pixel for pixel equal to OSRS (checked 11-12).
        b.graphic(BOX_BACK, BOX_X + 1, BOX_Y + 1, BOX_W - 2, BOX_H - 2, 0, STEEL_FILL, tiling = true)
        b.graphic(BOX_OUTER, BOX_X + 25, BOX_Y - 15, BOX_W - 50, 36, 0, STEEL_TOP, tiling = true)
        b.graphic(BOX_INNER, BOX_X + 25, BOX_Y + BOX_H - 36 + 15, BOX_W - 50, 36, 0, STEEL_BOTTOM, tiling = true)
        // Controls content: a full-size layer, so the rows keep their panel coordinates
        b.layer(MAIN, 0, 0, WIDTH, HEIGHT, 0)
        b.layer(SKULL, ROW_X, SKULL_Y, ROW_W, 24, MAIN, ops = listOf("Toggle skull prevention"))
        // 29-11 (eigenaar 'zet de groene vinkje aan de linkerkant net zoals osrs'): OSRS 116:5 = checkbox left, label right after it
        b.text(SKULL + 1, 21, 0, ROW_W - 21, 24, SKULL, fonts.p12, "PK Skull Prevention", alignX = 0)
        b.graphic(SKULL_CHECK, 0, 3, 17, 17, SKULL, CHECK_OFF)
        b.dropdownRow(PLAYER_ROW, PLAYER_Y, "Player 'Attack' options:", OPTIONS[0], MAIN)
        b.dropdownRow(NPC_ROW, NPC_Y, "NPC 'Attack' options:", OPTIONS[0], MAIN)
        BUTTON_OPS.forEachIndexed { i, op ->
            val base = button(i)
            b.layer(base, BUTTON_X + i * BUTTON_STEP, BUTTON_Y, 40, 40, MAIN, ops = listOf(op))
            b.graphic(base + 1, 0, 0, 40, 40, base, STONE)
            b.graphic(base + BUTTON_ON, 0, 0, 40, 40, base, STONE_ON)
            when (i) {
                1 -> b.graphic(base + 3, 10, 4, 20, 20, base, ICON_RUN)
                3 -> b.graphic(base + 3, 4, 4, 32, 32, base, ICON_KEYS)
                else -> b.graphic(base + 3, 4, 4, 32, 32, base, if (i == 0) ICON_ACCEPT_AID else ICON_HOUSE)
            }
            b.text(base + BUTTON_TEXT, 0, 23, 40, 14, base, fonts.p11, if (i == 1) "100%" else "", colour = ORANGE)
        }
        // OSRS 116:32 settings_open: 140x30, centred, 3 above the bottom, on every tab (owner 11-12: precies OSRS, Chat Setup weg).
        b.layer(ALL_SETTINGS, 25, ALL_SETTINGS_Y, 140, 30, 0, ops = listOf("All Settings"))
        b.stoneButton(ALL_SETTINGS + 1, 140, 30, ALL_SETTINGS, 913)
        // OSRS settings_open label: p12 orange (RuneLite/Wiki 11-12), not bold
        b.text(ALL_SETTINGS + 10, 0, 0, 140, 30, ALL_SETTINGS, fonts.p12, "All Settings")
        b.list(PLAYER_LIST, listY(PLAYER_Y), "Player 'Attack' options", OPTIONS, MAIN) { option(PLAYER_LIST, it) }
        b.list(NPC_LIST, listY(NPC_Y), "NPC 'Attack' options", OPTIONS, MAIN) { option(NPC_LIST, it) }
        // Audio (OSRS 116 audio: holders at 0 / 42 / bottom-42 / bottom, 38 high)
        b.layer(AUDIO, CONTENT_X, CONTENT_Y, CONTENT_W, CONTENT_H, 0, hidden = true)
        val audioIcons = listOf(1661, 660, 661, 673).map(::panelSprite)
        AUDIO_ROWS.forEachIndexed { i, kind ->
            val y = listOf(0, 42, CONTENT_H - 38 - 42, CONTENT_H - 38)[i]
            b.slider(audioRow(i), y, 38, AUDIO, kind, AUDIO_MAX[i], audioIcons[i], listOf("Mute"), mute = true, bobbleSprite = SLIDER_BOBBLE)
        }
        // Display (OSRS 116 display: brightness_holder y 4 h 34, zoom y 41 h 34, display_dynamic_setting_1 y 77 h 39)
        b.layer(DISPLAY, CONTENT_X, CONTENT_Y, CONTENT_W, CONTENT_H, 0, hidden = true)
        b.slider(BRIGHTNESS, 4, 34, DISPLAY, KIND_BRIGHTNESS, 3, panelSprite(659), emptyList(), mute = false, bobbleSprite = SLIDER_BOBBLE)
        b.slider(ZOOM, 41, 34, DISPLAY, KIND_ZOOM, 100, panelSprite(1162), listOf("Disable"), mute = false, bobbleSprite = panelSprite(1201))
        b.dropdownRow(
            LAYOUT_ROW, 77, "Game client layout:", LAYOUT_OPTIONS[0], DISPLAY,
            onLoad = listOf(LAYOUT_SCRIPT, 0, packed(LAYOUT_ROW + ROW_VALUE)),
        )
        b.list(LAYOUT_LIST, 77 + 17 + DROP_H, "Game client layout", LAYOUT_OPTIONS, DISPLAY) { layoutOption(it) }
        // steelbox sides + corners (appended, so no component above moves; they only cover the 6-px border of the box)
        b.graphic(STEEL_FIRST, BOX_X - 15, BOX_Y + 30, 36, BOX_H - 60, 0, STEEL_LEFT, tiling = true)
        b.graphic(STEEL_FIRST + 1, BOX_X + BOX_W - 36 + 15, BOX_Y + 30, 36, BOX_H - 60, 0, STEEL_RIGHT, tiling = true)
        STEEL_CORNERS.forEachIndexed { i, sprite ->
            b.graphic(STEEL_FIRST + 2 + i, if (i % 2 == 0) BOX_X else BOX_X + BOX_W - 25, if (i < 2) BOX_Y else BOX_Y + BOX_H - 30, 25, 30, 0, sprite)
        }
        return b.done(COUNT)
    }

    /** The two components appended to 261: a small "Back" text button at the top right of the tab (op Back). */
    fun back(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> =
        listOf(
            Comp(BACK, 0, 150, 1, 38, 16, 0, ops = listOf("Back"), opBase = "Controls Settings"),
            Comp(BACK_LABEL, TYPE_TEXT, 0, 0, 38, 16, BACK, font = fonts.p11, text = "Back", colour = ORANGE, alignX = 1, alignY = 1),
        )

    // ---- clientscripts ----

    /**
     * A tiny assembler for 667 clientscripts (same encoding as [PohTeleportInterfaceImportTool.colourScript]): opcodes from the
     * client's ClientScriptOpCode; operands are 4 bytes, except a string for PUSH_CONSTANT_STRING (3) and 1 byte for RETURN /
     * POP_INT_DISCARD / 39 and every opcode >= 150. A branch jumps to `pc + operand + 1` (ScriptRunner: pc++ after the jump).
     */
    class Cs2 {
        private sealed class Ins {
            data class Int4(val op: Int, val v: Int) : Ins()
            data class Byte1(val op: Int, val v: Int) : Ins()
            data class Str(val v: String) : Ins()
            data class Jump(val op: Int, val label: String) : Ins()
        }

        private val code = mutableListOf<Ins>()
        private val labels = mutableMapOf<String, Int>()

        fun push(v: Int) = apply { code += Ins.Int4(0, v) }

        fun str(v: String) = apply { code += Ins.Str(v) }

        fun load(local: Int) = apply { code += Ins.Int4(33, local) }

        fun store(local: Int) = apply { code += Ins.Int4(34, local) }

        fun op(op: Int) = apply { code += if (op >= 150 || op == 21 || op == 38 || op == 39) Ins.Byte1(op, 0) else Ins.Int4(op, 0) }

        /** An instruction with an int operand (JOIN_STRING 37: the number of strings). */
        fun op(op: Int, operand: Int) = apply { code += Ins.Int4(op, operand) }

        fun gosub(script: Int) = apply { code += Ins.Int4(40, script) }

        fun jump(op: Int, label: String) = apply { code += Ins.Jump(op, label) }

        fun goto(label: String) = jump(6, label)

        fun label(name: String) = apply {
            require(name !in labels) { "label $name twice" }
            labels[name] = code.size
        }

        fun ret() = op(21)

        /** [strArgs] / [strLocals] (Drop Viewer v7): string arguments; without them the bytes are the old ones. */
        fun encode(intArgs: Int, intLocals: Int, strArgs: Int = 0, strLocals: Int = strArgs): ByteArray {
            val out = ByteArrayOutputStream()
            fun u16(v: Int) {
                out.write(v ushr 8 and 0xFF)
                out.write(v and 0xFF)
            }
            fun i32(v: Int) {
                u16(v ushr 16)
                u16(v and 0xFFFF)
            }
            out.write(0) // no name
            code.forEachIndexed { pc, ins ->
                when (ins) {
                    is Ins.Int4 -> { u16(ins.op); i32(ins.v) }
                    is Ins.Byte1 -> { u16(ins.op); out.write(ins.v) }
                    is Ins.Str -> { u16(3); out.write(ins.v.toByteArray(Charsets.ISO_8859_1)); out.write(0) }
                    is Ins.Jump -> { u16(ins.op); i32((labels[ins.label] ?: error("no label ${ins.label}")) - pc - 1) }
                }
            }
            i32(code.size)
            u16(intLocals)
            u16(strLocals)
            u16(0)
            u16(intArgs)
            u16(strArgs)
            u16(0)
            out.write(0) // switch table count
            u16(1) // switch section length (the count byte)
            return out.toByteArray()
        }
    }

    // opcodes (client ClientScriptOpCode; IF_ = CC_ + 1000, the component pushed last)
    private const val BRANCH_NOT = 7
    private const val BRANCH_EQUALS = 8
    private const val BRANCH_GREATER_THAN = 10
    private const val BRANCH_GREATER_OR_EQUALS = 32
    private const val ADD = 4000
    private const val SUB = 4001
    private const val MULTIPLY = 4002
    private const val DIVIDE = 4003
    private const val MIN = 4016
    private const val MAX = 4017
    private const val IF_SETPOSITION = 2000
    private const val IF_SETHIDE = 2003
    private const val IF_SETTRANS = 2103
    private const val IF_SETTEXT = 2112
    private const val IF_SETOP = 2300
    const val GETWINDOWMODE = 5306
    const val FULLSCREEN_ENTER = 5300
    const val FULLSCREEN_EXIT = 5301
    /** Client window mode 3 (1 fixed, 2 resizable). */
    const val FULLSCREEN_MODE = 3
    private const val SETWINDOWMODE = 5307

    /** Per kind: the opcode that pushes the current value and the one that pops a new value (brightness is 1..4 in the client). */
    private val GET = mapOf(KIND_MASTER to 7951, KIND_MUSIC to 6119, KIND_SOUND to 6118, KIND_AREA to 6120, KIND_BRIGHTNESS to 6101, KIND_ZOOM to 7953)
    private val SET = mapOf(KIND_MASTER to 7950, KIND_MUSIC to 6019, KIND_SOUND to 6018, KIND_AREA to 6020, KIND_BRIGHTNESS to 6001, KIND_ZOOM to 7952)
    private const val MEMORY_SET = 7956
    private const val MEMORY_GET = 7957

    /** Pushes the slider value of the kind in local [kindLocal] (brightness 1..4 -> 0..3). */
    private fun Cs2.getValue(kindLocal: Int, tag: String) {
        GET.forEach { (kind, op) ->
            load(kindLocal).push(kind).jump(BRANCH_NOT, "$tag-n$kind")
            op(op)
            if (kind == KIND_BRIGHTNESS) push(1).op(SUB)
            goto("$tag-end")
            label("$tag-n$kind")
        }
        push(0)
        label("$tag-end")
    }

    /**
     * [SLIDER_SCRIPT](kind 0, max 1, mousex 2, value 3, bobble 4, stop 5, icon 6); locals v 7, set 8.
     * v = value (>= 0) | round(mousex * max / 111) (mousex >= 0) | the current value; clamped to 0..max; set when it came from
     * value or the mouse; the bobble at v * 96 / max; the stop icon shown at 0; the mute icon's op "Mute" / "Unmute".
     */
    fun sliderScript(): ByteArray {
        val c = Cs2()
        c.push(0).store(8)
        c.load(3).push(0).jump(BRANCH_GREATER_OR_EQUALS, "value")
        c.load(2).push(0).jump(BRANCH_GREATER_OR_EQUALS, "mouse")
        c.getValue(0, "get")
        c.store(7).goto("clamp")
        c.label("value").load(3).store(7).push(1).store(8).goto("clamp")
        c.label("mouse").load(2).load(1).op(MULTIPLY).push(55).op(ADD).push(111).op(DIVIDE).store(7).push(1).store(8)
        c.label("clamp").load(7).load(1).op(MIN).push(0).op(MAX).store(7)
        c.load(8).push(1).jump(BRANCH_NOT, "draw")
        SET.forEach { (kind, op) ->
            c.load(0).push(kind).jump(BRANCH_NOT, "set-n$kind")
            c.load(7)
            if (kind == KIND_BRIGHTNESS) c.push(1).op(ADD)
            c.op(op).goto("draw")
            c.label("set-n$kind")
        }
        c.label("draw")
        c.load(7).push(96).op(MULTIPLY).load(1).op(DIVIDE).push(0).push(0).push(0).load(4).op(IF_SETPOSITION)
        c.load(5).push(-1).jump(BRANCH_EQUALS, "op")
        c.load(7).push(0).jump(BRANCH_GREATER_THAN, "loud")
        c.push(0).load(5).op(IF_SETHIDE).goto("op")
        c.label("loud").push(1).load(5).op(IF_SETHIDE)
        c.label("op").load(6).push(-1).jump(BRANCH_EQUALS, "end")
        c.load(7).push(0).jump(BRANCH_GREATER_THAN, "mute")
        c.str("Unmute").push(1).load(6).op(IF_SETOP).goto("end")
        c.label("mute").str("Mute").push(1).load(6).op(IF_SETOP)
        c.label("end").ret()
        return c.encode(intArgs = 7, intLocals = 9)
    }

    /** [MUTE_SCRIPT](kind 0, max 1, bobble 2, stop 3, icon 4); local v 5: OSRS settings_side_mute_icon_op. */
    fun muteScript(): ByteArray {
        val c = Cs2()
        c.getValue(0, "get")
        c.store(5)
        c.load(5).push(0).jump(BRANCH_GREATER_THAN, "mute")
        c.load(0).op(MEMORY_GET).store(5)
        c.load(5).push(0).jump(BRANCH_GREATER_THAN, "go")
        c.load(1).store(5).goto("go")
        c.label("mute").load(0).load(5).op(MEMORY_SET).push(0).store(5)
        c.label("go").load(0).load(1).push(-1).load(5).load(2).load(3).load(4).gosub(SLIDER_SCRIPT)
        c.ret()
        return c.encode(intArgs = 5, intLocals = 6)
    }

    /** [WHEEL_SCRIPT](toggle 0, stop 1, icon 2); local on 3: OSRS zoom_mouse_toggle (stop icon + op Enable while it is off). */
    fun wheelScript(): ByteArray {
        val c = Cs2()
        c.op(7955).store(3)
        c.load(0).push(1).jump(BRANCH_NOT, "draw")
        c.push(1).load(3).op(SUB).store(3)
        c.load(3).op(7954)
        c.label("draw").load(3).load(1).op(IF_SETHIDE)
        c.load(3).push(1).jump(BRANCH_EQUALS, "on")
        c.str("Enable").push(1).load(2).op(IF_SETOP).ret()
        c.label("on").str("Disable").push(1).load(2).op(IF_SETOP).ret()
        return c.encode(intArgs = 3, intLocals = 4)
    }

    /**
     * [LAYOUT_SCRIPT](mode 0, text 1): SETWINDOWMODE for mode 1 / 2, FULLSCREEN_ENTER for mode 3 (ALLSETTINGS-BUGS-2212/01; the client
     * takes the desktop size itself), then the text from GETWINDOWMODE (1 fixed, 3 fullscreen, else resizable).
     */
    fun layoutScript(): ByteArray {
        val c = Cs2()
        c.load(0).push(FULLSCREEN_MODE).jump(BRANCH_EQUALS, "enter")
        c.load(0).push(0).jump(BRANCH_GREATER_THAN, "set").goto("text")
        c.label("enter").push(0).push(0).op(FULLSCREEN_ENTER).store(2).goto("text")
        c.label("set").load(0).op(SETWINDOWMODE)
        c.label("text").op(GETWINDOWMODE).push(1).jump(BRANCH_EQUALS, "fixed")
        c.op(GETWINDOWMODE).push(FULLSCREEN_MODE).jump(BRANCH_EQUALS, "full")
        c.str(LAYOUT_OPTIONS[1]).load(1).op(IF_SETTEXT).ret()
        c.label("fixed").str(LAYOUT_OPTIONS[0]).load(1).op(IF_SETTEXT).ret()
        c.label("full").str("Fullscreen").load(1).op(IF_SETTEXT).ret()
        return c.encode(intArgs = 2, intLocals = 3)
    }

    /** [TRANS_SCRIPT](a 0, b 1, trans 2). */
    fun transScript(): ByteArray {
        val c = Cs2()
        c.load(2).load(0).op(IF_SETTRANS)
        c.load(2).load(1).op(IF_SETTRANS)
        c.ret()
        return c.encode(intArgs = 3, intLocals = 3)
    }

    fun scripts(): Map<Int, ByteArray> =
        mapOf(SLIDER_SCRIPT to sliderScript(), MUTE_SCRIPT to muteScript(), WHEEL_SCRIPT to wheelScript(), LAYOUT_SCRIPT to layoutScript(), TRANS_SCRIPT to transScript())

    /**
     * SETTINGS-OSRS-ALLSETTINGS/12: OSRS acc_man_icons,14 (2932, the Display tab's monitor) carries an alpha block that is all 0, so
     * the 667 client drew it fully transparent (empty third tab). A frame whose alpha bytes are all 0 loses its alpha flag and block:
     * palette index 0 stays transparent, every other pixel opaque - what OSRS shows. Frames with real alpha are kept as they are.
     */
    fun dropEmptyAlpha(bytes: ByteArray): ByteArray {
        val n = bytes.size
        val count = ((bytes[n - 2].toInt() and 0xFF) shl 8) or (bytes[n - 1].toInt() and 0xFF)
        val footer = n - 7 - count * 8
        fun u16(p: Int) = ((bytes[p].toInt() and 0xFF) shl 8) or (bytes[p + 1].toInt() and 0xFF)
        val palette = (bytes[footer + 4].toInt() and 0xFF) + 1
        val pixelsEnd = footer - (palette - 1) * 3
        val out = ByteArrayOutputStream()
        var p = 0
        var changed = false
        for (f in 0 until count) {
            val w = u16(footer + 5 + count * 4 + f * 2)
            val h = u16(footer + 5 + count * 6 + f * 2)
            val flags = bytes[p].toInt() and 0xFF
            val size = w * h
            val hasAlpha = flags and 2 != 0
            val emptyAlpha = hasAlpha && (0 until size).all { bytes[p + 1 + size + it].toInt() == 0 }
            out.write(if (emptyAlpha) flags and 2.inv() else flags)
            out.write(bytes, p + 1, size)
            if (hasAlpha && !emptyAlpha) out.write(bytes, p + 1 + size, size)
            changed = changed || emptyAlpha
            p += 1 + size + if (hasAlpha) size else 0
        }
        require(p == pixelsEnd) { "sprite layout: pixels end at $p, palette starts at $pixelsEnd" }
        if (!changed) return bytes
        out.write(bytes, pixelsEnd, n - pixelsEnd)
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val previous = args.filter { it.startsWith("--replace-from-journal=") || it.startsWith("--sprites-from-journal=") }
            .flatMap { it.substringAfter('=').split(',') }
            .map(LootKeyInterfaceImportTool::journalIntendedSha1s)
            .fold(emptyMap<String, String>()) { a, b -> a + b }
        val fonts: LootKeyInterfaceImportTool.Fonts
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            fonts = LootKeyInterfaceImportTool.fonts(library)
            val old = library.index(INDEX_INTERFACES).archive(OLD_TAB)?.fileIds()?.maxOrNull() ?: -1
            require(old + 1 == BACK || "idx${INDEX_INTERFACES}_grp${OLD_TAB}_file$BACK" in previous) { "261 ends at component $old, the tool appends from $BACK - fix the constants" }
        } finally {
            library.close()
        }
        val mutations = mutableListOf<CacheMutation>()
        val check = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val source = ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE))
        try {
            listOf(SPRITE_FIRST to OSRS_SPRITES, PANEL_SPRITE_FIRST to PANEL_OSRS_SPRITES).forEach { (first, osrsIds) ->
                osrsIds.forEachIndexed { i, osrs ->
                    val key = "idx${INDEX_SPRITES}_grp${first + i}_file0"
                    require(check.index(INDEX_SPRITES).archive(first + i) == null || key in previous) { "sprite ${first + i} already exists" }
                    val bytes = dropEmptyAlpha(source.file(INDEX_SPRITES, osrs, 0) ?: error("OSRS sprite $osrs missing"))
                    mutations += CacheMutation(INDEX_SPRITES, first + i, 0, bytes, "sprite osrs:$osrs -> 667:${first + i}", expectedCurrentSha1 = previous[key])
                }
            }
            scripts().forEach { (id, bytes) ->
                val key = "idx${INDEX_CLIENTSCRIPTS}_grp${id}_file0"
                require(check.index(INDEX_CLIENTSCRIPTS).archive(id) == null || key in previous) { "clientscript $id already exists" }
                mutations += CacheMutation(INDEX_CLIENTSCRIPTS, id, 0, bytes, "clientscript $id (settings side panel)", expectedCurrentSha1 = previous[key])
            }
            val existing = check.index(INDEX_INTERFACES).archive(INTERFACE_ID)?.fileIds()?.toSet() ?: emptySet()
            val built = build(fonts)
            // components the old panel had past the new count would stay behind: the panel only grows (checked here)
            require(existing.all { it < built.size }) { "1258 has components past the new count ${built.size}" }
        } finally {
            check.close()
            source.close()
        }
        listOf(INTERFACE_ID to build(fonts), OLD_TAB to back(fonts)).forEach { (interfaceId, comps) ->
            comps.forEach { c ->
                mutations +=
                    CacheMutation(
                        INDEX_INTERFACES, interfaceId, c.id, encoded(c, interfaceId), "interface $interfaceId:${c.id} type=${c.type}",
                        expectedCurrentSha1 = previous["idx${INDEX_INTERFACES}_grp${interfaceId}_file${c.id}"],
                    )
            }
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID, its sprites and scripts, and the Back button of $OLD_TAB")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
