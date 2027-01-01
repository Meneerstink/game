package gg.rsmod.plugins.content.areas.yanille

import gg.rsmod.plugins.content.skills.agility.doorStep

import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport

/**
 * @author Eikenb00m <https://github.com/eikenb00m>
 */

// Doors
listOf(Objs.MAGIC_GUILD_DOOR, Objs.MAGIC_GUILD_DOOR_1601).forEach {
    on_obj_option(obj = it, option = "open") {
        val obj = player.getInteractingGameObj()
        // The guild is x 2585-2596 with a double door on either side; only the way in asks for the level, from both tiles.
        if (player.tile.x !in 2585..2596 && player.skills.getCurrentLevel(Skills.MAGIC) < 66) {
            player.queue {
                messageBox("You need a Magic level of 66 to access the Magic Guild.")
            }
            return@on_obj_option
        }
        player.queue {
            when (obj.tile.x) {
                2597 -> handleMagicGuildDoors(player, 2597, 2596, 1600, 1601)
                2584, 2585 -> handleMagicGuildDoors(player, 2585, 2584, 1600, 1601)
            }
        }
    }
}

fun handleMagicGuildDoors(
    player: Player,
    originalDoorX: Int,
    blockedDoorX: Int,
    doorIDSouth: Int,
    doorIDNorth: Int,
) {
    val southOriginalDoor = DynamicObject(id = doorIDSouth, type = 0, rot = 0, tile = Tile(x = originalDoorX, z = 3088))
    val northOriginalDoor = DynamicObject(id = doorIDNorth, type = 0, rot = 0, tile = Tile(x = originalDoorX, z = 3087))

    val southDoorBlocked = DynamicObject(id = 0, type = 0, rot = 0, tile = Tile(x = originalDoorX, z = 3088))
    val northDoorBlocked = DynamicObject(id = 0, type = 0, rot = 0, tile = Tile(x = originalDoorX, z = 3087))

    val southDoor = DynamicObject(id = doorIDSouth, type = 0, rot = 1, tile = Tile(x = blockedDoorX, z = 3088))
    val northDoor = DynamicObject(id = doorIDNorth, type = 0, rot = 3, tile = Tile(x = blockedDoorX, z = 3087))

    player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
        world.remove(southOriginalDoor)
        world.remove(northOriginalDoor)
        player.playSound(Sfx.DOOR_OPEN)
        world.spawn(southDoorBlocked)
        world.spawn(northDoorBlocked)
        world.spawn(southDoor)
        world.spawn(northDoor)
        val x = if (player.tile.x in originalDoorX..originalDoorX + 3) blockedDoorX else originalDoorX
        val z = player.tile.z
        doorStep(player, Tile(x = x, z = z))
        wait(3)
        world.remove(southDoor)
        world.remove(northDoor)
        world.spawn(southOriginalDoor)
        world.spawn(northOriginalDoor)
        player.playSound(Sfx.DOOR_CLOSE)
    }
}

on_obj_option(obj = Objs.GATE_2154, option = "Open") {
    player.message("The gate is locked")
}
on_obj_option(obj = Objs.GATE_2155, option = "Open") {
    player.message("The gate is locked")
}
// These loc IDs also serve other stairs. Match the four guild placements in the 667 map.
world.plugins.bindObjectOverride { player, obj, opt ->
    if (opt != 1) return@bindObjectOverride false
    val landing = when (obj.getTransform(player)) {
        Objs.STAIRCASE_1722 -> when (obj.tile) {
            Tile(2590, 3084, 1) -> Tile(2591, 3087, 2)
            Tile(2590, 3089, 0) -> Tile(2591, 3092, 1)
            else -> return@bindObjectOverride false
        }
        Objs.STAIRCASE_1723 -> when (obj.tile) {
            Tile(2590, 3085, 2) -> Tile(2591, 3083, 1)
            Tile(2590, 3090, 1) -> Tile(2591, 3088, 0)
            else -> return@bindObjectOverride false
        }
        else -> return@bindObjectOverride false
    }
    player.handleStairs(x = landing.x, z = landing.z, height = landing.height)
    true
}
// Portals
// East Portal
on_obj_option(obj = Objs.MAGIC_PORTAL, option = "Enter") {
    player.canTeleport(TeleportType.MODERN) {
        player.moveTo(3109, 3163, 0)
        player.message("You have been teleported...")
    }
}
// South Portal
on_obj_option(obj = Objs.MAGIC_PORTAL_2157, option = "Enter") {
    player.canTeleport(TeleportType.MODERN) {
        player.moveTo(2908, 3336, 0)
        player.message("You have been teleported...")
    }
}
// South Portal
on_obj_option(obj = Objs.MAGIC_PORTAL_2158, option = "Enter") {
    player.canTeleport(TeleportType.MODERN) {
        player.moveTo(2702, 3405, 0)
        player.message("You have been teleported...")
    }
}
