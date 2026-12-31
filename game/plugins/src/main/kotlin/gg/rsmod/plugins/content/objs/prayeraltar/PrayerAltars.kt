package gg.rsmod.plugins.content.objs.prayeraltar

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.prayer.Prayers

/**
 * OSRS Wiki "Prayer", Recharging points: two altars restore above the maximum - the altar of the Edgeville Monastery ("+2 bonus over the
 * player's max Prayer") and the Altar of nature in the Nature Grotto ("restores prayer points, and gives 2 extra points"). The God Wars
 * altars have their own rule (GodWars.altarBonus).
 */
object PrayerAltars {
    const val ALTAR_OF_NATURE = 3521
    private const val EDGEVILLE_MONASTERY_REGION = 12086

    fun bonus(
        altar: Int,
        tile: Tile,
    ): Int = if (altar == ALTAR_OF_NATURE || tile.regionId == EDGEVILLE_MONASTERY_REGION && tile.height == 1) 2 else 0

    fun recharge(
        player: Player,
        altar: Int,
        tile: Tile,
    ) {
        Prayers.rechargePrayerPoints(player)
        val bonus = bonus(altar, tile)
        if (bonus > 0) player.alterPrayerPoints(value = bonus, capValue = bonus)
    }
}
