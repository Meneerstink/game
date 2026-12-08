package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.api.ext.OPBASE_SCRIPT
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentItem
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces

/**
 * INTERFACES-OSRS-GROOTTE/06: the OSRS Collection Box (ge_collect 402, 460x247, OsrsUiWindowsPort 402) in place of the 667 box
 * 109 when the cache has the port (data/cfg/osrsui/interfaces.tsv). Eight OSRS slot panels; our GE has [GrandExchangeService.SLOTS]
 * (6) boxes, panels 7-8 stay empty. Payouts go through [GrandExchangeInterface.collect] / [GrandExchangeInterface.collectAll], the
 * same escrow-safe route as the old box.
 */
object GrandExchangeCollectBox {
    val iface: Int? get() = OsrsUiInterfaces.of(402)
    private val setOpsScript: Int? get() = OsrsUiInterfaces.script(OsrsUiWindowsPort.SETOPS_SOURCE)
    private val barScript: Int? get() = OsrsUiInterfaces.script(OsrsUiWindowsPort.BAR_SOURCE)
    val ported: Boolean get() = iface != null && setOpsScript != null && barScript != null

    /** OsrsUiWindowsPort 402: steelborder 14..25, then [OsrsUiWindowsPort.COLLECT_PER_SLOT] per slot panel, then the two buttons. */
    const val SLOT_FIRST = 26
    const val PANELS = 8
    const val BAR_WIDTH = 38 // w - 62 of a 100-wide panel
    const val COLLECT_INV = 3
    const val COLLECT_BANK = 4
    /** INTERFACES-OSRS-GROOTTE/40: the steelborder close of 402:2 (14..25, close last). */
    const val CLOSE = 25
    val BUTTON_TEXT_INV = SLOT_FIRST + PANELS * OsrsUiWindowsPort.COLLECT_PER_SLOT + 1
    val BUTTON_TEXT_BANK = BUTTON_TEXT_INV + 2

    private fun base(slot: Int) = SLOT_FIRST + OsrsUiWindowsPort.COLLECT_PER_SLOT * slot
    fun itemComponent(slot: Int, index: Int) = base(slot) + 3 + index
    private fun bar(slot: Int) = base(slot) + 15
    private fun buyIcon(slot: Int) = base(slot) + 19
    private fun sellIcon(slot: Int) = base(slot) + 20
    private fun model(slot: Int) = base(slot) + 22

    /** (slot, index) of an item component, or null. */
    fun itemAt(component: Int): Pair<Int, Int>? {
        val rel = component - SLOT_FIRST
        if (rel < 0) return null
        val slot = rel / OsrsUiWindowsPort.COLLECT_PER_SLOT
        val index = rel % OsrsUiWindowsPort.COLLECT_PER_SLOT - 3
        return if (slot < GrandExchangeService.SLOTS && index in 0..1) slot to index else null
    }

    /**
     * The collect parts shown left to right (0 = the item stock, 1 = the coins, [GrandExchangeInterface.collectItems]): OSRS draws the
     * offer's collect inventory from its first slot, so a finished sell offer shows its coins on the left, not an empty left box.
     * A click on display position k collects part `parts[k]`.
     */
    fun parts(items: gg.rsmod.game.model.container.ItemContainer): List<Int> = (0..1).filter { items[it] != null }

    val itemComponents: List<Int> get() = (0 until GrandExchangeService.SLOTS).flatMap { listOf(itemComponent(it, 0), itemComponent(it, 1)) }

    /**
     * [proc,ge_status_drawbar] 812 as (width, colour): a finished offer fills the bar, green when everything traded and red when
     * it was aborted part-way; an active offer is orange, interpolate(0, done, 0, total, width).
     */
    fun barOf(offer: GrandExchangeOffer): Pair<Int, Int> {
        val total = offer.totalQuantity.coerceAtLeast(1)
        val done = offer.quantityFilled.coerceAtMost(total)
        if (offer.status != OfferStatus.ACTIVE) return BAR_WIDTH to if (done < total) 0x8f0000 else 0x005f00
        return (done.toLong() * BAR_WIDTH / total).toInt() to 0xd88020
    }

