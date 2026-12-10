package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.model.attr.OBJ_DIALOG_ITEM_ATTR
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.tools.importer.OsrsGeOffersPort as Layout
import gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi

/**
 * RCV-010 C3: bindings of the native 667 Grand Exchange screens; all logic lives in [GrandExchangeInterface].
 */
val GE = GrandExchangeInterface

on_login {
    GE.onLogin(player)
}

/**
 * E6: buy offers held back by a buy limit carry on once their 4-hour window has reset, for online and offline owners
 * alike (OSRS); checked once a minute ([GrandExchangeService.resumeHeldOffers]), online owners are told at once.
 */
val GE_RESUME_TIMER = gg.rsmod.game.model.timer.TimerKey()
val GE_RESUME_TICKS = 100

on_world_init {
    world.timers[GE_RESUME_TIMER] = GE_RESUME_TICKS
}

on_timer(GE_RESUME_TIMER) {
    world.getService(GrandExchangeService::class.java)?.let { service ->
        GE.announceFills(world, service, service.resumeHeldOffers())
    }
    world.timers[GE_RESUME_TIMER] = GE_RESUME_TICKS
}

/** "You must choose an item first." with GE_TRADE_ERROR (2009scape plays it for every refused GE action). */
fun chooseFirst(player: Player) {
    player.playSound(GrandExchangeSounds.TRADE_ERROR)
    player.message(GE.MSG_CHOOSE_FIRST)
}

/** GE_UP_AMOUNT / GE_DOWN_AMOUNT for a quantity or price change. */
fun amountSound(player: Player, before: Int, after: Int) {
    GrandExchangeSounds.amountChange(before, after)?.let { player.playSound(it) }
}

GE.VIEW_OFFER.forEachIndexed { slot, component ->
    on_button(GE.MAIN, component) {
        if (player.getInteractingOpcode() == GE.OPCODE_OP2) GE.abort(player, slot) else GE.viewOffer(player, slot)
    }
}
GE.MAKE_BUY.forEachIndexed { slot, component -> on_button(GE.MAIN, component) { GE.beginBuy(player, slot) } }
GE.MAKE_SELL.forEachIndexed { slot, component -> on_button(GE.MAIN, component) { GE.beginSell(player, slot) } }

val osrsMain = GrandExchangeOffersUi.main
val osrsSide = GrandExchangeOffersUi.side
val setupControls = mapOf(
    GE.DECREASE_QUANTITY to Layout.QUANTITY_MINUS,
    GE.INCREASE_QUANTITY to Layout.QUANTITY_PLUS,
    GE.ADD_1 to Layout.QUANTITY_1,
    GE.ADD_10 to Layout.QUANTITY_10,
    GE.ADD_100 to Layout.QUANTITY_100,
    GE.ADD_1000 to Layout.QUANTITY_LAST,
    GE.EDIT_QUANTITY to Layout.QUANTITY_X,
    GE.DECREASE_PRICE to Layout.PRICE_MINUS,
    GE.INCREASE_PRICE to Layout.PRICE_PLUS,
    GE.PLUS_FIVE_PERCENT to Layout.PRICE_PLUS_5,
    GE.MINUS_FIVE_PERCENT to Layout.PRICE_MINUS_5,
    GE.OFFER_GUIDE_PRICE to Layout.PRICE_GUIDE,
    GE.EDIT_PRICE to Layout.PRICE_X,
)

