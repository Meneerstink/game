package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing

// QUESTS-VOLLEDIG/16 Temple of Ikov (donors 2009scape kandarin/quest/templeofikov and Darkan quests/templeofikov, placements of the 667 map): only bindings, the
// rules are in [TempleOfIkov] and the conversations in [IkovTalk]. Talk-to of the npcs: B7190Quests; the dark stairs 35121: batch9; the ladders: object teleports.

val LEVER_DOWN = 88
val PULL = 2140
val WALK = 819
val CHEST_ANIM = 536

spawn_item(item = Items.LEVER, amount = 1, x = TempleOfIkov.LOST_LEVER.x, z = TempleOfIkov.LOST_LEVER.z, respawnCycles = 90)

on_npc_killed { killer, npc -> TempleOfIkov.lucienKilled(killer, npc) }

/** Shows [obj] as [id] for [ticks], then as [after]. */
fun show(obj: GameObject, id: Int, ticks: Int, after: Int = obj.id) {
    val shown = DynamicObject(obj, id)
    world.spawn(shown)
    world.queue {
        wait(ticks)
        if (world.getObject(obj.tile, ObjectType.values().first { it.value == obj.type })?.id == id) world.spawn(DynamicObject(obj, after))
    }
}

// The gate to the Chamber of Fear.
listOf(Objs.GATE_94, Objs.GATE_95).forEach { gate ->
    on_obj_option(gate, "Open") {
        val door = player.getInteractingGameObj()
        if (!TempleOfIkov.passFearGate(player)) return@on_obj_option player.message("As you reach to open the door a great terror overcomes you!")
        player.queue { DoorCrossing.enter(this, player, door) }
    }
}

// The trapped lever and the pit under it.
on_obj_option(Objs.LEVER_91, "Search for traps") {
    val found = TempleOfIkov.searchForTraps(player)
    player.queue { messageBox(if (found) "You find a trap on the lever! You disable the trap." else "You find nothing.") }
}
on_obj_option(Objs.LEVER_91, "Pull") {
    val lever = player.getInteractingGameObj()
    val safe = TempleOfIkov.pullTrappedLever(player)
    player.animate(PULL)
    show(lever, LEVER_DOWN, 3)
    if (safe) return@on_obj_option player.message("You hear the clunking of some hidden machinery.")
    player.lockingQueue(TaskPriority.STRONG, LockState.DELAY_ACTIONS) {
        wait(1)
        player.message("You slip and fall to the pit below.")
        player.animate(770)
        wait(2)
        player.moveTo(TempleOfIkov.PIT)
        player.animate(-1)
        player.hit(20)
    }
}
on_obj_option(Objs.TRAPDOOR_100, "Open") {
    player.queue { messageBox("You try to open the trapdoor but it won't budge! It looks like the trapdoor can only be opened from the other side.") }
}

// The chamber of the Fire Warrior.
on_obj_option(Objs.DOOR_92, "Open") {
    val door = player.getInteractingGameObj()
    if (!TempleOfIkov.passWarriorDoor(player)) return@on_obj_option player.message("The door won't open.")
    player.queue { DoorCrossing.enter(this, player, door) }
}
on_obj_option(Objs.DOOR_93, "Open") {
    val door = player.getInteractingGameObj()
    when (TempleOfIkov.backDoor(player)) {
        TempleOfIkov.BackDoor.OPEN -> player.queue { DoorCrossing.enter(this, player, door) }
        TempleOfIkov.BackDoor.SHUT -> player.message("The door won't open.")
        TempleOfIkov.BackDoor.WARRIOR -> Unit
    }
}

