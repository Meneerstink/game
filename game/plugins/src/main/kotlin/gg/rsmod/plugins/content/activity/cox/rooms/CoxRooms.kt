package gg.rsmod.plugins.content.activity.cox.rooms

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.content.activity.cox.CoxLaidRoom
import gg.rsmod.plugins.content.activity.cox.CoxRaid
import gg.rsmod.plugins.content.activity.cox.CoxRoom as RoomType
import java.util.concurrent.ConcurrentHashMap

/**
 * The rooms of every running raid (kept outside CoxRaid so the raid class stays patchable - skill rsps-raid-import 'veld toevoegen').
 * The tsps donor loads a room's contents when the raid begins ('The raid has started: spawn what the room holds'); rooms without an
 * encounter class (start/end/farming for now) get nothing.
 */
object CoxRooms {
    private val byRaid = ConcurrentHashMap<Long, List<CoxRoom>>()
    /** Which room owns an npc (attack rules, test commands). */
    val owner = ConcurrentHashMap<Npc, CoxRoom>()

    private val factories: Map<RoomType, (CoxRaid, Int, CoxLaidRoom) -> CoxRoom> = mapOf(
        RoomType.DARK_ALTAR_ROOM to ::MysticsRoom,
        RoomType.LIZARDMEN_SHAMAN to ::ShamansRoom,
        RoomType.SMALL_SCAVENGER_RUNT to ::ScavengersRoom,
        RoomType.LARGE_SCAVENGER_BEAST to ::ScavengersRoom,
        RoomType.GUARDIANS to ::GuardiansRoom,
        RoomType.TEKTON to ::TektonRoom,
        RoomType.VANGUARD to ::VanguardsRoom,
        RoomType.VASA_NISTIRIO to ::VasaRoom,
        RoomType.MUTTADILES to ::MuttadilesRoom,
        RoomType.VESPULA to ::VespulaRoom,
        RoomType.ICE_DEMON to ::IceDemonRoom,
        RoomType.DEATHLY_ROOM to ::TightropeRoom,
        RoomType.CRAB_PUZZLE to ::CrabsRoom,
        RoomType.CREATURE_KEEPER to ::ThievingRoom,
        RoomType.RESOURCES_A to ::ResourcesRoom,
        RoomType.RESOURCES_B to ::ResourcesRoom,
    )

    fun rooms(raid: CoxRaid): List<CoxRoom> = byRaid[raid.id] ?: emptyList()

    fun load(raid: CoxRaid) {
        if (byRaid.containsKey(raid.id)) return
        val rooms = raid.layout.floors.flatMapIndexed { f, floor -> floor.mapNotNull { laid -> factories[laid.room]?.invoke(raid, f, laid) } } +
            OlmRoom(raid, raid.layout.floors.last().last())
        byRaid[raid.id] = rooms
        rooms.forEach { room ->
            runCatching { room.load() }.onFailure { CoxRaidLog.logger.error(it) { "CoX room ${room.laid.room} load in raid ${raid.id}" } }
        }
    }

    fun tick(raid: CoxRaid) {
        rooms(raid).forEach { room ->
            runCatching { room.cycle() }.onFailure {
                CoxRaidLog.logger.error(it) { "CoX room ${room.laid.room} tick in raid ${raid.id} - room closed" }
                room.close()
            }
        }
    }

    fun unload(raid: CoxRaid) {
        byRaid.remove(raid.id)?.forEach { it.close() }
    }

    /**
     * RAID-REWARDS-OPTIES/06+15: the raid-wide line when a mini-boss dies (OSRS Wiki 'Chambers of Xeric': "Whenever a mini-boss is
     * killed, a broadcast will go out to player as to who obtained its drops"). Text and colour taken over from Zenyte
     * import-source/donors/github-2811/kurdowns_RSPS-NEAR-REALITY/near-reality-server-main/core/src/main/java/com/zenyte/game/content/
     * chambersofxeric/npc/RaidNPC.java:101-102 (announce), SmallMuttadile.java:169, LargeMuttadile.java:283, Raid.java:327-330
     * (sendGlobalMessage = every raider, Colour.RS_PINK "FC02E7").
     */
    fun suppliesMessage(bossName: String, killerName: String): String =
        "<col=fc02e7>As the $bossName is slain, supplies are dropped for $killerName.</col>"

    /** Prayer blocks (Vasa's special, the Olm's Lightning): username -> (until cycle, refusal line). Read by ActivityRestrictions PRAYER. */
    private val prayerBlocks = ConcurrentHashMap<String, Pair<Int, String>>()

    fun blockPrayers(p: gg.rsmod.game.model.entity.Player, untilCycle: Int, message: String?) {
        if (message == null || untilCycle <= p.world.currentCycle) prayerBlocks.remove(p.username.lowercase())
        else prayerBlocks[p.username.lowercase()] = untilCycle to message
    }

    fun prayerRefusal(p: gg.rsmod.game.model.entity.Player): String? {
        val (until, msg) = prayerBlocks[p.username.lowercase()] ?: return null
        if (p.world.currentCycle >= until) { prayerBlocks.remove(p.username.lowercase()); return null }
        return msg
    }

    /** A room refusing [p] the passage at [passage] (its exit crystal, the Thieving scavenger ...): the line to show, or null. */
    fun passRefusal(raid: CoxRaid, p: gg.rsmod.game.model.entity.Player, passage: gg.rsmod.game.model.Tile): String? =
        rooms(raid).firstNotNullOfOrNull { r -> if (r.closed || r.completed) null else r.passRefusal(p, passage) }

    fun olm(raid: CoxRaid): OlmRoom? = rooms(raid).filterIsInstance<OlmRoom>().firstOrNull()

    /** The room [npc] belongs to. */
    fun of(npc: Npc): CoxRoom? = owner[npc]

    /** Local ids of every npc a room drives itself (the generic auto-retaliate loop is switched off for them). */
    val DRIVEN_OSRS: List<Int> = listOf(7587, 7588, 7589, 7590, 7591, 7592, 7593, 7594, 7550, 7551, 7552, 7553, 7554, 7555, 7556, 7557, 7558, 7602, 7603, 7576, 7577, 7578, 7579, 7580, 7581, 7582, 7583, 7559, 7560, 7584, 7585, 7586, 7530, 7531, 7532, 7533, 7534, 7535, 7536, 7537, 7538, 7539, 7561, 7562, 7563, 7564, 7565, 7566, 7567, 7568, 7525, 7526, 7527, 7528, 7529, 7540, 7541, 7542, 7543, 7544, 7545, 7548, 7549, 7569, 7570, 7571, 7572, 7573, 7574, 7575, 7604, 7605, 7606)

}

object CoxRaidLog : mu.KLogging()
