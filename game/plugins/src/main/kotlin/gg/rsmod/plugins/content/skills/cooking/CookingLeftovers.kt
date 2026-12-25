package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player

/** The empty container a recipe gives back next to its product: into the pack, or at the player's feet when the pack is full. */
fun Player.giveBack(item: Int) {
    if (inventory.add(item, 1, assureFullInsertion = true).hasFailed()) world.spawn(GroundItem(item, 1, tile, this))
}
