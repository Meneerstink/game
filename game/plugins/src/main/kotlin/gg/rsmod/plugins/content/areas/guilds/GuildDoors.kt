package gg.rsmod.plugins.content.areas.guilds

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills

/**
 * The guilds whose outside door was left to the general door script (run 1-1-2027): it swung open for everybody and stayed open, so a level 1 account
 * walked in. OSRS Wiki: Ranging Guild level 40 Ranged, Farming Guild 45 Farming, Woodcutting Guild 60 Woodcutting, a boost counts at all three.
 * Only the way in asks for the level.
 */
enum class GuildDoors(
    val guild: String,
    val skill: Int,
    val skillName: String,
    val level: Int,
    /** Every leaf of the closed doors and where it stands. */
    val doors: Map<Tile, Int>,
    /** Closed leaf -> opened leaf; the same id where the cache has one model for both. */
    val opened: Map<Int, Int>,
    private val outside: (Tile, Tile) -> Boolean,
) {
    RANGING(
        "Ranging Guild", Skills.RANGED, "Ranged", 40,
        mapOf(Tile(2658, 3438) to 2514),
        mapOf(2514 to 2514),
        // A diagonal door: the guild lies south-east of it.
        { at, door -> (at.x - door.x) - (at.z - door.z) < 0 },
    ),
    FARMING(
        "Farming Guild", Skills.FARMING, "Farming", 45,
        mapOf(Tile(1248, 3723) to 70430, Tile(1249, 3723) to 70431),
        mapOf(70430 to 70430, 70431 to 70431),
        { at, door -> at.z < door.z },
    ),
    WOODCUTTING(
        "Woodcutting Guild", Skills.WOODCUTTING, "Woodcutting", 60,
        mapOf(Tile(1562, 3487) to 70003, Tile(1562, 3488) to 70002, Tile(1657, 3504) to 70003, Tile(1657, 3505) to 70002),
        mapOf(70002 to 73003, 70003 to 73004),
        // Two gates on the east face of their tile: the guild lies between them.
        { at, door -> if (door.x == 1562) at.x <= door.x else at.x > door.x },
    ),
    ;

    fun isOutside(
        at: Tile,
        door: Tile,
    ): Boolean = outside(at, door)

    fun refuses(
        at: Tile,
        door: Tile,
        currentLevel: Int,
    ): Boolean = isOutside(at, door) && currentLevel < level

    val refusal: String get() = "You need a $skillName level of $level to enter the $guild."

    companion object {
        val IDS: Map<Int, GuildDoors> = values().flatMap { g -> g.doors.values.toSet().map { it to g } }.toMap()

        /**
         * Warriors' Guild (OSRS Wiki): Attack and Strength together 130, or 99 in one of them; "temporary boosts cannot be used", so a drained level does
         * not lock anybody out either.
         */
        fun warriors(player: Player): Boolean = warriors(player.skills.getMaxLevel(Skills.ATTACK), player.skills.getMaxLevel(Skills.STRENGTH))

        fun warriors(
            attack: Int,
            strength: Int,
        ): Boolean = attack + strength >= 130 || attack >= 99 || strength >= 99
    }
}
