package gg.rsmod.plugins.content.skills.crafting.jewellery

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort as W
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces
import gg.rsmod.plugins.content.skills.crafting.MouldItems

/**
 * INTERFACES-OSRS-GROOTTE/30 (09-12): the OSRS gold jewellery window (crafting_gold 446, 492x300) instead of the 667 one (480x293).
 * Ported by OsrsInterfacePortTool 'osrsui' (component N = OSRS component N; the make buttons are OsrsUiWindowsPort's GOLD_* parts).
 * Behaviour = the OSRS clientscripts, run here because the 667 client cannot run them (Joshua-F/osrs-dumps):
 *  - [clientscript,crafting_gold_checkmould] 428: with the mould the row ('got' layer) shows, else the 'need' layer with the mould.
 *  - [clientscript,crafting_gold_checkgem] 429: gold bar + gem (gold: no gem) -> the product with op 1 "Make <col=ff9040>name</col>",
 *    else the black placeholder (black ring 1647 / necklace 1666 / amulet 1685 / bracelet 11067) and no op.
 *  - [proc,skillmain_setup] 2928: the quantity buttons 1 (>1 bar), 5 (>5), 10 (>10), X (>2), All (always) and the chosen amount
 *    (make_some, when it is none of those) stacked from the top in steps of 40; the chosen one pressed with a white text.
 *    %makexcrafting: 0 = X (asks the amount on Make), 28 = All. Clicking Make closes the window and starts crafting.
 * Zenyte jewellery (zenyte ring/necklace/amulet/bracelet) does not exist in this cache: those slots always show the black placeholder
 * (register: ZENYTE-SIERADEN). Without the port (no table row) the old 667 window is used (Player.openJewelleryCraftingInterface).
 * Keuze agent (kopje F INTERFACE): first opening = quantity 1 (OSRS varp default 0 would pre-select X).
 */
object GoldJewelleryUi {
    /** OSRS %makexcrafting (shared by the skill windows; here only this one). */
    val QUANTITY = AttributeKey<Int>(persistenceKey = "crafting_gold_makex")

    val iface: Int? get() = OsrsUiInterfaces.of(W.GOLD_GROUP)
    private val setOpsScript: Int? get() = OsrsUiInterfaces.script(W.SETOPS_SOURCE)
    val ported: Boolean get() = iface != null && setOpsScript != null

    const val BLACK_RING = 1647
    const val BLACK_NECKLACE = 1666
    const val BLACK_AMULET = 1685
    const val BLACK_BRACELET = 11067

    /** One OSRS row: title text, need/got layers, the mould model of the need layer, and the product slots in OSRS gem order. */
    class Row(val mould: MouldItems, val need: Int, val got: Int, val mouldModel: Int, val black: Int, val slots: List<Int>)

    /** Gem order of every row (OSRS 446): gold, sapphire, emerald, ruby, diamond, dragonstone, onyx, zenyte, (rings) slayer. */
    private val GEM_ORDER = listOf(
        JewelleryData.GOLD, JewelleryData.SAPPHIRE, JewelleryData.EMERALD, JewelleryData.RUBY, JewelleryData.DIAMOND,
        JewelleryData.DRAGONSTONE, JewelleryData.ONYX, null, JewelleryData.SLAYER_RING,
    )

    val ROWS = listOf(
        Row(MouldItems.RING, 3, 6, 4, BLACK_RING, listOf(8, 9, 10, 11, 12, 13, 14, 15, 16)),
        Row(MouldItems.NECKLACE, 18, 21, 19, BLACK_NECKLACE, (23..30).toList()),
        Row(MouldItems.AMULET, 32, 35, 33, BLACK_AMULET, (37..44).toList()),
        Row(MouldItems.BRACELET, 46, 51, 47, BLACK_BRACELET, listOf(50) + (52..58).toList()),
    )

    /** OSRS slot -> what it makes (null = zenyte, not in this cache). */
    val SLOTS: Map<Int, JewelleryItem?> = ROWS.flatMap { row ->
        row.slots.mapIndexed { k, slot -> slot to GEM_ORDER[k]?.products?.firstOrNull { it.mould == row.mould } }
    }.toMap()

    fun rowOf(slot: Int): Row = ROWS.first { slot in it.slots }

    /** Make button -> quantity it chooses (X = 0, All = 28); make_some (65) keeps the chosen amount. */
    val BUTTON_QUANTITY = mapOf(60 to 1, 61 to 5, 62 to 10, 63 to 0, 64 to 28)
    const val MAKE_SOME = 65

