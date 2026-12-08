package gg.rsmod.game.tools.importer

import gg.rsmod.game.tools.importer.OsrsInterfacePortTool.C
import java.io.ByteArrayOutputStream

/**
 * INTERFACES-OSRS-GROOTTE (08-12): the parts of ordinary OSRS windows that OSRS builds with its own clientscripts (which the 667
 * client cannot run), rebuilt as STATIC components after the ported ones - the same way OsrsInterfacePortTool rebuilds
 * [proc,steelborder]. The server fills texts/items (IF_SETTEXT / IF_SETOBJECT) and shows/hides; ids are appended, so OSRS
 * component N stays N. Source for every number: Joshua-F/osrs-dumps (import-source/donors/github-2811/Joshua-F_osrs-dumps/script).
 *
 * 125 farming_tools (Tool Leprechaun store) - [clientscript,farming_tools_main_init] 1055:
 *  - per tool layer 8..19 (108x60) [proc,farming_tools_main_recreate] 2749: [proc,v2_stone_button_out_filled] 208 (tradebacking_light
 *    + 9-slice), a p11 name text (0,3 centre/top, size 0/16 minus/abs, centre/top), a p11 count text (10,0 centre/bottom, size 10/0
 *    minus/minus, left/centre) and a 36x32 object graphic (10,20 right/top, outline 1, shadow 0x333333) -> 4 new components per tool:
 *    frame first, then name, count, item = [toolChildren].
 *  - quantity_selection 3: steelborder2,0 (0,-10 centre/top, 0/20 minus/abs, tiling) + "Withdrawal / Storage<br>Quantity" (p12
 *    0xff981f, 20,5 rel_left/centre, 140x36).
 *  - quantity buttons 4 "1" / 5 "5" / 6 "X" / 7 "All" ([proc,storage_main_create_quantitybutton] 2004): options_button_off (835, grey
 *    9-slice) always, options_button_on (836, red 9-slice) in a hidden layer the server shows for the selected one, text p12 0xff981f;
 *    op 1 "Default quantity: <col=ff9040>n</col>".
 * 126 farming_tools_side - [proc,farming_tools_side_recreate] 2751 per layer 1..12 (95x43): same frame, name (0,2 centre/top, 10/16
 *    minus/abs), count (10,3 centre/centre, 5/20 minus/minus, left/centre), item (5,1 right/bottom).
 * Ops (OSRS sets them per refresh, [proc,farming_tools_main_update] 1060 / side_update 1062): static defaults here, the server
 *    re-sets op 1..4 with [SETOPS_SCRIPT] when the quantity changes (667 IF_SETOP = 2300, ScriptRunner CC_IF_SETOP). Examine = op 10.
 * NOT rebuilt (REPORT): the mouse-over swap to v2_stone_button_in (onMouseRepeat/onMouseLeave), cc_settrans_temporarily on op.
 */
object OsrsUiWindowsPort {
    /** Table key ("script" row in data/cfg/osrsui/interfaces.tsv) of [setOpsScript]. */
    const val SETOPS_SOURCE = 125001

    const val TRADEBACKING_LIGHT = 1040
    val STONE_OUT = intArrayOf(929, 930, 931, 932, 933, 934, 935, 936)
    const val STEELBORDER2_0 = 314
    /** miscgraphics_buttontile nw, nc, ne, cw, cc, ce, sw, sc, se (graphic.sym 1141-1149 grey, 1150-1158 red). */
    val BUTTON_GREY = (1141..1149).toList()
    val BUTTON_RED = (1150..1158).toList()

    /** OSRS main tool layers in order; multi = stores more than one (ops Remove-1/5/X/All), else op "Remove". */
    val MAIN_TOOLS = (8..19).toList()
    val SIDE_TOOLS = (1..12).toList()
    /** Quantity button component -> label ([proc,storage_create_quantitybuttons]: 4 = 1, 5 = 5, 6 = X, 7 = All). */
    val QUANTITY = linkedMapOf(4 to "1", 5 to "5", 6 to "X", 7 to "All")

