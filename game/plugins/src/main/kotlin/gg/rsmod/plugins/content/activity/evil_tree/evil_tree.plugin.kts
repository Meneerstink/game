package gg.rsmod.plugins.content.activity.evil_tree

import gg.rsmod.game.model.priv.Privilege

// The Evil Tree event (donor Void-634); rules in EvilTree.kt, numbers and ids in EvilTreeData.kt.

on_world_init {
    world.timers[EvilTreeSpawnTimer] = EvilTree.STARTUP_TICKS
}

on_timer(EvilTreeSpawnTimer) { EvilTree.spawn(world) }

on_timer(EvilTreeTimer) { EvilTree.tick(world) }

on_timer(EvilTreeMagicTimer) { player.message("<col=990000>Your evil tree magic has worn off.</col>") }

on_login { EvilTree.syncFires(player) }

suspend fun inspect(task: gg.rsmod.game.model.queue.QueueTask) = task.messageBox(*EvilTree.inspectText().split("<br>").toTypedArray())

EvilTree.SAPLINGS.forEach { loc ->
    on_obj_option(obj = loc, option = "Nurture") {
        val target = player.getInteractingGameObj()
        player.queue { EvilTree.nurture(this, player, target) }
    }
    on_obj_option(obj = loc, option = "Inspect") { if (EvilTree.active) player.queue { inspect(this) } }
}

EvilTreeType.values().forEach { type ->
    listOf(type.full, type.half, type.weak).forEach { loc ->
        on_obj_option(obj = loc, option = "Chop") {
            val target = player.getInteractingGameObj()
            player.queue { EvilTree.chop(this, player, target) }
        }
        on_obj_option(obj = loc, option = "Light fire") {
            val target = player.getInteractingGameObj()
            player.queue { EvilTree.light(this, player, target) }
        }
        on_obj_option(obj = loc, option = "Inspect") { if (EvilTree.active) player.queue { inspect(this) } }
    }
    on_obj_option(obj = type.rewardStump, option = "Take-rewards") { player.queue { EvilTreeRewards.claim(this, player) } }
}

EvilRoot.values().flatMap { listOf(it.loc) }.forEach { loc ->
    on_obj_option(obj = loc, option = "Chop") {
        val target = player.getInteractingGameObj()
        player.queue { EvilTree.chopRoot(this, player, target) }
    }
}

listOf(EvilTree.LEPRECHAUN, EvilTree.LEPRECHAUN_PANIC).forEach { npc ->
    on_npc_option(npc = npc, option = "Talk-to") {
        player.queue {
            chatNpc("Top o' the mornin' to yez! Terrible business, this evil tree.", npc = EvilTree.LEPRECHAUN)
            while (true) {
                when (options("What is this evil tree?", "Could I borrow some tools?", "I'd like my reward.", "Nothing, thanks.", title = "What would you like to say?")) {
                    1 -> {
                        chatPlayer("What is this evil tree?")
                        chatNpc("'Tis a tree grown from the taint in the land. Chop it, burn it, do whatever yez can - just be rid of it.", npc = EvilTree.LEPRECHAUN)
                        chatNpc("Chop the roots for kindling, then set the kindling alight against the trunk. The fires burn it far faster than any hatchet.", npc = EvilTree.LEPRECHAUN)
                    }
                    2 -> {
                        chatPlayer("Could I borrow some tools?")
                        EvilTreeRewards.lendTools(this, player)
                    }
                    3 -> {
                        chatPlayer("I'd like my reward.")
                        EvilTreeRewards.claim(this, player)
                        return@queue
                    }
                    else -> return@queue
                }
            }
        }
    }
}

// ::eviltree [type] [place] starts the event at once; ::eviltree grow turns the standing sapling evil, ::eviltree fell brings the grown tree down.
on_command("eviltree", Privilege.ADMIN_POWER) {
    val args = player.getCommandArgs()
    if (args.firstOrNull() == "grow") {
        EvilTree.mature(world)
        return@on_command
    }
    if (args.firstOrNull() == "fell") {
        EvilTree.damage(world, EvilTree.health)
        return@on_command
    }
    val type = args.getOrNull(0)?.let { a -> EvilTreeType.values().firstOrNull { it.name.equals(a, true) } } ?: EvilTreeType.NORMAL
    val place = args.getOrNull(1)?.let { a -> EvilTreePlace.values().firstOrNull { it.name.equals(a, true) } } ?: EvilTreePlace.VARROCK
    EvilTree.spawn(world, type, place)
    player.message("Evil tree (${type.name.lowercase()}) at ${EvilTree.tile}.")
}
