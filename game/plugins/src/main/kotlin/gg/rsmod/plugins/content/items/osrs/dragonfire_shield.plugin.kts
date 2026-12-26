package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.plugins.api.BonusSlot
import gg.rsmod.game.fs.def.ItemDef

/**
 * OSRS-IMPORT Inspect / Check / Empty of the breath-charged shields: Dragonfire shield, Dragonfire ward, Ancient wyvern shield (rules
 * and sources in [DragonfireShield]). Owner live report 2026-09-17c: "dragonfire ward inspect empty unhandled item" - the first build
 * bound the Dragonfire shield alone. The wyvern shield's Empty message is the wiki's; the other wording follows it (ADAPTED).
 */
fun shieldHasOption(
    itemId: Int,
    option: String,
    worn: Boolean,
): Boolean {
    val def = world.definitions.get(ItemDef::class.java, itemId)
    return (if (worn) def.equipmentMenu else def.inventoryMenu).any { it.equals(option, ignoreCase = true) }
}

DragonfireShield.FAMILIES.forEach { family ->
    family.ids.forEach { id ->
        val inspectOption = world.definitions.get(ItemDef::class.java, id).inventoryMenu
            .indexOfFirst { it.equals("Inspect", ignoreCase = true) } + 1
        if (inspectOption > 0 && !world.plugins.hasItemOption(id, inspectOption)) {
            on_item_option(item = id, option = "Inspect") {
                val slot = player.getInteractingItemSlot()
                val item = player.inventory[slot]?.takeIf { it.id == id } ?: return@on_item_option
                // Owner 2026-09-18: Inspect opens the chatbox item dialogue (item sprite + text), not a bare game message.
                player.queue {
                    if (player.inventory[slot] === item) itemMessageBox(DragonfireShield.inspectMessage(item), item = item.id)
                }
            }
        }
        if (shieldHasOption(id, "Check", worn = true)) {
            on_equipment_option(item = id, option = "Check") {
                val item = player.getEquipment(EquipmentType.SHIELD)?.takeIf { it.id == id } ?: return@on_equipment_option
                player.message(DragonfireShield.inspectMessage(item))
            }
        }
        if (shieldHasOption(id, "Empty", worn = false)) {
            on_item_option(item = id, option = "Empty") {
                val slot = player.getInteractingItemSlot()
                val item = player.inventory[slot]?.takeIf { it.id == id } ?: return@on_item_option
                if (DragonfireShield.charges(item) <= 0) {
                    player.message("The ${family.noun} has no charges.")
                    // A charged-id item without charges (spawned, or from before this model) still becomes the uncharged item.
                    player.inventory[slot] = DragonfireShield.withCharges(item, 0)
                    return@on_item_option
                }
                player.inventory[slot] = DragonfireShield.withCharges(item, 0)
                // Jagex config name "dragonslayer_shield_empty" (OSRS Wiki sound list; same id in the 667 cache).
                player.playSound(Sfx.DRAGONSLAYER_SHIELD_EMPTY)
                player.message(family.emptyMessage)
            }
        }
    }
}

// The summed bonuses of a worn ward / wyvern shield follow its charges (stab, slash, crush, ranged defence).
gg.rsmod.game.model.entity.Player.wornBonuses = { item, bonuses ->
    val less = DragonfireShield.bonusCorrection(item)
    if (less != 0) listOf(BonusSlot.DEFENCE_STAB, BonusSlot.DEFENCE_SLASH, BonusSlot.DEFENCE_CRUSH, BonusSlot.DEFENCE_RANGED).forEach { bonuses[it.id] += less }
}

// K12 N11: the worn shield's "Activate" was a dead option (census 2026-10-30) - the dragonfire blast ([DragonfireBlast]).
DragonfireBlast.SHIELDS.forEach { id ->
    if (shieldHasOption(id, "Activate", worn = true)) {
        on_equipment_option(item = id, option = "Activate") {
            DragonfireBlast.activate(player)
        }
    }
}

// Night run 26-12 (a player tried it on live, nothing happened). OSRS Wiki "Bottled dragonbreath": powered, it charges a dragonfire shield
// or ward "to full, consuming the item"; "the ancient wyvern shield cannot be charged with" it.
DragonfireShield.FAMILIES.filter { it.breathCharged }.flatMap { it.ids }.forEach { id ->
    on_item_on_item(item1 = Items.BOTTLED_DRAGONBREATH, item2 = id) {
        val slot = player.inventory.rawItems.indexOfFirst { it?.id == id && DragonfireShield.charges(it) < DragonfireShield.MAX_CHARGES }
        if (slot < 0) {
            player.message("The shield is already fully charged.")
            return@on_item_on_item
        }
        if (player.inventory.remove(Items.BOTTLED_DRAGONBREATH, 1).hasSucceeded()) {
            player.inventory[slot] = DragonfireShield.withCharges(player.inventory[slot]!!, DragonfireShield.MAX_CHARGES)
            player.message("You use the dragonbreath to charge the shield to full.")
        }
    }
}
