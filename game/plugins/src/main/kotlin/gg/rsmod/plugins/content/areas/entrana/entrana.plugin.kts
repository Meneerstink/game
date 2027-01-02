package gg.rsmod.plugins.content.areas.entrana

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.HAS_SPAWNED_TREE_SPIRIT
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.quests.advanceToNextStage
import gg.rsmod.plugins.content.quests.getCurrentStage
import gg.rsmod.plugins.content.quests.impl.LostCity
import gg.rsmod.plugins.content.skills.woodcutting.AxeType

val ladder = Objs.LADDER_2408
val dungeonTile = Tile(2822, 9774, 0)

on_npc_option(Npcs.CAVE_MONK, "talk-to") {
    player.queue {
        monkDialogue(this)
    }
}

suspend fun monkDialogue(it: QueueTask) {
    it.chatNpc(
        "Be careful going in there! You are unarmed, and there",
        "is much evilness lurking down there! The evilness seems",
        "to block off our contact with our gods,",
        npc = Npcs.CAVE_MONK,
    )
    it.chatNpc(
        "so our prayers seem to have less effect down there. Oh,",
        "also, you won't be able to come back this way -  This",
        "ladder only goes one way",
        npc = Npcs.CAVE_MONK,
    )
    it.chatNpc(
        "The only exit from the caves below is a portal which is",
        "guarded by greater demons!",
        npc = Npcs.CAVE_MONK,
    )
    it.chatPlayer("Well, that is a risk I will have to take.")
}

fun dungeonEntrance(player: Player) {
    player.moveTo(dungeonTile)
}

on_obj_option(ladder, "climb-down") {
    val currentStage = player.getCurrentStage(LostCity)
    if (currentStage == LostCity.ENTRANA_DUNGEON) {
        player.queue {
            monkDialogue(this)
            dungeonEntrance(player)
        }
    } else if (currentStage > LostCity.ENTRANA_DUNGEON) {
        dungeonEntrance(player)
    } else {
        player.message("Nothing interesting happens.")
    }
}

on_item_on_item(Items.KNIFE, Items.DRAMEN_BRANCH) {
    player.queue {
        player.lock()
        player.animate(Anims.CUT_LOGS)
        wait(8)
        // Audit 30-12: two clicks in one tick carved one branch into two staves.
        if (player.inventory.remove(Items.DRAMEN_BRANCH, amount = 1).hasSucceeded()) {
            player.inventory.add(Items.DRAMEN_STAFF)
            messageBox("You carve the branch into a staff.")
        }
        player.unlock()
    }
}

on_obj_option(Objs.DRAMEN_TREE, "chop down") {
    when (player.getCurrentStage(LostCity)) {
        LostCity.ENTRANA_DUNGEON -> {
            // Audit 30-12: a spirit that is gone (left behind, killed by someone else) must not keep the tree closed until the next login.
            if (player.attr.has(HAS_SPAWNED_TREE_SPIRIT) && world.npcs.any { it.id == Npcs.TREE_SPIRIT && it.owner == player && !it.isDead() })
                {
                    player.message("I should finish what I'm doing first.")
                } else {
                val treeSpiritNpc =
                    Npc(id = Npcs.TREE_SPIRIT, tile = Tile(2860, 9737, 0), world = world, owner = player)
                world.spawn(treeSpiritNpc)
                player.attr.set(HAS_SPAWNED_TREE_SPIRIT, value = 1)
            }
        }
        LostCity.CUT_DRAMEN_TREE, LostCity.CREATE_DRAMEN_BRANCH, LostCity.QUEST_COMPLETE -> {
            player.queue {
                if (player.skills.getMaxLevel(Skills.WOODCUTTING) >= 36) {
                    if (player.inventory.hasFreeSpace()) {
                        chopDramenTree(this)
                    } else {
                        messageBox("Your inventory is too full to hold any more logs.")
                    }
                } else {
                    messageBox("You need a Woodcutting level of 36 to chop this tree.")
                }
            }
        }
        else -> {
            player.queue {
                messageBox("The tree seems to have an ominous aura. <br> You do not feel like chopping it down.")
            }
        }
    }
}

