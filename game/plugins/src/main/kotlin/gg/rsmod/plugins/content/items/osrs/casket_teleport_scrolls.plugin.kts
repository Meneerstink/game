package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport

/**
 * OSRS-IMPORT casket-teleports: "Teleport" on a Treasure Trail teleport scroll (rules and sources in [CasketTeleportScrolls]). The scroll is
 * consumed only once the teleport is allowed.
 */

CasketTeleportScrolls.GATED.forEach { (scroll, gate) ->
    on_item_option(item = scroll, option = "Teleport") {
        if (gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, gate.quest)) {
            scrollTeleport(scroll, gate.destination, TeleportType.TAB)
        } else {
            player.message(gate.refusal)
        }
    }
}

CasketTeleportScrolls.DESTINATIONS.forEach { (scroll, destination) ->
    on_item_option(item = scroll, option = "Teleport") { scrollTeleport(scroll, destination, TeleportType.TAB) }
}

CasketTeleportScrolls.READ_SCROLLS.forEach { (scroll, destination) ->
    on_item_option(item = scroll, option = "Read") { scrollTeleport(scroll, destination, TeleportType.SCROLL) }
}

val revenantEntrance = AttributeKey<Int>(persistenceKey = "revenant_scroll_entrance")

on_item_option(item = Items.REVENANT_CAVE_TELEPORT, option = "Config") {
    val traveller = player
    traveller.queue {
        val choice = options("Northern entrance.", "Middle entrance.", "Southern entrance.", title = "Select a teleport location")
        val entrance = choice - 1
        if (entrance in CasketTeleportScrolls.REVENANT_ENTRANCES.indices) {
            traveller.attr[revenantEntrance] = entrance
        }
    }
}

on_item_option(item = Items.REVENANT_CAVE_TELEPORT, option = "Teleport") {
    val traveller = player
    val slot = traveller.getInteractingItemSlot()
    val entrances = CasketTeleportScrolls.REVENANT_ENTRANCES
    val destination = entrances.getOrNull(traveller.attr[revenantEntrance] ?: 0) ?: entrances.first()
    traveller.queue {
        if (options("Teleport into the Wilderness.", "Stay here.", title = "Warning: this teleports you into the Wilderness.") != 1) {
            return@queue
        }
        traveller.canTeleport(TeleportType.SCROLL) {
            if (traveller.inventory.remove(item = Items.REVENANT_CAVE_TELEPORT, amount = 1, beginSlot = slot).hasSucceeded()) {
                traveller.teleport(Landing.resolve(traveller.world.collision, destination), TeleportType.SCROLL)
            }
        }
    }
}

fun Plugin.scrollTeleport(
    scroll: Int,
    destination: CasketTeleportScrolls.Destination,
    type: TeleportType,
) {
    // Deadman PvP guards plan (2026-09-16): the two-arg canTeleport overload makes a skulled
    // player's 7-second countdown complete this action automatically.
    player.canTeleport(type) {
        val slot = player.getInteractingItemSlot()
        if (!player.inventory.remove(item = scroll, amount = 1, beginSlot = slot).hasSucceeded()) return@canTeleport
        val area = Area(destination.centreX - destination.radius, destination.centreZ - destination.radius, destination.centreX + destination.radius, destination.centreZ + destination.radius)
        // Walkable ground of the destination, never a tile inside scenery (Landing, owner 2026-09-30 Trollheim).
        val tile = gg.rsmod.game.model.collision.Landing.pick(world.collision, area)
        player.teleport(tile, type)
    }
}
