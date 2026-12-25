package gg.rsmod.plugins.content.mechanics.trading.impl

import getInterfaceHash
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.exchange.GePrice
import gg.rsmod.plugins.content.mechanics.trading.TRADE_ACCEPTED_ATTR
import gg.rsmod.plugins.content.mechanics.trading.getTradeSession
import gg.rsmod.plugins.content.mechanics.trading.hasAcceptedTrade
import gg.rsmod.plugins.content.mechanics.trading.removeTradeSession
import gg.rsmod.util.Misc

/**
 * @author Triston Plummer ("Dread")
 *
 * Represents a trading session between two players
 *
 * @param player    The player this trade session belongs to
 * @param partner   The partner of this trade session
 */
class TradeSession(
    private val player: Player,
    private val partner: Player,
) {
    /**
     * A copy of this player's inventory, so we don't interfere with the player's real inventory unless necessary
     */
    val inventory = ItemContainer(player.inventory)

    /**
     * The trade container for this trade session, in the current player's context
     */
    val container = ItemContainer(player.world.definitions, player.inventory.capacity, ContainerStackType.NORMAL)

    /**
     * The current 'stage' of the trade session
     */
    private var stage: TradeStage = TradeStage.TRADE_SCREEN

    /**
     * The summed value of an [ItemContainer]. Audit E-11: computed in Long ([TradeItems.value]); `cost * amount` in Int
     * wrapped to a wrong or negative value on a large stack, which the partner saw as the offer's worth.
     */
    private fun ItemContainer.getValue(): Long = TradeItems.value(this) { GePrice.unit(player.world, it) }

    /**
     * The "Value" option of the trade window (A15; donors Novite Trade.sendValue, Darkan Trade.sendValue): tells the player the Grand Exchange
     * market price of [item] and moves nothing. An untradeable item has no market price.
     */
    fun value(item: Item?) {
        if (item == null) return
        val definitions = player.world.definitions
        val def = definitions.get(ItemDef::class.java, item.toUnnoted(definitions).id)
        if (!def.tradeable) {
            player.message("That item isn't tradeable.")
            return
        }
        player.message(TradeItems.valueMessage(definitions.get(ItemDef::class.java, item.id).name, GePrice.unit(player.world, item.id)))
    }

    /** "Value" on slot [slot] of the partner's offer. */
    fun valuePartner(slot: Int) = value(partner.getTradeSession()?.container?.get(slot))

    /**
     * Opens the trade session, and configures the interfaces
     */
    fun open() {
        // Ensure the player isn't still marked as having accepted the trade
        player.attr[TRADE_ACCEPTED_ATTR] = false

        // Configure the trade text
        player.setComponentText(TRADE_INTERFACE, 15, "Trading with: ${Misc.formatForDisplay(partner.username)}")

        // Open the inventory overlay
        player.sendItemContainer(key = PLAYER_INVENTORY_KEY, container = inventory)
        player.openInterface(OVERLAY_INTERFACE, InterfaceDestination.TAB_AREA)

        // Open the trade screen interface
        player.openInterface(TRADE_INTERFACE, InterfaceDestination.MAIN_SCREEN)

        // Clears the "Waiting for other player..." string
        player.setComponentText(TRADE_INTERFACE, 37, "")
        partner.setComponentText(TRADE_INTERFACE, 37, "")

        // Sets the "trading with..." string
        player.setVarcString(203, Misc.formatForDisplay(partner.username))
        partner.setVarcString(203, Misc.formatForDisplay(player.username))

        // Initialise the trade containers
        initTradeContainers()

        player.lock()
        partner.lock()
    }

    /**
     * Refreshes the item containers for both players
     */
    private fun refresh() {
        // Calculate the trade value
        // Audit E-11: Long totals, clamped to Int.MAX_VALUE for the Int varc.
        val containerValue = TradeItems.displayValue(container.getValue())
        val partnerValue = TradeItems.displayValue(partner.getTradeSession()?.container?.getValue() ?: 0L)

        // Send the item containers
        player.sendItemContainer(PLAYER_INVENTORY_KEY, inventory)
        player.sendItemContainer(PLAYER_CONTAINER_KEY, container)

        // Send this player's container data to their partner
        partner.sendItemContainerOther(PLAYER_CONTAINER_KEY, container)
        partner.setComponentText(TRADE_INTERFACE, 21, "has ${inventory.freeSlotCount} free inventory slots.")

        player.setVarc(PLAYER_WEALTH_VARC, containerValue)
        player.setVarc(PARTNER_WEALTH_VARC, partnerValue)

        partner.setVarc(PLAYER_WEALTH_VARC, partnerValue)
        partner.setVarc(PARTNER_WEALTH_VARC, containerValue)
    }

    /**
     * Initialises the trade containers and enables the item container components for the player
     */
    private fun initTradeContainers() {
        player.setInterfaceEvents(
            interfaceId = TRADE_INTERFACE,
            component = PLAYER_TRADE_CHILD,
            range =
                0..container.capacity,
            setting = 1278,
        )
        player.setInterfaceEvents(
            interfaceId = TRADE_INTERFACE,
            component = PARTNER_TRADE_CHILD,
            range =
                0..container.capacity,
            setting = 1278,
        )
        player.setInterfaceEvents(
            interfaceId = OVERLAY_INTERFACE,
            component = 0,
            range = 0..container.capacity,
            setting = 1278,
        )
        player.setInterfaceEvents(
            interfaceId = TRADE_INTERFACE,
            component = 0,
            range = 0..container.capacity,
            setting = 2360446,
        )

        player.runClientScript(
            INTERFACE_INV_INIT_BIG,
            OVERLAY_INTERFACE.getInterfaceHash(),
            PLAYER_INVENTORY_KEY,
            4,
            7,
            0,
            -1,
            "Offer",
            "Offer-5",
            "Offer-10",
            "Offer-All",
            "Offer-X",
            "Value<col=FF9040>",
        )
        player.runClientScript(
            INTERFACE_INV_INIT_BIG,
            TRADE_INTERFACE.getInterfaceHash(30),
            PLAYER_CONTAINER_KEY,
            4,
            7,
            0,
            -1,
            "Remove",
            "Remove-5",
            "Remove-10",
            "Remove-All",
            "Remove-X",
            "Value<col=FF9040>",
        )
        player.runClientScript(
            695,
            TRADE_INTERFACE.getInterfaceHash(32),
            PLAYER_CONTAINER_KEY,
            4,
            7,
            0,
            -1,
            "Value<col=FF9040>",
            "",
            "",
            "",
            "",
        )
        refresh()
    }

    /**
     * Declines the trade session for both players
     */
    fun decline(forced: Boolean = false) {
        if (partner.getTradeSession() != null) {
            // Remove the trade sessions from both players
            player.removeTradeSession()
            partner.removeTradeSession()

            // Inform the player that they've declined the trade, and close the trade window
            if (!forced) player.message("You declined the trade")
            player.closeInterface(InterfaceDestination.MAIN_SCREEN)
            player.closeInterface(OVERLAY_INTERFACE)

            // Inform the partner that the player has declined the trade, and close their window
            if (!forced) partner.message(TRADE_DECLINED_MESSAGE)
            partner.closeInterface(InterfaceDestination.MAIN_SCREEN)
            partner.closeInterface(OVERLAY_INTERFACE)
            player.inventory.dirty = true
            partner.inventory.dirty = true
        }
    }

    /**
     * The player's window [interfaceId] closed (Esc, another button, an attack): that ends the trade, also after this player already
     * accepted. It used to stay open then, with the player locked and without a window until the partner acted. The first
     * screen making way for the second one is no close: the stage has moved on by then.
     */
    fun windowClosed(interfaceId: Int) {
        val current = (interfaceId == TRADE_INTERFACE && stage == TradeStage.TRADE_SCREEN) || (interfaceId == ACCEPT_INTERFACE && stage == TradeStage.ACCEPT_SCREEN)
        if (current) decline()
    }

    /** False for a session that ended while an amount prompt was still open. */
    private fun isCurrent() = player.getTradeSession() === this

    /**
     * Offers an item to this [Player]'s trade [ItemContainer]
     *
     * @param slot      The slot in the temporary inventory
     * @param amount    The amount to offer in trade
     */
    fun offer(
        slot: Int,
        amount: Int,
    ) {
        if (stage != TradeStage.TRADE_SCREEN || !isCurrent()) return
        // A cancelled/invalid "Offer-X" input yields -1; a negative count would corrupt the stacks.
        if (amount <= 0 || slot !in 0 until inventory.capacity) return

        val item = inventory[slot] ?: return
        val unnoted = Item(item).toUnnoted(player.world.definitions)
        val count = Math.min(amount, inventory.getItemCount(item.id))

        // PROJECT48 SIGILS: sigils cannot be traded from player to player, nor on the Grand Exchange (owner 25-12).
        if (gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.isSigilItem(unnoted.id) || !player.world.definitions
                .get(ItemDef::class.java, unnoted.id)
                .tradeable
        ) {
            player.message("You can't trade this item.")
            return
        }

        // Audit E-04: every exemplar moves with its own attributes (not the clicked item's).
        TradeItems.moveEach(from = inventory, to = container, itemId = item.id, amount = count, startSlot = slot)

        markChanged()
        refresh()
        progress(false)
    }

    /**
     * Removes an item from this [Player]'s trade [ItemContainer]
     *
     * @param slot      The slot in the trade container
     * @param amount    The amount to remove from the trade container
     */
    fun remove(
        slot: Int,
        amount: Int,
    ) {
        if (stage != TradeStage.TRADE_SCREEN || !isCurrent()) return
        if (amount <= 0 || slot !in 0 until container.capacity) return

        val item = container[slot] ?: return
        val count = Math.min(amount, container.getItemCount(item.id))

        // Audit E-04: every exemplar moves back with its own attributes (not the clicked item's).
        val emptied = TradeItems.moveEach(from = container, to = inventory, itemId = item.id, amount = count, startSlot = slot)

        // Flag the emptied slots
        emptied.forEach { emptiedSlot ->
            player.runClientScript(TRADE_MODIFIED_SCRIPT, TRADE_INTERFACE.getInterfaceHash(31), 4, 7, emptiedSlot)
            partner.runClientScript(TRADE_MODIFIED_SCRIPT, TRADE_INTERFACE.getInterfaceHash(33), 4, 7, emptiedSlot)
        }

        markChanged()
        refresh()
        progress(false)
    }

    /** All Settings 205: a change to either offer restarts the accept delay of BOTH players. */
    private fun markChanged() {
        val now = player.world.currentCycle
        player.attr[gg.rsmod.plugins.content.mechanics.trading.TRADE_LAST_CHANGE_CYCLE] = now
        partner.attr[gg.rsmod.plugins.content.mechanics.trading.TRADE_LAST_CHANGE_CYCLE] = now
    }

    /**
     * Progresses this [TradeSession] instance. If both players accept the trade, it will either
     * progress to the accept screen, or complete the trade and give each player the traded items.
     *
     * @param accepted  If the player accepted this trade session
     */
    fun progress(accepted: Boolean = true) {
        player.attr[TRADE_ACCEPTED_ATTR] = accepted

        // If the current trade session is on the trade screen
        if (stage == TradeStage.TRADE_SCREEN) {
            // If the player revoked their acceptation of the trade offer
            if (!player.hasAcceptedTrade()) {
                // Set the partner's option to revoked also
                partner.attr[TRADE_ACCEPTED_ATTR] = false

                // Reset the component text
                player.setComponentText(TRADE_INTERFACE, 37, "")
                partner.setComponentText(TRADE_INTERFACE, 37, "")
                return
            }

            // If the other player has not accepted, send the confirmation text
            if (player.hasAcceptedTrade() && !partner.hasAcceptedTrade()) {
                player.setComponentText(TRADE_INTERFACE, 37, "Waiting for other player...")
                partner.setComponentText(TRADE_INTERFACE, 37, "Other player has accepted.")
            } else if (player.hasAcceptedTrade() && partner.hasAcceptedTrade()) {
                // Open the accept screen
                openAcceptScreen()
                partner.getTradeSession()?.openAcceptScreen()
            }
        }

        // If the current trade session is on the progress screen
        if (stage == TradeStage.ACCEPT_SCREEN) {
            // If the player revoked their acceptation of the trade offer
            if (!player.hasAcceptedTrade()) {
                // Set the partner's option to revoked also
                partner.attr[TRADE_ACCEPTED_ATTR] = false

                // Reset the component text
                player.setComponentText(ACCEPT_INTERFACE, 34, "Are you sure you want to make this trade?")
                partner.setComponentText(ACCEPT_INTERFACE, 34, "Are you sure you want to make this trade?")

                player.setVarcString(203, Misc.formatForDisplay(partner.username))
                partner.setVarcString(203, Misc.formatForDisplay(player.username))
                return
            }

            // If the other player has not accepted, send the confirmation text
            if (player.hasAcceptedTrade() && !partner.hasAcceptedTrade()) {
                player.setComponentText(ACCEPT_INTERFACE, 34, "Waiting for other player...")
                partner.setComponentText(ACCEPT_INTERFACE, 34, "Other player has accepted.")
            } else if (player.hasAcceptedTrade() && partner.hasAcceptedTrade()) {
                // Complete the trade
                complete()
            }
        }
    }

    /**
     * Opens the accept screen for each player
     */
    private fun openAcceptScreen() {
        // If we don't have enough inventory space for the partner's container
        // (a stack that joins one the player already carries needs no slot of its own).
        if (!fits(this, partner.getTradeSession()!!)) {
            player.message("You don't have enough inventory space for this trade.")
            partner.message("Other player doesn't have enough inventory space for this trade.")
            decline(forced = true)
            return
        }

        // Set the trade stage
        stage = TradeStage.ACCEPT_SCREEN

        container.shift()
        // Send the item containers
        player.sendItemContainer(ACCEPT_CONTAINER_KEY, container)
        partner.getTradeSession()?.let { player.sendItemContainerOther(ACCEPT_CONTAINER_KEY, it.container) }

        // Open the accept screen interface
        player.openInterface(ACCEPT_INTERFACE, InterfaceDestination.MAIN_SCREEN)

        // Reset the accept state
        player.attr[TRADE_ACCEPTED_ATTR] = false
    }

    /**
     * Completes the trade session, which swaps the player's trade containers, and
     * sets their inventory to the temporary one operated on during the trade.
     */
    private fun complete() {
        if (stage != TradeStage.ACCEPT_SCREEN) return
        val partnerSession = partner.getTradeSession()
        if (partnerSession == null || partnerSession.stage != TradeStage.ACCEPT_SCREEN) {
            decline(forced = true)
            return
        }

        /*
         * The trade works on a snapshot of each inventory taken when the screen opened, and
         * completing writes that snapshot back over the real inventory. If the real inventory
         * changed in between (death removed the items and dropped them as loot, a queued task
         * consumed or granted something, an unequip landed an item in it), writing the snapshot
         * back would either duplicate items or destroy them. Refuse to complete unless both real
         * inventories still equal snapshot + offer, and unless every incoming item actually fits.
         */
        if (!matchesSnapshot(player.inventory, this) || !matchesSnapshot(partner.inventory, partnerSession) ||
            !fits(this, partnerSession) || !fits(partnerSession, this)
        ) {
            player.message("The trade was cancelled because an inventory changed during the trade.")
            partner.message("The trade was cancelled because an inventory changed during the trade.")
            decline(forced = true)
            return
        }

        stage = TradeStage.COMPLETED
        partnerSession.stage = TradeStage.COMPLETED

        // Assign the trade containers for this player
        val playerInv = player.inventory
        inventory.forEachIndexed { index, item -> playerInv[index] = item }
        partnerSession.container.filterNotNull().forEach { playerInv.addPreservingAttr(it) }

        // Assign the trade containers for the partner
        val partnerInv = partner.inventory
        partnerSession.inventory.forEachIndexed { index, item -> partnerInv[index] = item }
        container.filterNotNull().forEach { partnerInv.addPreservingAttr(it) }

        // Audit D-07: record what each side handed over, so a kill on the receiver doesn't count gifted risk. Bookkeeping
        // only - it must never keep an already-transferred trade from finalising.
        runCatching {
            gg.rsmod.plugins.content.mechanics.pvp.DeadmanTrade.onTradeCompleted(
                player,
                partnerSession.container.filterNotNull().toList(),
                partner,
                container.filterNotNull().toList(),
            )
        }

        // AC-4: who gave what to whom.
        gg.rsmod.game.service.log.ActivityLog.let { log ->
            log.write(
                "TRADE",
                "account" to log.quoted(player),
                "gave" to log.items(container.filterNotNull()),
                "partner" to log.quoted(partner),
                "partnerGave" to log.items(partnerSession.container.filterNotNull()),
            )
        }

        // Finalise the trade session
        finalise(player)
        finalise(partner)

        // Both saves land now, so a crash before the next autosave can never replay the trade
        // for one side and roll it back for the other.
        player.persistNow()
        partner.persistNow()
    }

    /**
     * Finalises the trade session by clearing the item containers, removing
     * the session attribute, and closing the trade screen interface
     *
     * @param player    The player to finalise the trade session for
     */
    /** Per-id-and-attributes totals of [real] must equal the session's snapshot inventory plus its offer (audit E-04). */
    private fun matchesSnapshot(
        real: ItemContainer,
        session: TradeSession,
    ): Boolean = TradeItems.matchesSnapshot(real, session.inventory, session.container)

    /** Every item [giver] offers must fully fit into [receiver]'s post-trade inventory, simulated on a copy. */
    private fun fits(
        receiver: TradeSession,
        giver: TradeSession,
    ): Boolean {
        val simulated = ItemContainer(receiver.inventory)
        return giver.container.filterNotNull().all { item ->
            simulated.addPreservingAttr(item).hasSucceeded()
        }
    }

    private fun finalise(player: Player) {
        // Clear the containers
        container.removeAll()
        inventory.removeAll()

        // Remove the trade session
        player.removeTradeSession()

        // Inform the player that the trade has been accepted
        player.message("Accepted trade.")
    }

    companion object {
        /**
         * The inventory overlay interface
         */
        const val OVERLAY_INTERFACE = 336

        /**
         * The primary trade screen interface
         */
        const val TRADE_INTERFACE = 335

        /**
         * The child id of this player's trade offer
         */
        const val PLAYER_TRADE_CHILD = 30

        /**
         * The child id of the partner's trade offer
         */
        const val PARTNER_TRADE_CHILD = 32

        /**
         * The progress trade interface
         */
        const val ACCEPT_INTERFACE = 334

        /**
         * The message that is shown to the partner when a player declined a trade
         */
        const val TRADE_DECLINED_MESSAGE = "Other player declined trade."

        /**
         * The container key for the trade accept screen
         */
        const val ACCEPT_CONTAINER_KEY = 90

        /**
         * The container key for the player's inventory overlay
         */
        const val PLAYER_INVENTORY_KEY = 93

        /**
         * The container key for this player's trade offer
         */
        const val PLAYER_CONTAINER_KEY = 90

        /**
         * The id of the ClientScript used to display the red exclamation marks when
         * an item has been removed from the trade container
         */
        const val TRADE_MODIFIED_SCRIPT = 143

        const val PLAYER_WEALTH_VARC = 729

        const val PARTNER_WEALTH_VARC = 697
    }
}
