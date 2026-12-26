package gg.rsmod.plugins.api.ext

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ContainerStackType
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.ItemTransaction
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.model.item.SlotItem

/**
 * Moves up to [item].amount of [item].id out of one slot of [this] container ([fromSlot], or the first slot holding the id) into [to].
 *
 * Bank/trade audit 2026-12-25: this used to move the amount over every slot of the id with the attributes of the clicked item, so two
 * blowpipes with 16,383 and 1 scales became two full ones (Deposit-All), or a full and an empty one (Withdraw-X). The moved items
 * now always keep the attributes of the slot they came from; a caller that wants more than one slot calls this once per slot.
 *
 * @return
 * The removal [ItemTransaction], or null when nothing moved.
 */
fun ItemContainer.transfer(
    to: ItemContainer,
    item: Item,
    fromSlot: Int = -1,
    toSlot: Int = -1,
    note: Boolean = false,
    unnote: Boolean = false,
): ItemTransaction? {
    check(item.amount > 0)

    val slot = if (this[fromSlot]?.id == item.id) fromSlot else getItemIndex(item.id, skipAttrItems = false)
    val held = this[slot] ?: return null
    if (held.amount <= 0) return null

    val copy = Item(held, minOf(item.amount, held.amount))

    /*
     * Turn the initial item into its noted or unnoted form, depending on [note]
     * and [unnote].
     */
    val finalItem =
        if (note) {
            copy.toNoted(definitions)
        } else if (unnote) {
            copy.toUnnoted(definitions)
        } else {
            copy
        }

    // Audit E-06: a transfer moves an existing item, so the charged-item creation redirect must not change its id.
    val added = to.addPreservingAttr(finalItem, assureFullInsertion = false, beginSlot = toSlot).completed
    if (added == 0) {
        return null
    }
    return remove(item.id, added, assureFullRemoval = true, beginSlot = slot)
}

/** Whether [itemId] stacks in this container (same rule as [ItemContainer.add]). */
private fun ItemContainer.stacks(itemId: Int): Boolean =
    key.stackType == ContainerStackType.STACK ||
        (key.stackType != ContainerStackType.NO_STACK && definitions.get(ItemDef::class.java, itemId).stackable)

/**
 * Adds [item] and carries its attributes (charges, degrade state) onto every slot the add created.
 * `ItemContainer.add(Item)` only copies id and amount, so a charged item handed over by trade or
 * given back by death recovery silently lost its charges.
 */
fun ItemContainer.addPreservingAttr(
    item: Item,
    assureFullInsertion: Boolean = true,
    beginSlot: Int = -1,
): ItemTransaction {
    // Bank audit 2026-12-25: an item with its own attributes never joins a stack of the same id (the whole stack got its charges).
    if (item.hasAnyAttr() && item.amount > 0 && stacks(item.id)) {
        val from = maxOf(0, beginSlot)
        val slot = (from until capacity).firstOrNull { this[it] == null } ?: nextFreeSlot
        if (slot == -1) return ItemTransaction(item.amount, 0, emptyList())
        val own = Item(item)
        this[slot] = own
        return ItemTransaction(item.amount, item.amount, listOf(SlotItem(slot, own)))
    }
    // Audit E-06: the item already exists (trade, death recovery), so it keeps its id; its attributes follow below.
    val transaction =
        add(item.id, item.amount, assureFullInsertion = assureFullInsertion, beginSlot = beginSlot, applyCreationRedirect = false)
    if (item.hasAnyAttr()) {
        transaction.items.forEach { it.item.copyAttr(item) }
    }
    return transaction
}

/**
 * Moves up to [amount] of [itemId] from this container into [to], one slot at a time starting at [startSlot] and
 * wrapping round. Every moved stack keeps its *own* attributes (charges, degradation, stored runes) and its id (no
 * creation redirect), so an item that passes through a holding screen comes back exactly as it went in.
 *
 * Bug search 2026-10-02: the price checker, duel stakes and the looting bag moved items as `add(item.id, count)`, which
 * dropped the attributes - a degraded Chaotic or Nex piece came back fully charged ("absent = full") and a trident lost
 * its charges ("absent = 0"). Every holding route moves items through here (audit E-04 began this for the trade screen).
 *
 * Returns the slots of this container that were emptied, in the order they were emptied; [MoveResult.moved] is the
 * amount that actually moved (less than [amount] when [to] filled up).
 */
