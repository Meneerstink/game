package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.plugins.content.diaries.Diaries

// AUDIT-2612: the trapped chests, see [TrapChests].
TrapChests.Chest.values().forEach { chest ->
    on_obj_option(obj = chest.obj, option = "open") {
        player.message("You have activated a trap on the chest.")
        player.animate(536)
        player.hit(chest.trap(player.getCurrentLifepoints()), type = HitType.REGULAR_HIT)
    }

    on_obj_option(obj = chest.obj, option = "search for traps") {
        val obj = player.getInteractingGameObj()
        when {
            player.skills.getCurrentLevel(Skills.THIEVING) < chest.level -> {
                player.message("You need a Thieving level of ${chest.level} to loot this chest.")
                return@on_obj_option
            }
            chest.lockpick && !player.inventory.contains(Items.LOCKPICK) -> {
                player.message("You need a lockpick for this lock.")
                return@on_obj_option
            }
            player.inventory.freeSlotCount < TrapChests.slotsNeeded(chest) { player.inventory.contains(it) } -> {
                player.message("You don't have enough inventory space.")
                return@on_obj_option
            }
        }
        player.lockingQueue {
            player.filterableMessage(if (chest.lockpick) "You attempt to pick the lock." else "You search the chest for traps.")
            player.animate(536)
            wait(2)
            player.filterableMessage(if (chest.lockpick) "You manage to pick the lock." else "You find a trap on the chest and disable it.")
            player.animate(536)
            wait(2)
            // Somebody else was faster.
            if (!obj.isSpawned(world)) {
                player.message("It looks like this chest has already been looted.")
                return@lockingQueue
            }
            world.spawnTemporaryObject(DynamicObject(TrapChests.EMPTY, obj.type, obj.rot, obj.tile), chest.closedTicks, DynamicObject(obj))
            chest.loot.forEach { player.inventory.add(it.id, it.amount) }
            player.addXp(Skills.THIEVING, chest.xp, checkBrawlingGloves = true)
            player.filterableMessage("You find treasure inside!")
            Diaries.event(player, "chest:${chest.event}")
            chest.teleport?.let {
                player.message("You have activated a second trap on the chest!")
                player.moveTo(it)
            }
        }
    }
}

TrapChests.EMPTY_IDS.forEach { empty ->
    listOf("open", "search for traps").forEach { option ->
        on_obj_option(obj = empty, option = option) { player.message("It looks like this chest has already been looted.") }
    }
}