for (screen in listOfNotNull(GE.MAIN, osrsMain)) {
    fun component(action: Int) = if (screen == GE.MAIN) action else setupControls.getValue(action)
    listOf(GE.DECREASE_QUANTITY, GE.INCREASE_QUANTITY, GE.ADD_1, GE.ADD_10, GE.ADD_100, GE.ADD_1000).forEach { action ->
        on_button(screen, component(action)) {
            val selection = player.attr[GE.SELECTION_ATTR]?.takeIf { it.itemId != -1 } ?: run {
                chooseFirst(player)
                return@on_button
            }
            val before = selection.quantity
            selection.quantity = GE.adjustQuantity(selection, action, GE.ownedCount(player, selection.itemId))
            amountSound(player, before, selection.quantity)
            GE.sendSelection(player, selection)
        }
    }

    listOf(GE.DECREASE_PRICE, GE.INCREASE_PRICE, GE.PLUS_FIVE_PERCENT, GE.MINUS_FIVE_PERCENT, GE.OFFER_GUIDE_PRICE).forEach { action ->
        on_button(screen, component(action)) {
            val selection = player.attr[GE.SELECTION_ATTR]?.takeIf { it.itemId != -1 } ?: run {
                chooseFirst(player)
                return@on_button
            }
            val before = selection.price
            selection.price = GE.adjustPrice(selection, action)
            amountSound(player, before, selection.price)
            GE.sendSelection(player, selection)
        }
    }

    on_button(screen, component(GE.EDIT_QUANTITY)) {
        val selection = player.attr[GE.SELECTION_ATTR]?.takeIf { it.itemId != -1 } ?: run {
            chooseFirst(player)
            return@on_button
        }
        if (player.getInteractingOpcode() == GE.OPCODE_OP2) {
            // E6: "All" (OSRS) - buy all that you can afford / sell everything owned.
            val before = selection.quantity
            selection.quantity =
                GE.allQuantity(selection, player.inventory.getItemCount(Items.COINS_995), player.bank.getItemCount(Items.COINS_995), GE.ownedCount(player, selection.itemId))
            amountSound(player, before, selection.quantity)
            GE.sendSelection(player, selection)
            return@on_button
        }
        val itemId = selection.itemId
        player.queue(TaskPriority.WEAK) {
            // Void "Edit Quantity" prompts.
            val input = inputInt(if (selection.type == OfferType.SELL) "Enter the amount you wish to sell:" else "Enter the amount you wish to purchase:")
            if (player.attr[GE.SELECTION_ATTR] !== selection || selection.itemId != itemId) return@queue
            val max = if (selection.type == OfferType.SELL) GE.ownedCount(player, selection.itemId) else Int.MAX_VALUE
            val before = selection.quantity
            selection.quantity = input.coerceIn(0, max)
            amountSound(player, before, selection.quantity)
            GE.sendSelection(player, selection)
        }
    }

    on_button(screen, component(GE.EDIT_PRICE)) {
        val selection = player.attr[GE.SELECTION_ATTR]?.takeIf { it.itemId != -1 } ?: run {
            chooseFirst(player)
            return@on_button
        }
        val itemId = selection.itemId
        player.queue(TaskPriority.WEAK) {
            // Void "Edit Price" prompts.
            val input = inputInt(if (selection.type == OfferType.SELL) "Enter the price you wish to sell for:" else "Enter the price you wish to buy for:")
            if (player.attr[GE.SELECTION_ATTR] !== selection || selection.itemId != itemId) return@queue
            val before = selection.price
            selection.price = GE.clampPrice(selection, input)
            amountSound(player, before, selection.price)
            GE.sendSelection(player, selection)
        }
    }
}

on_button(GE.MAIN, GE.CONFIRM) { GE.confirm(player) }
on_button(GE.MAIN, GE.CHOOSE_ITEM) {
    if (player.attr[GE.SELECTION_ATTR]?.type == OfferType.BUY) GE.openItemSearch(player)
}
on_button(GE.MAIN, GE.ABORT) {
    val slot = player.attr[GE.SELECTION_ATTR]?.slot ?: player.getVarp(GE.VARP_SLOT)
    if (slot in 0 until GrandExchangeService.SLOTS) GE.abort(player, slot)
}
on_button(GE.MAIN, GE.BACK) { GE.back(player) }
on_button(GE.MAIN, GE.WARNING_DISMISS) { player.setComponentHidden(GE.MAIN, GE.WARNING_CONTAINER, true) }