suspend fun chopDramenTree(it: QueueTask) {
    val player = it.player
    val axe =
        AxeType.values.reversed().firstOrNull {
            player.skills.getMaxLevel(Skills.WOODCUTTING) >= it.level &&
                (player.equipment.contains(it.item) || player.inventory.contains(it.item))
        } ?: return
    val axeAnimation = axe.animation
    player.lock()
    player.animate(axeAnimation, idleOnly = true)
    player.filterableMessage("You swing your hatchet at the dramen tree.")
    player.animate(axeAnimation, idleOnly = true)
    it.wait(5)
    if (player.getCurrentStage(LostCity) == LostCity.CUT_DRAMEN_TREE) {
        player.advanceToNextStage(LostCity)
    }
    player.inventory.add(Items.DRAMEN_BRANCH, amount = 1, assureFullInsertion = true)
    player.animate(Anims.RESET)
    player.unlock()
}

on_obj_option(Objs.MAGIC_DOOR, "open") {
    val obj = player.getInteractingGameObj()
    player.lockingQueue(TaskPriority.STRONG) {
        // Void Entrana.kt (magic_door_closed): no walk through, the fairy teleport only. The old walk onto the door tile, in a
        // second locking queue, left the player standing in the door when the teleport was refused (audit 2026-10-03).
        wait(2)
        player.message("You feel the world around you dissolve...")
        player.playSound(Sfx.FT_FAIRY_TELEPORT)
        player.canTeleport(TeleportType.FAIRY) {
            player.teleport(Tile(3237, 3773, 0), type = TeleportType.FAIRY)
        }
    }
}

suspend fun handleDoor(
    player: Player,
    obj: GameObject,
) {
    val openDoor = DynamicObject(id = 20988, type = 0, rot = 1, tile = Tile(x = 2874, z = 9750))
    val door = DynamicObject(id = 2407, type = 0, rot = 0, tile = Tile(x = 2874, z = 9750))
    player.lockingQueue {
        val x = 2874
        val z = 9750
        world.remove(obj)
        world.spawn(openDoor)
        player.playSound(Sfx.DOOR_OPEN)
        player.walkTo(tile = Tile(x = x, z = z), detectCollision = false)
        wait(3)
        world.remove(openDoor)
        player.playSound(Sfx.DOOR_CLOSE)
        world.spawn(door)
    }
}

/**
 * The candle stand in the church (OSRS Wiki "Candles"): level 20 Thieving, 20 experience, no respawn; a miss stuns for a few seconds,
 * deals 1 damage and puts the player one tile south-west. The Wiki has no success chart: 25 to 160 of 256 is the Void donor's (Entrana.kt).
 */
on_obj_option(obj = Objs.CANDLES_19127, option = "steal") {
    if (player.skills.getCurrentLevel(Skills.THIEVING) < 20) {
        player.message("You need a Thieving level of 20 to do that.")
        return@on_obj_option
    }
    if (!player.inventory.hasSpace) {
        player.message("You don't have enough inventory space to do that.")
        return@on_obj_option
    }
    player.queue {
        player.animate(Anims.REACH_OUT_GRAB)
        wait(2)
        if (interpolate(25, 160, player.skills.getCurrentLevel(Skills.THIEVING)) > world.random(255)) {
            if (!player.inventory.add(Items.CANDLE).hasSucceeded()) return@queue
            player.playSound(Sfx.PICK2)
            player.addXp(Skills.THIEVING, 20.0)
            player.filterableMessage("You steal a candle.")
        } else {
            player.message("A higher power smites you.")
            if (world.collision.canStep(player.tile, Direction.SOUTH_WEST)) player.moveTo(player.tile.step(Direction.SOUTH_WEST))
            player.hit(1)
            player.stun(8)
        }
    }
}
