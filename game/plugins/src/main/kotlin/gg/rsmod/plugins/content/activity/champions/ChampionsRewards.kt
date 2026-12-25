package gg.rsmod.plugins.content.activity.champions

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.tab.CollectionLog

/**
 * The Chest of Champions and the champion's cape (OSRS Wiki "Chest of Champions", "Champion's lamp", "Champion's cape"). A beaten champion leaves
 * one lamp worth ten times his experience; the chest gives them one at a time, and again when the player lost the one he was given.
 */
object ChampionsRewards {
    /** Imported from OSRS cache 2686: Champion's cape 21439 and Champion's lamp 22320; Chest of Champions 22456 (closed) and 31944 (open). */
    const val CAPE = 26397
    const val LAMP = 26398
    const val CHEST = 73121
    const val CHEST_OPEN = 73122
    /** OSRS map (cache 2686): loc 31945 on 3168,9776 with rotation 2, 8 tiles further south than here. The loc may only be opened from its front. */
    val CHEST_TILE = Tile(3168, 9784)
    const val CHEST_ROTATION = 2

    const val PAGE = "champions_challenge"

    /** The champion whose lamp the player holds; it stays in [ChampionsChallenge.LAMPS] until the lamp is rubbed. */
    fun nextLamp(lamps: Int): Champion? = Champion.values().firstOrNull { lamps and it.bit != 0 }

    fun lampXp(champion: Champion): Int = champion.xp * 10

    fun lamps(player: Player): Int = player.attr[ChampionsChallenge.LAMPS] ?: 0

    fun search(player: Player) {
        when {
            player.hasItem(LAMP) -> player.message("You already have a lamp. Rub that one first.")
            nextLamp(lamps(player)) == null -> player.message("The chest is empty.")
            player.inventory.isFull -> player.message("You don't have enough inventory space.")
            else -> {
                player.inventory.add(LAMP)
                player.filterableMessage("You find a lamp in the chest.")
            }
        }
    }

    suspend fun rub(task: gg.rsmod.game.model.queue.QueueTask, player: Player) {
        val champion = nextLamp(lamps(player))
        if (champion == null) {
            player.inventory.remove(LAMP)
            player.message("The lamp has lost its magic.")
            return
        }
        val xp = lampXp(champion)
        val answer = task.options("Yes.", "No.", title = "Gain ${"%,d".format(java.util.Locale.ENGLISH, xp)} Hitpoints and Slayer experience?")
        if (answer != 1 || nextLamp(lamps(player)) != champion || !player.inventory.remove(LAMP).hasSucceeded()) return
        player.attr[ChampionsChallenge.LAMPS] = lamps(player) and champion.bit.inv()
        player.addXp(Skills.CONSTITUTION, xp.toDouble(), modifiers = false)
        player.addXp(Skills.SLAYER, xp.toDouble(), modifiers = false)
        player.message("You rub the lamp and gain ${"%,d".format(java.util.Locale.ENGLISH, xp)} Hitpoints and Slayer experience.")
    }

    /** Leon's cape, in the bag or with Larxus when the bag is full. */
    fun giveCape(player: Player): Boolean {
        if (!player.inventory.add(CAPE).hasSucceeded()) return false
        CollectionLog.record(player, PAGE, listOf(CAPE to 1))
        return true
    }
}