GE.COLLECT.forEachIndexed { index, component ->
    on_button(GE.MAIN, component) {
        val slot = player.getVarp(GE.VARP_SLOT)
        if (slot in 0 until GrandExchangeService.SLOTS) {
            GE.collect(player, slot, index, op1 = player.getInteractingOpcode() == GE.OPCODE_OP1, returnToIndex = true)
        }
    }
}

GE.COLLECTION_BOX_OFFERS.forEachIndexed { slot, component ->
    on_button(GE.COLLECTION_BOX, component) {
        val index = if (player.getInteractingSlot() == 0) 0 else 1
        GE.collect(player, slot, index, op1 = player.getInteractingOpcode() == GE.OPCODE_OP1)
    }
}

fun offerInventoryItem(player: Player, allowNewOffer: Boolean) {
    val item = player.inventory[player.getInteractingSlot()] ?: return
    val selection = player.attr[GE.SELECTION_ATTR]
    when {
        selection == null && allowNewOffer -> GE.offerFromInventory(player, item.id, item.amount)
        selection?.type == OfferType.SELL -> GE.select(player, item.id, item.amount)
    }
}

on_button(GE.SELL_INVENTORY, GE.SELL_INVENTORY_ITEMS) { offerInventoryItem(player, allowNewOffer = true) }

if (osrsMain != null && osrsSide != null) {
    on_button(osrsSide, Layout.SIDE_ITEMS) {
        if (GrandExchangeOffersUi.isOpen(player)) offerInventoryItem(player, allowNewOffer = player.getVarp(GE.VARP_SLOT) == -1)
    }
    repeat(Layout.SLOTS) { slot ->
        on_button(osrsMain, Layout.slotBuy(slot)) {
            if (player.getVarp(GE.VARP_SLOT) == -1) GE.beginBuy(player, slot)
        }
        on_button(osrsMain, Layout.slotSell(slot)) {
            if (player.getVarp(GE.VARP_SLOT) == -1) GE.beginSell(player, slot)
        }
        on_button(osrsMain, Layout.slotView(slot)) {
            if (player.getVarp(GE.VARP_SLOT) != -1) return@on_button
            if (player.getInteractingOpcode() == GE.OPCODE_OP2) {
                val offer = GE.service(player)?.offerInSlot(GE.username(player), slot)
                if (offer?.status == OfferStatus.ACTIVE) GE.abort(player, slot)
            } else GE.viewOffer(player, slot)
        }
    }
    on_button(osrsMain, Layout.CONFIRM) {
        if (player.attr[GE.SELECTION_ATTR] != null) GE.confirm(player)
    }
    on_button(osrsMain, Layout.SETUP_CHOOSE) {
        if (player.attr[GE.SELECTION_ATTR]?.type == OfferType.BUY) GE.openItemSearch(player)
    }
    on_button(osrsMain, Layout.BACK) { GE.back(player) }
    on_button(osrsMain, Layout.CLOSE) { player.closeInterface(interfaceId = osrsMain) }
    on_button(osrsMain, Layout.HISTORY) {
        if (player.getVarp(GE.VARP_SLOT) == -1) GrandExchangeHistory.open(player)
    }
    on_button(osrsMain, Layout.COLLECT_ALL) {
        if (player.getVarp(GE.VARP_SLOT) == -1) GE.collectAll(player, toBank = player.getInteractingOpcode() == GE.OPCODE_OP2)
    }
    on_button(osrsMain, Layout.ABORT) {
        val slot = player.getVarp(GE.VARP_SLOT)
        if (player.attr[GE.SELECTION_ATTR] != null || slot !in 0 until Layout.SLOTS) return@on_button
        val offer = GE.service(player)?.offerInSlot(GE.username(player), slot)
        if (offer?.status == OfferStatus.ACTIVE) GE.abort(player, slot)
    }
    repeat(2) { position ->
        on_button(osrsMain, Layout.DETAIL_COLLECT_FIRST + position) {
            val slot = player.getVarp(GE.VARP_SLOT)
            if (player.attr[GE.SELECTION_ATTR] != null || slot !in 0 until Layout.SLOTS) return@on_button
            val offer = GE.service(player)?.offerInSlot(GE.username(player), slot) ?: return@on_button
            val items = GE.collectItems(world.definitions, offer)
            val index = GrandExchangeCollectBox.parts(items).getOrNull(position) ?: return@on_button
            when (SlayerRewardsUi.opOf(player.getInteractingOpcode())) {
                1 -> GE.collect(player, slot, index, op1 = true, returnToIndex = true)
                2 -> GE.collect(player, slot, index, op1 = false, returnToIndex = true)
                3 -> GE.collect(player, slot, index, op1 = false, returnToIndex = true, toBank = true)
                10 -> items[index]?.let { world.definitions.getNullable(ItemDef::class.java, it.id)?.examine }?.let { player.message(it) }
            }
        }
    }
}

