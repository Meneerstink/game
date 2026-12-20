package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.item.Item

/**
 * OSRS-ONTBREKEND-2012/03+04 ([OsrsRaidUpgrades]): the upgraded item's own cache option (Holy sanguinesti staff (uncharged) 'Dismantle',
 * Dinh's blazing bulwark 'Revert', Ghommal's avernic defender 'Dismantle') gives the player's base item back in the same slot. The
 * Deadman Points Nigel took are not refunded (asked first). The charged Holy sanguinesti staff has 'Uncharge' (powered staves) instead.
 */
fun optionOf(itemId: Int): String? {
    val menu = world.definitions.get(ItemDef::class.java, itemId).inventoryMenu
    return menu.firstOrNull { it != null && (it.equals("Revert", true) || it.equals("Dismantle", true)) }
}

OsrsRaidUpgrades.REVERT.forEach { (upgraded, base) ->
    val option = optionOf(upgraded) ?: return@forEach
    gg.rsmod.plugins.content.items.ItemActionGuard.selfConfirming(option.lowercase(), upgraded)
    on_item_option(item = upgraded, option = option) {
        val slot = player.getInteractingItemSlot()
        player.queue {
            val baseName = world.definitions.get(ItemDef::class.java, base).name
            if (options("Yes, turn it back into a $baseName.", "No.", title = "The Deadman Points are not refunded.") != 1) return@queue
            val held = player.inventory[slot]?.takeIf { it.id == upgraded } ?: return@queue
            player.inventory[slot] = Item(base, 1).copyAttr(held)
            player.message("You turn it back into a ${baseName.lowercase()}.")
        }
    }
}
