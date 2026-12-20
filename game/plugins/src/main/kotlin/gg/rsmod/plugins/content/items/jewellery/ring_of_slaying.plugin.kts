package gg.rsmod.plugins.content.items.jewellery

import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport

val RING_OF_SLAYING =
    intArrayOf(
        Items.RING_OF_SLAYING_8,
        Items.RING_OF_SLAYING_7,
        Items.RING_OF_SLAYING_6,
        Items.RING_OF_SLAYING_5,
        Items.RING_OF_SLAYING_4,
        Items.RING_OF_SLAYING_3,
        Items.RING_OF_SLAYING_2,
        Items.RING_OF_SLAYING_1,
    )


// Darkan ItemTeleports (ring of slaying row; night run 2026-10-10: the old Slayer Tower tile was the tower's closed door and
// Tarn's Lair's a clipped tile - found by the house's nexus landing check, `pohdev leaves`).
private val LOCATIONS =
    mapOf(
        "Sumona" to Tile(3353, 3006, 0),
        "Slayer Tower" to Tile(3427, 3538, 0),
        "Fremennik Slayer Dungeon" to Tile(2787, 3616, 0),
        "Tarn's Lair" to Tile(3150, 4666, 0),
    )

RING_OF_SLAYING.forEach { ring ->
    on_item_option(item = ring, option = "rub") {
        teleportInterface(player, false)
    }

    on_equipment_option(item = ring, option = "rub") {
        teleportInterface(player, true)
    }

    on_item_option(item = ring, option = "kills-left") {
        player.getSlayerKillsRemaining()
    }

    on_equipment_option(item = ring, option = "kills-left") {
        player.getSlayerKillsRemaining()
    }
}

// OSRS-ONTBREKEND-2012/13: Slayer ring (eternal) 26159 - the ring of slaying's teleports without charges, plus the gem options.
// Only the menus the cache really has (tx-20261220-091338: bag Wear/Rub/Teleport/Check, worn Check/Teleport/Master/Partner/Log).
run {
    val ring = gg.rsmod.plugins.content.skills.slayer.SlayerRings.ETERNAL_RING
    val def = world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, ring)
    val bag = def.inventoryMenu.filterNotNull().map { it.lowercase() }
    val worn = def.equipmentMenu.filterNotNull().map { it.lowercase() }
    if ("rub" in bag) on_item_option(item = ring, option = "rub") { teleportInterface(player, false) }
    if ("teleport" in bag) on_item_option(item = ring, option = "teleport") { teleportInterface(player, false) }
    if ("check" in bag) on_item_option(item = ring, option = "check") { gg.rsmod.plugins.content.skills.slayer.SlayerGem.check(player) }
    if ("teleport" in worn) on_equipment_option(item = ring, option = "teleport") { teleportInterface(player, true) }
    if ("check" in worn) on_equipment_option(item = ring, option = "check") { gg.rsmod.plugins.content.skills.slayer.SlayerGem.check(player) }
    if ("master" in worn) on_equipment_option(item = ring, option = "master") {
        gg.rsmod.plugins.content.skills.slayer.SlayerGem.open(player, fromRing = true)
    }
    if ("partner" in worn) on_equipment_option(item = ring, option = "partner") { gg.rsmod.plugins.content.skills.slayer.SlayerPartners.menu(player) }
    if ("log" in worn) on_equipment_option(item = ring, option = "log") { gg.rsmod.plugins.content.skills.slayer.SlayerLog.show(player) }
}

fun teleportInterface(
    player: Player,
    isEquipped: Boolean,
) {
    player.queue {
        when (
            options(
                "Sumona.",
                "Slayer Tower.",
                "Fremennik Slayer Dungeon.",
                "Tarn's Lair.",
                "Nowhere. Give me Slayer options.", // TODO: Confirm this text. Taken from RS3.
            )
        ) {
            1 -> player.teleportWithRing(LOCATIONS["Sumona"]!!, isEquipped)
            2 -> player.teleportWithRing(LOCATIONS["Slayer Tower"]!!, isEquipped)
            3 -> player.teleportWithRing(LOCATIONS["Fremennik Slayer Dungeon"]!!, isEquipped)
            4 -> player.teleportWithRing(LOCATIONS["Tarn's Lair"]!!, isEquipped)
            5 -> gg.rsmod.plugins.content.skills.slayer.SlayerGem.open(player, fromRing = true)
        }
    }
}

/**
 * Teleports the player using a ring of slaying and updates the ring's charges.
 *
 * @param endTile The destination tile for the player after teleportation.
 * @param isEquipped Indicates if the ring is equipped on the player (true) or in the inventory (false).
 */
fun Player.teleportWithRing(
    endTile: Tile,
    isEquipped: Boolean,
) {
    gg.rsmod.plugins.content.skills.slayer.SlayerRings.teleport(this, endTile, isEquipped)
}

/**
 * Returns the replacement ring with updated charges.
 *
 * @param original The original ring ID.
 * @return The replacement ring ID, or -1 if the original ring is out of charges.
 */
fun ringReplacement(original: Int): Int {
    return gg.rsmod.plugins.content.skills.slayer.SlayerRings.replacement(original) ?: -1
}

/**
 * Returns a message with the remaining charges for the specified ring.
 *
 * @param original The original ring ID.
 * @return A message with the remaining charges, or a message indicating the ring has crumbled to dust.
 */
fun ringChargeMessage(original: Int): String {
    return when (original) {
        Items.RING_OF_SLAYING_8 -> "Your ring of slaying has seven uses left."
        Items.RING_OF_SLAYING_7 -> "Your ring of slaying has six uses left."
        Items.RING_OF_SLAYING_6 -> "Your ring of slaying has five uses left."
        Items.RING_OF_SLAYING_5 -> "Your ring of slaying has four uses left."
        Items.RING_OF_SLAYING_4 -> "Your ring of slaying has three uses left."
        Items.RING_OF_SLAYING_3 -> "Your ring of slaying has two uses left."
        Items.RING_OF_SLAYING_2 -> "Your ring of slaying has one use left."
        else -> "The ring collapses into a Slayer gem, which you stow in your pack."
    }
}
