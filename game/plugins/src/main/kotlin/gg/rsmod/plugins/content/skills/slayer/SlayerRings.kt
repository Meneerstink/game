package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.attr.CRAFT_ROS
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilJeweller

/** One captured physical ring per teleport. A delayed Deadman callback must never spend a different item or an old charge. */
object SlayerRings {
    /** OSRS-ONTBREKEND-2012/13: Slayer ring (eternal) - unlimited teleports, never consumed. */
    const val ETERNAL_RING = 26159
    const val ETERNAL_GEM = 26157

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
        if (ring.id == ETERNAL_RING) {
            player.canTeleport(TeleportType.JEWELRY) {
                if (container[slot] !== ring) return@canTeleport
                player.teleport(destination, TeleportType.JEWELRY)
            }
            return
        }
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

    const val ETERNAL_RING_LEVEL = 75
    const val ETERNAL_RING_XP = 15.0

    /** OSRS Wiki: eternal gem + gold bar with a ring mould at a furnace, 75 Crafting and Ring Bling, 15 Crafting xp. */
    fun craftEternal(player: Player) {
        when {
            player.skills.getCurrentLevel(Skills.CRAFTING) < ETERNAL_RING_LEVEL ->
                player.message("You need a Crafting level of $ETERNAL_RING_LEVEL to make a Slayer ring (eternal).")
            player.attr[CRAFT_ROS] != true -> player.message("You need to unlock Ring Bling from a Slayer Master before crafting Slayer rings.")
            !player.inventory.contains(Items.RING_MOULD) -> player.message("You need a ring mould to make a Slayer ring (eternal).")
            !player.inventory.contains(Items.GOLD_BAR) -> player.message("You need a gold bar to make a Slayer ring (eternal).")
            !player.inventory.contains(ETERNAL_GEM) -> return
            else -> {
                if (player.inventory.remove(ETERNAL_GEM, 1, assureFullRemoval = true).hasFailed()) return
                if (player.inventory.remove(Items.GOLD_BAR, 1, assureFullRemoval = true).hasFailed()) {
                    player.inventory.add(ETERNAL_GEM, 1)
                    return
                }
                player.animate(Anims.SMELT_FURNACE)
                player.inventory.add(ETERNAL_RING, 1)
                player.addXp(Skills.CRAFTING, ETERNAL_RING_XP)
                player.message("You make a Slayer ring (eternal).")
            }
        }
    }
}
