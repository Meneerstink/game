package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.plugins.content.quests.foundation.FoundationQuests

on_npc_option(Npcs.OLD_CRONE, "Talk-to") {
    player.queue {
        if (!FoundationQuests.talk(this, Npcs.OLD_CRONE)) chatNpc("It's been a quiet day here.")
    }
}

on_item_on_item(Items.HAMMER, Items.SELECTED_IRON) { AnimalMagnetism.hammerIron(player) }
on_item_on_item(Items.A_PATTERN, intArrayOf(Items.HARD_LEATHER, Items.POLISHED_BUTTONS)) { AnimalMagnetism.sewContainer(player) }
on_item_option(Items.RESEARCH_NOTES_10492, "Translate") { AnimalMagnetism.openNotes(player) }

for (index in 0..8) {
    for (component in listOf(39 + index * 2, 40 + index * 2)) {
        on_button(AnimalMagnetism.NOTES_INTERFACE, component) { AnimalMagnetism.toggleNote(player, index) }
    }
}
on_button(AnimalMagnetism.NOTES_INTERFACE, 2) { player.closeInterface(AnimalMagnetism.NOTES_INTERFACE) }

on_logout { AnimalMagnetism.dismissChase(player) }
