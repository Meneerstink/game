package gg.rsmod.plugins.content.inter.ge

import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeSounds

/*
 * Grand Exchange item sets (645 + side 644). Messages, the component-space rule and the GE_TRADE_OK / GE_TRADE_ERROR
 * sounds are 2009scape `GrandExchangeInterface` (sets branch).
 */
val geClerk = arrayOf(Npcs.GRAND_EXCHANGE_CLERK, Npcs.GRAND_EXCHANGE_CLERK_2240, Npcs.GRAND_EXCHANGE_CLERK_2241, Npcs.GRAND_EXCHANGE_CLERK_2593)

geClerk.forEach {
    on_npc_option(npc = it, option = "sets", lineOfSightDistance = 2) {
        openGeSets(player)
    }
}

on_interface_close(GE_SETS_INTERFACE) {
    player.closeInterface(interfaceId = GE_SETS_SIDE_INTERFACE)
    player.openInterface(dest = InterfaceDestination.INVENTORY_TAB)
    player.inventory.dirty = true
}

fun setComponents(p: Player, set: GeItemSet?) {
    if (set != null) {
        // RCV-010 C3-b: the 667 cache carries the real components text per set item (enum 1088).
        val text = p.world.definitions.getNullable(gg.rsmod.game.fs.def.EnumDef::class.java, 1088)?.values?.get(set.id) as? String
        if (text != null) {
            p.message(text)
        }
    } else {
        p.message("This isn't a set item.")
    }
}

fun unpackSet(player: Player, set: GeItemSet?) {
    if (set == null) {
        player.message("This isn't a set item.")
        return
    }
    if (!player.inventory.contains(set.id)) {
        return
    }
    // The set itself frees one slot.
    if (player.inventory.freeSlotCount < set.items.size - 1) {
        player.playSound(GrandExchangeSounds.TRADE_ERROR)
        player.message("You don't have enough inventory space for the component parts.")
        return
    }
    if (player.inventory.remove(set.id, 1).hasFailed()) {
        return
    }
    set.items.forEach { itemId ->
        player.inventory.add(itemId, 1)
    }
    player.playSound(GrandExchangeSounds.TRADE_OK)
    player.message("You successfully traded your set for its component items!")
}

fun packSet(player: Player, set: GeItemSet?) {
    if (set == null) {
        return
    }
    if (set.items.any { !player.inventory.contains(it) }) {
        // INTERFACES-OSRS-GROOTTE/38: OSRS packs noted parts into a noted set ([proc,itemsets_draw] inv_total oc_cert; OSRS Wiki
        // "Item set": "If you bring noted items, you will receive a noted set."), one set per click like the unnoted route.
        val notedParts = GeItemSetsOsrs.notedParts(player, set)
        val notedSet = GeItemSetsOsrs.noted(player, set.id)
        if (notedParts != null && notedSet != null) {
            val room = player.inventory.freeSlotCount > 0 || player.inventory.contains(notedSet) ||
                notedParts.any { player.inventory.getItemCount(it) == 1 }
            if (!room) {
                player.playSound(GrandExchangeSounds.TRADE_ERROR)
                player.message("You don't have enough inventory space.")
                return
            }
            notedParts.forEach { player.inventory.remove(it, 1) }
            player.inventory.add(notedSet, 1)
            player.playSound(GrandExchangeSounds.TRADE_OK)
            player.message("You successfully traded your item components for a set!")
            return
        }
        player.playSound(GrandExchangeSounds.TRADE_ERROR)
        player.message("You don't have the parts that make up this set.")
        return
    }
    set.items.forEach { itemId ->
        player.inventory.remove(itemId, 1)
    }
    player.inventory.add(set.id, 1)
    player.playSound(GrandExchangeSounds.TRADE_OK)
    player.message("You successfully traded your item components for a set!")
}

