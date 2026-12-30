package gg.rsmod.plugins.content.mechanics.travel

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.getVarp
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.api.ext.setVarp
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.Seed

/**
 * The spirit tree network (Q-017), one list for every route to it: the trees themselves (spirit_tree.plugin.kts) and the Trinket of
 * fairies (trinket_of_fairies.plugin.kts). Names and tiles decoded from this 667 cache: `ConfigDefProbeTool enum 2535` (menu text) and
 * `enum 2536` (packed tile), cross-checked against the static "Spirit tree" placements. Enum indices 0-4 are the permanent stations, 5-7
 * the player-grown trees ([GROWN], SPIRIT-TREE-PATCH-3012); 8 needs an unlock counter this server does not have.
 */
object SpiritTrees {
    data class Station(
        val label: String,
        val tile: Tile,
    )

    /** A28: the OSRS menu's names ("Gnome Stronghold", "Grand Exchange"); Mobilising Armies has no OSRS tree and keeps its 667 name. */
    val STATIONS =
        listOf(
            Station("Tree Gnome Village", Tile(2542, 3169, 0)),
            Station("Gnome Stronghold", Tile(2462, 3444, 0)),
            Station("Battlefield of Khazard", Tile(2557, 3259, 0)),
            Station("Grand Exchange", Tile(3185, 3511, 0)),
            Station("Mobilising Armies", Tile(2416, 2851, 0)),
            Station("Port Sarim", Tile(3060, 3256, 0)),
            Station("Etceteria", Tile(2613, 3856, 0)),
            Station("Brimhaven", Tile(2802, 3201, 0)),
        )

    /** Stations with a tree the player grows himself (the tile is just south of the 3x3 patch). */
    private val GROWN = mapOf("Port Sarim" to Patch.PortSarimSpiritTree, "Etceteria" to Patch.EtceteriaSpiritTree, "Brimhaven" to Patch.BrimhavenSpiritTree)

    /** OSRS Wiki "Spirit sapling": a grown tree "which has not had its health checked by the player cannot be teleported to". */
    fun grown(player: Player, station: Station): Boolean {
        val patch = GROWN[station.label] ?: return true
        return patch.varbit != -1 && player.getVarbit(patch.varbit) == Seed.SpiritTree.harvest.fullLivesHarvestableVarbit
    }

    /**
     * A28: the menu lines ([ScrollMenu], OSRS "Spirit Tree Locations"): the stations, then Cancel; a station the player stands at is
     * greyed (OSRS greys what cannot be picked).
     */
    fun lines(origin: Station?, reachable: (Station) -> Boolean = { true }): List<String> =
        ScrollMenu.keyed(STATIONS.map { it.label } + "Cancel").mapIndexed { i, line ->
            if (i < STATIONS.size && (STATIONS[i] == origin || !reachable(STATIONS[i]))) ScrollMenu.GREY + line else line
        }

    private const val NEAREST_STATION_RADIUS = 30

    /**
     * The real destination menu, interface 864 ("Spirit Tree" / "Where would you like to go?"; owner 2026-10-02: interfaces, not chat
     * menus). Its list is built by the client itself (clientscript 2141 on 864:7, one row per entry of enum 2535 through script 942,
     * each row a text child with op "Teleport", slot = the enum index, script 2142); 2141 builds nothing while the varp is -1. Script 942
     * leaves out the entry whose enum-2536
     * tile equals varp [CURRENT_TREE_VARP] (the tree the player stands at) and shows 5-8 only for a grown tree (varbits 720/722/724,
     * 3959 >= 20) - never set here, matching [STATIONS].
     */
    const val INTERFACE = 864
    const val LIST = 7
    const val CURRENT_TREE_VARP = 1469
    const val BUILD_LIST_SCRIPT = 2141

    private val TYPE = gg.rsmod.game.model.attr.AttributeKey<TeleportType>()
    private val ORIGIN = gg.rsmod.game.model.attr.AttributeKey<Int>()

