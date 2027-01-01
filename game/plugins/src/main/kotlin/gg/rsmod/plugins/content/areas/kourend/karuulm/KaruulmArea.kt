package gg.rsmod.plugins.content.areas.kourend.karuulm

import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.zoneTile
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.content.items.osrs.OsrsBootsCapes
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import gg.rsmod.plugins.content.skills.slayer.getSlayerAssignment

/**
 * The Karuulm Slayer Dungeon (OSRS Wiki 'Karuulm Slayer Dungeon'; polygons: Zenyte KaruulmSlayerDungeon, -Lobby, *TaskOnlyArea).
 * Beyond the entrance chamber the floor burns for 4 every tick without boots of stone / brimstone or granite boots. In the lower
 * wyrm, drake and hydra halls the monster can only be fought on a matching Slayer task.
 */
object KaruulmArea {
    const val HEAT_DAMAGE = 4
    val HEAT = gg.rsmod.game.model.timer.TimerKey()

    /** Says where the damage comes from: without it a player who teleports in thinks something invisible attacks him (owner 24-12). */
    const val HEAT_LINE = "The scorching floor burns your feet! You need boots of stone, boots of brimstone or granite boots here."
    const val HEAT_LINE_CYCLES = 25
    private val HEAT_LINE_AT = gg.rsmod.game.model.attr.AttributeKey<Int>()

    /** True on the first burn and then once every [HEAT_LINE_CYCLES] while he keeps burning. */
    fun heatLineDue(player: Player, cycle: Int): Boolean {
        val last = player.attr[HEAT_LINE_AT]
        if (last != null && cycle - last in 0 until HEAT_LINE_CYCLES) return false
        player.attr[HEAT_LINE_AT] = cycle
        return true
    }

    /** Map squares of the dungeon (the 5021 / 5278 border squares are only scenery). */
    val REGIONS = intArrayOf(5022, 5023, 5279, 5280, 5535, 5536)

    private fun area(vararg xz: Int) = SimplePolygonArea(Array(xz.size / 2) { Tile(xz[it * 2], xz[it * 2 + 1]) })

    private val DUNGEON = area(1408, 10304, 1408, 10240, 1373, 10240, 1374, 10176, 1344, 10176, 1344, 10112, 1216, 10112, 1216, 10304)
    private val LOBBY = area(
        1303, 10211, 1303, 10201, 1307, 10201, 1307, 10197, 1311, 10197, 1311, 10187, 1313, 10187, 1313, 10197, 1317, 10197,
        1317, 10201, 1321, 10201, 1321, 10211, 1317, 10211, 1317, 10215, 1307, 10215, 1307, 10211,
    )
    private val WYRM_TASK = area(
        1251, 10163, 1251, 10157, 1255, 10157, 1255, 10147, 1259, 10147, 1259, 10151, 1271, 10151, 1271, 10157, 1277, 10157,
        1277, 10163, 1273, 10163, 1273, 10171, 1269, 10171, 1269, 10163,
    )
    private val DRAKE_TASK = area(
        1337, 10241, 1337, 10237, 1340, 10237, 1340, 10230, 1341, 10230, 1341, 10229, 1344, 10229, 1344, 10226, 1345, 10226,
        1345, 10225, 1349, 10225, 1349, 10226, 1350, 10226, 1350, 10229, 1353, 10229, 1353, 10230, 1354, 10230, 1354, 10237,
        1361, 10237, 1361, 10238, 1362, 10238, 1362, 10246, 1361, 10246, 1361, 10247, 1350, 10247, 1350, 10252, 1349, 10252,
        1349, 10253, 1345, 10253, 1345, 10252, 1344, 10252, 1344, 10249, 1341, 10249, 1341, 10248, 1340, 10248, 1340, 10241,
    )
    private val HYDRA_TASK = area(
        1307, 10257, 1311, 10257, 1311, 10259, 1315, 10259, 1315, 10265, 1323, 10265, 1323, 10261, 1327, 10261, 1327, 10259,
        1331, 10259, 1331, 10265, 1333, 10265, 1333, 10271, 1327, 10271, 1327, 10273, 1323, 10273, 1323, 10269, 1317, 10269,
        1317, 10275, 1313, 10275, 1313, 10277, 1309, 10277, 1309, 10271, 1301, 10271, 1301, 10267, 1303, 10267, 1303, 10259,
        1307, 10259,
    )

    /** The dungeon tile [player] stands on; in his copy of the Alchemical Hydra's room the tile it was copied from. */
    fun tileOf(player: Player): Tile = AlchemicalHydra.session(player)?.takeIf { it.inside() }?.source(player.tile) ?: player.zoneTile()

    fun inDungeon(tile: Tile): Boolean = DUNGEON.containsTile(tile)

    /** The entrance chamber: only its ground floor is cool. */
    fun inLobby(tile: Tile): Boolean = tile.height == 0 && LOBBY.containsTile(tile)

    fun isHot(tile: Tile): Boolean = inDungeon(tile) && !inLobby(tile)

    fun heatProof(player: Player): Boolean =
        player.hasEquipped(EquipmentType.BOOTS, OsrsBootsCapes.BOOTS_OF_STONE, OsrsBootsCapes.BOOTS_OF_BRIMSTONE, OsrsBootsCapes.GRANITE_BOOTS)

    /** The task a fight with [npcId] on [tile] needs, or null where anyone may fight. */
    fun requiredTask(npcId: Int, tile: Tile): SlayerAssignment? =
        when {
            npcId == KaruulmIds.WYRM && tile.height == 0 && WYRM_TASK.containsTile(tile) -> SlayerAssignment.WYRMS
            npcId == KaruulmIds.DRAKE && tile.height == 1 && DRAKE_TASK.containsTile(tile) -> SlayerAssignment.DRAKES
            npcId == KaruulmIds.HYDRA && tile.height == 0 && HYDRA_TASK.containsTile(tile) -> SlayerAssignment.HYDRAS
            else -> null
        }

    /** The line that refuses the fight, null when it is allowed. Judged on the monster's spawn, so luring it out does not help. */
    fun refusal(player: Player, npc: Npc): String? {
        AlchemicalHydra.refusal(player, npc)?.let { return it }
        val task = requiredTask(npc.id, npc.spawnTile) ?: return null
        if (gg.rsmod.plugins.content.skills.slayer.SlayerFreePass.has(player)) return null
        if (player.getSlayerAssignment() == task && SlayerTaskTable.matches(player, npc)) return null
        val name = task.identifier.lowercase()
        return "You can only kill $name in this area if you're assigned to kill them."
    }

    /** On a Slayer task that covers [npcId]: the uniques are five times as common (OSRS Wiki, Wyrm / Drake / Hydra). */
    fun onTask(player: Player, task: SlayerAssignment): Boolean =
        (player.attr[gg.rsmod.game.model.attr.SLAYER_AMOUNT] ?: 0) > 0 && player.getSlayerAssignment() == task
}
