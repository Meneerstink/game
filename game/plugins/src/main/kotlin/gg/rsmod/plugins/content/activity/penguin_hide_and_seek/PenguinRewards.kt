package gg.rsmod.plugins.content.activity.penguin_hide_and_seek

import gg.rsmod.game.model.attr.PointBalance
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.lamps.ExperienceLamps

/** What Larry pays for Penguin Points: 6,500 coins or 25 experience per level, for each point (Void Larry.kt, 2009scape LarryHandler.kt). */
object PenguinRewards {
    const val COINS_PER_POINT = 6500
    const val EXPERIENCE_PER_LEVEL = 25

    /** The place of a penguin that is not found yet. */
    fun hint(found: Int, spots: List<PenguinSpot>): String? =
        spots.withIndex().filter { (index, spot) -> found and (1 shl index) == 0 && spot.hint != null }.map { it.value.hint }.randomOrNull()

    /** The points only go when the coins are in: 0 = no room, nothing taken. */
    fun coins(player: Player, points: Int): Int {
        if (player.attr[PenguinPoints] != points) return 0
        val coins = points * COINS_PER_POINT
        if (!player.inventory.add(Items.COINS_995, coins, assureFullInsertion = true).hasSucceeded()) return 0
        PointBalance.set(player.attr, PenguinPoints, 0L)
        return coins
    }

    fun experience(player: Player, points: Int, skill: Int): Int {
        if (player.attr[PenguinPoints] != points) return 0
        val experience = points * EXPERIENCE_PER_LEVEL * player.skills.getMaxLevel(skill)
        PointBalance.set(player.attr, PenguinPoints, 0L)
        return ExperienceLamps.grant(player, skill, experience.toDouble()).toInt()
    }
}
