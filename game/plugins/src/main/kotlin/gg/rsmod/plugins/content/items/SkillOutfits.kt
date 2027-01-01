package gg.rsmod.plugins.content.items

import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.mechanics.store.UsefulItems

/**
 * HANDIG-0101 (owner 2027-01-01): two outfits that come from doing the skill. The Rogue set (Rogues' Den is not here) is a small chance at every
 * successful pickpocket, the Golden mining suit (667: the Lava Flow Mine, not here either) at every ore. Only a piece the player has nowhere can
 * come, so five pieces are five drops. Chances: [UsefulItems].
 */
object SkillOutfits {
    /** Each piece with its ids (the Golden mining helmet has a second one). */
    val ROGUE: List<Set<Int>> = listOf(Items.ROGUE_MASK, Items.ROGUE_TOP, Items.ROGUE_TROUSERS, Items.ROGUE_GLOVES, Items.ROGUE_BOOTS).map { setOf(it) }
    val GOLDEN_MINING: List<Set<Int>> =
        listOf(
            setOf(Items.GOLDEN_MINING_HELMET, 20792),
            setOf(Items.GOLDEN_MINING_TOP),
            setOf(Items.GOLDEN_MINING_TROUSERS),
            setOf(Items.GOLDEN_MINING_GLOVES),
            setOf(Items.GOLDEN_MINING_BOOTS),
        )

    fun pickpocketed(player: Player) = roll(player, ROGUE, UsefulItems.ROGUE_PIECE_ONE_IN, "You find a piece of rogue equipment in the pocket!")

    fun mined(player: Player) = roll(player, GOLDEN_MINING, UsefulItems.GOLDEN_MINING_PIECE_ONE_IN, "You find a piece of the golden mining suit in the rock!")

    /** Hat, robe, skirt and gloves in the three colours; the hat is given with its goggles up, its option swaps the two. */
    val RUNECRAFTER: List<Set<Int>> =
        listOf(Items.RUNECRAFTER_ROBE, Items.RUNECRAFTER_ROBE_13619, Items.RUNECRAFTER_ROBE_13624)
            .flatMap { robe -> listOf(setOf(robe + 1, robe + 2), setOf(robe), setOf(robe + 3), setOf(robe + 4)) }

    /** [essence] crafted in one go: every one of them is a chance of 1 in [UsefulItems.RUNECRAFTER_PIECE_ONE_IN]. */
    fun runecrafted(
        player: Player,
        essence: Int,
    ) {
        if (player.world.random(UsefulItems.RUNECRAFTER_PIECE_ONE_IN - 1) < essence) award(player, RUNECRAFTER, "You find a piece of a runecrafter's outfit by the altar!")
    }

    private fun roll(
        player: Player,
        pieces: List<Set<Int>>,
        oneIn: Int,
        text: String,
    ) {
        if (player.world.random(oneIn - 1) == 0) award(player, pieces, text)
    }

    /** One missing piece in the backpack, or under the player when it is full; null when he has them all. */
    fun award(
        player: Player,
        pieces: List<Set<Int>>,
        text: String,
    ): Int? {
        val missing = pieces.filter { Possessions.whereOwned(player, it) == null }
        if (missing.isEmpty()) return null
        val piece = missing[player.world.random(missing.size - 1)].first()
        if (!player.inventory.add(piece, 1, assureFullInsertion = true).hasSucceeded()) {
            player.world.spawn(GroundItem(Item(piece), player.tile, player))
            player.message("<col=006000>$text It falls on the floor.")
        } else {
            player.message("<col=006000>$text")
        }
        return piece
    }

    /** The Golden mining suit's share of every Mining experience gain: 1% a piece, 6% for all five. */
    fun miningBonus(
        player: Player,
        skill: Int,
    ): Double {
        if (skill != Skills.MINING) return 1.0
        val worn = GOLDEN_MINING.count { ids -> ids.any { player.equipment.contains(it) } }
        return 1.0 + if (worn == GOLDEN_MINING.size) UsefulItems.GOLDEN_MINING_SET_XP else worn * UsefulItems.GOLDEN_MINING_PIECE_XP
    }
}
