package gg.rsmod.plugins.content.mechanics.poison

import gg.rsmod.game.fs.def.ItemDef

/** AUDIT-2612: weapon poison and the cleaning cloth on every weapon and ammunition that has a poisoned form (see [WeaponPoisoning]). */
on_world_init_late {
    val names = HashMap<Int, String>()
    for (id in 0 until world.definitions.getCount(ItemDef::class.java)) {
        val def = world.definitions.getNullable(ItemDef::class.java, id) ?: continue
        if (def.noted || def.isPlaceholder || def.lendTemplateId > 0 || def.recolourTemplateId > 0) continue
        names[id] = def.name
    }
    WeaponPoisoning.pairs(names).forEach { (clean, mark, poisoned) ->
        val vial = WeaponPoisoning.VIALS.entries.first { it.value == mark }.key
        val label = names.getValue(clean).lowercase()
        on_item_on_item(item1 = vial, item2 = clean) {
            if (WeaponPoisoning.coat(player.inventory, vial, clean, poisoned) > 0) {
                player.message("You poison the $label.")
            } else {
                player.message("You don't have enough inventory space to do that.")
            }
        }
        on_item_on_item(item1 = Items.CLEANING_CLOTH, item2 = poisoned) {
            if (WeaponPoisoning.clean(player.inventory, poisoned, clean) > 0) player.message("You clean the poison from the weapon.")
        }
    }
}
