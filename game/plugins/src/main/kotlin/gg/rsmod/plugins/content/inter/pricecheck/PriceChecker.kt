package gg.rsmod.plugins.content.inter.pricecheck

import getInterfaceHash
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces
import gg.rsmod.plugins.content.mechanics.exchange.GePrice
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeInterface
import gg.rsmod.plugins.content.mechanics.exchange.OsrsGuidePrices

/**
 * The Price Checker, opened from the "Show Price-checker" button on the worn-equipment tab.
 *
 * This was never implemented on this server - there is no handler for 387:42 anywhere - so the
 * button drew its menu entry and did nothing. Everything below is built from what the cache says
 * interface 206 expects, read with
 * `./gradlew :game:runInterfaceHookProbeTool --args="../data/cache layout 206"` and the clientscripts
 * that layout names:
 *
 *  - 206:15 is a layer whose `onLoad` and `onInvTransmit`/`onVarcTransmit` hooks are clientscripts
 *    2182/2183, both of which call 2184, and whose triggers are `inventoryTriggers=[90]` and
 *    `varcTriggers=[700..728]`. So the client rebuilds the screen by itself whenever container
 *    [CONTAINER_KEY] or one of those varcs is sent - the server never has to draw the grid;
 *  - the hook arguments are the component hashes 13500432 and 13500434, which are 206:16 (the item
 *    grid) and 206:18 (the total line);
 *  - clientscript 2184 lays container 90 out over 206:16 in four columns and calls `cc_setop` with
 *    "Remove-1", "Remove-5", "Remove-10", "Remove-All", "Remove-X" and "Examine" - so those six ops
 *    are the grid's, in that order, and [GRID_OPS] has to enable exactly them;
 *  - 2184 reads varc [TOTAL_VALUE_VARC] for the "Total value:" line, and calls clientscript 2185
 *    per slot. 2185 is a 28-case switch that pushes one of varcs 700..727, which is what makes
 *    [SLOT_VALUE_VARC] + slot the value of the item in that slot.
 *
 * `cc_setop` only sets an op's *text*: `ScriptRunner` (opcode 1300, `CC_IF_SETOP`) writes
 * `component.setOp(...)` and nothing else, and a click is only transmitted if the server has
 * enabled that op with an IF_SETEVENTS. That is why both [setInterfaceEvents] calls in [open] are
 * required even though the cache builds the grid.
 *
 * Two things here are deliberate server-side choices rather than sourced facts, because the cache
 * does not state them:
 *
 *  - interface 206 has no inventory of its own, and the cache holds no price-checker-specific
 *    inventory overlay, so the player's items are shown in the same bare, entirely server-driven
 *    overlay the trade screen uses ([OVERLAY_INTERFACE_ID], a single component with no cache
 *    hooks). Its op labels ("Check", "Check-5", ...) are ours;
 *  - the price checker uses the same market-price source as the Grand Exchange: an executed-trade
 *    average when one exists, otherwise the OSRS guide-price seed, and finally the local cache
 *    value for items without an OSRS name match. This keeps the checker and GE offer screen on
 *    one economic valuation instead of making the checker silently use stale cache costs.
 */
object PriceChecker {
    const val INTERFACE_ID = 206

    /** The bare inventory overlay the trade screen also uses; see the class note. */
    const val OVERLAY_INTERFACE_ID = 336

    /** 206:16, the item grid clientscript 2184 builds over container [CONTAINER_KEY]. */
    const val GRID_COMPONENT = 16

    /** 206:13, `Close`. The component bakes op1 itself, so the click always reaches us. */
    const val CLOSE_COMPONENT = 13

    /** The overlay's only component. */
    const val OVERLAY_COMPONENT = 0

    /** An inventory's worth of slots, which is also the range of the per-slot value varcs. */
    const val CAPACITY = 28

    /** Container 90, the `inventoryTriggers` of 206:15. */
    private const val CONTAINER_KEY = 90

    /** Container 93, the player's real inventory, which is what the overlay shows. */
    private const val INVENTORY_KEY = 93

    /** varcs 700..727, one per slot, read by clientscript 2185. */
    private const val SLOT_VALUE_VARC = 700

    /** varc 728, the "Total value:" figure. */
    private const val TOTAL_VALUE_VARC = 728

    /** Ops 1-5 on the inventory overlay: the five "Check" amounts. Same mask the trade screen uses. */
    private const val INVENTORY_OPS = 1086

    /** Ops 1-6 on the grid: "Remove-1" through "Remove-X", then "Examine". */
    private const val GRID_OPS = 1278

