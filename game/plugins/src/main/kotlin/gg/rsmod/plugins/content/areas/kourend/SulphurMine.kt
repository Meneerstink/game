package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.skills.slayer.SlayerEquipment

/** Numbers and places of the sulphur mine; the rules stand in sulphur_mine.plugin.kts. */
object SulphurMine {
    /** OSRS 28498. */
    const val ROCK = 69905

    /** OSRS 7070, npc batch 'kourend-veos'. */
    const val CLOUD = KourendNpcs.GAS_CLOUD
    const val REGION = 5692
    const val CHOKE = "You'll choke on the fumes if you try to mine without protection."

    /** ADAPTED: the donor map data has the first tile; the Wiki shows more clouds without their tiles, so three others start at the deposits. */
    val CLOUDS = listOf(Tile(1440, 3868), Tile(1427, 3871), Tile(1435, 3867), Tile(1445, 3870))

    fun masked(player: Player): Boolean = SlayerEquipment.headProtection(player, "face mask") || SlayerEquipment.headProtection(player, "gas mask")

    fun near(tile: Tile): Boolean = tile.height == 0 && tile.x in 1408..1462 && tile.z in 3850..3890

    fun touches(cloud: Tile, player: Tile): Boolean = cloud.height == player.height && kotlin.math.abs(cloud.x - player.x) <= 1 && kotlin.math.abs(cloud.z - player.z) <= 1
}
