package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.mechanics.objteleports.ObjectTeleports
import gg.rsmod.plugins.content.npcs.TranscriptDialogue
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests

// QUESTS-VOLLEDIG/13 The Grand Tree (donor 2009scape kandarin/quest/grandtree, placements of the 667 map): only bindings, the rules are in
// [TheGrandTree] and the conversations in [GrandTreeTalk]. King Narnode, Hazelmere, Charlie, the foreman and Anita already have their Talk-to.

/** [npc]'s quest conversation, else his own OSRS one. */
fun questTalk(npc: Int, other: suspend QueueTask.(Npc) -> Boolean = { false }) {
    on_npc_option(npc = npc, option = "talk-to") {
        val spoken = player.getInteractingNpc()
        player.queue {
            if (FoundationQuests.talk(this, npc) || other(spoken)) return@queue
            if (!TranscriptDialogue.play(this, spoken)) player.message("${spoken.name} isn't interested in talking right now.")
        }
    }
}

questTalk(Npcs.GLOUGH) {
    if (TheGrandTree.isFinished(player)) with(GrandTreeTalk) { gloughAfter() } else with(GrandTreeTalk) { gloughBefore() }
    true
}
questTalk(Npcs.CAPTAIN_ERRDO)
questTalk(Npcs.FEMI)
listOf(Npcs.SHIPYARD_WORKER, Npcs.SHIPYARD_WORKER_39, Npcs.SHIPYARD_WORKER_675).forEach { worker ->
    questTalk(worker) {
        with(GrandTreeTalk) { shipyardWorker(worker) }
        true
    }
}

// The king at the ladder in the tunnels, the foreman in his office (2009scape npc_spawns 670 and 674); Charlie is spoken to through the bars.
spawn_npc(npc = Npcs.KING_NARNODE_SHAREEN, x = TheGrandTree.TUNNEL_KING.x, z = TheGrandTree.TUNNEL_KING.z, direction = Direction.WEST)
spawn_npc(npc = Npcs.FOREMAN, x = TheGrandTree.OFFICE_FOREMAN.x, z = TheGrandTree.OFFICE_FOREMAN.z, direction = Direction.EAST)
world.plugins.setNpcInteractionDistance(Npcs.CHARLIE, 2)
on_npc_killed { killer, npc -> TheGrandTree.foremanKilled(killer, npc) }
on_global_item_pickup { TheGrandTree.pickedUp(player, player.getInteractingGroundItem().item) }

// The two cells: only the king has the key. The same door elsewhere stays an ordinary one.
world.plugins.bindObjectOverride { player, obj, _ ->
    if (obj.id != Objs.PRISON_DOOR_3367 || obj.tile.height != 3 || obj.tile.x != TheGrandTree.CELL_DOOR.x || obj.tile.z !in 3495..3496) return@bindObjectOverride false
    player.message("The door is locked.")
    true
}

// The shipyard: from inside the gate simply opens.
listOf(Objs.GATE_2438 to 2263, Objs.GATE_2439 to 2264).forEach { (gate, opened) ->
    on_obj_option(gate, "Open") {
        val clicked = player.getInteractingGameObj()
        player.queue {
            if (player.tile.x < clicked.tile.x) {
                when (with(GrandTreeTalk) { shipyardGate() }) {
                    GrandTreeTalk.Gate.OPEN -> Unit
                    GrandTreeTalk.Gate.FIGHT -> return@queue TheGrandTree.workerAttacks(player)
                    GrandTreeTalk.Gate.SHUT -> return@queue
                }
            }
            DoorCrossing.enter(this, player, clicked, openedId = opened)
        }
    }
}

// Glough's house: the cupboard (it opens like every other one), the chest, the tree to his lookout.
on_obj_option(Objs.CUPBOARD_2435, "Search") {
    if (TheGrandTree.searchCupboard(player)) {
        player.queue { itemMessageBox("You've found Glough's Journal!", Items.GLOUGHS_JOURNAL) }
    } else {
        player.message("You search the cupboard but find nothing of interest.")
    }
}
on_obj_option(Objs.CLOSED_CHEST_2436, "Open") {
    if (player.inventory.contains(Items.GLOUGHS_KEY)) openGloughsChest(player) else player.message("The chest is locked.")
}
on_item_on_obj(Objs.CLOSED_CHEST_2436, Items.GLOUGHS_KEY) { openGloughsChest(player) }

fun openGloughsChest(player: Player) {
    val chest = player.getInteractingGameObj()
    val found = TheGrandTree.openChest(player)
    val open = DynamicObject(chest, 2437)
    world.spawn(open)
    world.queue {
        wait(3)
        world.remove(open)
        world.spawn(DynamicObject(chest))
    }
    if (found) player.queue { itemMessageBox("You have found a scroll!", Items.INVASION_PLANS) } else player.message("The chest is empty.")
}

on_obj_option(Objs.TREE_2447, "Climb-up") {
    if (player.skills.getCurrentLevel(Skills.AGILITY) < 25) {
        player.message("You need an Agility level of 25 to climb this tree.")
        return@on_obj_option
    }
    ObjectTeleports.tryTeleport(player, player.getInteractingGameObj(), 1)
}

// The four pillars: T U Z O.
TheGrandTree.PILLARS.forEach { pillar ->
    TheGrandTree.TWIGS.forEach { twigs ->
        on_item_on_obj(obj = pillar, item = twigs) {
            when (TheGrandTree.placeTwigs(player, pillar, twigs)) {
                TheGrandTree.Pillar.OPENED -> player.queue { messageBox("With a grinding of machinery, a trapdoor snaps open!") }
                TheGrandTree.Pillar.PLACED -> player.message("You put the twigs on the pillar.")
                TheGrandTree.Pillar.TAKEN -> player.message("There are already some twigs on this pillar.")
                TheGrandTree.Pillar.REFUSED -> player.message("You cannot put that on the pillar.")
            }
        }
    }
    on_any_item_on_obj(pillar) { player.message("You cannot put that on the pillar.") }
}

on_obj_option(Objs.TRAPDOOR_2444, "Open") {
    if (TheGrandTree.trapdoorOpen(player) || TheGrandTree.mayEnterTunnels(player)) TheGrandTree.descend(player) else player.message("The trapdoor won't open.")
}
world.plugins.bindObjectOverride { player, obj, _ ->
    if (obj.id != Objs.LADDER_32016 || obj.tile != Tile(2492, 9864)) return@bindObjectOverride false
    player.handleLadder(x = TheGrandTree.PLATFORM.x, z = TheGrandTree.PLATFORM.z, height = TheGrandTree.PLATFORM.height)
    true
}

// The king's own trapdoor: open for a friend of the tree (the mine lies behind the roots 2451, grand_tree_roots.plugin.kts).
on_obj_option(Objs.TRAP_DOOR, "Open") {
    if (player.getInteractingGameObj().tile.sameAs(Tile(2463, 3497)) && TheGrandTree.mayEnterTunnels(player)) {
        player.handleLadder(x = TheGrandTree.TUNNEL_LADDER.x, z = TheGrandTree.TUNNEL_LADDER.z)
    } else {
        player.message("The trapdoor won't open.")
    }
}
listOf(Objs.ROOT_32319, Objs.ROOT_32320).forEach { root ->
    on_obj_option(root, "Search") {
        if (TheGrandTree.searchRoot(player, player.getInteractingGameObj().tile)) {
            player.queue { itemMessageBox("You've found a Daconia rock!", Items.DACONIA_ROCK) }
        } else {
            player.message("You search the root but don't find anything.")
        }
    }
}
