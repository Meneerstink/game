package gg.rsmod.plugins.content.areas.alkharid

import gg.rsmod.plugins.content.quests.finishedQuest
import gg.rsmod.plugins.content.quests.impl.PrinceAliRescue
import gg.rsmod.plugins.content.skills.agility.ObstacleApproachFailed
import gg.rsmod.plugins.content.skills.agility.Render
import gg.rsmod.plugins.content.skills.agility.walkOverTile
import gg.rsmod.plugins.content.skills.agility.walkToTile

/**
 * The two leaves this cache places at the toll gate. Until 26-12 the options hung on 10565 / 10566, which stand nowhere: "Pay-toll" did
 * nothing and "Open" was served by the plain door code, so everybody walked through for free.
 */
listOf(35549, 35551).forEach {
    on_obj_option(obj = it, option = "open") {
        if (player.finishedQuest(PrinceAliRescue)) {
            handleKharidGate(player)
        } else {
            player.queue {
                chat(this)
            }
        }
    }

    on_obj_option(obj = it, option = "pay-toll(10gp)") {
        if (payToll(player)) {
            handleKharidGate(player)
            player.filterableMessage("You pay the guards and pass through the gate.")
        } else {
            player.queue { chat(this) }
        }
    }
}

on_npc_option(Npcs.BORDER_GUARD, "talk-to") {
    player.queue { chat(this) }
}

suspend fun chat(it: QueueTask) {
    val player = it.player
    if (player.finishedQuest(PrinceAliRescue)) {
        it.chatPlayer("Can I come through this gate?")
        it.chatNpc("You may pass for free! You are a friend of Al Kharid.", npc = Npcs.BORDER_GUARD)
        handleKharidGate(player)
        return
    }
    it.chatPlayer("Can I come through this gate?")
    it.chatNpc("You must pay a toll of ten gold coins to pass.", npc = Npcs.BORDER_GUARD)
    when (it.options("Yes, okay.", "Who does my money go to?", "No thank you, I'll walk around.")) {
        1 -> {
            it.chatPlayer("Yes, okay.")
            if (payToll(player)) {
                handleKharidGate(player)
                player.filterableMessage("You pay the guards and pass through the gate.")
            } else {
                it.chatPlayer("Oh dear, I don't actually seem to have enough money.")
            }
        }
        2 -> {
            it.chatPlayer("Who does my money go to?")
            it.chatNpc("The money goes to the city of Al Kharid.", npc = Npcs.BORDER_GUARD)
        }
        3 -> {
            it.chatPlayer("No thank you, I'll walk around.")
            it.chatNpc("Okay, suit yourself.", npc = Npcs.BORDER_GUARD)
        }
    }
}

fun payToll(player: Player): Boolean {
    val toll = Item(Items.COINS_995, amount = 10)
    return (player.inventory.remove(item = toll, assureFullRemoval = true).hasSucceeded())
}

/**
 * The toll gate (35549 / 35551 at x 3268, z 3227-3228, wall on the west face): Void Tollgate `enterDoor` - the player first walks
 * with collision to the gate tile on his side of his row and arrives there (also when he talked to the border guard from further
 * away), the gate shows open, then the one step through. The old script walked a collision-free line from wherever the player
 * stood - from the guard dialogue that crossed the fence (audit 2026-10-03, HIGH).
 */
fun handleKharidGate(player: Player) {
    val southOriginalGate = DynamicObject(id = 35549, type = 0, rot = 0, tile = Tile(x = 3268, z = 3227))
    val northOriginalGate = DynamicObject(id = 35551, type = 0, rot = 0, tile = Tile(x = 3268, z = 3228))

    val southBlockedGate = DynamicObject(id = 0, type = 0, rot = 0, tile = Tile(x = 3268, z = 3227))
    val northBlockedGate = DynamicObject(id = 0, type = 0, rot = 0, tile = Tile(x = 3268, z = 3228))

    val northGate = DynamicObject(id = 35552, type = 0, rot = 1, tile = Tile(x = 3267, z = 3228))
    val southGate = DynamicObject(id = 35550, type = 0, rot = 3, tile = Tile(x = 3267, z = 3227))

    player.lockingQueue(lockState = LockState.FULL) {
        val west = player.tile.x <= 3267
        val z = player.tile.z.coerceIn(3227, 3228)
        try {
            walkToTile(player, Tile(if (west) 3267 else 3268, z))
        } catch (e: ObstacleApproachFailed) {
            player.message("I can't reach that!")
            return@lockingQueue
        }
        world.remove(southOriginalGate)
        world.remove(northOriginalGate)
        world.spawn(southBlockedGate)
        world.spawn(northBlockedGate)
        player.playSound(Sfx.DOOR_OPEN)
        world.spawn(northGate)
        world.spawn(southGate)
        try {
            walkOverTile(player, Tile(if (west) 3268 else 3267, z), Render.NONE)
        } catch (e: ObstacleApproachFailed) {
            player.stopMovement()
        }
        wait(2)
        world.remove(northGate)
        world.remove(southGate)
        world.spawn(northOriginalGate)
        world.spawn(southOriginalGate)
        player.playSound(Sfx.DOOR_CLOSE)
    }
}
