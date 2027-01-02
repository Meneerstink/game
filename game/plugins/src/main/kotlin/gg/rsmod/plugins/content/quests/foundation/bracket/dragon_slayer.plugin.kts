package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing

// QUESTS-VOLLEDIG/18 Dragon Slayer (donors Darkan and 2009scape dragonslayer, placements of the 667 map): only bindings, the rules are in
// [DragonSlayer] and the conversations in [DragonSlayerTalk]. Talk-to of the npcs: B91110Quests and their own plugins; the ladders of the
// maze, the hole of Crandor and its rope: object teleports; the secret wall: areas/karamja/crandor_wall; the gangplank: ship_gangplanks.

on_login { DragonSlayer.syncHull(player) }

on_npc_killed { killer, npc -> DragonSlayer.onKilled(killer, npc) }

// Wormbrain sits behind the bars of his cell.
world.plugins.setNpcInteractionDistance(Npcs.WORMBRAIN, 2)

// Melzar's Maze.
on_obj_option(Objs.DOOR_2595, "Open") {
    val door = player.getInteractingGameObj()
    player.queue { DragonSlayer.frontDoor(this, door) }
}
DragonSlayer.COLOURED_DOORS.keys.forEach { id ->
    on_obj_option(id, "Open") {
        val door = player.getInteractingGameObj()
        player.queue { DragonSlayer.colouredDoor(this, door) }
    }
}
listOf(2602, 32968).forEach { id ->
    on_obj_option(id, "Open") {
        val door = player.getInteractingGameObj()
        player.queue { DragonSlayer.exitDoor(this, door) }
    }
}
on_obj_option(25214, "Open") { player.message("The trapdoor can only be opened from below.") }

on_obj_option(2603, "Open") {
    val chest = player.getInteractingGameObj()
    val open = DynamicObject(chest, 2604)
    player.animate(536)
    player.playSound(Sfx.CHEST_OPEN)
    player.message("You open the chest.")
    world.spawn(open)
    world.queue {
        wait(100)
        if (world.isSpawned(open)) world.spawn(DynamicObject(open, 2603))
    }
}
on_obj_option(2604, "Search") { player.queue { DragonSlayer.searchMelzarChest(this) } }
on_obj_option(2604, "Close") {
    player.animate(536)
    player.message("You shut the chest.")
    world.spawn(DynamicObject(player.getInteractingGameObj(), 2603))
}

// The magic door of the Dwarven Mine and Thalzar's chest behind it.
val DOOR_OPENS = 6636
val DOOR_SHUTS = 6637

on_obj_option(Objs.MAGIC_DOOR_25115, "Open") {
    val door = player.getInteractingGameObj()
    val outside = player.tile.x < DragonSlayer.MAGIC_DOOR.x
    if (outside && !DragonSlayer.doorOpen(player)) {
        player.message("You can't see any way to open the door.")
        return@on_obj_option
    }
    val from = if (outside) DragonSlayer.MAGIC_DOOR_WEST else DragonSlayer.MAGIC_DOOR_EAST
    val to = if (outside) DragonSlayer.MAGIC_DOOR_EAST else DragonSlayer.MAGIC_DOOR_WEST
    player.lockingQueue(TaskPriority.STRONG, LockState.DELAY_ACTIONS) {
        if (!player.tile.sameAs(from)) player.walkTo(this, from)
        if (!player.tile.sameAs(from)) {
            player.message("I can't reach that!")
            return@lockingQueue
        }
        player.faceTile(to)
        player.write(LocAnimMessage(door, DOOR_OPENS))
        player.message("The magic door opens...")
        wait(3)
        player.walkTo(this, to, detectCollision = false)
        wait(1)
        player.write(LocAnimMessage(door, DOOR_SHUTS))
    }
}
DragonSlayer.DOOR_OFFERINGS.keys.forEach { item ->
    on_item_on_obj(obj = Objs.MAGIC_DOOR_25115, item = item) {
        val name = world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, item).name.lowercase()
        if (!DragonSlayer.offerToDoor(player, item)) {
            player.message("Nothing interesting happens.")
            return@on_item_on_obj
        }
        player.message("You put the $name into the opening in the door.")
        if (DragonSlayer.doorOpen(player)) player.message("The magic door is no longer locked.")
    }
}
on_obj_option(2587, "Open") { player.queue { DragonSlayer.openThalzarChest(this) } }

// The three map pieces, in any order.
DragonSlayer.PIECES.forEachIndexed { i, one ->
    DragonSlayer.PIECES.drop(i + 1).forEach { other -> on_item_on_item(one, other) { DragonSlayer.joinPieces(player) } }
}

// The hole in the hold of the Lady Lumbridge (multi-loc 25036).
on_obj_option(2589, "Repair") { player.queue { DragonSlayer.repair(this) } }
listOf(Items.PLANK, Items.HAMMER, Items.STEEL_NAILS).forEach { item ->
    on_item_on_obj(obj = 2589, item = item) { player.queue { DragonSlayer.repair(this) } }
}

// Donor 2009scape DragonSlayerPlugin.java (MAP_COMPONENT 547): the joined map opens as a drawing; the loose pieces already answered.
on_item_option(Items.CRANDOR_MAP, "Study") { player.openInterface(547, InterfaceDestination.MAIN_SCREEN) }
