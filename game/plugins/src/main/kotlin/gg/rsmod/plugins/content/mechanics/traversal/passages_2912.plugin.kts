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
 * The two energy barriers of Port Phasmatys (5259): nobody could walk into or out of the town. OSRS (Transcript:Ghost guard) before
 * Ghosts Ahoy, a quest this game does not have: 2 ectotokens to get in, a ghostspeak amulet to understand the guard. Out is free.
 */
val GHOST_GUARD = 1706
val TOLL = 2

suspend fun QueueTask.crossBarrier() {
    val landing = phasmatysLanding(player.tile) ?: return player.message("You can't reach that.")
    player.lock = LockState.FULL
    try {
        walkOverTile(player, landing, Render.NONE)
    } finally {
        player.lock = LockState.NONE
    }
}

suspend fun QueueTask.payToll() {
    if (phasmatysLanding(player.tile) == null) return player.message("You can't reach that.")
    if (!player.inventory.remove(Items.ECTOTOKEN, TOLL, assureFullRemoval = true).hasSucceeded()) {
        player.message("You do not have enough Ectotokens to pay the toll.")
        return
    }
    crossBarrier()
}

suspend fun QueueTask.barrier(payAtOnce: Boolean) {
    if (insidePhasmatys(player.tile)) return crossBarrier()
    if (!DiaryItems.ghostspeak(player)) {
        messageBox("The ghostly guards wail at you incomprehensibly, and though you cannot understand their exact words you understand their meaning - you may not pass the barriers of Port Phasmatys.")
        return
    }
    if (payAtOnce) return payToll()
    chatNpc("All visitors to Port Phasmatys must pay a toll charge of 2 Ectotokens.", npc = GHOST_GUARD)
    when (options("I would like to enter Port Phasmatys - here's 2 Ectotokens.", "I'm not paying you Ectotokens just to go through a gate.", "Where can I get Ectotokens?")) {
        1 -> {
            chatPlayer("I would like to enter Port Phasmatys - here's 2 Ectotokens.")
            payToll()
        }
        2 -> {
            chatPlayer("I'm not paying you Ectotokens just to go through a gate.")
            chatNpc("Sorry - it's Town Policy.", npc = GHOST_GUARD)
        }
        3 -> {
            chatPlayer("Where can I get Ectotokens?")
            chatNpc("You need to go to the Temple and earn some. Talk to the disciples - they will tell you how.", npc = GHOST_GUARD)
        }
    }
}

shortcut(52760, "pass") { player.queue { barrier(payAtOnce = false) } }
shortcut(52761, "pass") { player.queue { barrier(payAtOnce = false) } }
shortcut(52760, "pay-toll(2-ecto)") { player.queue { barrier(payAtOnce = true) } }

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
