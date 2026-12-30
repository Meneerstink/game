package gg.rsmod.plugins.content.items.packs

PackData.values().forEach { pack ->
    on_item_option(pack.pack, "open") { PackOpening.open(player, pack, 1) }
    on_item_option(pack.pack, "open-all") { PackOpening.open(player, pack, player.inventory.getItemCount(pack.pack)) }
}