fun handleButton(player: Player, interfaceId: Int) {
    val opcode = player.getInteractingOpcode()
    val itemId = player.getInteractingItemId()
    val set = GeItemSet.values().find { it.id == itemId || it.items.contains(itemId) }

    when (opcode) {
        61 -> setComponents(player, set)
        64 -> {
            when (interfaceId) {
                // N183 (owner 2026-10-22: "uitpakken lukt niet - you don't have the parts"): Exchange on a set in the sets window
                // packs the parts; holding the set without its parts, it unpacks the set instead of refusing.
                GE_SETS_INTERFACE ->
                    if (set != null && set.items.any { !player.inventory.contains(it) } && player.inventory.contains(set.id)) {
                        unpackSet(player, set)
                    } else {
                        packSet(player, set)
                    }
                GE_SETS_SIDE_INTERFACE -> unpackSet(player, set)
            }
            // INTERFACES-OSRS-GROOTTE/07: unpacking from the side changes what the OSRS window can pack.
            if (GeItemSetsOsrs.isOpen(player)) GeItemSetsOsrs.draw(player)
        }
    }
}

/** INTERFACES-OSRS-GROOTTE/07: the OSRS Item Sets window (451 port). */
val OSRS_SETS = GeItemSetsOsrs.iface
if (GeItemSetsOsrs.ported && OSRS_SETS != null) {
    on_interface_close(OSRS_SETS) {
        player.closeInterface(interfaceId = GE_SETS_SIDE_INTERFACE)
        GeItemSetsOsrs.side?.let { player.closeInterface(interfaceId = it) }
        player.openInterface(dest = InterfaceDestination.INVENTORY_TAB)
        player.inventory.dirty = true
    }
    GeItemSetsOsrs.sets.indices.forEach { i ->
        on_button(interfaceId = OSRS_SETS, component = GeItemSetsOsrs.component(i)) {
            val set = GeItemSetsOsrs.sets[i]
            when (player.getInteractingOpcode()) {
                61 -> if (GeItemSetsOsrs.craftable(player, set)) packSet(player, set) else setComponents(player, set)
                25 -> world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, set.id)?.examine?.let { player.message(it) }
            }
            GeItemSetsOsrs.draw(player)
        }
    }
    on_button(interfaceId = OSRS_SETS, component = GeItemSetsOsrs.FILTER) {
        GeItemSetsOsrs.toggleFilter(player)
    }
    // INTERFACES-OSRS-GROOTTE/39: the OSRS side 430 - Unpack (op 1) on a set in that inventory slot, Examine (op 10).
    GeItemSetsOsrs.side?.let { side ->
        for (slot in 0 until 28) {
            on_button(interfaceId = side, component = GeItemSetsOsrs.sideComponent(slot)) {
                val item = player.inventory[slot] ?: return@on_button
                when (player.getInteractingOpcode()) {
                    61 -> {
                        val set = GeItemSetsOsrs.setOf(player, item.id) ?: return@on_button
                        if (item.id == set.id) unpackSet(player, set) else GeItemSetsOsrs.unpackNoted(player, set)
                        GeItemSetsOsrs.draw(player)
                    }
                    25 -> world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, item.id)?.examine?.let { player.message(it) }
                }
            }
        }
    }
    on_button(interfaceId = OSRS_SETS, component = GeItemSetsOsrs.CLOSE) {
        player.closeInterface(interfaceId = OSRS_SETS)
    }
}

on_button(interfaceId = GE_SETS_INTERFACE, component = 0) {
    handleButton(player, GE_SETS_INTERFACE)
}

on_button(interfaceId = GE_SETS_INTERFACE, component = 16) {
    handleButton(player, GE_SETS_INTERFACE)
}

on_button(interfaceId = GE_SETS_SIDE_INTERFACE, component = 0) {
    handleButton(player, GE_SETS_SIDE_INTERFACE)
}

on_button(interfaceId = GE_SETS_SIDE_INTERFACE, component = 16) {
    handleButton(player, GE_SETS_SIDE_INTERFACE)
}
