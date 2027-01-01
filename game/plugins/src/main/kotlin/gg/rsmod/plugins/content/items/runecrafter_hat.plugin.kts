package gg.rsmod.plugins.content.items

/* HANDIG-0101: "Goggles" on a Runecrafter hat puts them up or down (two looks of one hat). */
SkillOutfits.RUNECRAFTER.filter { it.size == 2 }.forEach { looks ->
    looks.forEach { hat ->
        on_item_option(hat, "goggles") {
            val slot = player.getInteractingItemSlot()
            if (player.inventory[slot]?.id == hat) player.inventory[slot] = Item(looks.first { it != hat })
        }
    }
}