    fun canMake(p: Player, item: JewelleryItem?): Boolean {
        if (item == null || !p.inventory.contains(Items.GOLD_BAR)) return false
        val data = JewelleryData.getJewelleryDataFromItem(item) ?: return false
        return data == JewelleryData.GOLD || p.inventory.contains(data.gemRequired)
    }

    /** [proc,skillmain_setup]: the buttons shown (OSRS component, label, selected) from the top, for [bars] gold bars and quantity [q]. */
    fun buttons(bars: Int, q: Int): List<Triple<Int, String, Boolean>> {
        val max = minOf(28, bars)
        val sel = minOf(max, q)
        val out = ArrayList<Triple<Int, String, Boolean>>()
        if (max > 1) out += Triple(60, "1", sel == 1)
        if (max > 5) out += Triple(61, "5", sel == 5)
        if (max > 10) out += Triple(62, "10", sel == 10)
        if (max > 2) out += Triple(63, if (sel == 0) "?" else "X", sel == 0)
        out += Triple(64, "All", sel >= max)
        if (sel != 1 && sel != 5 && sel != 10 && sel != 0 && sel < max) out += Triple(MAKE_SOME, sel.toString(), true)
        return out
    }

    fun open(p: Player) {
        val i = iface
        if (!ported || i == null) {
            p.openJewelleryCraftingInterfaceLegacy()
            return
        }
        p.openInterface(i, InterfaceDestination.MAIN_SCREEN)
        SLOTS.keys.forEach { p.setInterfaceEvents(i, it, -1..-1, 0x2) }
        (BUTTON_QUANTITY.keys + MAKE_SOME + W.GOLD_CLOSE).forEach { p.setInterfaceEvents(i, it, -1..-1, 0x2) }
        refresh(p)
    }

    fun refresh(p: Player) {
        val i = iface ?: return
        val ops = setOpsScript ?: return
        for (row in ROWS) {
            val has = p.inventory.contains(row.mould.id)
            p.setComponentHidden(i, row.got, !has)
            p.setComponentHidden(i, row.need, has)
            p.setComponentItem(i, row.mouldModel, row.mould.id, 1)
            for (slot in row.slots) {
                val item = SLOTS[slot]
                if (canMake(p, item)) {
                    val name = p.world.definitions.get(ItemDef::class.java, item!!.resultItem).name
                    p.setComponentItem(i, slot, item.resultItem, 1)
                    p.runClientScript(ops, (i shl 16) or slot, "Make <col=ff9040>$name</col>", "", "", "")
                } else {
                    p.setComponentItem(i, slot, row.black, 1)
                    p.runClientScript(ops, (i shl 16) or slot, "", "", "", "")
                }
            }
        }
        val shown = buttons(p.inventory.getItemCount(Items.GOLD_BAR), p.attr[QUANTITY] ?: 1)
        for ((k, b) in W.GOLD_MAKE.keys.withIndex()) {
            val at = shown.indexOfFirst { it.first == b }
            p.setComponentHidden(i, b, at < 0)
            if (at < 0) continue
            val (_, label, selected) = shown[at]
            p.setComponentPosition(i, b, 0, 40 * at)
            p.setComponentHidden(i, W.goldOut(k), selected)
            p.setComponentHidden(i, W.goldIn(k), !selected)
            p.setComponentText(i, W.goldText(k), if (selected) "<col=ffffff>$label</col>" else label)
            if (b == MAKE_SOME) p.runClientScript(ops, (i shl 16) or b, "Quantity: <col=ff9040>$label</col>", "", "", "")
        }
    }

    fun button(p: Player, component: Int) {
        if (component == W.GOLD_CLOSE) {
            iface?.let { p.closeInterface(it) }
            return
        }
        BUTTON_QUANTITY[component]?.let { q ->
            p.attr[QUANTITY] = q
            refresh(p)
            return
        }
        if (component == MAKE_SOME) return
        val item = SLOTS[component] ?: return
        if (!canMake(p, item)) return
        val q = p.attr[QUANTITY] ?: 1
        iface?.let { p.closeInterface(it) }
        if (q == 0) {
            p.queue(TaskPriority.WEAK) {
                val amount = inputInt("Enter amount:")
                if (amount <= 0) return@queue
                player.attr[QUANTITY] = amount
                player.queue(TaskPriority.STRONG) { JewelleryAction.craftJewellery(this, player, item, amount) }
            }
        } else {
            p.queue(TaskPriority.STRONG) { JewelleryAction.craftJewellery(this, player, item, q) }
        }
    }
}
