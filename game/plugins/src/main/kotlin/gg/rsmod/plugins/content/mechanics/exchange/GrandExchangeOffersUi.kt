package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.OsrsGeOffersPort as Layout
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces
import java.util.Locale

/** Renders the ported GE pages from the same offer book used by the legacy interface. */
object GrandExchangeOffersUi {
    val main: Int? get() = OsrsUiInterfaces.of(Layout.MAIN_GROUP)
    val side: Int? get() = OsrsUiInterfaces.of(Layout.SIDE_GROUP)
    private val opsScript get() = OsrsUiInterfaces.script(OsrsUiWindowsPort.SETOPS_SOURCE)
    private val barScript get() = OsrsUiInterfaces.script(OsrsUiWindowsPort.BAR_SOURCE)

    fun isOpen(player: Player) = main?.let(player.interfaces::isVisible) == true

    fun open(player: Player): Boolean {
        val id = main ?: return false
        val inv = side ?: return false
        val ops = opsScript ?: return false
        val bar = barScript ?: return false
        val cache = player.world.filestore
        val ready = runCatching {
            cache.index(3).archive(id)?.fileIds()?.size == Layout.COMPONENT_COUNT &&
                cache.index(3).archive(inv)?.fileIds()?.size == 2 &&
                cache.data(12, ops, 0) != null && cache.data(12, bar, 0) != null
        }.getOrDefault(false)
        if (!ready) return false
        player.openInterface(id, InterfaceDestination.MAIN_SCREEN)
        for (c in listOf(Layout.HISTORY, Layout.CLOSE, Layout.BACK, Layout.CONFIRM, Layout.ABORT, Layout.SETUP_CHOOSE)) {
            player.setInterfaceEvents(id, c, -1..-1, 0x2)
        }
        player.setInterfaceEvents(id, Layout.COLLECT_ALL, -1..-1, 0x6)
        for (c in Layout.QUANTITY_MINUS..Layout.PRICE_PLUS_5) {
            player.setInterfaceEvents(id, c, -1..-1, 0x2)
        }
        repeat(Layout.SLOTS) { slot ->
            player.setInterfaceEvents(id, Layout.slotBuy(slot), -1..-1, 0x2)
            player.setInterfaceEvents(id, Layout.slotSell(slot), -1..-1, 0x2)
        }
        repeat(2) { index -> player.setInterfaceEvents(id, Layout.DETAIL_COLLECT_FIRST + index, -1..-1, 0x40e) }
        return true
    }

    private fun pages(player: Player, index: Boolean, setup: Boolean, title: String = "Grand Exchange") {
        val id = main ?: return
        player.setComponentText(id, Layout.TITLE, title)
        player.setComponentHidden(id, Layout.INDEX, !index)
        player.setComponentHidden(id, Layout.HISTORY, !index)
        if (!index) player.setComponentHidden(id, Layout.COLLECT_ALL, true)
        player.setComponentHidden(id, Layout.BACK, index)
        player.setComponentHidden(id, Layout.SETUP, !setup)
        player.setComponentHidden(id, Layout.DETAILS, index || setup)
    }

    fun drawSetup(player: Player, selection: GeSelection) {
        val id = main ?: return
        val buy = selection.type == OfferType.BUY
        pages(player, index = false, setup = true, title = if (buy) "Buy offer" else "Sell offer")
        val item = definition(player, selection.itemId)
        player.setComponentHidden(id, Layout.SETUP_CHOOSE, !buy && item == null)
        player.setInterfaceEvents(id, Layout.SETUP_CHOOSE, -1..-1, if (buy) 0x2 else 0)
        player.setComponentHidden(id, Layout.SETUP_ITEM, item == null)
        if (item != null) player.setComponentItem(id, Layout.SETUP_ITEM, item.id, 1)
        player.setComponentText(id, Layout.SETUP_NAME, item?.name ?: if (buy) "Choose an item..." else "Choose an item from your inventory.")
        player.setComponentText(id, Layout.SETUP_DESC, item?.examine.orEmpty())
        player.setComponentText(id, Layout.SETUP_GUIDE, guide(selection.guide))
        player.setComponentText(id, Layout.QUANTITY, item?.let { number(selection.quantity.toLong()) }.orEmpty())
        player.setComponentText(id, Layout.PRICE, item?.let { coins(selection.price.toLong()) }.orEmpty())
        val total = selection.quantity.toLong() * selection.price
        player.setComponentText(id, Layout.TOTAL, if (item == null) "" else "Total: ${coins(total)}")
        player.setComponentText(id, Layout.QUANTITY_LAST_LABEL, if (buy) "+1K" else "All")
        setOps(player, id, Layout.QUANTITY_LAST, listOf(if (buy) "+1K" else "All", "", "", ""))
    }

