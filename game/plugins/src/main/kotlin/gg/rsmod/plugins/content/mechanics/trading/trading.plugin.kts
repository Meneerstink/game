package gg.rsmod.plugins.content.mechanics.trading

import gg.rsmod.plugins.content.inter.pricecheck.PriceChecker
import gg.rsmod.plugins.content.mechanics.trading.impl.TradeItems
import gg.rsmod.plugins.content.mechanics.trading.impl.TradeSession
import gg.rsmod.plugins.content.mechanics.trading.impl.TradeSession.Companion.ACCEPT_INTERFACE
import gg.rsmod.plugins.content.mechanics.trading.impl.TradeSession.Companion.OVERLAY_INTERFACE
import gg.rsmod.plugins.content.mechanics.trading.impl.TradeSession.Companion.PARTNER_TRADE_CHILD
import gg.rsmod.plugins.content.mechanics.trading.impl.TradeSession.Companion.PLAYER_TRADE_CHILD
import gg.rsmod.plugins.content.mechanics.trading.impl.TradeSession.Companion.TRADE_INTERFACE
import gg.rsmod.util.Misc

/**
 * The message sent when a player requests to trade.
 */
val TRADE_REQ_STRING = "wishes to trade with you."

/**
 * Initiate the set of trade requests
 */
on_login { player.attr[TRADE_REQUESTS] = HashMap() }

/**
 * When a player requests to trade a user, we should first check to see if the player they
 * are interacting with has recently sent them a trade request. If so, we should progress the trade request
 * rather than sending out a new request.
 */
on_player_option(option = "Trade with") {

    // The trade partner instance
    val partner = player.getInteractingPlayer()

    // R09.1: real trade-item leak guard for Practice PvP temp gear - either side holding it
    // blocks the request cleanly, before anything is sent (no item/point ever at risk).
    if (gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp.isHoldingTempGear(player) ||
        gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp.isHoldingTempGear(partner)
    ) {
        player.message("You can't trade while in a Practice PvP match.")
        return@on_player_option
    }

    // DMM-OSRS-GELIJK 39: no trading shortly after combat (OSRS Wiki Deadman Mode). Checked on the request AND on the accepting
    // click (both come through this option), so a request sent before a fight cannot be accepted during it.
    DeadmanTradeRules.refusal(player, partner)?.let {
        player.message(it)
        return@on_player_option
    }

    // If the player is already in a trade
    if (partner.getTradeSession() != null || partner.isLocked()) {
        player.message("Other player is busy at the moment.")
        return@on_player_option
    }

    // Requests are only meaningful between players who can actually trade right now: the same
    // distance initiate() enforces, checked here so a request cannot be parked from across the map.
    if (!player.tile.isWithinRadius(partner.tile, 15)) {
        player.message("Other player is too far away.")
        return@on_player_option
    }

    // If the partner hasn't recently requested a trade (requests expire, see TRADE_REQUEST_TICKS)
    if (!player.hasTradeRequestFrom(partner)) {

        // Add the player to the partner's requests
        partner.addTradeRequest(player)

        // Send the trade request
        player.message("Sending trade request...")
        partner.message(TRADE_REQ_STRING, ChatMessageType.TRADE_REQ, Misc.formatForDisplay(player.username))
    } else {

        // Remove the requests
        player.removeTradeRequest(partner)
        partner.removeTradeRequest(player)

        // Initiate the trade
        initiate(player, partner)
    }
}

/**
 * Initiates a trade between two players
 *
 * @param player    The first player
 * @param partner   The partner player
 */
fun initiate(
    player: Player,
    partner: Player,
) {
    if (!player.tile.isWithinRadius(partner.tile, 15)) {
        return
    }

    // The trade session instances
    val playerSession = TradeSession(player, partner)
    val partnerSession = TradeSession(partner, player)

    // Define the session attribute for both players
    player.attr[TRADE_SESSION_ATTR] = playerSession
    partner.attr[TRADE_SESSION_ATTR] = partnerSession

    // Initialise the sessions
    playerSession.open()
    partnerSession.open()
}

