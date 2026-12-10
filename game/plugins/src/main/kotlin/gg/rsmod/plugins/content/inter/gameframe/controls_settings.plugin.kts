package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool as Ui
import gg.rsmod.plugins.content.mechanics.run.RunEnergy

/*
 * CONTROLS-SETTINGS (owner 2026-11-28/29, design v3): the OSRS Controls Settings panel is the Settings tab (InterfaceDestination
 * SETTINGS_TAB = Ui.INTERFACE_ID); ControlsSettings holds the logic.
 */
gg.rsmod.plugins.api.ext.PaneMountHooks.register(Ui.INTERFACE_ID) { p -> ControlsSettings.afterMount(p) }

on_login {
    // 29-11 (nalopen instellingen): login handlers run in plugin order - this one ran before AcceptAid's, so the Accept Aid button
    // showed 'off' after login while varp 427 was on. applyDefault is idempotent (once per account), so apply it here first.
    gg.rsmod.plugins.content.mechanics.aid.AcceptAid.applyDefault(player)
    ControlsSettings.applyFixedSettings(player)
    ControlsSettings.afterMount(player)
}

// Tabs: Controls = this panel, Audio = the 667 sound window (743), Display = the 667 graphics window (742).
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.tab(0)) { ControlsSettings.closeList(player) }
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.tab(1)) { player.openInterface(743, InterfaceDestination.MAIN_SCREEN) }
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.tab(2)) { player.openInterface(742, InterfaceDestination.MAIN_SCREEN) }

on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.SKULL) { ControlsSettings.toggleSkullPrevention(player) }
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.PLAYER_ROW + Ui.ROW_BOX) { ControlsSettings.toggleList(player, Ui.PLAYER_LIST) }
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.NPC_ROW + Ui.ROW_BOX) { ControlsSettings.toggleList(player, Ui.NPC_LIST) }
Ui.OPTIONS.indices.forEach { option ->
    on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.option(Ui.PLAYER_LIST, option)) { ControlsSettings.choose(player, Ui.PLAYER_LIST, option) }
    on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.option(Ui.NPC_LIST, option)) { ControlsSettings.choose(player, Ui.NPC_LIST, option) }
}

on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.ACCEPT_AID) { ControlsSettings.toggleAcceptAid(player) }
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.RUN) {
    RunEnergy.toggle(player)
    ControlsSettings.renderRun(player)
}
// House Options and Key Bindings: the same routes as the old tab's buttons (261:8 / 261:23).
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.HOUSE) { gg.rsmod.plugins.content.areas.poh.HouseOptions.open(player) }
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.KEYS) { KeybindingUi.open(player) }

// 10-12 TANDWIEL-MENU-OPSCHONEN (eigenaar, mock v5 B): the bottom button is Chat Setup (982); All Settings (the old tab 261) is gone.
// 982's Back/close button (982:5) returns here (settings_tab.plugin.kts).
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.CHAT_SETUP) { ControlsSettings.openChatSetup(player) }
