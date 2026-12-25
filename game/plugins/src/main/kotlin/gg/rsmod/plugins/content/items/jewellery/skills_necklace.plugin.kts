package gg.rsmod.plugins.content.items.jewellery

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport


private val LOCATIONS =
    mapOf(
        "Fishing Guild" to Tile(2611, 3390, 0),
        "Mining Guild" to Tile(3049, 9763, 0),
        "Crafting Guild" to Tile(2933, 3294, 0),
        "Cooking Guild" to Tile(3143, 3441, 0),
        // Great Kourend is open since 24-12 (OSRS Wiki "Skills necklace").
        "Woodcutting Guild" to gg.rsmod.plugins.content.areas.kourend.KourendTeleports.WOODCUTTING_GUILD,
        "Farming Guild" to gg.rsmod.plugins.content.areas.kourend.KourendTeleports.FARMING_GUILD,
    )

val SKILLS_NECKLACE =
    intArrayOf(
        // O26 PROJECT48: (6)/(5) from the Fountain of Rune (OSRS imports).
        gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.SKILLS_6,
        gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.SKILLS_5,
        Items.SKILLS_NECKLACE_4,
        Items.SKILLS_NECKLACE_3,
        Items.SKILLS_NECKLACE_2,
        Items.SKILLS_NECKLACE_1,
    )

on_equipment_option(item = Items.SKILLS_NECKLACE, option = "Rub") {
    player.message(
        "You will need to recharge your skills necklace before you can use it again.",
        type = ChatMessageType.GAME_MESSAGE,
    )
}
on_item_option(item = Items.SKILLS_NECKLACE, option = "Rub") {
    player.message("The necklace has lost its charge.", type = ChatMessageType.GAME_MESSAGE)
    player.message("It will need to be recharged before you can use it again.", type = ChatMessageType.GAME_MESSAGE)
}

SKILLS_NECKLACE.forEach { item ->
    on_item_option(item = item, option = "Rub") {
        player.queue {
            val places = LOCATIONS.keys.toList()
            val pick = options(*places.map { "$it." }.toTypedArray(), "Nowhere.")
            places.getOrNull(pick - 1)?.let { player.teleport(LOCATIONS.getValue(it), isEquipped = false) }
        }
    }
}

SKILLS_NECKLACE.forEach { item ->
    // The worn menu of (4) to (1) is the rev-667 one with four guilds, the (6) and (5) of the Fountain of Rune have the OSRS six.
    val worn = world.definitions.get(ItemDef::class.java, item).equipmentMenu
    LOCATIONS.filterKeys { name -> worn.any { it.equals(name, ignoreCase = true) } }.forEach { (location, endTile) ->
        on_equipment_option(item, option = location) {
            player.queue(TaskPriority.STRONG) {
                player.teleport(endTile, isEquipped = true)
            }
        }
    }
}

/**
 * Teleports the player using jewellery and updates the item's charges.
 *
 * @param endTile The destination tile for the player after teleportation.
 * @param isEquipped Indicates if the item is equipped on the player (true) or in the inventory (false).
 */
fun Player.teleport(
    endTile: Tile,
    isEquipped: Boolean,
) {
    // Check if the player can teleport using items
    // Deadman PvP guards plan (2026-09-16): two-arg canTeleport - a skulled player's 7-second
    // countdown completes this action automatically.
    canTeleport(TeleportType.JEWELRY) {
        // Start/land sounds come from TeleportType.JEWELRY in the shared teleport (one rule, no second copy here).

        // Get the replacement ring with updated charges
        val replacement = gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilJeweller.keep(this, getInteractingItemId(), replacement(getInteractingItemId()))

        if (isEquipped) {
            // Update the equipped item, or remove it if there are no charges left
            equipment[EquipmentType.AMULET.id] = if (replacement > -1) Item(replacement) else null
        } else {
            // Remove the item from the inventory and add the replacement if there are charges left
            inventory.remove(getInteractingItem())
            if (replacement > -1) {
                inventory.add(replacement)
            }
        }

        // Teleport the player to the destination tile
        this@teleport.teleport(endTile, TeleportType.JEWELRY)

        // Send a message to the player about the remaining ring charges
        message(message(getInteractingItemId()))
    }
}

/**
 * Returns the replacement item with updated charges.
 *
 * @param original The original item ID.
 * @return The replacement item ID, or -1 if the original item is out of charges.
 */
fun replacement(original: Int): Int {
    return when (original) {
        gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.SKILLS_6 -> gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.SKILLS_5
        gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.SKILLS_5 -> Items.SKILLS_NECKLACE_4
        else -> original + 2
    }
}

/**
 * Returns a message with the remaining charges for the specified item.
 *
 * @param original The original item ID.
 * @return A message with the remaining charges, or a message indicating the item has crumbled to dust.
 */
fun message(original: Int): String {
    return when (original) {
        gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.SKILLS_6 -> "Your skills necklace has five charges left."
        gg.rsmod.plugins.content.areas.wilderness.FountainOfRune.SKILLS_5 -> "Your skills necklace has four charges left."
        Items.SKILLS_NECKLACE_4 -> "Your skills necklace has three charges left."
        Items.SKILLS_NECKLACE_3 -> "Your skills necklace has two charges left."
        Items.SKILLS_NECKLACE_2 -> "Your skills necklace has one charge left."
        else -> "You use your skills necklace's last charge."
    }
}