    /** Packed like enum 2536 (and the client's coords): plane << 28 | x << 14 | z. */
    private fun packed(tile: Tile) = (tile.height shl 28) or (tile.x shl 14) or tile.z

    /**
     * Opens the destination menu. At a tree the tree's own station is left out (client script 942 via varp 1469); from the trinket
     * (no tree) every station is offered. Spirit trees are teleports: Tele Block, the Deadman countdown and the Wilderness limit of
     * [type] apply when a row is picked ([select]).
     */
    fun open(
        player: Player,
        type: TeleportType = TeleportType.SPIRIT_TREE,
        atTree: Boolean = true,
    ) {
        // PROJECT48 Q17 ONTGR: the spirit trees (and the Trinket of fairies' tree route) open with Tree Gnome Village (OSRS Wiki).
        if (!gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Tree Gnome Village")) {
            player.message("You must complete Tree Gnome Village before you can use the spirit trees.")
            return
        }
        val origin = if (atTree) STATIONS.minByOrNull { it.tile.getDistance(player.tile) }?.takeIf { it.tile.getDistance(player.tile) <= NEAREST_STATION_RADIUS } else null
        player.attr[TYPE] = type
        player.attr[ORIGIN] = origin?.let { STATIONS.indexOf(it) } ?: -1
        ScrollMenu.open(player, "Spirit Tree Locations", lines(origin) { grown(player, it) }) { p, row -> selectRow(p, row) }
    }

    /** Line [row] of the OSRS menu was clicked: a station, or Cancel. */
    fun selectRow(
        player: Player,
        row: Int,
    ) {
        if (row == STATIONS.size) {
            ScrollMenu.close(player)
            return
        }
        if (row == player.attr[ORIGIN]) return
        val dest = STATIONS.getOrNull(row)?.takeIf { grown(player, it) } ?: return
        val type = player.attr[TYPE] ?: TeleportType.SPIRIT_TREE
        ScrollMenu.close(player)
        player.canTeleport(type) {
            gg.rsmod.plugins.content.diaries.Diaries.event(player, "spirit_tree") // DIARIES-OSRS Varrock medium 4 (the origin tree = where the player stands now)
            player.teleport(dest.tile, type)
        }
    }

    /** Row [slot] (the enum-2535 index) of the open menu was picked. */
    fun select(
        player: Player,
        slot: Int,
    ) {
        val dest = STATIONS.getOrNull(slot)?.takeIf { grown(player, it) } ?: return
        if (player.getVarp(CURRENT_TREE_VARP) == packed(dest.tile)) return
        val type = player.attr[TYPE] ?: TeleportType.SPIRIT_TREE
        player.closeInterface(INTERFACE)
        player.canTeleport(type) {
            gg.rsmod.plugins.content.diaries.Diaries.event(player, "spirit_tree") // DIARIES-OSRS Varrock medium 4 (the origin tree = where the player stands now)
            player.teleport(dest.tile, type)
        }
    }

    /** Straight to the standing evil tree; the same quest and teleport rules as every other trip. */
    fun toEvilTree(player: Player) {
        val tile = gg.rsmod.plugins.content.activity.evil_tree.EvilTree.tile ?: return
        if (!gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Tree Gnome Village")) {
            player.message("You must complete Tree Gnome Village before you can use the spirit trees.")
            return
        }
        player.canTeleport(TeleportType.SPIRIT_TREE) { player.teleport(tile.transform(-1, -2), TeleportType.SPIRIT_TREE) }
    }

    /** Kept for the callers that run inside a queue (tree options, Talk-to, the trinket). */
    @Suppress("UNUSED_PARAMETER")
    suspend fun travel(
        task: QueueTask,
        player: Player,
        type: TeleportType = TeleportType.SPIRIT_TREE,
        atTree: Boolean = true,
    ) = open(player, type, atTree)
}
