package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.ExamineEntityType
import gg.rsmod.plugins.api.ext.*

/**
 * CONSTRUCTION-99 deel 6: the menagerie's pet house window ([PohMenagerie]; Darkan `PetHouse` buttons on 879 / 878).
 */
register_container_key(PohMenagerie.KEY)

on_button(PohMenagerie.WINDOW, PohMenagerie.WINDOW_CLOSE) { PohMenagerie.close(player) }

on_interface_close(PohMenagerie.WINDOW) { PohMenagerie.onClosed(player) }

// Withdraw (op1) / Examine (op10) on a stored pet.
on_button(PohMenagerie.WINDOW, PohMenagerie.WINDOW_GRID) p@{
    val slot = player.getInteractingSlot()
    val house = PohMenagerie.container(player)
    if (slot !in 0 until house.capacity) return@p
    val item = house[slot] ?: return@p
    if (player.getInteractingOpcode() == 25) {
        world.sendExamine(player, item.id, ExamineEntityType.ITEM)
        return@p
    }
    PohMenagerie.withdraw(player, slot)
}

// Store (op1) / Examine (op10) on an inventory slot.
on_button(PohMenagerie.SIDE, PohMenagerie.SIDE_GRID) p@{
    val slot = player.getInteractingSlot()
    if (slot !in 0 until player.inventory.capacity) return@p
    val item = player.inventory[slot] ?: return@p
    if (player.getInteractingOpcode() == 25) {
        world.sendExamine(player, item.id, ExamineEntityType.ITEM)
        return@p
    }
    // INTERFACES-OSRS-GROOTTE/10: the same side panel serves the OSRS costume-room window 675.
    if (PohCostumeOsrs.isOpen(player)) {
        PohCostumeOsrs.storeSlot(player, slot)
        return@p
    }
    PohMenagerie.store(player, slot)
}

// PET-HOUSE-GEBRUIK: a pet used on the pet house is stored, as with "Store".
PohMenagerie.HOUSE_IDS.forEach { house ->
    on_any_item_on_obj(house) { PohMenagerie.use(player, player.getInteractingItemSlot()) }
}

// INTERFACES-OSRS-GROOTTE 02: the ported OSRS window 211 - Take (op1) / Examine (op10) on a pet, Toggle on "Allow pets to roam".
PohMenagerie.PORTED?.let { ported ->
    on_button(ported, PohMenagerie.PORTED_CLOSE) { PohMenagerie.close(player) }
    on_interface_close(ported) { PohMenagerie.onClosed(player) }
    on_button(ported, PohMenagerie.PORTED_ROAMING) { PohMenagerie.toggleRoaming(player) }
    for (slot in 0 until PohMenagerie.KEY.capacity) {
        on_button(ported, PohMenagerie.PORTED_PETS + slot) p@{
            val item = PohMenagerie.container(player)[slot] ?: return@p
            if (player.getInteractingOpcode() == 25) {
                world.sendExamine(player, item.id, ExamineEntityType.ITEM)
                return@p
            }
            PohMenagerie.withdraw(player, slot)
        }
    }
}