on_obj_dialog {
    val selection = player.attr[GE.SELECTION_ATTR] ?: return@on_obj_dialog
    if (selection.type != OfferType.BUY) return@on_obj_dialog
    val item = player.attr[OBJ_DIALOG_ITEM_ATTR] ?: return@on_obj_dialog
    // E6: OSRS remembers the last item searched ("Previous search:" in the next search, Enter picks it).
    if (GE.select(player, item)) GE.rememberSearch(player, selection.itemId)
}

/** E6: the 78 client's OSRS buttons - History / Collect on the offer-box page, Inventory / Bank in the collection box. */
on_button(GE.MAIN, GE.INDEX_LAYER) {
    GE.pressButton(player, GE.INDEX_BUTTONS, player.getInteractingSlot(), op2 = player.getInteractingOpcode() == GE.OPCODE_OP2)
}

/** INTERFACES-OSRS-GROOTTE/06: the OSRS Collection Box (402 port) - collect items (op 1/2 inventory, op 3 bank, op 10 examine) and the buttons. */
val COLLECT_BOX = GrandExchangeCollectBox.iface
if (GrandExchangeCollectBox.ported && COLLECT_BOX != null) {
    GrandExchangeCollectBox.itemComponents.forEach { c ->
        on_button(interfaceId = COLLECT_BOX, component = c) {
            val (slot, shownAt) = GrandExchangeCollectBox.itemAt(c) ?: return@on_button
            val service = GE.service(player) ?: return@on_button
            val items = GE.collectItems(world.definitions, service.offerInSlot(GE.username(player), slot))
            // The box draws the parts compacted to the left (GrandExchangeCollectBox.parts): map the position back to the part.
            val index = GrandExchangeCollectBox.parts(items).getOrNull(shownAt) ?: return@on_button
            when (gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi.opOf(player.getInteractingOpcode())) {
                1 -> GE.collect(player, slot, index, op1 = true)
                2 -> GE.collect(player, slot, index, op1 = false)
                3 -> GE.collect(player, slot, index, op1 = false, toBank = true)
                10 -> {
                    val item = items[index] ?: return@on_button
                    world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, item.id)?.examine?.let { player.message(it) }
                }
            }
        }
    }
    on_button(interfaceId = COLLECT_BOX, component = GrandExchangeCollectBox.COLLECT_INV) { GE.collectAll(player, toBank = false) }
    on_button(interfaceId = COLLECT_BOX, component = GrandExchangeCollectBox.COLLECT_BANK) { GE.collectAll(player, toBank = true) }
    on_button(interfaceId = COLLECT_BOX, component = GrandExchangeCollectBox.CLOSE) { player.closeInterface(interfaceId = COLLECT_BOX) }
}

on_button(GE.COLLECTION_BOX, GE.COLLECTION_BOX_LAYER) {
    GE.pressButton(player, GE.COLLECTION_BOX_BUTTONS, player.getInteractingSlot(), op2 = player.getInteractingOpcode() == GE.OPCODE_OP2)
}

for (screen in listOfNotNull(GE.MAIN, osrsMain)) {
    on_interface_close(screen) {
        player.attr.remove(GE.SELECTION_ATTR)
        player.runClientScript(GE.SCRIPT_CLOSE_SEARCH)
        player.closeInterface(dest = InterfaceDestination.TAB_AREA)
    }
}