// Item Offer Event
on_button(OVERLAY_INTERFACE, 0) {
    /*
     * The price checker shows the player's inventory in this same bare overlay, and the engine
     * allows only one plugin per button hash, so this one binding has to dispatch. A price-check
     * session and a trade session can never both be open, since each of them owns the main screen.
     */
    if (PriceChecker.isOpen(player)) {
        val slot = player.getInteractingSlot()
        val opt = player.getInteractingOpcode()
        val item = player.inventory[slot] ?: return@on_button

        player.queue(TaskPriority.WEAK) {
            val amount =
                when (opt) {
                    61 -> 1
                    64 -> 5
                    4 -> 10
                    52 -> player.inventory.getItemCount(item.id)
                    81 -> inputInt("Enter amount:")
                    else -> return@queue
                }
            PriceChecker.check(player, slot, amount)
        }
        return@on_button
    }

    player.getTradeSession()?.let { trade ->

        // The player's inventory
        val inventory = player.inventory

        // The item slot, and the option that was pressed
        val slot = player.getInteractingSlot()
        val opt = player.getInteractingOpcode()

        // The item being traded
        val item = inventory[slot] ?: return@on_button

        // A15: "Value" tells the Grand Exchange price and moves nothing.
        if (opt in TradeItems.VALUE_OPCODES) {
            trade.value(item)
            return@on_button
        }

        // Queue the action, as we might need to access queued dialogue
        player.queue(TaskPriority.WEAK) {

            // The amount being traded
            val amount =
                when (opt) {
                    61 -> 1
                    64 -> 5
                    4 -> 10
                    52 -> inventory.getItemCount(item.id)
                    81 -> inputInt("Enter amount:")
                    else -> return@queue
                }

            // Offer the amount to the trade
            trade.offer(slot, amount)
        }
    }
}

// Item Remove Event
on_button(TRADE_INTERFACE, PLAYER_TRADE_CHILD) {
    player.getTradeSession()?.let { trade ->

        // The player's trade container
        val container = trade.container

        // The item slot, and the option that was pressed
        val slot = player.getInteractingSlot()
        val opt = player.getInteractingOpcode()

        // The item being traded
        if (slot !in 0 until container.capacity) return@on_button
        val item = container[slot] ?: return@on_button

        // A15: "Value" tells the Grand Exchange price and moves nothing.
        if (opt in TradeItems.VALUE_OPCODES) {
            trade.value(item)
            return@on_button
        }

        // Queue the action, as we might need to access queued dialogue
        player.queue(TaskPriority.WEAK) {

            // The amount being traded
            val amount =
                when (opt) {
                    61 -> 1
                    64 -> 5
                    4 -> 10
                    52 -> container.getItemCount(item.id)
                    81 -> inputInt("Enter amount:")
                    else -> return@queue
                }

            // Offer the amount to the trade
            trade.remove(slot, amount)
        }
    }
}

// A15: the partner's offer only has "Value" (first option; donors Novite/Darkan Trade.sendOptions).
on_button(TRADE_INTERFACE, PARTNER_TRADE_CHILD) {
    val trade = player.getTradeSession() ?: return@on_button
    if (player.getInteractingOpcode() != 61) return@on_button
    val slot = player.getInteractingSlot()
    if (slot !in 0 until player.inventory.capacity) return@on_button
    trade.valuePartner(slot)
}

// Accept buttons
on_button(TRADE_INTERFACE, 16) {
    // All Settings 205 "Accept trade delay": 3 seconds after a change the accept click does nothing (SETTINGS-OSRS-ALLSETTINGS/20).
    if (player.acceptTradeHeldBack()) return@on_button
    player.getTradeSession()?.progress()
}
on_button(ACCEPT_INTERFACE, 21) { player.getTradeSession()?.progress() }

// Decline buttons
on_button(TRADE_INTERFACE, 18) { player.getTradeSession()?.decline() }
on_button(ACCEPT_INTERFACE, 22) { player.getTradeSession()?.decline() }

// Interface close events
on_interface_close(TRADE_INTERFACE) {

    if (player.hasTradeSession() && !player.hasAcceptedTrade()) {
        player.getTradeSession()?.decline()
    }
}

on_interface_close(ACCEPT_INTERFACE) {

    if (player.hasTradeSession() && !player.hasAcceptedTrade()) {
        player.getTradeSession()?.decline()
    }
}

// Decline the trade when a player logs out
on_logout { player.getTradeSession()?.decline() }

/*
 * Death removes items from the real inventory and drops them as loot; the open trade still holds a
 * pre-death snapshot of that inventory, and completing it afterwards would hand the items back.
 * End the trade before the loot is resolved, for both players.
 */
on_player_pre_death { player.getTradeSession()?.decline(forced = true) }
