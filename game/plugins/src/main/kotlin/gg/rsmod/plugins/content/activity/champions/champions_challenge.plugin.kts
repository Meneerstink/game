package gg.rsmod.plugins.content.activity.champions

import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.plugins.content.combat.scripts.impl.*
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions

// Champions' Challenge: the cellar of the Champions' Guild (OSRS Wiki; donors 2009scape cchallenge, Void-634). Rules in ChampionsChallenge.kt.

on_login {
    ChampionsChallenge.syncBanners(player)
    // Logged out in the arena: the champion is gone, so back beside the statue.
    if (ChampionsChallenge.inArena(player.tile)) player.moveTo(ChampionsChallenge.CELLAR_AT_STATUE)
}

ActivityRestrictions.register { p, action -> ChampionsChallenge.refusal(p, action) }

ChampionCombatScript.ids.forEach { id -> on_npc_combat(npc = id) { npc.queue { ChampionCombatScript.handleSpecialCombat(this) } } }

Champion.values().forEach { champion -> on_npc_death(champion.npc) { ChampionsChallenge.victory(npc) } }

on_world_init {
    world.spawn(DynamicObject(ChampionsRewards.CHEST, ObjectType.INTERACTABLE.value, ChampionsRewards.CHEST_ROTATION, ChampionsRewards.CHEST_TILE))
}

// ---- the way down and back ----

on_obj_option(Objs.TRAPDOOR_10558, "Open") {
    val trapdoor = player.getInteractingGameObj()
    player.playSound(Sfx.TRAPDOOR_OPEN)
    world.spawnTemporaryObject(DynamicObject(Objs.TRAPDOOR_10559, trapdoor.type, trapdoor.rot, trapdoor.tile), ChampionsChallenge.OPEN_TICKS, trapdoor)
}

on_obj_option(Objs.TRAPDOOR_10559, "Climb-down") {
    player.lockingQueue { ChampionsChallenge.climb(this, player, up = false, to = ChampionsChallenge.CELLAR_AT_LADDER) }
}

on_obj_option(Objs.TRAPDOOR_10559, "Close") {
    val trapdoor = player.getInteractingGameObj()
    world.spawn(DynamicObject(Objs.TRAPDOOR_10558, trapdoor.type, trapdoor.rot, trapdoor.tile))
}

on_obj_option(Objs.CHAMPION_STATUE, "Open") {
    val statue = player.getInteractingGameObj()
    world.spawnTemporaryObject(DynamicObject(Objs.CHAMPION_STATUE_10557, statue.type, statue.rot, statue.tile), ChampionsChallenge.OPEN_TICKS, statue)
}

on_obj_option(Objs.CHAMPION_STATUE_10557, "Climb-down") {
    player.lockingQueue {
        val champion = player.attr[ChampionsChallenge.ACCEPTED]
        val refusal =
            when {
                champion == null -> "You need to arrange a challenge with me before you enter the arena."
                else -> ChampionsChallenge.entryRefusal(player, champion)
            }
        if (refusal != null) {
            player.lock = LockState.NONE
            chatNpc(refusal, npc = ChampionsChallenge.LARXUS)
            return@lockingQueue
        }
        ChampionsChallenge.climb(this, player, up = false, to = ChampionsChallenge.ARENA_ENTRY)
    }
}

on_obj_option(10554, "Climb-up") {
    player.lockingQueue {
        ChampionsChallenge.leave(player)
        ChampionsChallenge.climb(this, player, up = true, to = ChampionsChallenge.CELLAR_AT_STATUE)
    }
}

on_obj_option(10553, "Open") {
    val inside = player.tile.x <= ChampionsChallenge.GATE_X
    if (!inside) {
        // Asked again here: something can be put on or picked up between the statue and the gate.
        val champion = player.attr[ChampionsChallenge.ACCEPTED]
        val refusal =
            if (champion == null) {
                "You need to arrange a challenge with me before you enter the arena."
            } else {
                ChampionsChallenge.entryRefusal(player, champion)
            }
        if (refusal != null) {
            player.queue { chatNpc(refusal, npc = ChampionsChallenge.LARXUS) }
            return@on_obj_option
        }
    }
    player.lockingQueue {
        player.playSound(Sfx.PORTCULLIS_OPEN)
        val to = Tile(if (inside) ChampionsChallenge.ARENA_ENTRY.x else ChampionsChallenge.GATE_X, ChampionsChallenge.ARENA_ENTRY.z)
        player.walkTo(this, to, detectCollision = false)
        wait(2)
        if (!inside) ChampionsChallenge.begin(player)
    }
}

