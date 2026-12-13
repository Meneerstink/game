package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.game.fs.def.NpcDef

/*
 * Farming tool store ("Exchange" on every tool leprechaun): interface 125 (store) with 126 (inventory side). Component ids, ops and
 * the per-tool varbits 1435-1443/1778/1848 are the 667 cache's own (Void donor, content/skill/farming/FarmingEquipmentStore.kt); the
 * cache's onVarTransmit hooks draw the stored counts from those varbits. Before this the cache offered "Exchange" on 13 leprechauns
 * with nothing bound. Logic + the OSRS window: FarmingToolStore.kt.
 */
val STORE = 125
val SIDE = 126

private val OP1 = 61
private val OP2 = 64
private val OP3 = 4
private val OP4 = 52

/*
 * INTERFACES-OSRS-GROOTTE 04 (08-12): the OSRS window (FarmingToolStore, ported ids from data/cfg/osrsui/interfaces.tsv). The old
 * 667 window 125/126 below stays only for a cache without the port (no table) - same storage, same varbits.
 */
val LEPRECHAUNS =
    world.definitions.getAllKeys(NpcDef::class.java).filter { id ->
        val def = world.definitions.get(NpcDef::class.java, id)
        def.name.equals("Tool leprechaun", ignoreCase = true) && def.options.any { it.equals("Exchange", ignoreCase = true) }
    }

LEPRECHAUNS.forEach { npc ->
    on_npc_option(npc = npc, option = "exchange") {
        FarmingToolStore.open(player)
    }
}

// This tool leprechaun's 667 menu distinguishes tools from potions and teleport.
on_npc_option(npc = Npcs.TOOL_LEPRECHAUN_3121, option = "Exchange-tools") {
    FarmingToolStore.open(player)
}

// Teclyn looks after farming tools at the Lletya patch.
on_npc_option(npc = Npcs.TECLYN, option = "Exchange") {
    FarmingToolStore.open(player)
}

val MAIN = FarmingToolStore.main
val SIDE_PORTED = FarmingToolStore.side
if (FarmingToolStore.ported && MAIN != null && SIDE_PORTED != null) {
    on_interface_close(interfaceId = MAIN) {
        if (player.interfaces.isVisible(SIDE_PORTED)) player.closeInterface(interfaceId = SIDE_PORTED)
        player.openInterface(dest = InterfaceDestination.INVENTORY_TAB)
        player.inventory.dirty = true
    }
    val mainComponents = FarmingToolStore.TOOLS.map(FarmingToolStore::mainLayer) +
        FarmingToolStore.QUANTITY_BUTTONS.keys + FarmingToolStore.DEPOSIT_INVENTORY + FarmingToolStore.CLOSE
    mainComponents.forEach { c ->
        on_button(interfaceId = MAIN, component = c) {
            FarmingToolStore.clickMain(player, c, gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi.opOf(player.getInteractingOpcode()))
        }
    }
    FarmingToolStore.TOOLS.map(FarmingToolStore::sideLayer).forEach { c ->
        on_button(interfaceId = SIDE_PORTED, component = c) {
            FarmingToolStore.clickSide(player, c, gg.rsmod.plugins.content.inter.slayer.SlayerRewardsUi.opOf(player.getInteractingOpcode()))
        }
    }
}

// ---- legacy 667 window (cache without the port) ----
on_interface_close(interfaceId = STORE) {
    if (player.interfaces.isVisible(SIDE)) player.closeInterface(interfaceId = SIDE)
    player.openInterface(dest = InterfaceDestination.INVENTORY_TAB)
    player.inventory.dirty = true
}

on_button(interfaceId = STORE, component = 34) {
    player.closeInterface(STORE)
}

FarmingToolStore.TOOLS.filter { it.legacyStore >= 0 }.forEach { tool ->
    on_button(interfaceId = STORE, component = tool.legacyStore) {
        val stored = tool.stored(player)
        if (stored == 0) return@on_button
        when (player.getInteractingOpcode()) {
            OP1 -> FarmingToolStore.withdraw(player, tool, 1)
            OP2 -> FarmingToolStore.withdraw(player, tool, 5)
            OP3 -> FarmingToolStore.withdraw(player, tool, stored)
            // ROOT_CAUSES 92 (2026-09-30): asked with the store open - a STANDARD task would never run.
            OP4 -> player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) { FarmingToolStore.withdraw(player, tool, inputInt("Enter amount:")) }
        }
    }

    on_button(interfaceId = SIDE, component = tool.legacySide) {
        when (player.getInteractingOpcode()) {
            OP1 -> FarmingToolStore.store(player, tool, 1)
            OP2 -> FarmingToolStore.store(player, tool, 5)
            OP3 -> FarmingToolStore.store(player, tool, Int.MAX_VALUE)
            OP4 -> player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) { FarmingToolStore.store(player, tool, inputInt("Enter amount:")) }
        }
    }
}
