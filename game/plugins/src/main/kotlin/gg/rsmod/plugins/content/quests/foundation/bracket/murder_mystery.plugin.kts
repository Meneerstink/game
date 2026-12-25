package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.bracket.MurderMystery.Suspect

// QUESTS-VOLLEDIG/21: Sinclair Mansion (donor: Darkan quests/murdermystery on our 667 map; people on their OSRS Wiki tiles). The guard, the
// Poison Salesman (B111Quests.NPCS), the Gossip and Anna (FoundationQuests.NPC_POSTS) already have their Talk-to.

val household =
    Suspect.values().filter { it != Suspect.ANNA }.map { it.npc to it.npcTile } +
        listOf(
            Npcs.DONOVAN_THE_FAMILY_HANDYMAN to Tile(2746, 3578, 1),
            Npcs.PIERRE to Tile(2750, 3576, 0),
            Npcs.HOBBES to Tile(2740, 3577, 0),
            Npcs.LOUISA to Tile(2735, 3580, 0),
            Npcs.MARY to Tile(2737, 3576, 1),
            Npcs.STANFORD to Tile(2731, 3579, 0),
        )
household.forEach { (npc, tile) ->
    spawn_npc(npc = npc, x = tile.x, z = tile.z, height = tile.height, walkRadius = 2, direction = Direction.SOUTH)
    on_npc_option(npc = npc, option = "talk-to") {
        player.queue { if (!FoundationQuests.talk(this, npc)) with(MurderTalk) { idle(npc) } }
    }
}
spawn_npc(npc = Npcs.SINCLAIR_GUARD_DOG, x = 2750, z = 3580, walkRadius = 1, direction = Direction.SOUTH)

// The study: the dagger and the pungent pot of whoever is on the case.
val study = SimplePolygonArea(arrayOf(Tile(2741, 3573), Tile(2751, 3583)))
on_enter_simple_polygon_area(study) { MurderMystery.reveal(player) }
on_login { if (study.containsTile(player.tile)) MurderMystery.reveal(player) }
on_global_item_pickup {
    MurderMystery.pickedUp(player, player.getInteractingGroundItem().item)?.let { text -> player.queue { messageBox(text) } }
}
on_obj_option(Objs.SMASHED_WINDOW, "Investigate") { MurderMystery.window(player).let { text -> player.queue { messageBox(text) } } }
on_obj_option(Objs.SMASHED_WINDOW, "Break") { player.queue { messageBox("You don't want to damage evidence!") } }
listOf(Objs.STURDY_WOODEN_GATE, Objs.STURDY_WOODEN_GATE_2665).forEach { gate ->
    on_obj_option(gate, "Investigate") { MurderMystery.gate(player).let { text -> player.queue { messageBox(text) } } }
}

// Finger prints: silver items in the barrels, flypaper in the shed, flour in the kitchen.
on_obj_option(Objs.SACKS_2663, "Investigate") { player.queue { MurderMystery.sacks(this) } }
on_obj_option(Objs.BARREL_OF_FLOUR, "Take From") { MurderMystery.takeFlour(player) }
on_item_on_obj(obj = Objs.BARREL_OF_FLOUR, item = Items.EMPTY_POT) { MurderMystery.takeFlour(player) }
listOf(Items.PUNGENT_POT, Items.SILVER_POT, Items.SILVER_POT_1807).forEach { pot ->
    on_item_on_obj(obj = Objs.BARREL_OF_FLOUR, item = pot) {
        player.queue { messageBox("You probably shouldn't use evidence from a crime scene to keep flour in...") }
    }
}
Suspect.values().forEach { suspect ->
    on_obj_option(suspect.barrel, "Search") { MurderMystery.searchBarrel(player, suspect).let { text -> player.queue { messageBox(text) } } }
    on_obj_option(suspect.spot, "Investigate") {
        val (text, box) = MurderMystery.investigate(player, suspect)
        if (box) {
            player.queue {
                messageBox(text)
                if (suspect == Suspect.ELIZABETH && MurderMystery.foundPoisonLie(player)) {
                    chatPlayer("I hate mosquitos, they're so annoying!", facialExpression = FacialExpression.CALM_TALK)
                    messageBox("It's certainly clear nobody's used poison here.")
                }
            }
        } else {
            player.message(text)
        }
    }
    on_item_on_item(Items.POT_OF_FLOUR, suspect.silver) { MurderMystery.dust(player, suspect.silver) }
    on_item_on_item(Items.FLYPAPER, suspect.dusted) { MurderMystery.lift(player, suspect.dusted) }
    on_item_on_item(Items.UNKNOWN_PRINT, suspect.print) { MurderMystery.compare(player, suspect)?.let { text -> player.queue { messageBox(text) } } }
}
listOf(MurderMystery.DAGGER, Items.PUNGENT_POT).forEach { item -> on_item_on_item(Items.POT_OF_FLOUR, item) { MurderMystery.dust(player, item) } }
on_item_on_item(Items.FLYPAPER, MurderMystery.DUSTED_DAGGER) { MurderMystery.lift(player, MurderMystery.DUSTED_DAGGER) }
