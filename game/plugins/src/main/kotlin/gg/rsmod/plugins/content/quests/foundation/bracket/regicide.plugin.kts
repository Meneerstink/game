package gg.rsmod.plugins.content.quests.foundation.bracket

// QUESTS-VOLLEDIG 10: Regicide. Quest: B5170Regicide.kt; conversations: RegicideTalk.kt; world: RegicideWorld.kt; bomb: RegicideBomb.kt.

on_obj_option(obj = Objs.WELL_4004, option = "Climb-down") { RegicideWorld.climbIntoWell(player, fromEast = true) }
on_obj_option(obj = Objs.WELL_4005, option = "Climb-down") { RegicideWorld.climbIntoWell(player, fromEast = false) }
on_obj_option(obj = Objs.CAVE_EXIT_4007, option = "Exit") { RegicideWorld.leaveCave(player) }
on_obj_option(obj = Objs.CAVE_ENTRANCE_4006, option = "Enter") { RegicideWorld.enterCave(player) }
on_obj_option(obj = Objs.TRACKS, option = "Follow") { RegicideWorld.followTracks(player) }
on_obj_option(obj = Objs.TENT_FLAP, option = "Enter") { player.queue { with(RegicideTalk) { tent() } } }

on_enter_simple_polygon_area(RegicideWorld.ARRIVAL_AREA) { RegicideWorld.arrive(player) }
on_enter_simple_polygon_area(RegicideWorld.CAMP_AREA) { RegicideWorld.findCamp(player) }
on_enter_simple_polygon_area(RegicideWorld.CASTLE_AREA) { RegicideWorld.meetArianwyn(player) }

on_login { RegicideWorld.scheduleMessenger(player) }
on_timer(RegicideWorld.messengerTimer) { RegicideWorld.messengerArrives(player) }

// Koftik at the well (Darkan caveguide7) and the camp's guards.
spawn_npc(npc = Npcs.KOFTIK_1209, x = 2012, z = 4712, height = 1, direction = Direction.SOUTH)
on_npc_option(Npcs.KOFTIK_1209, "Talk-to") { player.queue { with(RegicideWorld) { koftikAtWell(Npcs.KOFTIK_1209) } } }
for (guard in listOf(Npcs.TYRAS_GUARD_1203, Npcs.TYRAS_GUARD_1204, Npcs.TYRAS_GUARD_1206)) {
    on_npc_option(guard, "Talk-to") { player.queue { with(RegicideTalk) { campGuard(guard, atTent = guard == Npcs.TYRAS_GUARD_1206) } } }
}
on_npc_option(Npcs.TYRAS_GUARD_7120, "Talk-to") { player.queue { with(RegicideTalk) { lazyGuard(Npcs.TYRAS_GUARD_7120) } } }
on_item_on_npc(item = Items.COOKED_RABBIT, npc = Npcs.TYRAS_GUARD_7120) { player.queue { with(RegicideTalk) { feedGuard(Npcs.TYRAS_GUARD_7120) } } }

on_item_option(Items.KINGS_MESSAGE, "Read") { RegicideWorld.readKingsMessage(player) }
on_item_option(Items.IORWERTHS_MESSAGE, "Read") { RegicideWorld.readSealedMessage(player) }

// Ingredients. Barrels: OSRS Wiki "Barrel" (Tyras Camp, Iorwerth Camp, the orchard west of the Combat Training Camp; respawn 30 seconds).
for ((x, z) in listOf(2184 to 3139, 2189 to 3140, 2190 to 3144, 2208 to 3259, 2205 to 3257, 2487 to 3371)) {
    spawn_item(item = Items.BARREL_3216, amount = 1, x = x, z = z, respawnCycles = 50)
}
for (rock in listOf(Objs.SULPHUR_3962, Objs.SULPHUR_3963, Objs.SULPHUR_3964)) {
    on_obj_option(obj = rock, option = "Take") { RegicideBomb.takeSulphur(player) }
}
on_obj_option(obj = Objs.TAR, option = "Take") { player.message("You need something to hold the coal tar.") }
on_item_on_obj(obj = Objs.TAR, item = Items.BARREL_3216) { RegicideBomb.fillWithTar(player) }
on_item_on_item(Items.PESTLE_AND_MORTAR, Items.SULPHUR) { RegicideBomb.grindSulphur(player) }
on_item_on_item(Items.PESTLE_AND_MORTAR, Items.QUICKLIME) { RegicideBomb.grindQuicklime(player) }
on_item_on_obj(obj = Objs.SMALL_FURNACE, item = Items.LIMESTONE) { player.message("This furnace is not hot enough to make quicklime.") }
on_item_on_item(Items.BARREL_OF_NAPHTHA, Items.GROUND_SULPHUR) { RegicideBomb.mix(player, Items.BARREL_OF_NAPHTHA, Items.GROUND_SULPHUR, Items.NAPHTHA_MIX) }
on_item_on_item(Items.BARREL_OF_NAPHTHA, Items.POT_OF_QUICKLIME) { RegicideBomb.mix(player, Items.BARREL_OF_NAPHTHA, Items.POT_OF_QUICKLIME, Items.NAPHTHA_MIX_3223) }
on_item_on_item(Items.NAPHTHA_MIX, Items.POT_OF_QUICKLIME) { RegicideBomb.mix(player, Items.NAPHTHA_MIX, Items.POT_OF_QUICKLIME, RegicideBomb.UNFUSED) }
on_item_on_item(Items.NAPHTHA_MIX_3223, Items.GROUND_SULPHUR) { RegicideBomb.mix(player, Items.NAPHTHA_MIX_3223, Items.GROUND_SULPHUR, RegicideBomb.UNFUSED) }
on_item_on_item(RegicideBomb.UNFUSED, Items.STRIP_OF_CLOTH) { RegicideBomb.addFuse(player) }

// The fractional still of Rimmington.
on_obj_option(obj = Objs.FRACTIONALIZING_STILL, option = "Operate") { RegicideBomb.openStill(player, player.getInteractingGameObj().tile) }
on_item_on_obj(obj = Objs.FRACTIONALIZING_STILL, item = Items.BARREL_OF_COALTAR) { RegicideBomb.fillStill(player) }
for (button in listOf(RegicideBomb.COAL_BUTTON, RegicideBomb.LESS_PRESSURE, RegicideBomb.MORE_PRESSURE, RegicideBomb.LESS_TAR, RegicideBomb.MORE_TAR)) {
    on_button(RegicideBomb.STILL, button) { RegicideBomb.press(player, button) }
}
on_button(RegicideBomb.STILL, 8) { RegicideBomb.closeStill(player) }

for (part in listOf(3976, 3977, 3978)) {
    for (barrel in listOf(RegicideBomb.BOMB, RegicideBomb.UNFUSED)) {
        on_item_on_obj(obj = part, item = barrel) { RegicideWorld.fireCatapult(player, player.getInteractingGameObj()) }
    }
}
