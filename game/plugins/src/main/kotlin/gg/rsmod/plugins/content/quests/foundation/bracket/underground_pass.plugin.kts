package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.skills.agility.obstacle

// QUESTS-VOLLEDIG 09: Underground Pass. Quest and conversations: B5170UndergroundPass.kt; obstacles: UndergroundPassCaves.kt.

on_world_init {
    val update = CollisionUpdate.Builder()
    update.setType(CollisionUpdate.Type.ADD)
    UndergroundPassCaves.SWAMP_BARRIER.forEach { update.putTile(it, false, *Direction.NESW) }
    world.collision.applyUpdate(update.build())
}

for (koftik in listOf(Npcs.KOFTIK_973, Npcs.KOFTIK_974, Npcs.KOFTIK_975, Npcs.KOFTIK_976)) {
    on_npc_option(koftik, "Talk-to") {
        player.queue {
            if (!FoundationQuests.talk(this, koftik)) chatNpc("This place chills me to the bone. Stay on your guard.", npc = koftik)
        }
    }
}

on_obj_option(obj = Objs.CAVE_ENTRANCE_36000, option = "Enter") { UndergroundPassCaves.enter(player) }
on_obj_option(obj = Objs.UNDERGROUND_PASS_EXIT, option = "Leave") { player.moveTo(UndergroundPassCaves.SURFACE) } // NOT-QUEST-TRAVEL: a cave entrance

UndergroundPassCaves.ARROWS.forEach { (arrow, unlit, lit) ->
    on_item_on_item(Items.DAMP_CLOTH, arrow) { UndergroundPassCaves.wrapArrow(player, arrow, unlit) }
    on_item_on_item(Items.TINDERBOX_590, unlit) { UndergroundPassCaves.lightArrow(player, unlit, lit) }
    on_item_on_obj(obj = Objs.FIRE_32099, item = unlit) { UndergroundPassCaves.lightArrow(player, unlit, lit) }
}

on_obj_option(obj = Objs.GUIDE_ROPE, option = "Fire-at", lineOfSightDistance = 8) { obstacle { UndergroundPassCaves.run { shootGuideRope() } } }
on_obj_option(obj = Objs.LEVER_3241, option = "Pull") { obstacle { UndergroundPassCaves.run { pullBridgeLever() } } }
on_obj_option(obj = 3360, option = "Search") { UndergroundPassCaves.searchFoodCrate(player) }

on_obj_option(obj = Objs.SWAMP, option = "Cross") { obstacle { UndergroundPassCaves.run { crossSwamp(it) } } }
on_obj_option(obj = Objs.PILE_OF_ROCKS, option = "Climb") { UndergroundPassCaves.climbOutOfSwamp(player) }
on_obj_option(obj = Objs.ROCKSLIDE_3309, option = "Climb-over") { obstacle { UndergroundPassCaves.run { climbRockslide(it) } } }
on_obj_option(obj = Objs.ROPE_SWING_36746, option = "Swing-on") { obstacle { UndergroundPassCaves.run { swingOnRope(it) } } }
for (spike in listOf(Objs.OLD_SPIKE, Objs.OLD_SPIKE_32767)) {
    on_item_on_obj(obj = spike, item = Items.ROPE) { obstacle { UndergroundPassCaves.run { balanceOnRope(it) } } }
}
for (pipe in listOf(Objs.OBSTACLE_PIPE_3235, Objs.OBSTACLE_PIPE_3236, Objs.OBSTACLE_PIPE_3237)) {
    on_obj_option(obj = pipe, option = "Squeeze-through") { obstacle { UndergroundPassCaves.run { squeezeThroughPipe(it) } } }
}

on_obj_option(obj = Objs.LEVER_3337, option = "Pull") { obstacle { UndergroundPassCaves.run { pullGridLever() } } }
on_obj_option(obj = Objs.PROTRUDING_ROCKS_3927, option = "Climb") { UndergroundPassCaves.climbOutOfPit(player, player.getInteractingGameObj().tile) }
on_obj_option(obj = Objs.ODD_MARKINGS, option = "Search") { UndergroundPassCaves.disarm(player, player.getInteractingGameObj().tile) }
val watchedAreas = listOf(UndergroundPassCaves.GRID_AREA, UndergroundPassCaves.TRAP_AREA) + UndergroundPassOrbs.ROCK_AREAS
for (area in watchedAreas) {
    on_enter_simple_polygon_area(area) { UndergroundPassCaves.startWatch(player) }
}
on_login {
    if (watchedAreas.any { it.containsTile(player.tile) }) UndergroundPassCaves.startWatch(player)
    UndergroundPassOrbs.ORBS.filter { UndergroundPassOrbs.orbArea(it).containsTile(player.tile) }.forEach { UndergroundPassOrbs.revealOrb(player, it) }
}
on_timer(UndergroundPassCaves.watchTimer) { UndergroundPassCaves.watch(player) }

