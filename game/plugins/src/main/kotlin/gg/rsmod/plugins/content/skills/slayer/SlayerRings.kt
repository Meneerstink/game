package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilJeweller

/** One captured physical ring per teleport. A delayed Deadman callback must never spend a different item or an old charge. */
object SlayerRings {
    fun charges(id: Int): Int = if (id in Items.RING_OF_SLAYING_8..Items.RING_OF_SLAYING_1) Items.RING_OF_SLAYING_1 - id + 1 else 0
    fun replacement(id: Int): Int? = when (charges(id)) {
        0 -> null
        1 -> Items.ENCHANTED_GEM
        else -> id + 1
    }

    fun consume(player: Player, equipped: Boolean, slot: Int, expected: Item): Boolean {
        val container = if (equipped) player.equipment else player.inventory
        if (slot !in 0 until container.capacity || container[slot] !== expected) return false
        val next = replacement(expected.id) ?: return false
        val replacement = SigilJeweller.keep(player, expected.id, next)
        if (equipped && replacement == Items.ENCHANTED_GEM) {
            // The gem is not wearable. Refuse a full pack before consuming the last charge.
            if (!player.inventory.add(Items.ENCHANTED_GEM, 1, assureFullInsertion = true).hasSucceeded()) return false
            container[slot] = null
        } else container[slot] = Item(replacement)
        return true
    }

    fun teleport(player: Player, destination: Tile, equipped: Boolean) {
        val quest = when (destination) {
            Tile(3427, 3538) -> "Priest in Peril"
            Tile(3150, 4666) -> "Haunted Mine"
            else -> null
        }
        if (quest != null && !gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, quest)) {
            player.message("You must complete $quest before using this teleport.")
            return
        }
        val slot = if (equipped) EquipmentType.RING.id else player.getInteractingItemSlot()
        val container = if (equipped) player.equipment else player.inventory
        if (slot !in 0 until container.capacity) return
        val ring = container[slot] ?: return
        if (charges(ring.id) == 0) return
        player.canTeleport(TeleportType.JEWELRY) {
            if (!consume(player, equipped, slot, ring)) {
                player.message("Your ring has moved, or you do not have enough inventory space.")
                return@canTeleport
            }
            player.teleport(destination, TeleportType.JEWELRY)
            val remaining = charges(container[slot]?.id ?: -1)
            player.message(if (remaining == 0) "The ring collapses into a Slayer gem, which you stow in your pack." else "Your ring of slaying has $remaining uses left.")
        }
    }
}
