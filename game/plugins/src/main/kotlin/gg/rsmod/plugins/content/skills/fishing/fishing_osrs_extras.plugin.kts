package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.objs.bank_locs.BankObjects

/*
 * LIJST 24-12 point 4 (OSRS import batch "fishing-2412"): anglerfish, sacred eel, the crystal and infernal harpoons, the fish barrel.
 * Rules and sources: [Fishing], [Harpoons], [FishBarrel].
 */

// The anglerfish spots of Port Piscarilius and the sacred eel spots of Zul-Andra: the Bait spot on the OSRS tiles ([Fishing.spotTool]).
(Fishing.ANGLERFISH_SPOTS + Fishing.SACRED_EEL_SPOTS).forEach { (x, z, h) -> spawn_npc(npc = Npcs.FISHING_SPOT, x = x, z = z, height = h, walkRadius = 0) }

// Sacred eel + knife (OSRS Wiki Sacred eel): 72 Cooking, Zulrah's scales and Cooking xp by level.
on_item_on_item(item1 = Items.KNIFE, item2 = FishingItems.SACRED_EEL) {
    val cooking = player.skills.getCurrentLevel(Skills.COOKING)
    if (cooking < Fishing.SACRED_EEL_COOKING) {
        player.message("You need a Cooking level of ${Fishing.SACRED_EEL_COOKING} to dissect a sacred eel.")
        return@on_item_on_item
    }
    if (!player.inventory.remove(FishingItems.SACRED_EEL).hasSucceeded()) return@on_item_on_item
    val scales = Fishing.sacredEelScales(cooking, world.random(2))
    player.inventory.add(Items.ZULRAHS_SCALES, scales)
    player.addXp(Skills.COOKING, Fishing.sacredEelXp(scales))
    player.filterableMessage("You dissect the eel and extract some of Zulrah's scales.")
}

// Fish barrel.
for (id in intArrayOf(FishingItems.FISH_BARREL, FishingItems.OPEN_FISH_BARREL)) {
    on_item_option(id, "fill") { FishBarrel.fill(player) }
    on_item_option(id, "check") { FishBarrel.check(player) }
    on_item_on_obj(obj = BankObjects.BOOTHS.toTypedArray(), item = id) { FishBarrel.emptyIntoBank(player) }
    on_item_option(id, "destroy") {
        val slot = player.getInteractingItemSlot()
        player.queue(TaskPriority.WEAK) {
            // OSRS destroy text: "The barrel and its contents will be lost. You may win another barrel from Tempoross."
            if (confirmItemAction(id, "Are you sure you want to destroy this item?", "The barrel and its contents will be lost.")) {
                if (player.inventory.remove(id, beginSlot = slot).hasSucceeded()) FishBarrel.destroyed(player)
            }
        }
    }
}
on_item_option(FishingItems.FISH_BARREL, "open") { FishBarrel.toggle(player, player.getInteractingItemSlot()) }
on_item_option(FishingItems.OPEN_FISH_BARREL, "close") { FishBarrel.toggle(player, player.getInteractingItemSlot()) }

// Shark lure (Transcript:Shark lure).
on_item_option(SharkLure.ITEM, "configure") {
    player.queue(TaskPriority.WEAK) {
        SharkLure.values().getOrNull(options(*SharkLure.values().map { "${it.amount}" }.toTypedArray(), title = "How many lures would you like to use at a time?") - 1)
            ?.let { player.attr[SharkLure.CONFIGURED] = it.amount }
    }
}

// Tackle box.
val TACKLE_BOX = gg.rsmod.plugins.content.activity.tempoross.Tempoross.TACKLE_BOX
on_item_option(TACKLE_BOX, "view") { player.queue(TaskPriority.WEAK) { with(TackleBox) { view() } } }
on_item_option(TACKLE_BOX, "fill") { TackleBox.fill(player) }
on_item_option(TACKLE_BOX, "empty") { TackleBox.empty(player) }
on_item_option(TACKLE_BOX, "destroy") {
    val slot = player.getInteractingItemSlot()
    player.queue(TaskPriority.WEAK) {
        if (confirmItemAction(TACKLE_BOX, "Are you sure you want to destroy this item?", "The tackle box and its contents will be lost.")) {
            if (player.inventory.remove(TACKLE_BOX, beginSlot = slot).hasSucceeded()) TackleBox.destroyed(player)
        }
    }
}
for (item in TackleBox.TACKLE) {
    on_item_on_item(item1 = item, item2 = TACKLE_BOX) { if (TackleBox.store(player, item) == 0) player.message("The tackle box cannot hold that.") }
}

// Harpoon charges: Check (carried or wielded), crystal shards, the Smouldering stone.
for (id in intArrayOf(FishingItems.CRYSTAL_HARPOON, FishingItems.INFERNAL_HARPOON)) {
    on_item_option(id, "check") { player.inventory[player.getInteractingItemSlot()]?.let { Harpoons.check(player, it) } }
    on_equipment_option(id, "check") { Harpoons.checkCarried(player, id) }
}
for (id in intArrayOf(FishingItems.CRYSTAL_HARPOON, FishingItems.CRYSTAL_HARPOON_INACTIVE)) {
    on_item_on_item(item1 = Items.CRYSTAL_SHARD, item2 = id) {
        val slot = (0 until player.inventory.capacity).firstOrNull { player.inventory[it]?.id == id } ?: return@on_item_on_item
        Harpoons.addShards(player, slot)
    }
    // OSRS Revert gives the Dragon harpoon and the crystal tool seed back; the seed is not in this game (SOURCE_GAP), so only the harpoon.
    on_item_option(id, "revert") {
        val slot = player.getInteractingItemSlot()
        player.queue(TaskPriority.WEAK) {
            if (confirmItemAction(id, "Are you sure you want to revert your crystal harpoon?", "You get the Dragon harpoon back; the crystal and its charges are lost.")) {
                if (player.inventory[slot]?.id == id) player.inventory[slot] = Item(KourendItems.DRAGON_HARPOON)
            }
        }
    }
}
on_item_on_item(item1 = FishingItems.SMOULDERING_STONE, item2 = KourendItems.DRAGON_HARPOON) { Harpoons.makeInfernal(player) }
on_item_on_item(item1 = FishingItems.SMOULDERING_STONE, item2 = FishingItems.INFERNAL_HARPOON_UNCHARGED) { Harpoons.rechargeInfernal(player, FishingItems.SMOULDERING_STONE) }
on_item_on_item(item1 = KourendItems.DRAGON_HARPOON, item2 = FishingItems.INFERNAL_HARPOON_UNCHARGED) { Harpoons.rechargeInfernal(player, KourendItems.DRAGON_HARPOON) }

// Eat on the two eels (OSRS Wiki Sacred eel, Infernal eel): neither is food.
on_item_option(FishingItems.SACRED_EEL, "eat") {
    player.message("You've seen what these eels did to the Zul-Andra tribe. Eating one yourself seems remarkably unwise. Try using a knife to extract the contents.")
}
on_item_option(FishingItems.INFERNAL_EEL, "eat") {
    player.message("Removing the eel from the lava has caused it to harden. You don't want to test your teeth against one of these.")
}