// ---- Larxus ----

// Void-634 spawn (3187,9766); 2009scape and the OSRS Wiki have 3187,9758 in the OSRS map, 8 tiles further south.
spawn_npc(npc = ChampionsChallenge.LARXUS, x = 3187, z = 9766, walkRadius = 0, direction = Direction.EAST)

// The Champions of Champions, seated around the arena (Void-634): they only watch.
spawn_npc(npc = Npcs.MYSTERY_FIGURE, x = 3168, z = 9773, walkRadius = 0, direction = Direction.SOUTH)
spawn_npc(npc = Npcs.MYSTERY_FIGURE_3052, x = 3175, z = 9760, walkRadius = 0, direction = Direction.NORTH)
spawn_npc(npc = Npcs.MYSTERY_FIGURE_3053, x = 3175, z = 9771, walkRadius = 0, direction = Direction.SOUTH)
spawn_npc(npc = Npcs.MYSTERY_FIGURE_3054, x = 3160, z = 9760, walkRadius = 0, direction = Direction.NORTH)
spawn_npc(npc = Npcs.MYSTERY_FIGURE_3055, x = 3160, z = 9771, walkRadius = 0, direction = Direction.SOUTH)
spawn_npc(npc = Npcs.MYSTERY_FIGURE_3056, x = 3168, z = 9758, walkRadius = 0, direction = Direction.NORTH)

suspend fun QueueTask.accept(champion: Champion) {
    val intro =
        if (champion == Champion.LEON) {
            "Leon d'Cour has issued you a challenge. He has stated there will be no items allowed except those you're wearing. Do you want to accept the challenge?"
        } else {
            "So you want to accept the challenge huh? Well there are some specific rules for these Champion fights. For this fight ${champion.ruleLine} Do you still want to proceed?"
        }
    chatNpc(intro, npc = ChampionsChallenge.LARXUS)
    val choices = mutableListOf("Yes, let me at him!", "No thanks, I'll pass.")
    if (champion == Champion.LEON) choices += "Have you any rewards for me?"
    when (options(*choices.toTypedArray())) {
        1 -> {
            chatPlayer("Yes, let me at him!")
            player.attr[ChampionsChallenge.ACCEPTED] = champion
            chatNpc("Your challenger is ready! Please go down through the trapdoor when you're ready.", npc = ChampionsChallenge.LARXUS)
        }
        2 -> chatPlayer("No thanks, I'll pass.")
        3 -> rewards()
    }
}

suspend fun QueueTask.rewards() {
    chatPlayer("Have you any rewards for me?")
    val answer =
        when {
            ChampionsChallenge.defeated(player) == 0 -> "No, you've not earned any."
            player.hasItem(ChampionsRewards.LAMP) -> "You're holding it already. Go and rub your lamp."
            ChampionsRewards.lamps(player) != 0 ->
                "Have a look in the chest by the Wall of Defeated Champions, on the north side of this gallery. I think you'll find something in there for you."
            else -> "I don't think I've got anything more for you."
        }
    chatNpc(answer, npc = ChampionsChallenge.LARXUS)
}

suspend fun QueueTask.place() {
    chatPlayer("What is this place?")
    chatNpc(
        "This is the champions' arena. The champions of various races use it to duel those they deem worthy of the honour. If you find a challenge scroll in " +
            "your travels, bring it here to face your challenger.",
        npc = ChampionsChallenge.LARXUS,
    )
}

