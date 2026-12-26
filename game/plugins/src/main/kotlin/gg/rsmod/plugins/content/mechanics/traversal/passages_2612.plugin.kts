package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.game.model.LockState
import gg.rsmod.plugins.content.skills.agility.hasAgility
import gg.rsmod.plugins.content.skills.agility.shortcut
import gg.rsmod.plugins.content.skills.mining.PickaxeType

/*
 * Night run 26-12: passages found by walking bots over every OSRS transport (RuneLite plugin Shortest Path) that were dead here.
 */

// The hidden doors under Canifis ("Open"): they opened onto a sealed tile. OSRS leads out behind the pub, 3509,3449.
world.plugins.bindObjectOverride { player, obj, opt ->
    if (opt != 1 || obj.id !in 30261..30262 || obj.tile.z != 9813 || obj.tile.x !in 3500..3501 || player.tile.z >= 9813) return@bindObjectOverride false
    player.lockingQueue(lockState = LockState.FULL) {
        player.playSound(62)
        wait(1)
        player.moveTo(Tile(3509, 3449, 0))
    }
    true
}

// The slopes of Trollweiss Mountain: 18 and 30 ticks down on a sled in OSRS (transport 5015, item 4084 = the sled he sits on).
// ADAPTED: he arrives after a short ride instead of being dragged over every tile.
shortcut(5015, "slide") {
    if (!player.equipment.contains(Items.SLED_4084)) {
        player.message("You need to be riding a sled to go down this slope.")
        return@shortcut
    }
    val upper = player.getInteractingGameObj().tile.z > 3800
    player.lockingQueue(lockState = LockState.FULL) {
        player.faceTile(player.tile.transform(0, -3))
        wait(3)
        player.moveTo(if (upper) Tile(2790, 3794, 0) else Tile(2794, 3719, 0))
    }
}

// The rock slide on White Wolf Mountain: 50 Mining and a pickaxe (OSRS transport 2634).
shortcut(2634, "mine") {
    val skills = player.skills
    if (skills.getCurrentLevel(Skills.MINING) < 50) {
        player.message("You need a Mining level of 50 to mine this rock slide.")
        return@shortcut
    }
    val pick = PickaxeType.values.reversed().firstOrNull {
        skills.getMaxLevel(Skills.MINING) >= it.level && (player.equipment.contains(it.item) || player.inventory.contains(it.item))
    }
    if (pick == null) {
        player.message("You need a pickaxe to mine this rock slide.")
        return@shortcut
    }
    val west = player.tile.x < 2839
    val landing = when {
        west -> Tile(2840, 3517, 0)
        else -> Tile(2837, 3518, 0)
    }
    player.lockingQueue(lockState = LockState.FULL) {
        player.animate(pick.animation)
        wait(4)
        player.animate(-1)
        player.moveTo(landing)
    }
}

// The ladders down on the upper floor near Arceuus open to a side another object stands on; from the free side everyone was refused.
world.plugins.setObjApproachDistance(71317, 1)
