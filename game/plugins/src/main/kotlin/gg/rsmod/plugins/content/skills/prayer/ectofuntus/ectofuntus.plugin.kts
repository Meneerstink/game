package gg.rsmod.plugins.content.skills.prayer.ectofuntus

import gg.rsmod.plugins.content.skills.prayer.burying.BoneData

// The Ectofuntus north of Port Phasmatys ([Ectofuntus]): worship, the pool of slime and the bone grinder upstairs.

on_obj_option(obj = Objs.ECTOFUNTUS, option = "worship") {
    player.queue(TaskPriority.STANDARD) {
        player.faceTile(player.getInteractingGameObj().tile)
        if (Ectofuntus.worship(player)) gg.rsmod.plugins.content.diaries.Diaries.event(player, "ectofuntus:offer")
    }
}

// Darkan Ectofuntus.kt: the empty ectophial is filled at the fountain.
on_item_on_obj(obj = Objs.ECTOFUNTUS, item = Items.ECTOPHIAL_4252) {
    if (Ectofuntus.swap(player, Items.ECTOPHIAL_4252, Items.ECTOPHIAL)) {
        player.animate(833)
        player.message("You refill your ectophial from the ectofuntus.")
    }
}
on_item_on_obj(obj = Objs.ECTOFUNTUS, item = Items.ECTOPHIAL) { player.message("Your ectophial is already full.") }

// OSRS Wiki: "Use a bucket on the pool of slime: this will automatically fill all the buckets in your inventory over the next few seconds."
Ectofuntus.POOLS.forEach { pool ->
    on_item_on_obj(obj = pool, item = Items.BUCKET) {
        player.queue(TaskPriority.WEAK) {
            while (Ectofuntus.fillBucket(player)) {
                player.filterableMessage("You fill the bucket with ectoplasm.")
                wait(3)
            }
        }
    }
}

on_obj_option(obj = Objs.HOPPER_11162, option = "fill") {
    val bone = Ectofuntus.firstBone(player)
    if (bone != null && Ectofuntus.automatic(player) && Ectofuntus.stage(player) == Ectofuntus.Stage.EMPTY) {
        player.queue(TaskPriority.WEAK) { grindAll(bone) }
    } else {
        Ectofuntus.fill(player, bone)
    }
}
on_obj_option(obj = Objs.BONE_GRINDER, option = "wind") { Ectofuntus.wind(player) }
on_obj_option(obj = Objs.BIN, option = "empty") { Ectofuntus.empty(player) }
on_obj_option(obj = Objs.BONE_GRINDER, option = "status") { Ectofuntus.status(player) }
on_obj_option(obj = Objs.BONE_GRINDER, option = "settings") {
    player.queue {
        val automatic = options("Automatic.", "Manual.", title = "How should the grinder operate?") == 1
        Ectofuntus.setAutomatic(player, automatic)
        player.message("The grinder is now set to ${if (automatic) "automatic" else "manual"}.")
    }
}

// OSRS Wiki: a bone used on the loader "will begin an automated process [...] and then automatically repeat this for each subsequent bone".
BoneData.values.map { it.bone }.distinct().forEach { bone ->
    on_item_on_obj(obj = Objs.HOPPER_11162, item = bone) {
        if (bone !in Ectofuntus.BONEMEAL) {
            player.queue { messageBox("These bones could break the bone grinder. Perhaps I should find some different bones.") }
        } else {
            player.queue(TaskPriority.WEAK) { grindAll(bone) }
        }
    }
}

/** Hopper, handle and bin for every [bone] he has, as long as there are pots. */
suspend fun QueueTask.grindAll(bone: Int) {
    suspend fun stand(
        at: Tile,
        part: Tile,
    ): Boolean {
        if (player.tile != at) {
            player.walkTo(this, at)
            while (player.tile != at && player.movementQueue.hasDestination()) wait(1)
            if (player.tile != at) return false
        }
        player.faceTile(part)
        return true
    }
    while (player.inventory.contains(bone)) {
        if (!player.inventory.contains(Items.EMPTY_POT)) {
            player.message("You don't have any pots to take the bonemeal with.")
            return
        }
        if (!stand(Ectofuntus.HOPPER_TILE, Ectofuntus.HOPPER) || !Ectofuntus.fill(player, bone)) return
        wait(4)
        if (!stand(Ectofuntus.GRINDER_TILE, Ectofuntus.GRINDER) || !Ectofuntus.wind(player)) return
        wait(3)
        if (!stand(Ectofuntus.BIN_TILE, Ectofuntus.BIN) || !Ectofuntus.empty(player)) return
        wait(3)
    }
}

on_npc_option(npc = Npcs.GHOST_DISCIPLE, option = "collect") {
    player.queue {
        when (val given = Ectofuntus.claimTokens(player)) {
            null -> chatNpc("I have ${Ectofuntus.tokens(player)} ectotokens waiting for you mortal, but you do not have room in your inventory for them.")
            0 -> chatNpc("I'm sorry, but you haven't earned any.")
            else -> chatNpc("Certainly, mortal. Here's $given ectotokens.")
        }
    }
}
