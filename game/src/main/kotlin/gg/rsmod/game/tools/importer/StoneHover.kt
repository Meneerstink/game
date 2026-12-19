package gg.rsmod.game.tools.importer

import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp

/**
 * The OSRS stone-button mouse-over (CLANCHAT-HOVER-1812, ALLSETTINGS-HOVER-1912). OSRS swaps the 8 frame pieces of a stone button
 * from v2_stone_button (913-920) to v2_stone_button_in (921-928) under the mouse and back when it leaves (OSRS 7 Join/Setup:
 * onMouseRepeat 94 / onMouseLeave 92 set by script 1658; OSRS 116:32 settings_open the same). Ours: a stone layer built with
 * Builder.stoneButton(layer + 1, ..., 913) (+1 backing, +2..+9 the 8 pieces) gets onMouseOver / onMouseLeave running [SCRIPT],
 * which sets the 8 sprites in place.
 */
object StoneHover {
    /** Free 667 clientscript (19-12: 5468 DMM start location, 5469 account sub-tab hover, 5470.. free): (8 components, 8 sprites). */
    const val SCRIPT = 5470
    private const val IF_SETGRAPHIC = 2105

    /** OSRS v2_stone_button (out) / v2_stone_button_in first piece sprites. */
    const val STONE_OUT = 913
    const val STONE_IN = 921

    /** The hook of stone layer [button] in [iface]: [SCRIPT] with its 8 pieces and the 8 sprites from [first] (OSRS id). */
    fun hook(iface: Int, button: Int, first: Int): List<Int> =
        listOf(SCRIPT) + (0 until 8).map { (iface shl 16) or (button + 2 + it) } + (0 until 8).map { DeathsOfficeInterfaceImportTool.sprite(first + it) }

    /** SCRIPT(c0..c7, s0..s7): if_setgraphic(s k, c k) for the 8 stone pieces. */
    fun script(): ByteArray {
        val cs2 = ControlsSettingsInterfaceImportTool.Cs2()
        for (k in 0 until 8) cs2.load(8 + k).load(k).op(IF_SETGRAPHIC)
        return cs2.ret().encode(intArgs = 16, intLocals = 16)
    }

    /** The cache bytes of [c] in [iface]: the layers in [buttons] get their hover hooks. */
    fun encoded(c: Comp, iface: Int, buttons: Collection<Int>): ByteArray {
        val bytes = DeathsOfficeInterfaceImportTool.encode(c)
        return if (c.id in buttons) GeHistoryInterfaceImportTool.withHoverHooks(bytes, hook(iface, c.id, STONE_IN), hook(iface, c.id, STONE_OUT)) else bytes
    }
}
