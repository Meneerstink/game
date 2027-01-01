package gg.rsmod.plugins.content.inter.ge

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

fun handleButton(player: Player, interfaceId: Int) {
    val opcode = player.getInteractingOpcode()
    val itemId = player.getInteractingItemId()
    val def = player.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, itemId)
    val unnoted = if (def != null && def.noteTemplateId > 0) def.noteLinkId else itemId
    val set = GeItemSet.values().find { it.id == unnoted || it.items.contains(unnoted) }

    when (opcode) {
        61 -> setComponents(player, set)
        64 -> {
            when (interfaceId) {
                // N183 (owner 2026-10-22: "uitpakken lukt niet - you don't have the parts"): Exchange on a set in the sets window
                // packs the parts; holding the set without its parts, it unpacks the set instead of refusing.
                GE_SETS_INTERFACE -> {
                    if (set == null) return
                    val missingParts = set.items.any { !player.inventory.contains(it) }
                    when {
                        missingParts && player.inventory.contains(set.id) -> unpackSet(player, set)
                        missingParts && set.unpackNoted(player) -> Unit
                        else -> packSet(player, set)
                    }
                }
                GE_SETS_SIDE_INTERFACE -> {
                    if (itemId == unnoted) unpackSet(player, set)
                    else if (set?.id == unnoted) set.unpackNoted(player)
                }
            }
        }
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