// The lava bridge: stepping on one end walks the player to the other; anything with weight falls through (Darkan IkovDungeon.handleBridge).
val crossing = AttributeKey<Boolean>()
listOf(TempleOfIkov.BRIDGE_EAST.x, TempleOfIkov.BRIDGE_WEST.x + 1).forEach { x ->
    on_enter_simple_polygon_area(SimplePolygonArea(arrayOf(Tile(x, 9828), Tile(x, 9829)))) {
        val to = TempleOfIkov.otherEnd(player.tile) ?: return@on_enter_simple_polygon_area
        if (player.attr[crossing] == true) return@on_enter_simple_polygon_area
        player.attr[crossing] = true
        val heavy = player.weight > 0
        val direction = if (to.x < player.tile.x) Direction.WEST else Direction.EAST
        player.stopMovement()
        player.lockingQueue(TaskPriority.STRONG, LockState.DELAY_ACTIONS) {
            terminateAction = { player.attr.remove(crossing) }
            val steps = player.tile.getDistance(to)
            repeat(if (heavy) 1 else steps) {
                player.faceTile(to)
                player.animate(WALK)
                wait(1)
                player.moveTo(player.tile.step(direction))
            }
            if (heavy) {
                player.message("The bridge gives way under your weight!")
                player.animate(4280)
                player.forceChat("Ow! Hot! Hot!")
                wait(2)
                player.moveTo(TempleOfIkov.SHALLOW_LAVA)
                player.hit(20)
                player.message("Good thing that lava was shallow!")
            }
            player.animate(-1)
            wait(1)
            player.attr.remove(crossing)
        }
    }
}

// The lever for the ice room.
on_item_on_obj(obj = Objs.LEVER_BRACKET, item = Items.LEVER) {
    val bracket = player.getInteractingGameObj()
    if (!player.inventory.remove(Items.LEVER).hasSucceeded()) return@on_item_on_obj
    world.spawn(DynamicObject(bracket, Objs.LEVER_87))
    world.queue {
        wait(20)
        if (world.getObject(bracket.tile, ObjectType.values().first { it.value == bracket.type })?.id == Objs.LEVER_87) world.spawn(DynamicObject(bracket, Objs.LEVER_BRACKET))
    }
    player.queue { messageBox("You fit the lever into the bracket.") }
}
on_obj_option(Objs.LEVER_87, "Pull") {
    val lever = player.getInteractingGameObj()
    player.animate(PULL)
    TempleOfIkov.openIceRoom(player)
    show(lever, LEVER_DOWN, 6, Objs.LEVER_BRACKET)
    player.queue { messageBox("You hear the clunking of some hidden machinery.") }
}
listOf(Objs.GATE_89, Objs.GATE_90).forEach { gate ->
    on_obj_option(gate, "Open") {
        val door = player.getInteractingGameObj()
        if (!TempleOfIkov.passIceGate(player)) return@on_obj_option player.queue { messageBox("The door won't open!") }
        player.queue { DoorCrossing.enter(this, player, door) }
    }
}
on_obj_option(Objs.CLOSED_CHEST_35122, "Open") {
    player.animate(CHEST_ANIM)
    player.playSound(Sfx.CHEST_OPEN)
    show(player.getInteractingGameObj(), Objs.OPEN_CHEST_35123, 100)
}
on_obj_option(Objs.OPEN_CHEST_35123, "Shut") {
    player.animate(CHEST_ANIM)
    world.spawn(DynamicObject(player.getInteractingGameObj(), Objs.CLOSED_CHEST_35122))
}
on_obj_option(Objs.OPEN_CHEST_35123, "Search") {
    when (TempleOfIkov.searchChest(player, player.getInteractingGameObj().tile)) {
        -1 -> player.message("You do not have enough inventory space to do that.")
        0 -> player.message("You search the chest, but find nothing.")
        else -> player.queue { itemMessageBox("You found some ice arrows!", Items.ICE_ARROWS) }
    }
}

// The back way in: the door at McGrubor's Wood takes the shiny key.
fun shinyDoor(player: Player) {
    val door = player.getInteractingGameObj()
    if (!player.inventory.contains(Items.SHINY_KEY)) return player.message("The door is locked.")
    player.queue { DoorCrossing.enter(this, player, door) }
}
on_obj_option(Objs.DOOR_99, "Open") { shinyDoor(player) }
on_item_on_obj(obj = Objs.DOOR_99, item = Items.SHINY_KEY) { shinyDoor(player) }

// The Staff of Armadyl.
set_ground_item_condition(Items.STAFF_OF_ARMADYL) {
    when (TempleOfIkov.reachForStaff(player)) {
        TempleOfIkov.Staff.TAKE -> true
        TempleOfIkov.Staff.AGREED -> false.also { player.message("You decide not to steal the staff as you have agreed to help the Guardians.") }
        TempleOfIkov.Staff.GUARDED -> false
        TempleOfIkov.Staff.NO_REASON -> false.also { player.message("You have no reason to take the staff.") }
    }
}
