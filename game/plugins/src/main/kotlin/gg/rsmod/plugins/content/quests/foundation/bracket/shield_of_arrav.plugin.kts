package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing

on_obj_options(Objs.BOOKCASE_2402, options = arrayOf("Search", "Check")) {
    ShieldOfArrav.searchShelf(player)
}

on_item_option(Items.BOOK, "Read") { ShieldOfArrav.readBook(player) }

on_npc_killed { killer, npc ->
    if (npc.id == Npcs.JONNY_THE_BEARD) ShieldOfArrav.jonnyDefeated(killer, npc.tile)
}

for ((closed, opened, phoenix) in listOf(
    Triple(Objs.CHEST_2403, Objs.CHEST_2404, true),
    Triple(Objs.CUPBOARD_2400, Objs.CUPBOARD_2401, false),
)) {
    val location = if (phoenix) ShieldOfArrav.phoenixChest else ShieldOfArrav.blackArmCupboard
    on_obj_option(closed, "Open") {
        val container = player.getInteractingGameObj()
        if (container.tile.sameAs(location)) {
            world.spawnTemporaryObject(DynamicObject(opened, container.type, container.rot, container.tile), 50, DynamicObject(container))
        }
    }
    on_obj_option(opened, "Search") {
        if (player.getInteractingGameObj().tile.sameAs(location)) ShieldOfArrav.searchShieldContainer(player, phoenix)
    }
}

on_obj_option(Objs.DOOR_2397, "Open") {
    val door = player.getInteractingGameObj()
    if (door.tile.sameAs(Tile(3247, 9779)) && player.tile.z >= door.tile.z && !ShieldOfArrav.phoenixAccess(player)) {
        player.message("Straven only lets Phoenix Gang members past this door.")
        return@on_obj_option
    }
    player.queue { DoorCrossing.enter(this, player, door, openedId = door.id) }
}

on_obj_option(Objs.DOOR_2399, "Open") {
    val door = player.getInteractingGameObj()
    if (door.tile.sameAs(Tile(3185, 3388)) && player.tile.z >= door.tile.z && !ShieldOfArrav.blackArmAccess(player)) {
        player.message("The door is locked. Ask Charlie about the Black Arm Gang.")
        return@on_obj_option
    }
    player.queue { DoorCrossing.enter(this, player, door, openedId = door.id) }
}

on_obj_option(Objs.DOOR_2398, "Open") {
    val door = player.getInteractingGameObj()
    if (door.tile.sameAs(Tile(3251, 3386)) && player.tile.z >= door.tile.z && !player.inventory.contains(Items.WEAPON_STORE_KEY)) {
        player.message("The weapon store is locked. You need the store key.")
        return@on_obj_option
    }
    player.queue { DoorCrossing.enter(this, player, door, openedId = door.id) }
}

on_item_on_obj(Objs.DOOR_2398, Items.WEAPON_STORE_KEY) {
    val door = player.getInteractingGameObj()
    if (player.inventory.contains(Items.WEAPON_STORE_KEY)) {
        player.queue { DoorCrossing.enter(this, player, door, openedId = door.id) }
    }
}

set_ground_item_condition_with_method(Items.PHOENIX_CROSSBOW) { telekinetic ->
    ShieldOfArrav.mayTakeCrossbow(player, player.getInteractingGroundItem().tile, telekinetic)
}

for (item in listOf(Items.WEAPON_STORE_KEY, Items.HALF_CERTIFICATE, Items.HALF_CERTIFICATE_11174)) {
    on_item_on_player(item) { ShieldOfArrav.shareItem(player, player.getInteractingPlayer(), item) }
}

on_item_on_item(Items.HALF_CERTIFICATE, Items.HALF_CERTIFICATE_11174) {
    ShieldOfArrav.combineCertificate(player)
}
