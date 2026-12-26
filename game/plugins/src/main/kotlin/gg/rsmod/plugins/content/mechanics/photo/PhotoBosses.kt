package gg.rsmod.plugins.content.mechanics.photo

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.activity.cox.CoxMap
import gg.rsmod.plugins.content.activity.cox.CoxRaids
import gg.rsmod.plugins.content.activity.cox.rooms.CoxRooms
import gg.rsmod.plugins.content.activity.toa.ToaLobby
import gg.rsmod.plugins.content.activity.toa.ToaMap
import gg.rsmod.plugins.content.activity.toa.ToaPath
import gg.rsmod.plugins.content.activity.toa.ToaRaid

/**
 * FOTOTOOL2-1812 (owner 18-12: 'knop in de fototool om mijzelf, met vinkje bring all bots, te teleporteren naar elke boss op onze
 * server: elke godwars boss room, corporeal beast, kalphite queen, toa en cox'). Open-world rooms: a tile a few steps from the
 * boss's own spawn (spawns_*.plugin.kts). Raids: the director's own test raid (as ::coxstart / ::toatest), then the boss room.
 * The key list is what the client's Photo Studio sends (`hud photo boss <key> [bring]`).
 */
object PhotoBosses {
    class Boss(val key: String, val label: String, val tile: Tile?)

    val ALL = listOf(
        Boss("bandos", "GWD: General Graardor", Tile(2868, 5358, 2)),
        Boss("armadyl", "GWD: Kree'arra", Tile(2832, 5297, 2)),
        Boss("saradomin", "GWD: Commander Zilyana", Tile(2899, 5260, 0)),
        Boss("zamorak", "GWD: K'ril Tsutsaroth", Tile(2920, 5328, 2)),
        Boss("nex", "GWD: Nex", Tile(2914, 5202, 0)),
        Boss("corp", "Corporeal Beast", Tile(2978, 4383, 2)),
        Boss("kq", "Kalphite Queen", Tile(3484, 9496, 0)),
        Boss("kbd", "King Black Dragon", Tile(2270, 4695, 0)),
        Boss("mole", "Giant Mole", Tile(1760, 5180, 0)),
        Boss("dks", "Dagannoth Kings", Tile(2918, 4441, 0)),
        Boss("chaosele", "Chaos Elemental", Tile(3260, 3918, 0)),
        Boss("olm", "CoX: Great Olm", null),
        Boss("wardens", "ToA: Wardens", null),
        Boss("kephri", "ToA: Kephri", null),
        Boss("akkha", "ToA: Akkha", null),
        Boss("baba", "ToA: Ba-Ba", null),
        Boss("zebak", "ToA: Zebak", null),
    )

    fun teleport(player: Player, key: String): Boolean {
        val boss = ALL.firstOrNull { it.key == key } ?: return false
        boss.tile?.let { player.teleportTo(it); player.message("Photo Studio: ${boss.label}."); return true }
        return when (key) {
            "olm" -> {
                val raid = CoxRaids.raidAt(player.tile) ?: CoxRaids.enter(player) ?: return false
                player.teleportTo(CoxRaids.nearestOpen(player.world, CoxMap.olmTile(raid.map, CoxMap.OLM_ENTRANCE_SOURCE)))
                player.message("Photo Studio: your own CoX raid, at the Great Olm.")
                true
            }
            else -> toa(player, key)
        }
    }

    /** A scene needs the boss awake: into Olm's chamber, or past Osmumten, who starts the Wardens. */
    internal fun wake(player: Player, key: String) {
        when (key) {
            "olm" -> CoxRaids.raidAt(player.tile)?.let { raid ->
                // The rooms (and the Olm) are only there once the raid has begun.
                if (!raid.started) CoxRaids.begin(player, raid)
                CoxRooms.olm(raid)?.photoStart(player)
            }
            "wardens" -> ToaLobby.of(player.world).raid(player.uid)?.readyForWardens(player)
        }
    }

    private fun toa(player: Player, key: String): Boolean {
        val lobby = ToaLobby.of(player.world)
        val raid = lobby.raid(player.uid) ?: run {
            player.moveTo(ToaMap.LOBBY)
            lobby.start(player)
        } ?: return false
        val path = when (key) {
            "kephri" -> ToaPath.SCABARAS
            "akkha" -> ToaPath.HET
            "baba" -> ToaPath.APMEKEN
            "zebak" -> ToaPath.CRONDIS
            else -> null
        }
        // SPELER-20261220-8: settle the rooms in the way first, otherwise the boss room stays shut behind its unsolved puzzle.
        raid.progress.photoOpen(path, player.world.currentCycle)
        val entered = if (path == null) raid.enterWardens(player) else raid.enterBoss(player, path)
        // A room the raid does not open yet: stand in it anyway (the room looks right for a photo, the boss may not be up).
        if (!entered) player.teleportTo(ToaMap.instance(raid.map, path?.bossEntry ?: ToaRaid.WARDENS_ENTRY))
        player.message("Photo Studio: your own ToA raid, ${ALL.first { it.key == key }.label}.")
        return true
    }
}
