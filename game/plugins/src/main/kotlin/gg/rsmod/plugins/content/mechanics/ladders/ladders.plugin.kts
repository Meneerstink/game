package gg.rsmod.plugins.content.mechanics.ladders

import gg.rsmod.game.Server.Companion.logger
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.attr.INTERACTING_OPT_ATTR
import gg.rsmod.game.model.entity.Entity
import gg.rsmod.plugins.content.mechanics.objteleports.ObjectTeleports

/*
 * These ids are shared by ladders all over the world; tiles without a case here fall through to the
 * sourced object-teleport table and then the cache-derived rule instead of silently doing nothing.
 */
fun climbElsewhere(player: Player, slot: Int, direction: GenericLadders.Direction) {
    val obj = player.getInteractingGameObj()
    if (ObjectTeleports.tryTeleport(player, obj, slot)) {
        return
    }
    val destination = GenericLadders.destination(world, obj, player.tile, direction)
    if (destination == null) {
        player.message(Entity.NOTHING_INTERESTING_HAPPENS)
        return
    }
    player.lockingQueue(lockState = LockState.FULL) {
        wait(1)
        player.animate(Anims.LADDER_CLIMB, idleOnly = true)
        wait(2)
        player.moveTo(destination)
    }
}

on_obj_option(obj = Objs.LADDER_1747, option = "climb-up") {
    val obj = player.getInteractingGameObj()
    when (obj.tile.x) {
        2895, 2890 -> player.handleLadder(player.tile.x, player.tile.z, 2)
        else -> climbElsewhere(player, player.attr[INTERACTING_OPT_ATTR]!!, GenericLadders.Direction.UP)
    }
}

on_obj_option(obj = Objs.LADDER_1746, option = "climb-down") {
    val obj = player.getInteractingGameObj()
    when (obj.tile.x) {
        2895, 2890 -> player.handleLadder(player.tile.x, player.tile.z, 1)
        2725, 2732 -> player.handleLadder(player.tile.x, player.tile.z, player.tile.height - 1)
        else -> climbElsewhere(player, player.attr[INTERACTING_OPT_ATTR]!!, GenericLadders.Direction.DOWN)
    }
}

on_obj_option(obj = Objs.LADDER_1754, option = "climb-down") {
    val obj = player.getInteractingGameObj()
    when (obj.tile.x) {
        2594 -> player.handleLadder(2594, 9486, 0) // Wizards' Tower Basement
        2892 -> player.handleLadder(2893, 9907, 0) // Heroes' Guild Basement
        else -> climbElsewhere(player, player.attr[INTERACTING_OPT_ATTR]!!, GenericLadders.Direction.DOWN)
    }
}

on_obj_option(obj = Objs.LADDER_1757, option = "climb-up") {
    val obj = player.getInteractingGameObj()
    when (obj.tile.x) {
        2594 -> player.handleLadder(2594, 3086, 0) // Wizards' Tower Basement
        2892 -> player.handleLadder(2892, 3508, 0) // Heroes' Guild Basement
        2556 -> player.handleLadder(2557, 3444, 0) // Glarial's tomb: the gravestone above is no ladder
        else -> climbElsewhere(player, player.attr[INTERACTING_OPT_ATTR]!!, GenericLadders.Direction.UP)
    }
}

/*
 * Cache-derived fallback for every ladder option no hand-written handler above (or anywhere else)
 * claims - see GenericLadders for the evidence rule. Bound in the late world-init phase so every
 * ordinary binding is visible first; a destination is resolved at click time from the loaded map.
 */
on_world_init_late {
    var bound = 0
    var skipped = 0
    world.definitions.getAllKeys(ObjectDef::class.java).forEach { id ->
        val def = world.definitions.getNullable(ObjectDef::class.java, id) ?: return@forEach
        if (!GenericLadders.isLadder(def)) {
            return@forEach
        }
        def.options.forEachIndexed { slot, option ->
            val direction = GenericLadders.optionDirection(option) ?: return@forEachIndexed
            if ((slot + 1) in world.plugins.boundObjectOptions(id)) {
                skipped++
                return@forEachIndexed
            }
            on_obj_option(obj = id, option = option!!) {
                val obj = player.getInteractingGameObj()
                if (ObjectTeleports.tryTeleport(player, obj, slot + 1)) {
                    return@on_obj_option
                }
                val destination = GenericLadders.destination(world, obj, player.tile, direction)
                if (destination == null) {
                    // A dead ladder must answer, not swallow the click (batch 6 report: the player walked there and nothing happened).
                    player.message(Entity.NOTHING_INTERESTING_HAPPENS)
                    gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "generic ladder ${obj.id} (${def.name}) at ${obj.tile} [$option]: no source and no counterpart" }
                    return@on_obj_option
                }
                player.lockingQueue(lockState = LockState.FULL) {
                    // Void ObjectTeleports / Stairs.kt: a climbable (ladder, vine, trapdoor) plays climb_up 828 / climb_down 827
                    // and moves after two ticks; a staircase moves after one tick with no sequence.
                    if (GenericLadders.isStairs(def)) {
                        wait(1)
                    } else {
                        player.animate(if (direction == GenericLadders.Direction.UP) 828 else 827)
                        wait(2)
                    }
                    player.moveTo(destination)
                }
            }
            bound++
        }
    }
    logger.info("Generic ladders: bound {} cache-derived ladder options ({} already handled elsewhere).", bound, skipped)
}
