package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.plugins.content.skills.agility.obstacle

// QUESTS-VOLLEDIG 09: Underground Pass. Quest and conversations: B5170UndergroundPass.kt; obstacles: UndergroundPassCaves.kt.

on_world_init {
    val update = CollisionUpdate.Builder()
    update.setType(CollisionUpdate.Type.ADD)
    UndergroundPassCaves.SWAMP_BARRIER.forEach { update.putTile(it, false, *Direction.NESW) }
    world.collision.applyUpdate(update.build())
}

on_obj_option(obj = Objs.CAVE_ENTRANCE_36000, option = "Enter") { UndergroundPassCaves.enter(player) }
on_obj_option(obj = Objs.UNDERGROUND_PASS_EXIT, option = "Leave") { player.moveTo(UndergroundPassCaves.SURFACE) }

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
for (area in listOf(UndergroundPassCaves.GRID_AREA, UndergroundPassCaves.TRAP_AREA)) {
    on_enter_simple_polygon_area(area) { UndergroundPassCaves.startWatch(player) }
}
on_login {
    if (UndergroundPassCaves.GRID_AREA.containsTile(player.tile) || UndergroundPassCaves.TRAP_AREA.containsTile(player.tile)) {
        UndergroundPassCaves.startWatch(player)
    }
}
on_timer(UndergroundPassCaves.watchTimer) { UndergroundPassCaves.watch(player) }

on_item_on_obj(obj = Objs.MUD_3216, item = Items.SPADE) { UndergroundPassCaves.digThroughMud(player) }
on_obj_option(obj = Objs.CAVE, option = "Enter") { player.moveTo(2393, 9651, 0) }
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
