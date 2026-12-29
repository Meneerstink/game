package gg.rsmod.plugins.content.items.store

// Not used up: what these items do is not decided yet (STORE-ITEMS-2912).
StoreItems.ALL.forEach { (item, look) ->
    look.second.forEach { option -> on_item_option(item, option = option.lowercase()) { player.message(StoreItems.notYet(option)) } }
}
