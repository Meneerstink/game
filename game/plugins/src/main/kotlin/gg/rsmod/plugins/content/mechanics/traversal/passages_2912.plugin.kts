package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.content.diaries.DiaryItems
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.skills.agility.Render
import gg.rsmod.plugins.content.skills.agility.darkanClimbOver
import gg.rsmod.plugins.content.skills.agility.hasAgility
import gg.rsmod.plugins.content.skills.agility.obstacle
import gg.rsmod.plugins.content.skills.agility.shortcut
import gg.rsmod.plugins.content.skills.agility.walkOverTile

/*
 * BUGZOEK-2912: bots clicked every option on the 667 map that had no code; these shortcuts did nothing.
 * The passages with a fixed landing are rows of data/cfg/object-teleports/batch-29.json.
 */

// The fence south of Varrock (Darkan Varrock.java handleFenceShortcut: climbOver to the other side, animation 839). Level 13 as in OSRS.
shortcut(9300, "jump-over") {
    obstacle { target ->
        if (player.hasAgility(13)) darkanClimbOver(player, fenceLanding(player.tile, target.tile))
    }
}

// The broken railing of Draynor Manor (Darkan Draynor.java handleDraynorManorRailing), level 28.
shortcut(37703, "squeeze-through") {
    obstacle { target ->
        if (player.hasAgility(28)) darkanClimbOver(player, railingLanding(player.tile, target.tile))
    }
}

// The rock passage between Oo'glog and the coast (Darkan Ooglog.java rockPassage): out on the far side, in the middle of the rocks.
shortcut(29099, "squeeze-through") {
    obstacle { target -> player.moveTo(rockPassageLanding(player.tile, target.tile)) }
}

/*
 * The two energy barriers of Port Phasmatys (5259): nobody could walk into or out of the town. This game has no Ghosts Ahoy and no
 * working Ectofuntus, so the toll of 2 ectotokens could never be paid: everyone passes as OSRS lets a player pass after that quest
 * (Transcript:Ghost guard, both texts). Out is free without a word.
 */
val GHOST_GUARD = 1706

suspend fun QueueTask.crossBarrier() {
    val landing = phasmatysLanding(player.tile) ?: return player.message("You can't reach that.")
    player.lock = LockState.FULL
    try {
        walkOverTile(player, landing, Render.NONE)
    } finally {
        player.lock = LockState.NONE
    }
}

suspend fun QueueTask.passBarrier() {
    if (insidePhasmatys(player.tile)) return crossBarrier()
    if (DiaryItems.ghostspeak(player)) {
        chatNpc("All visitors to Port Phasmatys must pay a toll charge of 2 Ectotokens. However, you have done the ghosts of our town a service that surpasses all value, so you may pass without charge.", npc = GHOST_GUARD)
    } else {
        messageBox("The ghostly guards wail at you incomprehensibly, and though you cannot understand their exact words you understand their meaning - you may pass the barriers of Port Phasmatys without charge.")
    }
    crossBarrier()
}

shortcut(52760, "pass") { player.queue { passBarrier() } }
shortcut(52761, "pass") { player.queue { passBarrier() } }
shortcut(52760, "pay-toll(2-ecto)") { player.queue { crossBarrier() } }

/** Walks through a shut door that stays shut, as the other doors with a price or a lock. */
suspend fun QueueTask.through(door: GameObject) {
    player.lock = LockState.FULL
    try {
        player.playSound(Sfx.DOOR_OPEN)
        DoorCrossing.cross(this, player, door)
    } finally {
        player.lock = LockState.NONE
    }
}

suspend fun QueueTask.payAndEnter(door: GameObject, item: Int, amount: Int, tooPoor: suspend QueueTask.() -> Unit) {
    if (DoorCrossing.destination(player.tile, door) == null) return player.message("The door is blocked.")
    if (!player.inventory.remove(item, amount, assureFullRemoval = true).hasSucceeded()) return tooPoor()
    through(door)
}

// The furnace house of Shilo Village (Darkan Karamja.java handleShiloFurnaceDoor): 20 coins to get in from the south, free on the way out.
val YOHNUS = 513

suspend fun QueueTask.payYohnus(door: GameObject) =
    payAndEnter(door, Items.COINS_995, 20) { chatNpc("Sorry Bwana, you do not have enough gold!", npc = YOHNUS) }

shortcut(2266, "open") {
    val door = player.getInteractingGameObj()
    player.queue {
        if (player.tile.z > door.tile.z) return@queue through(door)
        chatNpc("Sorry but the blacksmiths is closed. But I can let you use the furnace at the cost of 20 gold pieces.", npc = YOHNUS)
        when (options("Use Furnace - 20 Gold", "No thanks!")) {
            1 -> payYohnus(door)
            2 -> {
                chatPlayer("No thanks!")
                chatNpc("Very well Bwana, have a nice day.", npc = YOHNUS)
            }
        }
    }
}
shortcut(2266, "use-furnace(20gp)") {
    val door = player.getInteractingGameObj()
    player.queue { if (player.tile.z > door.tile.z) through(door) else payYohnus(door) }
}

// The hardwood grove of Tai Bwo Wannai (Darkan Karamja.java handleRareTreeDoors): 100 trading sticks to get in, free on the way out.
suspend fun QueueTask.paySticks(door: GameObject) =
    payAndEnter(door, Items.TRADING_STICKS, 100) { player.message("You need 100 trading sticks to use this door.") }

for (id in 9038..9039) {
    shortcut(id, "open") {
        val door = player.getInteractingGameObj()
        player.queue {
            if (player.tile.x >= door.tile.x) return@queue through(door)
            if (options("Yes", "No", title = "Pay 100 trading sticks to enter?") == 1) paySticks(door)
        }
    }
    shortcut(id, "quick-pay(100)") {
        val door = player.getInteractingGameObj()
        player.queue { if (player.tile.x >= door.tile.x) through(door) else paySticks(door) }
    }
}

// The gates of the Desert Mining Camp (Darkan Doors.java handleDoubleDoors).
for (id in 2673..2674) {
    shortcut(id, "open") {
        val door = player.getInteractingGameObj()
        player.queue { through(door) }
    }
}

// SPELER-20270102-45 (owner 2027-01-02: "zet standaard ropes bij kalpite hives"): both ropes hang there for everybody from the start.
on_login { KALPHITE_ROPES.values.forEach { if (player.getVarbit(it) != 1) player.setVarbit(it, 1) } }

// The way into the Kalphite Lair and down to its Queen: a tunnel without a rope until the player ties one, once and for good, as in OSRS and
// in Darkan (Desert.kt 48802 / 48803 with a rope, varbits 7262 / 7263). Climbing down is in object-teleports/batch-29.json.
for ((tunnel, varbit) in KALPHITE_ROPES) {
    on_item_on_obj(obj = tunnel, item = Items.ROPE) {
        if (player.getVarbit(varbit) == 1) return@on_item_on_obj player.message("There is already a rope tied here.")
        if (!player.inventory.remove(Items.ROPE).hasSucceeded()) return@on_item_on_obj
        player.setVarbit(varbit, 1)
        player.message("You tie the rope to the tunnel entrance.")
    }
}