fun ItemContainer.moveEach(
    to: ItemContainer,
    itemId: Int,
    amount: Int,
    startSlot: Int = 0,
    /** The most slots of [to] that may be in use: a container that may hold less than its size (a beast of burden, NERF-2612). */
    slotLimit: Int = Int.MAX_VALUE,
): MoveResult {
    val emptied = mutableListOf<Int>()
    if (amount <= 0 || capacity <= 0) return MoveResult(0, emptied)
    val start = startSlot.coerceIn(0, capacity - 1)
    var left = amount
    for (slot in (start until capacity) + (0 until start)) {
        if (left <= 0) break
        val held = this[slot] ?: continue
        if (held.id != itemId || held.amount <= 0) continue
        val take = minOf(left, held.amount)
        if (!to.hasRoomWithin(held, slotLimit)) break
        if (!to.addPreservingAttr(Item(held, take), assureFullInsertion = true).hasSucceeded()) break
        if (take >= held.amount) {
            this[slot] = null
            emptied.add(slot)
        } else {
            this[slot] = Item(held, held.amount - take)
        }
        left -= take
    }
    return MoveResult(amount - left, emptied)
}

/** Whether [item] can go in without using more than [slotLimit] slots: a free one is left, or it joins a stack that is there already. */
private fun ItemContainer.hasRoomWithin(
    item: Item,
    slotLimit: Int,
): Boolean =
    slotLimit >= capacity || (0 until capacity).count { this[it] != null } < slotLimit ||
        (!item.hasAnyAttr() && stacks(item.id) && getItemCount(item.id) > 0)

/** What [moveEach] moved: the amount, and the source slots it emptied. */
data class MoveResult(
    val moved: Int,
    val emptied: List<Int>,
)

/**
 * Hands an item that already exists (it left this player's inventory for a holding screen, a stake or a bag) back to
 * [player] with its attributes. Whatever the inventory cannot take is dropped under the player as their own ground
 * item, attributes included - it is never destroyed and never rebuilt from its id alone.
 */
fun giveOrDrop(
    player: Player,
    item: Item,
) {
    val added = player.inventory.addPreservingAttr(item, assureFullInsertion = false).completed
    val left = item.amount - added
    if (left > 0) {
        player.world.spawn(GroundItem(Item(item, left), player.tile, player))
    }
}

/**
 * The attributes that are part of an item's value: charges, degradation, attached/stored contents (blowpipe darts, rune
 * pouch runes) and the broken state. A route that turns the item into its bare id (the Grand Exchange book, a shop's
 * stock) would erase them - and the next owner gets a fully charged, undegraded item ("absent = full" for degrading gear).
 * Bookkeeping attributes (bank tab, a toggle, an attack counter, the death-fee mark) are not value.
 */
val VALUE_STATE_ATTRIBUTES: Set<ItemAttribute> =
    setOf(
        ItemAttribute.CHARGES, ItemAttribute.DEGRADE, ItemAttribute.ATTACHED_ITEM_ID, ItemAttribute.ATTACHED_ITEM_COUNT,
        ItemAttribute.RUNE_POUCH_ID_1, ItemAttribute.RUNE_POUCH_AMOUNT_1, ItemAttribute.RUNE_POUCH_ID_2, ItemAttribute.RUNE_POUCH_AMOUNT_2,
        ItemAttribute.RUNE_POUCH_ID_3, ItemAttribute.RUNE_POUCH_AMOUNT_3, ItemAttribute.RUNE_POUCH_ID_4, ItemAttribute.RUNE_POUCH_AMOUNT_4,
        ItemAttribute.BROKEN,
    )

/** True when this item carries [VALUE_STATE_ATTRIBUTES] that rebuilding it from its id would lose. */
fun Item.carriesState(): Boolean = attr.keys.any { it in VALUE_STATE_ATTRIBUTES }

/** How many of [itemId] this container holds without value state - all an exchange that rebuilds items may take. */
fun ItemContainer.statelessCount(itemId: Int): Int = rawItems.sumOf { if (it != null && it.id == itemId && !it.carriesState()) it.amount else 0 }

/**
 * Removes up to [amount] of [itemId], taking only exemplars without value state (bug search 2026-10-02: the Grand Exchange
 * and shops removed by id, so a used Chaotic or a degraded Moon piece could be sold and came out fresh for its buyer).
 * Returns the amount removed.
 */
fun ItemContainer.removeStateless(
    itemId: Int,
    amount: Int,
): Int {
    var left = amount
    for (slot in 0 until capacity) {
        if (left <= 0) break
        val held = this[slot] ?: continue
        if (held.id != itemId || held.amount <= 0 || held.carriesState()) continue
        val take = minOf(left, held.amount)
        this[slot] = if (take >= held.amount) null else Item(held, held.amount - take)
        left -= take
    }
    return amount - left
}

fun ItemTransaction.revert(from: ItemContainer) {
    items.forEach {
        from.remove(item = it.item, beginSlot = it.slot)
    }
}
