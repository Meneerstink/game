package gg.rsmod.plugins.content.areas.edgeville.player_safety

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items

/**
 * Stronghold of Player Safety (rev 667): the training centre south of Edgeville, the jail under it and the old jail full of cockroaches behind the
 * poster. Donor Void-634 (`area/misthalin/edgeville/stronghold_of_player_safety`, BSD-3); the student and professor lines are its 2011 text. The
 * stairs, the rope and the way back from the cells run on `data/cfg/object-teleports`, the cockroaches on `data/cfg/npcs`.
 */
object PlayerSafety {
    /** Persisted flags. */
    val GUARD_TALKED = AttributeKey<Boolean>("player_safety_guard_talked")
    val ROPE_CLIMBED = AttributeKey<Boolean>("player_safety_rope_climbed")

    /** The chest is open for this player (loc 29734), the lever is down (29736), the poster hides a tunnel (29735). */
    const val CHEST_VARBIT = 4499
    const val LEVER_VARBIT = 4500
    const val POSTER_VARBIT = 6278

    const val EXAM_DOOR = 29732
    const val EXAM_DOOR_OPENED = 29733
    val EXAM_DOOR_TILE = Tile(3086, 3457)

    val JAIL = Tile(3082, 4229)
    val OLD_JAIL = Tile(3140, 4230, 2)
    val CREVICE = Tile(3157, 4279, 3)

    const val COINS = 10_000
    val CHEST_ITEMS = listOf(Items.SAFETY_GLOVES, 12627, 12628)

    /** The four jail doors the lever unlocks: where each one leads. */
    val JAIL_DOORS =
        mapOf(
            Tile(3178, 4266, 0) to Tile(3177, 4269, 2),
            Tile(3178, 4269, 2) to Tile(3177, 4266, 0),
            Tile(3142, 4270, 0) to Tile(3142, 4272, 1),
            Tile(3141, 4272, 1) to Tile(3143, 4270, 0),
        )

    /** The plaques on the cell doors: door loc to the window with the prisoner's crime. */
    val PLAQUES = mapOf(29595 to 701, 29596 to 703, 29597 to 711, 29598 to 695, 29599 to 702, 29600 to 706, 29601 to 698)

    /** From inside the centre the exam door always opens; from the street only after the guard in the jail explained everything. */
    fun mayOpenExamDoor(player: Player): Boolean = player.tile.x < EXAM_DOOR_TILE.x || player.attr[GUARD_TALKED] == true

    fun hasGloves(player: Player): Boolean =
        player.inventory.contains(Items.SAFETY_GLOVES) || player.equipment.contains(Items.SAFETY_GLOVES) || player.bank.contains(Items.SAFETY_GLOVES)

    /** What the first opening of the chest needs: coins may join a stack. */
    fun roomForChest(player: Player): Boolean {
        val copy = gg.rsmod.game.model.container.ItemContainer(player.inventory)
        return (listOf(Items.COINS_995 to COINS) + CHEST_ITEMS.map { it to 1 }).all { (item, amount) -> copy.add(item, amount, assureFullInsertion = true).hasSucceeded() }
    }
}
