package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.plugins.content.items.EnchantedLyre

// QUESTS-VOLLEDIG: The Fremennik Trials (FremennikCouncil.kt, FremennikTasks.kt). Ladders 4158, 4160, 4163, 4164, 4173 and 4188 already
// work through object-teleports; Swensen's last portal calls FremennikTasks.mazeSolved itself.

// Manni. The kegs stand on the tables of the longhall.
for ((x, z) in listOf(2656 to 3671, 2657 to 3676, 2661 to 3666)) {
    spawn_item(item = Items.KEG_OF_BEER, amount = 1, x = x, z = z, respawnCycles = 50)
}
on_item_on_item(Items.TINDERBOX_590, Items.STRANGE_OBJECT) { FremennikTasks.lightObject(player) }
on_item_on_obj(obj = Objs.PIPE_4162, item = Items.LIT_STRANGE_OBJECT) { FremennikTasks.distract(player) }
on_obj_option(obj = Objs.PIPE_4162, option = "Put-inside") {
    if (player.inventory.contains(Items.LIT_STRANGE_OBJECT)) FremennikTasks.distract(player) else player.message("You have nothing to put in the pipe.")
}
on_item_on_item(Items.LOW_ALCOHOL_KEG, Items.KEG_OF_BEER) { FremennikTasks.swapKeg(player) }

// Olaf.
on_obj_option(obj = Objs.SWAYING_TREE, option = "Cut-branch") { FremennikTasks.cutBranch(player) }
on_item_on_obj(obj = Objs.SWAYING_TREE, item = Items.KNIFE) { FremennikTasks.cutBranch(player) }
on_item_on_item(Items.KNIFE, Items.BRANCH) { FremennikTasks.carve(player) }
on_item_on_item(Items.UNSTRUNG_LYRE, Items.GOLDEN_WOOL) { FremennikTasks.string(player) }
for (wheel in listOf(Objs.SPINNING_WHEEL, Objs.SPINNING_WHEEL_4309, Objs.SPINNING_WHEEL_5707, Objs.SPINNING_WHEEL_8748, Objs.SPINNING_WHEEL_20365, Objs.SPINNING_WHEEL_21304, Objs.SPINNING_WHEEL_25824, Objs.SPINNING_WHEEL_36970, Objs.SPINNING_WHEEL_37476)) {
    on_item_on_obj(obj = wheel, item = Items.GOLDEN_FLEECE) { FremennikTasks.spinFleece(player) }
}
for (item in FremennikTasks.stewItems) on_item_on_obj(obj = 4149, item = item) { FremennikTasks.addToStew(player, item) }
for (fish in listOf(Items.RAW_SHARK, Items.RAW_MANTA_RAY, Items.RAW_SEA_TURTLE)) {
    on_item_on_obj(obj = Objs.STRANGE_ALTAR, item = fish) { FremennikTasks.enchant(player, fish) }
}
on_item_option(Items.LYRE, "Play") { FremennikTasks.play(player) }
on_item_option(Items.ENCHANTED_LYRE, "Play") {
    if (EnchantedLyre.teleports(player, Items.ENCHANTED_LYRE)) player.queue { EnchantedLyre.play(this, Items.ENCHANTED_LYRE) } else FremennikTasks.play(player)
}
on_obj_option(obj = Objs.DOOR_4148, option = "Open") {
    val door = player.getInteractingGameObj()
    player.queue { with(FremennikTasks) { stageDoor(door) } }
}

// Sigli and Thorvald.
for (talisman in listOf(Items.HUNTERS_TALISMAN, Items.HUNTERS_TALISMAN_3697)) on_item_option(talisman, "Locate") { FremennikTasks.locate(player) }
on_obj_option(obj = Objs.LADDER_34286, option = "Climb-down") { FremennikTasks.enterCellar(player) }

// Peer's house.
on_obj_option(obj = Objs.DOOR_4165, option = "Open") {
    val door = player.getInteractingGameObj()
    player.queue { with(FremennikTasks) { westDoor(door) } }
}
on_obj_option(obj = Objs.DOOR_4166, option = "Open") {
    val door = player.getInteractingGameObj()
    player.queue { with(FremennikTasks) { eastDoor(door) } }
}
for ((letter, back) in listOf(39, 35, 31, 27).withIndex()) {
    on_button(FremennikTasks.LOCK, back) { FremennikTasks.turn(player, letter, -1) }
    on_button(FremennikTasks.LOCK, back + 1) { FremennikTasks.turn(player, letter, 1) }
}
on_button(FremennikTasks.LOCK, 1) { FremennikTasks.enterLock(player) }
on_button(FremennikTasks.LOCK, 2) { FremennikTasks.closeLock(player) }

