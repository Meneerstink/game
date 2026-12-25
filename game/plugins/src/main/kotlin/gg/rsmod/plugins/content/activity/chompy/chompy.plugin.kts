package gg.rsmod.plugins.content.activity.chompy

import gg.rsmod.plugins.content.combat.removeCombatTarget
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.extra.BigChompyBirdHunting

/** DIARIES-OSRS 29-32: chompy bird hunting and its quest ([ChompyHunting], [BigChompyBirdHunting]). Rantz himself: quest_foundation (BracketNpc). */
spawn_npc(npc = Npcs.BUGS, x = BigChompyBirdHunting.BUGS_POST.x, z = BigChompyBirdHunting.BUGS_POST.z, walkRadius = 2, direction = Direction.SOUTH)

// OSRS Wiki Transcript:Fycie / Transcript:Big Chompy Bird Hunting.
on_npc_option(Npcs.FYCIE, "Talk") {
    player.queue {
        if (FoundationQuests.talk(this, Npcs.FYCIE)) return@queue
        if (QuestStatus.isCompleted(player, "Big Chompy Bird Hunting")) chatNpc("Thanks for da chompy, it was deloverly!", npc = Npcs.FYCIE)
        else chatNpc("You's better talk to Dad, We not talk to wierdly 'umans.", npc = Npcs.FYCIE)
    }
}
on_npc_option(Npcs.BUGS, "Talk") {
    player.queue {
        if (FoundationQuests.talk(this, Npcs.BUGS)) return@queue
        if (QuestStatus.isCompleted(player, "Big Chompy Bird Hunting")) chatNpc("Thanks for da chompy, it was deloverly!", npc = Npcs.BUGS)
        else chatNpc("You's better talk to Dad, him chasey sneaky da chompy.", npc = Npcs.BUGS)
    }
}

// Rantz's cave (2009scape-530 CAVE_ENTRANCE / CAVE_EXIT). NOT-QUEST-TRAVEL: an ordinary cave mouth, OSRS gives no warning.
on_obj_option(Objs.CAVE_ENTRANCE_3379, "Enter") {
    player.moveTo(BigChompyBirdHunting.CAVE_INSIDE)
    player.message("You walk through the cave entrance into a dimly lit cave.")
}
listOf(Objs.TUNNEL_32068, Objs.TUNNEL_32069).forEach { tunnel ->
    on_obj_option(tunnel, "Pass-through") {
        player.moveTo(BigChompyBirdHunting.CAVE_OUTSIDE)
        player.message("You walk back out of the darkness of the cave into daylight.")
    }
}
on_obj_option(Objs.LOCKED_OGRE_CHEST, "Unlock") {
    val chest = player.getInteractingGameObj()
    player.lockingQueue(lockState = LockState.DELAY_ACTIONS) { ChompyHunting.unlockChest(this, chest) }
}
on_obj_option(Objs.UNLOCKED_OGRE_CHEST, "Search") { player.queue { ChompyHunting.searchChest(this) } }
on_item_on_obj(obj = Objs.OGRE_SPITROAST_3375, item = Items.RAW_CHOMPY) { player.queue { BigChompyBirdHunting.cook(this) } }

ChompyHunting.BELLOWS.filter { it != Items.OGRE_BELLOWS_3 }.forEach { bellows ->
    on_item_on_obj(obj = Objs.SWAMP_BUBBLES, item = bellows) { player.queue { ChompyHunting.fillBellows(this) } }
}
ChompyHunting.BELLOWS.forEach { bellows ->
    on_item_on_npc(item = bellows, npc = Npcs.SWAMP_TOAD) {
        val toad = player.getInteractingNpc()
        if (bellows == Items.OGRE_BELLOWS) player.message("The bellows are empty. Fill them with swamp gas first.")
        else player.lockingQueue(lockState = LockState.DELAY_ACTIONS) { ChompyHunting.inflate(this, toad, bellows) }
    }
    on_item_on_item(item1 = bellows, item2 = Items.SWAMP_TOAD) { player.message("The chompy bird doesn't like this species of toad.") }
}

can_drop_item(Items.BLOATED_TOAD) {
    ChompyHunting.place(player)
    false
}
on_item_option(Items.BLOATED_TOAD, "release") {
    if (player.inventory.remove(Items.BLOATED_TOAD, 1).hasSucceeded()) player.message("You release the bloated toad.")
}
on_item_option(Items.BLOATED_TOAD, "release all") {
    player.inventory.remove(Items.BLOATED_TOAD, player.inventory.getItemCount(Items.BLOATED_TOAD))
    player.message("You release the bloated toads.")
}

// The bird never fights back; it only backs away (ChompyHunting.runBird).
can_attack { attacker, target -> ChompyHunting.mayAttack(attacker, target) }
on_npc_combat(npc = ChompyHunting.BIRD) { npc.removeCombatTarget() }
on_npc_completed { killer, npc ->
    when (npc.id) {
        ChompyHunting.BIRD -> ChompyHunting.died(killer, npc)
        Npcs.JUBBLY_BIRD -> ChompyHunting.countKill(killer)
    }
}
on_npc_option(ChompyHunting.CORPSE, "Pluck") {
    val corpse = player.getInteractingNpc()
    player.queue { ChompyHunting.pluck(this, corpse) }
}

// OSRS Wiki Chompy bird: the loot comes from plucking. A table of its own keeps the bulk table from dropping it at the kill as well,
// and is what the Drop Viewer shows.
DropTableFactory.register(DropTableFactory.build {
    guaranteed {
        obj(Items.BONES)
        obj(Items.RAW_CHOMPY)
        obj(Items.FEATHER, quantityRange = 10..30)
    }
}, ChompyHunting.BIRD)

on_item_on_item(item1 = Items.CHISEL, item2 = Items.WOLF_BONES) {
    ChompyHunting.fletchRefusal(player)?.let { player.message(it); return@on_item_on_item }
    if (player.inventory.getItemCount(Items.WOLF_BONES) == 1) player.queue { ChompyHunting.carveTips(this, 1) }
    else player.queue {
        produceItemBox(Items.WOLFBONE_ARROWTIPS, option = SkillDialogueOption.MAKE, logic = ::carveTips)
    }
}
on_item_on_item(item1 = Items.WOLFBONE_ARROWTIPS, item2 = Items.FLIGHTED_OGRE_ARROW) {
    ChompyHunting.fletchRefusal(player)?.let { player.message(it); return@on_item_on_item }
    player.queue {
        produceItemBox(Items.OGRE_ARROW, option = SkillDialogueOption.MAKE, title = "Choose how many sets of 6 ogre arrows you<br>wish to make, then click on the item to begin.",
            maxItems = 10, extraNames = arrayOf("(Set of 6)"), logic = ::makeArrows)
    }
}

fun carveTips(player: Player, item: Int, amount: Int) { player.queue(TaskPriority.WEAK) { ChompyHunting.carveTips(this, amount) } }
fun makeArrows(player: Player, item: Int, amount: Int) { player.queue(TaskPriority.WEAK) { ChompyHunting.makeArrows(this, amount) } }
