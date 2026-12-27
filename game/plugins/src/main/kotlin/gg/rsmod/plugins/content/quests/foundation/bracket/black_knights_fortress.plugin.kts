package gg.rsmod.plugins.content.quests.foundation.bracket

// QUESTS-VOLLEDIG/20 Black Knights' Fortress (donors Darkan and 2009scape blackknightsfortress): only bindings, the rules are in
// [BlackKnightsFortress]. The large front door and the secret walls: mechanics/doors; the ladders: object teleports.

on_login { BlackKnightsFortress.syncCauldron(player) }

on_obj_option(2337, "Open") {
    val door = player.getInteractingGameObj()
    player.queue { BlackKnightsFortress.guardDoor(this, door) }
}
on_obj_option(2338, "Open") {
    val door = player.getInteractingGameObj()
    player.queue { BlackKnightsFortress.meetingDoor(this, door) }
}

listOf(Items.CABBAGE, Items.CABBAGE_1967).forEach { cabbage ->
    on_item_on_obj(obj = 2336, item = cabbage) { player.queue { BlackKnightsFortress.dropCabbage(this, cabbage) } }
}