    /** [clientscript,reportabuse_init] 5084 rule list (a normal world: without the two Deadman Tournament rules). */
    val RULES = listOf(
        "Macroing or use of bots", "Seriously offensive language", "Advertising websites", "Scamming", "Breaking real-world laws",
        "Real-life threats", "Real-world trading", "Offensive display name", "Buying/selling accounts and services",
        "Asking for or providing contact information", "Solicitation", "Encouraging rule breaking", "Player-run Games of Chance",
        "Exploiting a bug", "Disruptive behaviour", "Staff impersonation", "Deathmatching", "PvP Cheating",
    )

    fun append(group: Int, list: MutableList<C>, sprites: MutableSet<Int>, extras: MutableList<String>, reports: MutableList<String>,
               font: (Int) -> Int) {
        var next = list.maxOf { it.id } + 1
        fun add(c: C): Int { list += c; return c.id }
        fun frame(p: Int, w: Int, h: Int) {
            fun s(x: Int, y: Int, sw: Int, sh: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int) {
                sprites += sprite
                add(C(next++, 5, x, y, sw, sh, p, wm, hm, xm, ym, false, sprite = sprite, tiling = true))
            }
            s(0, 0, 2, 2, 1, 1, 1, 1, TRADEBACKING_LIGHT)
            s(0, 0, 9, 9, 0, 0, 0, 0, STONE_OUT[0]); s(w - 9, 0, 9, 9, 0, 0, 0, 0, STONE_OUT[1])
            s(0, h - 9, 9, 9, 0, 0, 0, 0, STONE_OUT[2]); s(w - 9, h - 9, 9, 9, 0, 0, 0, 0, STONE_OUT[3])
            s(0, 9, 9, h - 18, 0, 0, 0, 0, STONE_OUT[4]); s(9, 0, w - 18, 9, 0, 0, 0, 0, STONE_OUT[5])
            s(w - 9, 9, 9, h - 18, 0, 0, 0, 0, STONE_OUT[6]); s(9, h - 9, w - 18, 9, 0, 0, 0, 0, STONE_OUT[7])
        }
        fun withOps(id: Int, ops: List<String>, opBase: String = "") {
            val index = list.indexOfFirst { it.id == id }
            val o = list[index]
            list[index] = C(o.id, o.type, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, o.hidden, o.scrollW, o.scrollH,
                o.noClickThrough, ops = ops, opBase = opBase)
        }
        fun ops(verb: String, multi: Boolean) =
            (if (multi) listOf("$verb-1", "$verb-5", "$verb-X", "$verb-All") else listOf(verb, "", "", "")) + List(5) { "" } + "Examine"
        when (group) {
            125 -> {
                val first = next
                for (t in MAIN_TOOLS) {
                    withOps(t, ops("Remove", t >= 14))
                    frame(t, 108, 60)
                    add(C(next++, 4, 0, 3, 0, 16, t, 1, 0, 1, 0, false, font = font(494), alignX = 1, alignY = 0, shadow = true, colour = 0xbb0000))
                    add(C(next++, 4, 10, 0, 10, 0, t, 1, 1, 1, 2, false, font = font(494), alignX = 0, alignY = 1, shadow = true, colour = 0xbb0000))
                    add(C(next++, 5, 10, 20, 36, 32, t, 0, 0, 2, 0, false, outline = 1, graphicShadow = 0x333333))
                }
                extras += "tools (2749) components=$first..${next - 1} (per OSRS layer 8+k: 9 frame, name, count, item = 12 each from $first + 12k)"
                val header = next
                sprites += STEELBORDER2_0
                add(C(next++, 5, 0, -10, 0, 20, 3, 1, 0, 1, 0, false, sprite = STEELBORDER2_0, tiling = true))
                add(C(next++, 4, 20, 5, 140, 36, 3, 0, 0, 3, 1, false, font = font(495), text = "Withdrawal / Storage<br>Quantity", alignX = 1,
                    alignY = 1, shadow = true, colour = 0xff981f))
                val buttons = next
                for ((b, label) in QUANTITY) {
                    withOps(b, listOf("Default quantity: <col=ff9040>$label</col>"))
                    for ((layerHidden, tiles) in listOf(false to BUTTON_GREY, true to BUTTON_RED)) {
                        val layer = add(C(next++, 0, 0, 0, 0, 0, b, 1, 1, 1, 1, layerHidden))
                        val pos = listOf(
                            intArrayOf(0, 0, 6, 6, 0, 0, 0, 0), intArrayOf(6, 0, 12, 6, 1, 0, 0, 0), intArrayOf(0, 0, 6, 6, 0, 0, 2, 0),
                            intArrayOf(0, 6, 6, 12, 0, 1, 0, 0), intArrayOf(6, 6, 12, 12, 1, 1, 0, 0), intArrayOf(0, 6, 6, 12, 0, 1, 2, 0),
                            intArrayOf(0, 0, 6, 6, 0, 0, 0, 2), intArrayOf(6, 0, 12, 6, 1, 0, 0, 2), intArrayOf(0, 0, 6, 6, 0, 0, 2, 2))
                        tiles.forEachIndexed { k, sprite ->
                            val q = pos[k]
                            sprites += sprite
                            add(C(next++, 5, q[0], q[1], q[2], q[3], layer, q[4], q[5], q[6], q[7], false, sprite = sprite, tiling = k % 2 == 1 || k == 4))
                        }
                    }
                    add(C(next++, 4, 0, 0, 0, 0, b, 1, 1, 1, 1, false, font = font(495), text = label, alignX = 1, alignY = 1, shadow = true,
                        colour = 0xff981f))
                }
                extras += "quantity header components=$header..${buttons - 1} | quantity buttons components=$buttons..${next - 1} " +
                    "(per button 4+k: off layer, 9 grey, on layer (hidden), 9 red, text = 21 each from $buttons + 21k; on layer = $buttons + 21k + 10)"
                reports += "125 stone buttons: mouse-over swap to v2_stone_button_in (2749 onMouseRepeat) not rebuilt"
            }
            211 -> {
                // [proc,poh_menagerie_drawlist] 641 / [proc,poh_menagerie_drawpet] 642: pet i of the list 211:7 (258 wide) at
                // ((258 - 6*36)/5 + 36 = 44) * (i % 6), 40 * (i / 6), 36x32, outline 1, shadow 0x333333, op 1 "Take", op 10 "Examine".
                // 72 slots (our pet house holds 72), hidden; the server sets the objects (IF_SETOBJECT + opbase) and shows them.
                val first = next
                for (i in 0 until 72) add(C(next++, 5, 44 * (i % 6), 40 * (i / 6), 36, 32, 7, 0, 0, 0, 0, true,
                    ops = listOf("Take") + List(8) { "" } + "Examine", outline = 1, graphicShadow = 0x333333))
                list.first { it.id == 7 }.scrollH = 12 * 40
                list.first { it.id == 8 }.scrollbarFor = 7
                // [clientscript,poh_menagerie_initroaming] 643 in 211:9 (280x20, op "Toggle"): radio 17x17 at (0, 3) - radio_buttons,1 (8379)
                // when %poh_menagerie_closed = 1, else ,2 (8380); "Allow pets to roam" p12 0xff981f left/centre at (22, 3) 258x17.
                val radio = next
                sprites += 8379; sprites += 8380
                add(C(next++, 5, 0, 3, 17, 17, 9, 0, 0, 0, 0, false, sprite = 8380))
                add(C(next++, 5, 0, 3, 17, 17, 9, 0, 0, 0, 0, true, sprite = 8379))
                add(C(next++, 4, 22, 3, 258, 17, 9, 0, 0, 0, 0, false, font = font(495), text = "Allow pets to roam", alignX = 0, alignY = 1,
                    colour = 0xff981f))
                extras += "pet slots (641/642) components=$first..${radio - 1} (pet i = $first + i) | roaming radio open=$radio closed=${radio + 1} " +
                    "text=${radio + 2} | scrollbar 8 -> list 7 (scrollHeight 480)"
                reports += "211 roaming text: hover colour swap to white not rebuilt; list scroll size fixed at 12 rows (OSRS: content height)"
            }
            875 -> {
                // [clientscript,reportabuse_init] 5084 (OSRS 'Report' in the chatbox, 519x142 parchment 1017).
                fun replace(id: Int, f: (C) -> C) { val i = list.indexOfFirst { it.id == id }; list[i] = f(list[i]) }
                fun text(id: Int, t: String) = replace(id) { o -> C(o.id, 4, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode,
                    o.hidden, font = o.font, text = t, lineHeight = o.lineHeight, alignX = o.alignX, alignY = o.alignY, shadow = o.shadow, colour = o.colour) }
                // [proc,reportabuse_hint_set](0), [proc,reportabuse_name_set] with an empty name.
                text(3, "This form is for reporting players who are breaking the game's rules.<br>Using it sends us a snapshot of the last " +
                    "minute of activity.<br>Enter the name of the offending player, then click <col=7f0000>Next</col>.")
                text(4, "<col=0000ff>|</col>")
                text(7, "<col=6f6f6f>Recent chat from the named player will be shown here.</col>")
                // [proc,beige_stone_button_init] / beige_stone_button_draw 5109 / beige_stone_button_out 2045: tradebacking_beige 1545 +
                // v2_stone_button_out,8..15 (1554-1561) + p12 0x403020 centred text (size minus 2); op 1 = the label.
                val beige = next
                for ((b, label) in listOf(5 to "Next", 6 to "Illegal / harmful content", 14 to "Check Name", 22 to "Illegal / harmful content")) {
                    withOps(b, listOf(label))
                    fun s(x: Int, y: Int, sw: Int, sh: Int, wm: Int, hm: Int, xm: Int, ym: Int, sprite: Int) {
                        sprites += sprite
                        add(C(next++, 5, x, y, sw, sh, b, wm, hm, xm, ym, false, sprite = sprite, tiling = true))
                    }
                    s(0, 0, 2, 2, 1, 1, 1, 1, 1545)
                    s(0, 0, 9, 9, 0, 0, 0, 0, 1554); s(0, 0, 9, 9, 0, 0, 2, 0, 1555)
                    s(0, 0, 9, 9, 0, 0, 0, 2, 1556); s(0, 0, 9, 9, 0, 0, 2, 2, 1557)
                    s(0, 0, 9, 18, 0, 1, 0, 1, 1558); s(0, 0, 18, 9, 1, 0, 1, 0, 1559)
                    s(0, 0, 9, 18, 0, 1, 2, 1, 1560); s(0, 0, 18, 9, 1, 0, 1, 2, 1561)
                    add(C(next++, 4, 0, 0, 2, 2, b, 1, 1, 1, 1, false, font = font(495), text = label, alignX = 1, alignY = 1, colour = 0x403020))
                }
                // [proc,reportabuse_toggle_set] 5098 for 10 'Mute player' (moderators only, hidden) and 11 'Add player to Ignore list':
                // a white rect (trans 255), radio_buttons,6 (on, 8384) / ,5 (off, 8383) 17x17 trans 50 left/centre - both, the server
                // hides one - and the label (p12 0x403020, size minus 22, right/centre); op 1 "Change".
                val toggles = next
                for ((t, label) in listOf(10 to "Mute player", 11 to "Add player to Ignore list")) {
                    withOps(t, listOf("Change"), "<col=ff9040>$label</col>")
                    sprites += 8384; sprites += 8383
                    add(C(next++, 3, 0, 0, 0, 0, t, 1, 1, 1, 1, false, colour = 0xffffff, filled = true, opacity = 255))
                    add(C(next++, 5, 0, 0, 17, 17, t, 0, 0, 0, 1, false, sprite = 8384, opacity = 50))
                    add(C(next++, 5, 0, 0, 17, 17, t, 0, 0, 0, 1, true, sprite = 8383, opacity = 50))
                    add(C(next++, 4, 0, 0, 22, 0, t, 1, 1, 2, 1, false, font = font(495), text = label, alignX = 0, alignY = 1, colour = 0x403020))
                }
                // [proc,reportabuse_rule_init] 5103: rule r in 875:19, 19 high: a white filled rect (trans 240 even / 255 odd) with op 1
                // "Report for" + opbase the rule, the key (1-9, then enum_1401 A-I) 20 wide left p12 0x605040 and the rule right p12 0x302010.
                val rules = next
                RULES.forEachIndexed { r, rule ->
                    add(C(next++, 3, 0, r * 19, 0, 19, 19, 1, 0, 1, 0, false, colour = 0xffffff, filled = true, opacity = if (r % 2 == 0) 240 else 255,
                        ops = listOf("Report for"), opBase = "<col=ff9040>$rule</col>"))
                    add(C(next++, 4, 0, r * 19, 20, 19, 19, 0, 0, 0, 0, false, font = font(495), text = if (r < 9) "${r + 1}" else "${'A' + (r - 9)}",
                        alignX = 1, alignY = 1, colour = 0x605040))
                    add(C(next++, 4, 0, r * 19, 20, 19, 19, 1, 0, 2, 0, false, font = font(495), text = rule, alignX = 1, alignY = 1, colour = 0x302010))
                }
                list.first { it.id == 19 }.scrollH = RULES.size * 19
                list.first { it.id == 20 }.scrollbarFor = 19
                // [clientscript,reportabuse_closebutton] 5086: close_buttons,6 (541), op Close.
                sprites += 541
                replace(23) { o -> C(o.id, 5, o.x, o.y, o.w, o.h, o.parent, o.wMode, o.hMode, o.xMode, o.yMode, o.hidden, sprite = 541, ops = listOf("Close")) }
                extras += "beige buttons components=$beige..${toggles - 1} (next 5, illegal1 6, back 14, illegal2 22: 10 each) | toggles=$toggles..${rules - 1} " +
                    "(mute 10, ignore 11: rect, on, off, text = 4 each) | rules=$rules..${next - 1} (rule r: rect $rules + 3r, key, text; ${RULES.size} rules)"
                reports += "875 name typing (onKey 5088), recent chat (onChatTransmit) and button/rule hover not rebuilt - the server asks the name and fills it"
            }
            126 -> {
                val first = next
                for (t in SIDE_TOOLS) {
                    withOps(t, ops("Store", t >= 7))
                    frame(t, 95, 43)
                    add(C(next++, 4, 0, 2, 10, 16, t, 1, 0, 1, 0, false, font = font(494), alignX = 1, alignY = 0, shadow = true, colour = 0xbb0000))
                    add(C(next++, 4, 10, 3, 5, 20, t, 1, 1, 1, 1, false, font = font(494), alignX = 0, alignY = 1, shadow = true, colour = 0xbb0000))
                    add(C(next++, 5, 5, 1, 36, 32, t, 0, 0, 2, 2, false, outline = 1, graphicShadow = 0x333333))
                }
                extras += "side tools (2751) components=$first..${next - 1} (per OSRS layer 1+k: 9 frame, name, count, item = 12 each from $first + 12k)"
                reports += "126 stone buttons: mouse-over swap to v2_stone_button_in (2751 onMouseRepeat) not rebuilt"
            }
        }
    }

