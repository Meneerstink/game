package gg.rsmod.plugins.content.items.birdnests

import gg.rsmod.plugins.content.items.ContainerLoot
import gg.rsmod.plugins.content.drops.DropTableFactory

/**
 * When woodcutting, a roll is done to determine the type of nest the player will receive.
 * The table contains 100 slots:
 * 3/100 egg nest (one for each colour),
 * 32/100 ring nest,
 * 65/100 seed nest.
 * When wearing a strung rabbit foot, five seed slots are removed, making the chances:
 * 3/95 for bird's egg, 32/95 for ring and 60/95 for seeds.
 *
 * Source: https://oldschool.runescape.wiki/w/Bird_nest_(ring)
 */

val BIRDS_NEST_DROP_ID = 10_000

val woodcuttingTable =
    DropTableFactory.build {
        main {
            if (player.equipment.contains(Items.STRUNG_RABBIT_FOOT)) {
                total(95)
                obj(Items.BIRDS_NEST_5073, slots = 60)
            } else {
                total(100)
                obj(Items.BIRDS_NEST_5073, slots = 65)
            }
            obj(Items.BIRDS_NEST, slots = 1)
            obj(Items.BIRDS_NEST_5071, slots = 1)
            obj(Items.BIRDS_NEST_5072, slots = 1)
            obj(Items.BIRDS_NEST_5074, slots = 32)
        }
    }

// N113: the nest tables were KILL tables under npc ids 10000-10002 (Astea Frostweb in the drop viewer, boosted like a kill).
DropTableFactory.register(woodcuttingTable, BIRDS_NEST_DROP_ID, type = gg.rsmod.plugins.content.drops.DropTableType.NEST)

DropTableFactory.register(
    { ContainerLoot.seedNest.build(this) },
    10001,
    type = gg.rsmod.plugins.content.drops.DropTableType.NEST,
)

on_item_option(item = Items.BIRDS_NEST_5073, option = "Search") {
    if (player.inventory.isFull) {
        player.queue {
            messageBox("Your inventory is too full to take anything out of the bird's nest.")
        }
        return@on_item_option
    }
    if (player.inventory
            .remove(
                item = Items.BIRDS_NEST_5073,
                beginSlot = player.getInteractingItemSlot(),
            ).hasSucceeded()
    ) {
        DropTableFactory.createDropInventory(player, 10001, gg.rsmod.plugins.content.drops.DropTableType.NEST)
    }
}

DropTableFactory.register(
    { ContainerLoot.ringNest.build(this) },
    10002,
    type = gg.rsmod.plugins.content.drops.DropTableType.NEST,
)

on_item_option(item = Items.BIRDS_NEST_5074, option = "Search") {
    if (player.inventory.isFull) {
        player.queue {
            messageBox("Your inventory is too full to take anything out of the bird's nest.")
        }
        return@on_item_option
    }
    if (player.inventory
            .remove(
                item = Items.BIRDS_NEST_5074,
                beginSlot = player.getInteractingItemSlot(),
            ).hasSucceeded()
    ) {
        DropTableFactory.createDropInventory(player, 10002, gg.rsmod.plugins.content.drops.DropTableType.NEST)
    }
}

// Zamorak egg
on_item_option(item = Items.BIRDS_NEST, option = "Search") {
    if (player.inventory.isFull) {
        player.queue {
            messageBox("Your inventory is too full to take anything out of the bird's nest.")
        }
        return@on_item_option
    }
    if (player.inventory.remove(item = Items.BIRDS_NEST, beginSlot = player.getInteractingItemSlot()).hasSucceeded()) {
        player.inventory.add(item = Items.BIRDS_NEST_5075)
        player.inventory.add(item = Items.BIRDS_EGG)
    }
}

// Guthix egg
on_item_option(item = Items.BIRDS_NEST_5071, option = "Search") {
    if (player.inventory.isFull) {
        player.queue {
            messageBox("Your inventory is too full to take anything out of the bird's nest.")
        }
        return@on_item_option
    }
    if (player.inventory
            .remove(
                item = Items.BIRDS_NEST_5071,
                beginSlot = player.getInteractingItemSlot(),
            ).hasSucceeded()
    ) {
        player.inventory.add(item = Items.BIRDS_NEST_5075)
        player.inventory.add(item = Items.BIRDS_EGG_5078)
    }
}

// Saradomin egg
on_item_option(item = Items.BIRDS_NEST_5072, option = "Search") {
    if (player.inventory.isFull) {
        player.queue {
            messageBox("Your inventory is too full to take anything out of the bird's nest.")
        }
        return@on_item_option
    }
    if (player.inventory
            .remove(
                item = Items.BIRDS_NEST_5072,
                beginSlot = player.getInteractingItemSlot(),
            ).hasSucceeded()
    ) {
        player.inventory.add(item = Items.BIRDS_NEST_5075)
        player.inventory.add(item = Items.BIRDS_EGG_5077)
    }
}