for ((closed, opened) in listOf(Objs.CUPBOARD_4177 to Objs.CUPBOARD_4178, Objs.CHEST_4167 to Objs.CHEST_4168)) {
    on_obj_option(closed, "Open") {
        val box = player.getInteractingGameObj()
        world.spawnTemporaryObject(DynamicObject(opened, box.type, box.rot, box.tile), 100, DynamicObject(box))
    }
}
on_obj_option(Objs.CUPBOARD_4178, "Search") { FremennikTasks.searchVessel(player, FremennikTasks.buckets, "an empty bucket") }
on_obj_option(Objs.CHEST_4168, "Search") { FremennikTasks.searchVessel(player, FremennikTasks.jugs, "an empty jug") }
on_obj_option(Objs.CHEST_4170, "Open") { player.message("The chest has no lock, only a hollow lid. Something of the right weight may open it.") }
on_obj_option(Objs.BOOKCASE_4171, "Search") { FremennikTasks.search(player, Items.RED_HERRING, "You find a red herring on the shelf.") }
on_obj_option(Objs.BOXES_4183, "Search") { FremennikTasks.search(player, Items.THREAD_3719, "You find some thread.") }
on_obj_option(Objs.CRATE_4185, "Search") { FremennikTasks.search(player, Items.PICK, "You find a small pick.") }
on_obj_option(Objs.CRATE_4186, "Search") { FremennikTasks.search(player, Items.SHIP_TOY, "You find a toy ship.") }
on_obj_option(Objs.BULLS_HEAD_4182, "Study") { FremennikTasks.search(player, Items.WOODEN_DISK, "The right eye is a disk made of wood. You take it from the head.") }
on_obj_option(Objs.UNICORNS_HEAD_4181, "Study") { FremennikTasks.search(player, Items.OLD_RED_DISK, "The left eye is an old red disk. You take it from the head.") }
on_obj_option(Objs.ABSTRACT_MURAL, "Study") { player.message("The mural has two round holes in it.") }
for (disk in listOf(Items.RED_DISK, Items.OLD_RED_DISK)) on_item_on_obj(obj = Objs.ABSTRACT_MURAL, item = disk) { FremennikTasks.mural(player) }

for (vessel in FremennikTasks.buckets + FremennikTasks.jugs) {
    on_item_on_obj(obj = Objs.TAP, item = vessel) { FremennikTasks.fill(player, vessel) }
    on_item_on_obj(obj = Objs.DRAIN, item = vessel) { FremennikTasks.empty(player, vessel) }
}
for (bucket in FremennikTasks.buckets) {
    on_item_on_obj(obj = Objs.CHEST_4170, item = bucket) { FremennikTasks.weigh(player, bucket) }
    for (jug in FremennikTasks.jugs) on_item_on_item(bucket, jug) { FremennikTasks.combineVessels(player, bucket, jug) }
}
FremennikTasks.RANGE.forEach { (item, result) -> on_item_on_obj(obj = Objs.COOKING_RANGE_4172, item = item) { FremennikTasks.change(player, item, result) } }
FremennikTasks.FREEZE.forEach { (item, result) -> on_item_on_obj(obj = Objs.FROZEN_TABLE, item = item) { FremennikTasks.change(player, item, result) } }

on_item_on_item(Items.STICKY_RED_GOOP, Items.WOODEN_DISK) {
    FremennikTasks.combine(player, listOf(Items.STICKY_RED_GOOP, Items.WOODEN_DISK), listOf(Items.RED_DISK), "You coat the wooden disk with the red goop.")
}
on_item_on_obj(obj = Objs.TAP, item = Items.VASE_3734) { FremennikTasks.combine(player, listOf(Items.VASE_3734), listOf(Items.VASE_OF_WATER), "You fill the strange looking vase with water.") }
on_item_on_item(Items.VASE_3734, Items.VASE_LID) { FremennikTasks.combine(player, listOf(Items.VASE_3734, Items.VASE_LID), listOf(Items.SEALED_VASE), "You screw the lid on tightly.") }
on_item_on_item(Items.VASE_OF_WATER, Items.VASE_LID) { FremennikTasks.combine(player, listOf(Items.VASE_OF_WATER, Items.VASE_LID), listOf(Items.SEALED_VASE_3739), "You screw the lid on tightly.") }
on_item_option(Items.SEALED_VASE, "Remove-lid") { FremennikTasks.combine(player, listOf(Items.SEALED_VASE), listOf(Items.VASE_3734, Items.VASE_LID), "You unscrew the lid from the vase.") }
on_item_option(Items.SEALED_VASE_3739, "Remove-lid") { FremennikTasks.combine(player, listOf(Items.SEALED_VASE_3739), listOf(Items.VASE_OF_WATER, Items.VASE_LID), "You unscrew the lid from the vase.") }
on_item_option(Items.VASE_3734, "Shake") { player.message("Something metallic rattles inside, but the neck of the vase is too narrow for it.") }
on_item_option(Items.VASE_OF_WATER, "Shake") { player.message("The water inside sloshes a little.") }