    fun refresh(player: Player, service: GrandExchangeService, slot: Int) {
        val id = main ?: return
        val user = GrandExchangeInterface.username(player)
        val offer = service.offerInSlot(user, slot)
        player.setComponentHidden(id, Layout.slotBuy(slot), offer != null)
        player.setComponentHidden(id, Layout.slotSell(slot), offer != null)
        player.setComponentHidden(id, Layout.slotEmpty(slot), offer != null)
        player.setComponentHidden(id, Layout.slotView(slot), offer == null)
        player.setInterfaceEvents(id, Layout.slotView(slot), -1..-1, if (offer?.status == OfferStatus.ACTIVE) 0x6 else 0x2)
        if (offer != null) {
            player.setComponentText(id, Layout.slotType(slot), if (offer.type == OfferType.BUY) "Buy" else "Sell")
            player.setComponentItem(id, Layout.slotItem(slot), offer.itemId, 1)
            player.setComponentText(id, Layout.slotName(slot), definition(player, offer.itemId)?.name.orEmpty())
            player.setComponentText(id, Layout.slotPrice(slot), coins(offer.pricePerItem.toLong()))
            bar(player, id, Layout.slotBar(slot), Layout.SLOT_BAR_WIDTH, offer)
        }
        val ready = service.offersFor(user).any { it.collectableItems > 0 || it.collectableCoins > 0 }
        val viewed = player.getVarp(GrandExchangeInterface.VARP_SLOT)
        val index = viewed == -1
        player.setComponentHidden(id, Layout.COLLECT_ALL, !index || !ready)
        if (player.attr[GrandExchangeInterface.SELECTION_ATTR] == null) {
            if (index) pages(player, index = true, setup = false)
            else if (viewed == slot && offer != null) drawDetails(player, service, offer)
            else if (viewed == slot) {
                player.setVarp(GrandExchangeInterface.VARP_SLOT, -1)
                pages(player, index = true, setup = false)
                player.setComponentHidden(id, Layout.COLLECT_ALL, !ready)
            }
        }
    }

    fun drawDetails(player: Player, service: GrandExchangeService, offer: GrandExchangeOffer) {
        val id = main ?: return
        pages(player, index = false, setup = false, title = if (offer.type == OfferType.BUY) "Buy offer" else "Sell offer")
        val item = definition(player, offer.itemId)
        player.setComponentText(id, Layout.DETAIL_NAME, item?.name.orEmpty())
        player.setComponentText(id, Layout.DETAIL_DESC, item?.examine.orEmpty())
        player.setComponentText(id, Layout.DETAIL_GUIDE, guide(item?.let { GrandExchangeInterface.offerGuide(service, it, offer.type) } ?: 0))
        player.setComponentItem(id, Layout.DETAIL_ITEM, offer.itemId, 1)
        player.setComponentText(id, Layout.DETAIL_STATUS,
            "${number(offer.quantityFilled.toLong())} / ${number(offer.totalQuantity.toLong())} traded at ${coins(offer.pricePerItem.toLong())}")
        player.setComponentHidden(id, Layout.ABORT, offer.status != OfferStatus.ACTIVE)
        bar(player, id, Layout.DETAIL_BAR, Layout.DETAIL_BAR_WIDTH, offer)
        val items = GrandExchangeInterface.collectItems(player.world.definitions, offer)
        val shown = GrandExchangeCollectBox.parts(items)
        repeat(2) { index ->
            val c = Layout.DETAIL_COLLECT_FIRST + index
            val part = shown.getOrNull(index)?.let { items[it] }
            player.setComponentHidden(id, c, part == null)
            if (part != null) {
                val def = definition(player, part.id)
                player.setComponentItem(id, c, part.id, part.amount)
                setOps(player, id, c, GrandExchangeCollectBox.opsOf(def, part.amount))
                player.runClientScript(OPBASE_SCRIPT, (id shl 16) or c, "<col=ff9040>${def?.name.orEmpty()}</col>")
            }
        }
    }

    private fun setOps(player: Player, id: Int, c: Int, ops: List<String>) {
        opsScript?.let { player.runClientScript(it, (id shl 16) or c, ops[0], ops[1], ops[2], ops[3]) }
    }

    private fun bar(player: Player, id: Int, c: Int, max: Int, offer: GrandExchangeOffer) {
        val (_, colour) = GrandExchangeCollectBox.barOf(offer)
        val width = if (offer.status == OfferStatus.ACTIVE) {
            (offer.quantityFilled.toLong() * max / offer.totalQuantity.coerceAtLeast(1)).toInt().coerceIn(0, max)
        } else max
        barScript?.let { player.runClientScript(it, (id shl 16) or c, width, colour) }
    }

    private fun definition(player: Player, item: Int) =
        if (item == -1) null else player.world.definitions.getNullable(ItemDef::class.java, item)

    private fun number(value: Long) = "%,d".format(Locale.ENGLISH, value)
    private fun coins(value: Long) = if (value == 1L) "1 coin" else "${number(value)} coins"
    private fun guide(value: Int) = if (value > 0) "Guide price: ${coins(value.toLong())}" else ""
}
