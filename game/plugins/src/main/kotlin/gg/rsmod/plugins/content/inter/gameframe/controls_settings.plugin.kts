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

// SETTINGS-OSRS-ALLSETTINGS (owner 11-12 'precies osrs'): Controls / Audio switch the panel itself, like OSRS 116; the third tab
// opens the 667 graphics window 742 again (owner 11-12 19:1x 'dus de graphic tab terug van 667', ControlsSettings.clickTab).
(0 until 3).forEach { tab ->
    on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.tab(tab)) { ControlsSettings.clickTab(player, tab) }
}
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.LAYOUT_ROW + Ui.ROW_BOX) { ControlsSettings.toggleList(player, Ui.LAYOUT_LIST) }
Ui.LAYOUT_OPTIONS.indices.forEach { option ->
    on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.layoutOption(option)) { ControlsSettings.chooseLayout(player, option) }
}
// The mute icons and the mouse icon act client-side (onClick clientscripts); their op only gives the OSRS menu text.
(Ui.AUDIO_ROWS.indices.map { Ui.audioRow(it) + Ui.SLIDER_ICON } + (Ui.ZOOM + Ui.SLIDER_ICON)).forEach { icon ->
    on_button(interfaceId = Ui.INTERFACE_ID, component = icon) { }
}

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

// SETTINGS-OSRS-ALLSETTINGS (owner 11-12, klikvraag 'precies OSRS'): the bottom button is All Settings again (OSRS 116:32), on every
// tab; it opens the OSRS All Settings window (AllSettings), whose Chat category holds Chat Setup (982).
on_button(interfaceId = Ui.INTERFACE_ID, component = Ui.ALL_SETTINGS) { ControlsSettings.openAllSettings(player) }
