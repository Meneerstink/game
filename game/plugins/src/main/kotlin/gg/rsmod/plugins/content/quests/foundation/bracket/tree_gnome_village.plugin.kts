package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing

// QUESTS-VOLLEDIG/14 Tree Gnome Village (donors 2009scape kandarin/quest/tree and Darkan quests/treegnomevillage, placements of the 667 map): only bindings, the
// rules are in [TreeGnomeVillage] and the conversations in [TreeGnomeTalk]. Talk-to of the quest npcs: B7190Quests; the loose railing and the crumbled wall: agility shortcuts.

// Tracker gnome 2 is locked up: he is spoken to through the bars.
world.plugins.setNpcInteractionDistance(Npcs.TRACKER_GNOME_2, 2)

on_npc_killed { killer, npc -> TreeGnomeVillage.warlordKilled(killer, npc) }

on_obj_option(Objs.BALLISTA, "Fire") {
    val stage = TreeGnomeVillage.stageOf(player)
    player.queue {
        when {
            stage > TreeGnomeVillage.TRACKERS -> messageBox("The Khazard stronghold has already been breached.")
            stage < TreeGnomeVillage.TRACKERS -> chatPlayer("I don't know what to do with this ballista...", facialExpression = FacialExpression.THINKING)
            else -> {
                val aim = with(TreeGnomeTalk) { aim() } ?: return@queue
                if (TreeGnomeVillage.shoot(player, aim)) {
                    messageBox("The huge spear flies through the air and screams down directly into the Khazard stronghold. A deafening crash echoes over the battlefield as the front entrance is reduced to rubble.")
                } else {
                    messageBox("The huge spear completely misses the Khazard stronghold!")
                }
            }
        }
    }
}

// The front door of the stronghold only opens from the inside.
on_obj_option(Objs.DOOR_2184, "Open") {
    val door = player.getInteractingGameObj()
    if (player.tile.z <= door.tile.z) return@on_obj_option player.message("The door is locked.")
    player.queue { DoorCrossing.enter(this, player, door) }
}

on_obj_option(Objs.CLOSED_CHEST_2183, "Open") {
    val chest = player.getInteractingGameObj()
    val open = DynamicObject(chest, Objs.OPEN_CHEST_2182)
    player.playSound(Sfx.CHEST_OPEN)
    world.spawn(open)
    world.queue {
        wait(100)
        if (world.getObject(open.tile, ObjectType.INTERACTABLE)?.id == open.id) world.spawn(DynamicObject(chest))
    }
    TreeGnomeVillage.commander(player)?.let {
        it.forceChat("Oi. You! Get out of there.")
        it.attack(player)
    }
}
on_obj_option(Objs.OPEN_CHEST_2182, "Close") { world.spawn(DynamicObject(player.getInteractingGameObj(), Objs.CLOSED_CHEST_2183)) }
on_obj_option(Objs.OPEN_CHEST_2182, "Search") {
    if (TreeGnomeVillage.searchChest(player)) {
        player.queue { itemMessageBox("You search the chest. Inside you find the gnomes' stolen orb of protection.", Items.ORB_OF_PROTECTION) }
    } else {
        player.message("You search the chest but find nothing.")
    }
}
