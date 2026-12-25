package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.bracket.TheDigSite.Student

// QUESTS-VOLLEDIG/11 The Dig Site (donors Darkan quests/dig_site and 2009scape misthalin/digsite, placements of the 667 map): only bindings, the rules are
// in [TheDigSite] and the conversations in [DigSiteTalk]. Talk-to of every quest npc: B7190Quests; panning: areas/digsite; the workmen's pockets: thieving.

// 2009scape npc_spawns: the students and the workmen on the site, the skeletons by the altar.
Student.values().forEach { spawn_npc(npc = it.npc, x = it.tile.x, z = it.tile.z, walkRadius = 3) }
listOf(
    Npcs.DIGSITE_WORKMAN to listOf(3370 to 3387, 3362 to 3416),
    Npcs.DIGSITE_WORKMAN_4564 to listOf(3356 to 3385, 3354 to 3408, 3365 to 3429, 3373 to 3418),
    Npcs.DIGSITE_WORKMAN_4565 to listOf(3350 to 3401, 3362 to 3408, 3366 to 3425),
).forEach { (npc, posts) -> posts.forEach { (x, z) -> spawn_npc(npc = npc, x = x, z = z, walkRadius = 4) } }
listOf(
    Npcs.SKELETON to listOf(3373 to 9748, 3378 to 9748, 3382 to 9753),
    Npcs.SKELETON_5332 to listOf(3368 to 9748, 3378 to 9757, 3383 to 9746),
    Npcs.SKELETON_5333 to listOf(3376 to 9751, 3380 to 9756),
    Npcs.SKELETON_5334 to listOf(3377 to 9743, 3377 to 9754),
).forEach { (npc, posts) -> posts.forEach { (x, z) -> spawn_npc(npc = npc, x = x, z = z, walkRadius = 5) } }

on_npc_option(Npcs.STUDENT_617, "Pickpocket") { player.queue { messageBox("I don't think I should try to steal from this poor student.") } }

TheDigSite.CERTIFICATES.forEach { certificate -> on_item_option(certificate, "Look-at") { player.queue { with(DigSiteTalk) { showCertificate(certificate) } } } }
on_item_option(Items.INVITATION_LETTER, "Read") {
    player.queue { chatPlayer("It says, 'I give permission for the bearer... to use the mine shafts on site. - signed Terrance Balando, Archaeological Expert, City of Varrock.'") }
}

// The archaeological expert looks at anything, a workman only at the invitation.
on_any_item_on_npc(Npcs.ARCHAEOLOGICAL_EXPERT) {
    val item = player.getInteractingItem().id
    player.queue { with(DigSiteTalk) { expertItem(item) } }
}
TheDigSite.WORKMEN.forEach { workman ->
    on_item_on_npc(item = Items.INVITATION_LETTER, npc = workman) {
        player.queue {
            if (TheDigSite.stageOf(player) != TheDigSite.INVITATION) return@queue player.message("Nothing interesting happens.")
            if (with(DigSiteTalk) { workmanInvitation() }) TheDigSite.complete(player, TheDigSite.INVITATION)
        }
    }
}

// Digging.
listOf(Objs.SOIL, Objs.SOIL_2377, Objs.SOIL_2378).forEach { soil ->
    listOf(Items.TROWEL, Items.ROCK_PICK).forEach { tool -> on_item_on_obj(obj = soil, item = tool) { TheDigSite.dig(player, player.getInteractingGameObj().tile, tool) } }
}
on_obj_option(Objs.SPECIMEN_TRAY, "Search") { TheDigSite.searchTray(player, player.getInteractingGameObj().tile) }
mapOf(
    Objs.SIGNPOST to "This site is for training purposes only.",
    Objs.SIGNPOST_2367 to "Level 1 digs only.",
    Objs.SIGNPOST_2368 to "Level 2 digs only.",
    Objs.SIGNPOST_2369 to "Level 3 digs only.",
    Objs.SIGNPOST_2370 to "Private dig.",
    Objs.SIGNPOST_2371 to "Digsite educational centre.",
).forEach { (sign, text) -> on_obj_option(sign, "Read") { player.queue { messageBox(text) } } }

// The bushes, the sacks and the cupboards.
on_obj_option(Objs.BUSH_2357, "Search") { player.message("You search the bush but find nothing of interest.") }
on_obj_option(Objs.BUSH_2358, "Search") {
    player.message("You search the bush...")
    if (!TheDigSite.searchBush(player)) return@on_obj_option player.message("You find nothing of interest.")
    player.queue {
        chatPlayer("Hey, something has been dropped here...")
        itemMessageBox("You find... something.", Items.TEDDY)
    }
}

fun find(player: Player, place: String, item: Int, name: String, once: Boolean = false) {
    player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
        player.message("You search the $place...")
        wait(2)
        when {
            once && player.inventory.contains(item) -> player.message("You find nothing of interest.")
            !player.inventory.hasSpace -> player.message("You find a $name but your inventory is too full to take it.")
            else -> {
                player.inventory.add(item)
                player.message("You find a $name.")
                QuestHelper.start(player)
            }
        }
    }
}
listOf(Objs.SACKS_2354, Objs.SACKS_2355, Objs.SACKS_2356).forEach { sacks -> on_obj_option(sacks, "Search") { find(player, "sack", Items.SPECIMEN_JAR, "specimen jar", once = true) } }
on_obj_option(Objs.BOOKCASE_35224, "Search") { find(player, "bookcase", Items.BOOK_ON_CHEMICALS, "book on chemicals", once = true) }