    val CONTAINER_ATTR = AttributeKey<ItemContainer>()

    const val MSG_UNTRADEABLE = "You can't price check that."

    /** Only a tradeable item (its unnoted form) can be price checked (N290). */
    fun canCheck(
        player: Player,
        itemId: Int,
    ): Boolean {
        val unnoted = gg.rsmod.game.model.item.Item(itemId).toUnnoted(player.world.definitions)
        return player.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, unnoted.id)?.tradeable == true
    }

    fun container(player: Player): ItemContainer? = player.attr[CONTAINER_ATTR]

    fun isOpen(player: Player): Boolean = player.attr.has(CONTAINER_ATTR)

    fun open(player: Player) {
        if (isOpen(player)) {
            return
        }
        player.attr[CONTAINER_ATTR] = ItemContainer(player.world.definitions, CAPACITY, ContainerStackType.NORMAL)
        player.attr.remove(SEARCH_ATTR)

        val osrs = osrsInterface
        player.openInterface(osrs ?: INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
        player.openInterface(OVERLAY_INTERFACE_ID, InterfaceDestination.TAB_AREA)

        player.setInterfaceEvents(OVERLAY_INTERFACE_ID, OVERLAY_COMPONENT, 0 until CAPACITY, INVENTORY_OPS)
        if (osrs != null) {
            for (i in 0 until CAPACITY) player.setInterfaceEvents(osrs, OsrsUiWindowsPort.priceItem(i), -1..-1, OSRS_SLOT_EVENTS)
            for (c in listOf(OsrsUiWindowsPort.PRICE_SEARCH, OsrsUiWindowsPort.PRICE_ADD_ALL, OsrsUiWindowsPort.PRICE_CLOSE)) {
                player.setInterfaceEvents(osrs, c, -1..-1, 0x2)
            }
        } else {
            player.setInterfaceEvents(INTERFACE_ID, GRID_COMPONENT, 0 until CAPACITY, GRID_OPS)
        }
        player.runClientScript(
            INTERFACE_INV_INIT_BIG,
            OVERLAY_INTERFACE_ID.getInterfaceHash(),
            INVENTORY_KEY,
            4,
            7,
            0,
            -1,
            // OSRS ge_pricechecker_side (OpenRune GuidePriceScript interfaceInvInit): Add / Add-5 / Add-10 / Add-All / Add-X.
            "Add",
            "Add-5",
            "Add-10",
            "Add-All",
            "Add-X",
        )

        player.inventory.dirty = true
        refresh(player)
    }

    /**
     * Moves [amount] of the item in inventory slot [slot] onto the price checker.
     *
     * The items really do leave the inventory, which is what keeps the overlay honest: it is the
     * player's own inventory container, not a copy, so it needs no separate bookkeeping.
     */
    fun check(
        player: Player,
        slot: Int,
        amount: Int,
    ) {
        val container = container(player) ?: return
        val item = player.inventory[slot] ?: return
        // N290 (owner 2026-10-24): an untradeable item (a pet, a Deadman reward ...) has no price - it stays in the inventory, the
        // same rule the trade screen uses (the unnoted item's tradeable flag).
        if (!canCheck(player, item.id)) {
            player.message(MSG_UNTRADEABLE)
            return
        }
        val count = Math.min(amount, player.inventory.getItemCount(item.id))
        if (count <= 0) {
            return
        }

        // Every exemplar moves with its own attributes (bug search 2026-10-02): a rebuilt `add(item.id, count)` gave a
        // degraded Chaotic/Nex piece back fully charged and wiped a trident's charges.
        val moved = player.inventory.moveEach(container, item.id, count, startSlot = slot).moved
        if (moved < count) {
            player.message("You can't check any more items at once.")
        }
        refresh(player)
    }

    /**
     * Takes [amount] of the item in price-checker slot [slot] back off the screen.
     */
    fun uncheck(
        player: Player,
        slot: Int,
        amount: Int,
    ) {
        val container = container(player) ?: return
        val item = container[slot] ?: return
        val count = Math.min(amount, container.getItemCount(item.id))
        if (count <= 0) {
            return
        }

        val moved = container.moveEach(player.inventory, item.id, count, startSlot = slot).moved
        if (moved < count) {
            player.message("You don't have enough inventory space.")
        }
        refresh(player)
    }

    /**
     * Gives back everything on the screen and forgets the session. Runs whenever interface 206
     * closes for any reason, and on logout, so there is no path that leaves items in the container.
     */
    fun close(player: Player) {
        val container = player.attr[CONTAINER_ATTR] ?: return
        player.attr.remove(CONTAINER_ATTR)
        if (player.attr[SEARCH_ATTR] == true) {
            player.attr.remove(SEARCH_ATTR)
            player.runClientScript(GrandExchangeInterface.SCRIPT_CLOSE_SEARCH)
        }

        container.rawItems.filterNotNull().forEach { item -> giveOrDrop(player, item) }
        container.removeAll()

        player.closeInterface(OVERLAY_INTERFACE_ID)
        player.openInterface(dest = InterfaceDestination.INVENTORY_TAB)
        player.inventory.dirty = true
    }

    /**
     * Sends the checked items and their values. Every slot is written, empty ones included: the
     * client redraws from the varcs it was last sent, so a value left behind by a removed item
     * would keep showing.
     */
    fun refresh(player: Player) {
        val container = container(player) ?: return
        val osrs = osrsInterface
        if (osrs == null) {
            sendGrid(player, container)
            return
        }
        // INTERFACES-OSRS-GROOTTE/33: [proc,ge_pricechecker_redraw] 787 - per slot the item (ops Remove... + the item's name) and
        // under it the price text; then the "Total guide price" line (OpenRune GuidePriceScript.updateTotalPrice).
        for (i in 0 until CAPACITY) {
            val item = container[i]
            player.setComponentHidden(osrs, OsrsUiWindowsPort.priceItem(i), item == null)
            player.setComponentHidden(osrs, OsrsUiWindowsPort.priceText(i), item == null)
            if (item == null) continue
            player.setComponentItemNamed(osrs, OsrsUiWindowsPort.priceItem(i), item.id, item.amount)
            player.setComponentText(osrs, OsrsUiWindowsPort.priceText(i), slotText(item.amount, unit(player, item.id)))
        }
        player.setComponentText(osrs, OsrsUiWindowsPort.PRICE_OUTPUT, totalText(totalLong(player, container)))
    }

    /** INTERFACES-OSRS-GROOTTE/33: the OSRS Guide Prices window (ge_pricechecker 464 port), or null when the cache has no port. */
    val osrsInterface: Int? get() = OsrsUiInterfaces.of(464)

    /** Ops 1-5 (Remove ... Remove-X) and op 10 (Examine) on an OSRS slot item. */
    const val OSRS_SLOT_EVENTS = 0x3E or 0x400

    /** Set while the chatbox item search of the "Search for item" button is open (OpenRune: objDialog). */
    val SEARCH_ATTR = AttributeKey<Boolean>()

    /** [proc,ge_pricechecker_redraw] 787: "n x unit<br>= total" for a stack (without the total when it overflows a long), else "unit". */
    fun slotText(count: Int, unit: Long): String {
        if (count <= 1) return spaced(unit)
        val total = if (unit > 0 && Long.MAX_VALUE / count < unit) Long.MAX_VALUE else count * unit
        return if (total in 0 until Long.MAX_VALUE) "${spaced(count.toLong())} x ${spaced(unit)}<br>= ${spaced(total)}"
        else "${spaced(count.toLong())} x ${spaced(unit)}"
    }

    fun totalText(total: Long): String = "Total guide price:<br><col=ffffff>${spaced(total)}</col>"

    fun searchText(name: String, unit: Long): String = "$name:<br><col=ffffff>${spaced(unit)} coins</col>"

    /** tostring_spacer_long(n, ","). */
    fun spaced(n: Long): String = "%,d".format(java.util.Locale.ROOT, n)

    /** The guide price of one [itemId] (notes as the item), the same source as [value]. */
    fun unit(player: Player, itemId: Int): Long = GePrice.stack(player.world, Item(itemId, 1)).coerceAtLeast(0L)

    private fun totalLong(player: Player, container: ItemContainer): Long =
        container.rawItems.filterNotNull().fold(0L) { sum, it ->
            val v = GePrice.stack(player.world, it).coerceAtLeast(0L)
            if (Long.MAX_VALUE - sum < v) Long.MAX_VALUE else sum + v
        }

    /** "Search for item" (464:5): the chatbox item search; the pick comes back in [searched]. */
    fun search(player: Player) {
        if (!isOpen(player)) return
        player.attr[SEARCH_ATTR] = true
        player.openInterface(parent = 752, child = 7, interfaceId = GrandExchangeInterface.ITEM_SEARCH, type = 1)
        player.runClientScript(GrandExchangeInterface.SCRIPT_ITEM_SEARCH, "Select an item to ask about its price:")
    }

    /** The searched item in 464:8 and its price on the bottom line (OpenRune GuidePriceScript.searchObj / updateSearchPrice). */
    fun searched(player: Player, itemId: Int) {
        val osrs = osrsInterface ?: return
        if (player.attr[SEARCH_ATTR] != true || !isOpen(player)) return
        player.attr.remove(SEARCH_ATTR)
        player.runClientScript(GrandExchangeInterface.SCRIPT_CLOSE_SEARCH)
        val def = player.world.definitions.getNullable(ItemDef::class.java, itemId) ?: return
        player.setComponentItem(osrs, OsrsUiWindowsPort.PRICE_SEARCH_ITEM, itemId, 1)
        player.setComponentText(osrs, OsrsUiWindowsPort.PRICE_OUTPUT, searchText(def.name, unit(player, itemId)))
    }

    /**
     * "Add all" (464:10, OpenRune GuidePriceScript.addAllFromInv): every tradeable inventory item onto the checker; untradeables stay.
     */
    fun addAll(player: Player) {
        val container = container(player) ?: return
        val slots = (0 until player.inventory.capacity).filter { player.inventory[it] != null }
        if (slots.isEmpty()) {
            player.message("You have no items that can be checked.")
            return
        }
        var moved = 0
        var full = false
        for (slot in slots) {
            val item = player.inventory[slot] ?: continue
            if (!canCheck(player, item.id)) continue
            val count = item.amount
            val done = player.inventory.moveEach(container, item.id, count, startSlot = slot).moved
            moved += done
            if (done < count) full = true
        }
        if (moved == 0) player.message("You have items that cannot be traded.")
        if (full) player.message("You can't check any more items at once.")
        refresh(player)
    }

    /** Opens interface 206 with its item grid enabled but without the inventory overlay (the Loot Chest reuses the grid, ADAPTED). */
    fun openGrid(player: Player) {
        player.openInterface(INTERFACE_ID, InterfaceDestination.MAIN_SCREEN)
        // The grid keeps the cache's own clientscript-2184 layout and op labels ("Remove-1" ...
        // "Remove-X"). Rebuilding the grid with the inventory init script broke the layout (owner
        // live retest 2026-09-17). The loot-key chest no longer shares this grid (LootKeyChest).
        player.setInterfaceEvents(INTERFACE_ID, GRID_COMPONENT, 0 until CAPACITY, GRID_OPS)
    }

    /** Sends [container] as the grid's items plus the per-slot and total value varcs. */
    fun sendGrid(
        player: Player,
        container: ItemContainer,
    ) {
        player.sendItemContainer(CONTAINER_KEY, container)

        for (slot in 0 until CAPACITY) {
            player.setVarc(SLOT_VALUE_VARC + slot, value(player, container[slot]))
        }
        player.setVarc(TOTAL_VALUE_VARC, total(player, container))
    }

    /**
     * The static/fallback valuation used by callers without a world service. The value starts with
     * the OSRS guide-price snapshot when the local item has the same name, then falls back to the
     * cache cost for a 667-only item. Notes are valued as their unnoted form.
     *
     * A varc carries an int, and a checked stack can be far larger than one: 2,147,483,647 coins
     * held as a single stack is already worth more than an int can hold once multiplied out. The
     * arithmetic is done in a long and clamped so the figure the player sees is a ceiling rather
     * than a wrapped negative number.
     */
    fun value(
        definitions: DefinitionSet,
        item: Item?,
    ): Int {
        if (item == null) {
            return 0
        }
        val guide = gg.rsmod.plugins.content.mechanics.exchange.GePrice.unit(definitions, null, item.id)
        return clamp(guide.toLong() * item.amount)
    }

    /** The "Total value:" figure: every slot's [value], clamped the same way. */
    fun total(
        definitions: DefinitionSet,
        container: ItemContainer,
    ): Int = clamp(container.rawItems.sumOf { value(definitions, it).toLong() })

    /**
     * The live player-facing valuation: [OsrsGuidePrices.seed] supplies the OSRS hourly price,
     * otherwise the exact cache cost. Executed player trades cannot override either source.
     */
    fun value(
        player: Player,
        item: Item?,
    ): Int {
        if (item == null) {
            return 0
        }
        return clamp(GePrice.stack(player.world, item))
    }

    /** The live player-facing total, using the same market source for every checked stack. */
    fun total(
        player: Player,
        container: ItemContainer,
    ): Int = clamp(container.rawItems.sumOf { value(player, it).toLong() })

    private fun clamp(value: Long): Int = Math.max(0L, Math.min(value, Int.MAX_VALUE.toLong())).toInt()
}