    /** [SETOPS_SOURCE] (int component, string op1, string op2, string op3, string op4): IF_SETOP 1..4 (an empty op is not shown). */
    fun setOpsScript(): ByteArray {
        val out = ByteArrayOutputStream()
        fun u16(v: Int) { out.write(v ushr 8 and 0xFF); out.write(v and 0xFF) }
        fun i32(v: Int) { u16(v ushr 16); u16(v and 0xFFFF) }
        val pushConstantInt = 0; val ret = 21; val pushIntLocal = 33; val pushStringLocal = 35; val ifSetOp = 2300
        out.write(0) // no name
        val ops = ArrayList<Pair<Int, Int>>()
        for (k in 1..4) {
            ops += pushStringLocal to (k - 1); ops += pushConstantInt to k; ops += pushIntLocal to 0; ops += ifSetOp to 0
        }
        ops += ret to 0
        for ((opcode, operand) in ops) {
            u16(opcode)
            if (opcode >= 150 || opcode == ret) out.write(operand and 0xFF) else i32(operand)
        }
        i32(ops.size)
        u16(1); u16(4); u16(0) // int / string / long locals
        u16(1); u16(4); u16(0) // int / string / long args
        out.write(0) // switch tables
        u16(1)
        return out.toByteArray()
    }
}