fun swap(player: Player, to: Int, sound: Int) {
    val shown = player.getInteractingGameObj()
    player.playSound(sound)
    world.spawn(DynamicObject(shown, to))
}
listOf(
    Triple(Objs.CUPBOARD_17302, Objs.CUPBOARD_17303, Items.SPECIMEN_JAR to "specimen jar"),
    Triple(Objs.CUPBOARD_35222, Objs.CUPBOARD_35223, Items.ROCK_PICK to "rock pick"),
).forEach { (closed, opened, content) ->
    on_obj_option(closed, "Open") { swap(player, opened, Sfx.DOOR_OPEN) }
    on_obj_option(opened, "Close") { swap(player, closed, Sfx.DOOR_CLOSE) }
    on_obj_option(opened, "Search") { find(player, "cupboard", content.first, content.second, once = true) }
}

// The winches and the ropes under them.
mapOf(Objs.WINCH_2350 to true, Objs.WINCH_2351 to false).forEach { (winch, west) ->
    on_obj_option(winch, "Operate") { TheDigSite.winch(player, west) }
    on_item_on_obj(obj = winch, item = Items.ROPE) {
        when {
            TheDigSite.tieRope(player, west) -> player.message("You tie the rope to the bucket.")
            TheDigSite.stageOf(player) < TheDigSite.SHAFT -> player.queue { with(DigSiteTalk) { privateShaft() } }
            else -> player.message("There is already a rope tied to this bucket.")
        }
    }
}
mapOf(Objs.ROPE_2352 to TheDigSite.NORTH_EAST_WINCH, Objs.ROPE_2353 to TheDigSite.WEST_WINCH).forEach { (rope, top) ->
    on_obj_option(rope, "Climb-up") { player.handleLadder(x = top.x, z = top.z) }
}

// The bricks, the chest in the tent and the barrel beside it.
on_obj_option(Objs.BRICK_2362, "Search") { player.queue { with(DigSiteTalk) { bricks() } } }
on_item_on_obj(obj = Objs.BRICK_2362, item = Items.CHEMICAL_COMPOUND) {
    if (!TheDigSite.pourCompound(player)) return@on_item_on_obj player.message("Nothing interesting happens.")
    player.queue { chatPlayer("Ok, the mixture is all over the bricks. I need some way to ignite this compound.", facialExpression = FacialExpression.THINKING) }
}
on_item_on_obj(obj = Objs.BRICK_2362, item = Items.TINDERBOX_590) { TheDigSite.ignite(player) }

fun openChest(player: Player) {
    if (!TheDigSite.openChest(player)) return player.message("The chest is locked.")
    val chest = player.getInteractingGameObj()
    val open = DynamicObject(chest, Objs.CHEST_2360)
    world.spawn(open)
    world.queue {
        wait(100)
        if (world.getObject(open.tile, ObjectType.INTERACTABLE)?.id == open.id) world.spawn(DynamicObject(chest))
    }
}
on_obj_option(Objs.CHEST_2361, "Open") { openChest(player) }
on_item_on_obj(obj = Objs.CHEST_2361, item = Items.CHEST_KEY_709) { openChest(player) }
on_obj_option(Objs.CHEST_2360, "Close") { swap(player, Objs.CHEST_2361, Sfx.DOOR_CLOSE) }
on_obj_option(Objs.CHEST_2360, "Search") {
    if (TheDigSite.searchChest(player)) player.queue { itemMessageBox("You find some unusual powder inside...", Items.CHEMICAL_POWDER) } else player.message("You find nothing of interest.")
}

val shut = "Mmmm... The lid is shut tight; I'll have to find something to lever it off."
listOf("Open", "Search").forEach { option -> on_obj_option(Objs.BARREL_17296, option) { player.queue { chatPlayer(shut, facialExpression = FacialExpression.THINKING) } } }
on_item_on_obj(obj = Objs.BARREL_17296, item = Items.TROWEL) {
    if (TheDigSite.openBarrel(player)) player.queue { chatPlayer("Great! It's opened it.") } else player.queue { chatPlayer("I'm not sure why I'd want to open this potentially dangerous looking barrel.") }
}
on_obj_option(Objs.BARREL_17297, "Search") {
    player.queue {
        chatPlayer(
            "I can't pick this up with my bare hands! I'll need something to put it in. It looks and smells rather dangerous though, so it'll need to be something small and capable of containing dangerous chemicals.",
            facialExpression = FacialExpression.THINKING,
        )
    }
}
on_item_on_obj(obj = Objs.BARREL_17297, item = Items.VIAL) {
    if (!TheDigSite.fillVial(player)) return@on_item_on_obj
    player.message("You put the lid back on the barrel just in case it's dangerous.")
    player.queue {
        itemMessageBox("You fill the vial with the liquid.", Items.UNIDENTIFIED_LIQUID)
        chatPlayer("I'm not sure what this stuff is. I had better be VERY careful with it; I had better not drop it either...", facialExpression = FacialExpression.WORRIED)
    }
}

// The compound.
TheDigSite.MIXES.forEach { mix ->
    on_item_on_item(mix.first, mix.second) {
        if (TheDigSite.mix(player, mix) && mix.result == Items.CHEMICAL_COMPOUND) player.queue { chatPlayer("Excellent! This looks just right!", facialExpression = FacialExpression.HAPPY) }
    }
}
TheDigSite.VOLATILE.keys.forEach { liquid ->
    can_drop_item(liquid) {
        TheDigSite.dropLiquid(player, liquid)
        false
    }
}
on_item_option(Items.UNIDENTIFIED_LIQUID, "Empty") {
    if (!player.inventory.remove(Items.UNIDENTIFIED_LIQUID).hasSucceeded()) return@on_item_option
    player.inventory.add(Items.VIAL)
    player.message("You very carefully empty out the liquid.")
}

on_obj_option(Objs.STONE_TABLET_17367, "Take") { TheDigSite.takeTablet(player) }
