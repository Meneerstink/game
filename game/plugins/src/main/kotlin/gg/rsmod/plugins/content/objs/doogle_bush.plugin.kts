package gg.rsmod.plugins.content.objs

// Doogle bush south of Varrock (3154,3398; Gertrude's Cat): "Pick-leaf" did nothing. Source: 2009scape DoogleLeafInteraction.kt.
on_obj_option(obj = Objs.DOOGLE_BUSH, option = "pick-leaf") {
    if (player.inventory.add(Items.DOOGLE_LEAVES, assureFullInsertion = true).hasSucceeded()) {
        player.message("You pick some doogle leaves.")
    } else {
        player.message("You don't have enough space in your inventory.")
    }
}
