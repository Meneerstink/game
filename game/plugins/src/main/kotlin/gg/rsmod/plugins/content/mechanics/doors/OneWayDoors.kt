package gg.rsmod.plugins.content.mechanics.doors

import gg.rsmod.game.model.Tile

/**
 * Doors that only open from one side.
 *
 * QUESTS-VOLLEDIG/34: the Black Knights' Fortress front door (Large door 73/74 on 3007,3515-3516) opens from inside only, the
 * guard's sturdy door is the way in (RuneScape Wiki, Black Knights' Fortress (historical); line from 2009scape BKFortressPlugin).
 * The other doors with these ids are ordinary ones.
 */
object OneWayDoors {
    private val FORTRESS_DOOR = setOf(73, 74)

    /** The line the player gets when he may not open door [id] on [door] from where he stands; null when it opens. */
    fun refusal(
        id: Int,
        door: Tile,
        player: Tile,
    ): String? {
        val fortress = id in FORTRESS_DOOR && door.height == 0 && door.x in 3007..3008 && door.z in 3515..3516
        return if (fortress && player.x <= 3007) "You can't open this door." else null
    }
}