    /** [proc,ge_collect_drawitem] 792: ops 1..4 of a collect item - notes first for a stack, the item first for one. */
    fun opsOf(def: ItemDef?, amount: Int): List<String> {
        val noteable = def != null && !def.noted && !def.stackable && def.noteLinkId > 0
        return when {
            !noteable -> listOf("", "Collect", "Bank", "")
            amount == 1 -> listOf("Collect-item", "Collect-note", "Bank", "")
            else -> listOf("Collect-notes", "Collect-items", "Bank", "")
        }
    }

    fun isOpen(player: Player): Boolean = iface?.let { player.interfaces.isVisible(it) } == true

    fun open(player: Player, service: GrandExchangeService) {
        val id = iface ?: return
        player.openInterface(id, InterfaceDestination.MAIN_SCREEN)
        val events = 0x2 or 0x4 or 0x8 or 0x400 // op 1-3 + op 10
        for (slot in 0 until GrandExchangeService.SLOTS) {
            for (index in 0..1) player.setInterfaceEvents(id, itemComponent(slot, index), -1..-1, events)
        }
        player.setInterfaceEvents(id, COLLECT_INV, -1..-1, 0x2)
        player.setInterfaceEvents(id, COLLECT_BANK, -1..-1, 0x2)
        player.setInterfaceEvents(id, CLOSE, -1..-1, 0x2)
        for (slot in 0 until GrandExchangeService.SLOTS) draw(player, service, slot)
        drawButtons(player, service)
    }

    /** One slot panel: its offer's two collect items, the status bar, the buy/sell icon and the item model; empty without an offer. */
    fun draw(player: Player, service: GrandExchangeService, slot: Int) {
        val id = iface ?: return
        if (slot !in 0 until GrandExchangeService.SLOTS) return
        val offer = service.offerInSlot(GrandExchangeInterface.username(player), slot)
        val items = GrandExchangeInterface.collectItems(player.world.definitions, offer)
        val shown = parts(items)
        for (index in 0..1) {
            val c = itemComponent(slot, index)
            val item = shown.getOrNull(index)?.let { items[it] }
            player.setComponentHidden(id, c, item == null)
            if (item == null) continue
            val def = player.world.definitions.getNullable(ItemDef::class.java, item.id)
            player.setComponentItem(id, c, item.id, item.amount)
            val ops = opsOf(def, item.amount)
            setOpsScript?.let { player.runClientScript(it, (id shl 16) or c, ops[0], ops[1], ops[2], ops[3]) }
            player.runClientScript(OPBASE_SCRIPT, (id shl 16) or c, "<col=ff9040>${def?.name ?: ""}</col>")
        }
        player.setComponentHidden(id, bar(slot), offer == null)
        player.setComponentHidden(id, buyIcon(slot), offer == null || offer.type != OfferType.BUY)
        player.setComponentHidden(id, sellIcon(slot), offer == null || offer.type != OfferType.SELL)
        player.setComponentHidden(id, model(slot), offer == null)
        if (offer == null) return
        val (width, colour) = barOf(offer)
        barScript?.let { player.runClientScript(it, (id shl 16) or bar(slot), width, colour) }
        player.setComponentItem(id, model(slot), offer.itemId, 1)
    }

    /** [proc,ge_collect_all_draw] 707: orange text when any box owes something, grey otherwise. */
    fun drawButtons(player: Player, service: GrandExchangeService) {
        val id = iface ?: return
        val any = (0 until GrandExchangeService.SLOTS).any { slot ->
            service.offerInSlot(GrandExchangeInterface.username(player), slot)?.let { it.collectableItems > 0 || it.collectableCoins > 0 } == true
        }
        val col = if (any) "ff981f" else "7f7f7f"
        player.setComponentText(id, BUTTON_TEXT_INV, "<col=$col>Inventory</col>")
        player.setComponentText(id, BUTTON_TEXT_BANK, "<col=$col>Bank</col>")
    }
}