on_item_on_obj(obj = Objs.MUD_3216, item = Items.SPADE) { UndergroundPassCaves.digThroughMud(player) }
on_obj_option(obj = Objs.CAVE, option = "Enter") { player.moveTo(2393, 9651, 0) } // NOT-QUEST-TRAVEL: a cave entrance
for (cage in listOf(Objs.CAGE_3266, Objs.CAGE_3268)) {
    on_obj_option(obj = cage, option = "Pick-lock") { obstacle { UndergroundPassCaves.run { pickCage(it) } } }
    on_obj_option(obj = cage, option = "Search") { player.message("You find nothing useful.") }
}
on_obj_option(obj = Objs.LEDGE, option = "Cross") { obstacle { UndergroundPassCaves.run { crossLedge() } } }
on_obj_option(obj = Objs.STONE_BRIDGE, option = "Cross") { obstacle { UndergroundPassCaves.run { crossStoneBridge(it) } } }
for (tunnel in listOf(Objs.TUNNEL, Objs.TUNNEL_3219)) {
    on_obj_option(obj = tunnel, option = "Pass-through") { UndergroundPassCaves.useTunnel(player, player.getInteractingGameObj().tile) }
}
for (bridge in listOf(3254, 3255)) {
    on_obj_option(obj = bridge, option = "Cross") { obstacle { UndergroundPassCaves.run { crossBrokenBridge(it) } } }
}

// ---- deel 3: the orbs of light, the wells, the unicorn, the paladins and the slaves (UndergroundPassOrbs.kt) ----------------

UndergroundPassOrbs.ORBS.forEach { orb ->
    on_enter_simple_polygon_area(UndergroundPassOrbs.orbArea(orb)) { UndergroundPassOrbs.revealOrb(player, orb) }
    set_ground_item_condition(orb.item) { UndergroundPassOrbs.mayTakeOrb(player, player.getInteractingGroundItem()) }
    on_item_on_obj(obj = Objs.FURNACE_3294, item = orb.item) { UndergroundPassOrbs.burnOrb(player, orb) }
}
on_obj_option(obj = Objs.FLAT_ROCK_3339, option = "Search") { UndergroundPassOrbs.searchTrappedOrb(player) }
on_obj_option(obj = Objs.FLAT_ROCK, option = "Search") { UndergroundPassOrbs.searchRock(player) }
for (rock in listOf(Objs.FLAT_ROCK, Objs.STALAGMITES_3232)) {
    on_item_on_obj(obj = rock, item = Items.PLANK) { obstacle { UndergroundPassOrbs.run { crossWithPlank(it) } } }
}

on_obj_option(obj = Objs.WELL_32024, option = "Climb-down") { UndergroundPassOrbs.climbDownFirstWell(player) }
on_obj_option(obj = Objs.ROCKPILE, option = "Climb") { UndergroundPassOrbs.climbUpFirstWell(player) }
on_obj_option(obj = Objs.WELL_32023, option = "Search") { UndergroundPassOrbs.searchSecondWell(player) }
on_item_on_obj(obj = Objs.WELL_32023, item = Items.UNICORN_HORN_1487) { UndergroundPassOrbs.offer(player, Items.UNICORN_HORN_1487, UndergroundPass.Flag.HORN) }
UndergroundPassOrbs.BADGES.forEach { (paladin, badge, flag) ->
    on_item_on_obj(obj = Objs.WELL_32023, item = badge) { UndergroundPassOrbs.offer(player, badge, flag) }
    on_npc_option(paladin, "Talk-to") { player.queue { UndergroundPassOrbs.run { talkToPaladin() } } }
}
for (door in listOf(Objs.DOOR_3220, Objs.DOOR_3221)) {
    on_obj_option(obj = door, option = "Open") { UndergroundPassOrbs.enterLair(player) }
}
for (door in listOf(Objs.DOOR_34288, Objs.DOOR_34289)) {
    on_obj_option(obj = door, option = "Open") { UndergroundPassOrbs.leaveLair(player) }
}
on_obj_option(obj = Objs.CAVE_STAIRS, option = "Descend") { UndergroundPassOrbs.descend(player, player.getInteractingGameObj().tile) }
on_obj_option(obj = Objs.CAVE_STAIRS_3223, option = "Ascend") { UndergroundPassOrbs.ascend(player, player.getInteractingGameObj().tile) }
on_obj_option(obj = Objs.CAVE_3224, option = "Enter") { UndergroundPassOrbs.leaveLastCave(player) }

