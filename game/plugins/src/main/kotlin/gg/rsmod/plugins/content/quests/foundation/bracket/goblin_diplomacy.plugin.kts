package gg.rsmod.plugins.content.quests.foundation.bracket

listOf(Objs.CRATE_16559, Objs.CRATE_16560, Objs.CRATE_16561).forEachIndexed { index, id ->
    on_obj_option(id, "Search") {
        GoblinDiplomacy.searchCrate(player, index)
    }
}

on_item_on_item(Items.RED_DYE, Items.YELLOW_DYE) {
    GoblinDiplomacy.mix(player, Items.RED_DYE, Items.YELLOW_DYE, Items.ORANGE_DYE)
}
on_item_on_item(Items.GOBLIN_MAIL, Items.ORANGE_DYE) {
    GoblinDiplomacy.mix(player, Items.GOBLIN_MAIL, Items.ORANGE_DYE, Items.ORANGE_GOBLIN_MAIL)
}
on_item_on_item(Items.GOBLIN_MAIL, Items.BLUE_DYE) {
    GoblinDiplomacy.mix(player, Items.GOBLIN_MAIL, Items.BLUE_DYE, Items.BLUE_GOBLIN_MAIL)
}