suspend fun QueueTask.capes() {
    chatNpc(
        "Welcome back, champion! Leon d'Cour has granted you his cloak for you to wear as a sign of your accomplishment. Do you want it now? Or do you want something else?",
        npc = ChampionsChallenge.LARXUS,
    )
    when (options("Yes, please.", "What is this place?", "Have you any rewards for me?", "Nothing thanks.")) {
        1 -> {
            chatPlayer("Yes, please.")
            while (true) {
                if (!ChampionsRewards.giveCape(player)) {
                    chatNpc("I'm afraid you don't have space to take it.", npc = ChampionsChallenge.LARXUS)
                    return
                }
                itemMessageBox("Larxus hands you the cape of Leon d'Cour.", item = ChampionsRewards.CAPE)
                if (options("I'd like another one.", "Thank you, and goodbye.") != 1) {
                    chatPlayer("Thank you, and goodbye.")
                    return
                }
                chatPlayer("I'd like another one.")
            }
        }
        2 -> place()
        3 -> rewards()
        4 -> chatPlayer("Nothing thanks.")
    }
}

on_npc_option(ChampionsChallenge.LARXUS, "Talk-to") {
    player.queue {
        if (ChampionsChallenge.hasDefeated(player, Champion.LEON)) {
            capes()
            return@queue
        }
        if (ChampionsChallenge.mayFightLeon(ChampionsChallenge.defeated(player)) && player.attr[ChampionsChallenge.ACCEPTED] == null) {
            accept(Champion.LEON)
            return@queue
        }
        chatNpc("Is there something I can help you with?", npc = ChampionsChallenge.LARXUS)
        val scroll = Champion.BY_SCROLL.keys.any { player.inventory.contains(it) }
        val choices = listOfNotNull("I was given a challenge, what now?".takeIf { scroll }, "What is this place?", "Have you any rewards for me?", "Nothing thanks.")
        when (choices.getOrNull(options(*choices.toTypedArray()) - 1)) {
            "I was given a challenge, what now?" -> {
                chatPlayer("I was given a challenge, what now?")
                chatNpc("Hand it to me, and we'll get you started.", npc = ChampionsChallenge.LARXUS)
            }
            "What is this place?" -> place()
            "Have you any rewards for me?" -> rewards()
            "Nothing thanks." -> chatPlayer("Nothing thanks.")
        }
    }
}

Champion.CHALLENGERS.forEach { champion ->
    on_item_on_npc(item = champion.scroll, npc = ChampionsChallenge.LARXUS) {
        player.queue {
            when {
                player.attr[ChampionsChallenge.ACCEPTED] != null -> chatNpc("You've already got a champion waiting for you.", npc = ChampionsChallenge.LARXUS)
                ChampionsChallenge.hasDefeated(player, champion) -> {
                    player.inventory.remove(champion.scroll)
                    chatNpc("You've already defeated this Champion. The challenge is void.", npc = ChampionsChallenge.LARXUS)
                }
                else -> accept(champion)
            }
        }
    }

    on_item_option(item = champion.scroll, option = "Read") {
        champion.scrollText.forEachIndexed { i, line -> player.setComponentText(interfaceId = 222, component = 4 + i, text = line) }
        player.openInterface(interfaceId = 222, dest = InterfaceDestination.MAIN_SCREEN)
    }
}

// ---- the chest and the lamp ----

on_obj_option(ChampionsRewards.CHEST, "Open") {
    val chest = player.getInteractingGameObj()
    player.lockingQueue {
        player.animate(Anims.REACH_FORWARD)
        wait(1)
        world.spawnTemporaryObject(DynamicObject(ChampionsRewards.CHEST_OPEN, chest.type, chest.rot, chest.tile), ChampionsChallenge.OPEN_TICKS, chest)
    }
}

on_obj_option(ChampionsRewards.CHEST_OPEN, "Search") { ChampionsRewards.search(player) }

on_item_option(ChampionsRewards.LAMP, "Rub") { player.queue { ChampionsRewards.rub(this, player) } }

/** Test server only: `::champions <mask>` sets which champions are beaten (1023 = the ten), so Leon d'Cour can be tested on his own. */
on_command("champions", gg.rsmod.game.model.priv.Privilege.ADMIN_POWER) {
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) return@on_command player.message("Only on the test server.")
    val mask = player.getCommandArgs().firstOrNull()?.toIntOrNull() ?: return@on_command player.message("champions <mask>")
    player.attr[ChampionsChallenge.DEFEATED] = mask
    ChampionsChallenge.syncBanners(player)
    player.message("Champions beaten: $mask (Leon ${if (ChampionsChallenge.mayFightLeon(mask)) "waits" else "does not wait yet"}).")
}
