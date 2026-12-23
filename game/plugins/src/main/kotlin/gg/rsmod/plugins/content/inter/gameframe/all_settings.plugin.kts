package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.tools.importer.AllSettingsData as D
import gg.rsmod.plugins.content.mechanics.exchange.ItemExaminePrice

on_world_init {
    world.itemExaminePrice = ItemExaminePrice::line
}

/*
 * SETTINGS-OSRS-ALLSETTINGS (owner 11-12): the OSRS All Settings window (interface 1288); AllSettings holds the logic.
 */
on_button(interfaceId = D.INTERFACE_ID, component = gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.CLOSE) {
    AllSettings.closeDropdown(player)
    player.closeInterface(D.INTERFACE_ID)
}

D.CATEGORIES.indices.forEach { category ->
    on_button(interfaceId = D.INTERFACE_ID, component = D.tab(category) + D.TAB_CLICK) { AllSettings.selectCategory(player, category) }
}

D.SLOTS.forEach { slot ->
    val click = AllSettings.click(slot) ?: return@forEach
    on_button(interfaceId = D.INTERFACE_ID, component = click) { AllSettings.clickRow(player, slot) }
}

(0 until D.DROPDOWN_OPTIONS).forEach { option ->
    on_button(interfaceId = D.INTERFACE_ID, component = D.dropdownOption(option) + 2) { AllSettings.chooseOption(player, option) }
}
on_button(interfaceId = D.INTERFACE_ID, component = D.DROPDOWN_CLOSE) { AllSettings.closeDropdown(player) }

on_button(interfaceId = D.INTERFACE_ID, component = D.HIDE_LOCKED) { AllSettings.toggleHideLocked(player) }
on_button(interfaceId = D.INTERFACE_ID, component = D.LESS_INFO) { AllSettings.toggleInfoMode(player) }
on_button(interfaceId = D.INTERFACE_ID, component = D.SEARCH_BAR) { AllSettings.startSearch(player) }

// The colour picker (ALLSETTINGS-BUGS-2212/08)
listOf(D.PICKER_CLOSE to false, D.PICKER_CANCEL to false, D.PICKER_SAVE to true).forEach { (component, save) ->
    on_button(interfaceId = D.INTERFACE_ID, component = component) { AllSettings.closePicker(player, save) }
}
(0 until D.PICKER_FIELDS).forEach { field ->
    on_button(interfaceId = D.INTERFACE_ID, component = D.pickerField(field) + D.PICKER_FIELD_CLICK) { AllSettings.typeColour(player, field) }
}
(0 until D.PICKER_SQUARES).forEach { square ->
    on_button(interfaceId = D.INTERFACE_ID, component = D.pickerSquare(square)) { AllSettings.pickSquare(player, square) }
}
