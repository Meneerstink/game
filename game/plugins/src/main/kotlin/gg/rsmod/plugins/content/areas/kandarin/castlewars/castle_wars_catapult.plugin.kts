package gg.rsmod.plugins.content.areas.kandarin.castlewars

/* SNELPLAN 31-12: catapults, their repair and the flares ([CastleWarsCatapult] has the rules and the sources). */

CastleWarsCatapult.Catapult.values().forEach { catapult ->
    on_obj_option(obj = catapult.working, option = "Operate") { CastleWarsCatapult.operate(player, catapult) }
    on_item_on_obj(obj = catapult.working, item = Items.TINDERBOX_590) { CastleWarsCatapult.setAlight(player, catapult, player.getInteractingGameObj()) }
    on_item_on_obj(obj = catapult.working, item = Items.EXPLOSIVE_POTION) { CastleWarsCatapult.blowUp(player, catapult, player.getInteractingGameObj()) }
    on_item_on_obj(obj = catapult.burning, item = Items.BUCKET_OF_WATER) { CastleWarsCatapult.putOut(player, catapult, player.getInteractingGameObj()) }
    on_obj_option(obj = catapult.damaged, option = "Repair") { CastleWarsCatapult.repair(player, catapult, player.getInteractingGameObj()) }
    on_item_on_obj(obj = catapult.damaged, item = Items.TOOLKIT_4051) { CastleWarsCatapult.repair(player, catapult, player.getInteractingGameObj()) }
}
CastleWarsCatapult.SQUARES.keys.forEach { square ->
    on_button(interfaceId = CastleWarsCatapult.INTERFACE, component = square) { CastleWarsCatapult.aim(player, square) }
}
on_button(interfaceId = CastleWarsCatapult.INTERFACE, component = CastleWarsCatapult.FIRE_BUTTON) { CastleWarsCatapult.fire(player) }

listOf(Objs.FLARES_TABLE, Objs.FLARES_TABLE_2207).forEach { table ->
    on_obj_option(obj = table, option = "Take-1") { player.inventory.add(Items.FLARE, 1) }
    on_obj_option(obj = table, option = "Take-5") { player.inventory.add(Items.FLARE, 5) }
}
on_item_option(item = Items.FLARE, option = "Ignite") { CastleWarsCatapult.ignite(player, player.getInteractingItemSlot()) }
