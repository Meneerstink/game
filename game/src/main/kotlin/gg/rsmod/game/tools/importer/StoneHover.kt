package gg.rsmod.game.tools.importer

import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp

/**
 * The OSRS stone-button mouse-over (CLANCHAT-HOVER-1812, ALLSETTINGS-HOVER-1912). OSRS swaps the 8 frame pieces of a stone button
 * from v2_stone_button (913-920) to v2_stone_button_in (921-928) under the mouse and back when it leaves, and the backing
 * from tradebacking (297) to tradebacking_dark (897) (OSRS v2_stone_button_change_in 3243 / _out 3241; OSRS 7 Join/Setup:
 * onMouseRepeat 94 / onMouseLeave 92 set by script 1658; OSRS 116:32 settings_open the same). Ours: a stone layer built with
 * Builder.stoneButton(layer + 1, ..., 913) (+1 backing, +2..+9 the 8 pieces) gets onMouseOver / onMouseLeave running [SCRIPT],
 * which sets the 9 sprites in place.
 */
object StoneHover {
    /** Free 667 clientscript (19-12: 5468 DMM start location, 5469 account sub-tab hover, 5470.. free): (9 components, 9 sprites). */
    const val SCRIPT = 5470
    private const val IF_SETGRAPHIC = 2105

    /** OSRS v2_stone_button (out) / v2_stone_button_in first piece sprites. */
    const val STONE_OUT = 913
    const val STONE_IN = 921

    /** OSRS tradebacking / tradebacking_dark: the backing out / in. */
    const val BACKING_OUT = 297
    const val BACKING_IN = 897

    /** The pieces: the backing (+1) and the 8 frame pieces (+2..+9). */
    const val PIECES = 9

    /** The hook of stone layer [button] in [iface]: [SCRIPT] with its 9 pieces, then [backing] and the 8 frame sprites from [first] (OSRS ids). */
    fun hook(iface: Int, button: Int, first: Int, backing: Int = if (first == STONE_IN) BACKING_IN else BACKING_OUT): List<Int> =
        listOf(SCRIPT) + (0 until PIECES).map { (iface shl 16) or (button + 1 + it) } +
            DeathsOfficeInterfaceImportTool.sprite(backing) + (0 until 8).map { DeathsOfficeInterfaceImportTool.sprite(first + it) }

    /** SCRIPT(c0..c8, s0..s8): if_setgraphic(s k, c k) for the backing and the 8 stone pieces. */
    fun script(): ByteArray {
        val cs2 = ControlsSettingsInterfaceImportTool.Cs2()
        for (k in 0 until PIECES) cs2.load(PIECES + k).load(k).op(IF_SETGRAPHIC)
        return cs2.ret().encode(intArgs = 2 * PIECES, intLocals = 2 * PIECES)
    }

    /** The cache bytes of [c] in [iface]: the layers in [buttons] get their hover hooks. */
    fun encoded(c: Comp, iface: Int, buttons: Collection<Int>): ByteArray {
        val bytes = DeathsOfficeInterfaceImportTool.encode(c)
        return if (c.id in buttons) GeHistoryInterfaceImportTool.withHoverHooks(bytes, hook(iface, c.id, STONE_IN), hook(iface, c.id, STONE_OUT)) else bytes
    }
}