on_npc_option(Npcs.BOULDER_986, "Push") { UndergroundPassOrbs.touchBoulder(player) }
on_npc_option(Npcs.BOULDER_986, 2) { UndergroundPassOrbs.touchBoulder(player) }
on_item_on_npc(item = Items.PIECE_OF_RAILING, npc = Npcs.BOULDER_986) { UndergroundPassOrbs.leverBoulder(player, player.getInteractingNpc()) }
on_obj_option(obj = Objs.CAGE_3267, option = "Search") { UndergroundPassOrbs.searchUnicornCage(player) }
on_obj_option(obj = Objs.SMASHED_CAGE, option = "Search") { UndergroundPassOrbs.searchSmashedCage(player) }

on_npc_killed { killer, npc -> UndergroundPassOrbs.paladinKilled(killer, npc) }
for (slave in UndergroundPassOrbs.SLAVES) {
    on_npc_option(slave, "Talk-to") { player.queue { UndergroundPassOrbs.run { talkToSlave(slave) } } }
}

// ---- deel 4: the dwarves, Kardia, the doll and Iban's temple (UndergroundPassIban.kt) ---------------------------------------

on_npc_option(Npcs.NILOOF, "Talk-to") { player.queue { UndergroundPassIban.run { talkToNiloof() } } }
on_npc_option(Npcs.KLANK, "Talk-to") { player.queue { UndergroundPassIban.run { talkToKlank() } } }
on_npc_option(Npcs.KAMEN, "Talk-to") { player.queue { UndergroundPassIban.run { talkToKamen() } } }
on_npc_option(Npcs.KARDIA, "Talk-to") { player.queue { UndergroundPassIban.run { talkToKardia() } } }
on_npc_option(Npcs.WITCHS_CAT, "Pick-up") { UndergroundPassIban.pickUpCat(player) }
on_npc_option(Npcs.DISCIPLE_OF_IBAN, "Talk-to") { player.queue { UndergroundPassIban.run { talkToDisciple() } } }

on_obj_option(obj = Objs.DOOR_3270, option = "Open") { obstacle { UndergroundPassIban.run { openKardiasDoor(it) } } }
on_obj_option(obj = Objs.DOOR_3270, option = "Knock") { UndergroundPassIban.knock(player) }
on_item_on_obj(obj = Objs.DOOR_3270, item = Items.WITCHS_CAT) { UndergroundPassIban.returnCat(player) }
on_obj_option(obj = Objs.WINDOW, option = "Search") { UndergroundPassIban.lookThroughWindow(player) }
on_obj_option(obj = Objs.CHEST_3272, option = "Open") { UndergroundPassIban.openKardiasChest(player) }

on_item_option(Items.DOLL_OF_IBAN, "Search") { UndergroundPassIban.searchDoll(player) }
UndergroundPassIban.DOLL_PARTS.keys.forEach { part ->
    on_item_on_item(Items.DOLL_OF_IBAN, part) { UndergroundPassIban.bindPart(player, part) }
}
on_npc_killed { killer, npc -> UndergroundPassIban.followerKilled(killer, npc) }
on_obj_option(obj = Objs.CHEST_3274, option = "Open") { UndergroundPassIban.openShadowChest(player) }
for (cage in listOf(Objs.CAGE_3351, Objs.CAGE_3352)) {
    on_obj_option(obj = cage, option = "Search") { UndergroundPassIban.searchCage(player, player.getInteractingGameObj()) }
}

on_item_on_obj(obj = Objs.BARREL_3344, item = Items.BUCKET) { UndergroundPassIban.fillBucket(player) }
on_item_on_obj(obj = Objs.TOMB, item = Items.DWARF_BREW) { UndergroundPassIban.pourBrew(player) }
on_item_on_obj(obj = Objs.TOMB, item = Items.TINDERBOX_590) { UndergroundPassIban.lightTomb(player, player.getInteractingGameObj().tile) }
on_obj_option(obj = Objs.TOMB, option = "Search") { UndergroundPassIban.searchTomb(player, player.getInteractingGameObj().tile) }

for (door in listOf(Objs.DOOR_3333, Objs.DOOR_3334)) {
    on_obj_option(obj = door, option = "Open") { obstacle { UndergroundPassIban.run { openTempleDoor(it) } } }
}
on_item_on_obj(obj = Objs.WELL_3359, item = Items.DOLL_OF_IBAN) { UndergroundPassIban.throwDoll(player) }
on_npc_spawn(Npcs.LORD_IBAN) { npc.timers[UndergroundPassIban.ibanTimer] = 1 }
on_timer(UndergroundPassIban.ibanTimer) { UndergroundPassIban.ibanPulse(npc) }
