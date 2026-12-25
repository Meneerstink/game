package gg.rsmod.plugins.content.areas.digsite

import gg.rsmod.plugins.content.quests.foundation.bracket.DigSiteTalk

// Missing from the region's old spawn list. OSRS Wiki Panning guide map: 3376,3379; native 667 npc620.
spawn_npc(npc = Npcs.PANNING_GUIDE, x = 3376, z = 3379)
on_npc_option(Npcs.PANNING_GUIDE, "Talk-to") {
    player.queue { with(DigSiteTalk) { panningGuide() } }
}

fun panHere(player: Player, slot: Int = player.inventory.getItemIndex(Items.PANNING_TRAY, skipAttrItems = false)) {
    if (player.attr[Panning.PERMISSION] != true) {
        player.queue { with(DigSiteTalk) { panningRefused() } }
    } else Panning.pan(player, slot)
}

on_obj_option(Objs.PANNING_POINT, "Pan") { panHere(player) }
on_item_on_obj(obj = Objs.PANNING_POINT, item = Items.PANNING_TRAY) {
    val slot = player.getInteractingItemSlot()
    val held = player.attr[gg.rsmod.game.model.attr.INTERACTING_ITEM]?.get() ?: return@on_item_on_obj
    if (player.inventory[slot] === held && held.id == Items.PANNING_TRAY) panHere(player, slot)
}

on_item_option(Items.PANNING_TRAY, "Search") { player.message("An empty tray for panning.") }
on_item_option(Items.PANNING_TRAY_679, "Search") {
    val slot = player.getInteractingItemSlot()
    val held = player.inventory[slot] ?: return@on_item_option
    Panning.search(player, slot, held)
}
Panning.TEA.forEach { tea ->
    on_item_on_npc(item = tea, npc = Npcs.PANNING_GUIDE) {
        val slot = player.getInteractingItemSlot()
        val held = player.attr[gg.rsmod.game.model.attr.INTERACTING_ITEM]?.get() ?: return@on_item_on_npc
        if (Panning.bribe(player, slot, held)) player.queue { with(DigSiteTalk) { thanksForTea() } }
    }
}
// The nuggets go to the archaeological expert: dig_site.plugin.kts (every item used on him answers there).
