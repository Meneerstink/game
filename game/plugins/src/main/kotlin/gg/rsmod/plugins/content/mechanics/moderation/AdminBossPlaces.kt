package gg.rsmod.plugins.content.mechanics.moderation

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.activity.champions.ChampionsChallenge
import gg.rsmod.plugins.content.activity.cox.CoxLayouts
import gg.rsmod.plugins.content.activity.cox.CoxMap
import gg.rsmod.plugins.content.activity.cox.CoxRaids
import gg.rsmod.plugins.content.activity.cox.CoxRoom
import gg.rsmod.plugins.content.activity.toa.ToaLobby
import gg.rsmod.plugins.content.activity.toa.ToaPath
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter
import gg.rsmod.plugins.content.areas.kourend.kourendData
import gg.rsmod.plugins.content.areas.tzhaar.fightcaves.FightCaves
import gg.rsmod.plugins.content.mechanics.photo.PhotoBosses
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanRaidLobby
import java.io.File
import kotlin.random.Random

/**
 * Owner 1-1-2027 "alle quest bosses. alle slayermonsters ik moet overal na toe kunnen teleporteren" and "ook elke toa boss elke cox boss. en
 * elke boss die er nog niet in staat": where the Item Tool goes for a monster the world itself does not hold.
 */
object AdminBossPlaces {
    /** A name as the lists of the tool know it: without the colour some OSRS names carry. */
    internal fun plain(name: String): String = name.replace(TAG, "").trim().lowercase()

    private val TAG = Regex("<[^>]*>")

    /** The first id of the raid monsters: a "Guardian" or an "Ice demon" of the 667 game is another monster. */
    private const val FIRST_RAID_ID = 15_000

    private val COX: Map<String, CoxRoom> = mapOf(
        "tekton" to CoxRoom.TEKTON, "tekton (enraged)" to CoxRoom.TEKTON, "vasa nistirio" to CoxRoom.VASA_NISTIRIO, "vespula" to CoxRoom.VESPULA,
        "vespine soldier" to CoxRoom.VESPULA, "abyssal portal" to CoxRoom.VESPULA, "muttadile" to CoxRoom.MUTTADILES, "vanguard" to CoxRoom.VANGUARD,
        "ice demon" to CoxRoom.ICE_DEMON, "skeletal mystic" to CoxRoom.DARK_ALTAR_ROOM, "guardian" to CoxRoom.GUARDIANS,
        "deathly ranger" to CoxRoom.DEATHLY_ROOM, "deathly mage" to CoxRoom.DEATHLY_ROOM,
    )

    /** The keys of [PhotoBosses]: the rooms the Photo Studio already opens. */
    private val ROOMS: Map<String, String> = mapOf(
        "great olm" to "olm", "great olm (right claw)" to "olm", "great olm (left claw)" to "olm", "elidinis' warden" to "wardens", "tumeken's warden" to "wardens",
        "kephri" to "kephri", "akkha" to "akkha", "akkha's shadow" to "akkha", "ba-ba" to "baba", "zebak" to "zebak",
    )

    private val ARENAS = mapOf("kephri" to ToaPath.SCABARAS, "akkha" to ToaPath.HET, "baba" to ToaPath.APMEKEN, "zebak" to ToaPath.CRONDIS)

    /** A raid boss has no drop table of its own (the chest pays), so the list would leave it out. */
    fun isRaid(id: Int, name: String): Boolean = id >= FIRST_RAID_ID && plain(name).let { it in COX || it in ROOMS }

    class Place(val tile: Tile, val source: String)

    /** `data/cfg/npcs/fight-places.tsv`: quest monsters, each with the source of its place. */
    val TABLE: Map<String, Place> by lazy { load(kourendData("npcs/fight-places.tsv")) }

    internal fun load(file: File): Map<String, Place> =
        file.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.associate { line ->
            val (name, x, z, height, source) = line.split("\t")
            name to Place(Tile(x.toInt(), z.toInt(), height.toInt()), source)
        }

    /** Monsters of a fight that only starts at its own door. */
    val DOORS: Map<String, Tile> by lazy {
        listOf("tz-kih", "tz-kek", "tok-xil", "yt-mejkot", "yt-hurkot", "ket-zek").associateWith { FightCaves.OUTSIDE } +
            listOf("fumus", "umbra", "cruor", "glacies").associateWith { NexEncounter.ENTRY_TILE }
    }

    /** No place known: the empty arena under the Champions' Guild. */
    val ARENA: Tile get() = ChampionsChallenge.CHAMPION_TILE

    /** Into a raid of his own, in the room of this boss, with the raid begun. False = not a raid boss; what went wrong is told here. */
    fun toRaid(player: Player, id: Int, name: String): Boolean {
        if (!isRaid(id, name)) return false
        val key = ROOMS[plain(name)]
        val room = COX[plain(name)]
        player.attr[DeadmanRaidLobby.STAFF_VISIT] = true
        val opened = try { open(player, key, room) } finally { player.attr.remove(DeadmanRaidLobby.STAFF_VISIT) }
        if (!opened) {
            AdminItems.tell(player, "The raid of ${name.replace(TAG, "")} could not be opened: leave your raid party, or take your raid reward first.")
            return true
        }
        AdminItems.tell(player, "Teleported to ${name.replace(TAG, "")}, in a raid of your own.")
        if (key != null) player.world.queue {
            wait(WAKE_AFTER)
            if (!player.isOnline || player.isDead()) return@queue
            PhotoBosses.wake(player, key)
            // These four wait behind the crystal of their room: into the arena, and the fight starts.
            ARENAS[key]?.let { path -> ToaLobby.of(player.world).raid(player.uid)?.crystal(player, path) }
        }
        return true
    }

    private fun open(player: Player, key: String?, room: CoxRoom?): Boolean {
        // A raid that runs already may be past this room, or its leader may not open it again: a new one each time.
        if (CoxRaids.raidAt(player.tile) != null) CoxRaids.leave(player)
        val lobby = ToaLobby.of(player.world)
        if (lobby.raid(player.uid) != null) lobby.leaveRaid(player)
        return if (key != null) PhotoBosses.teleport(player, key) else room != null && cox(player, room)
    }

    /** A raid whose layout has [room]. */
    internal fun layoutWith(room: CoxRoom) =
        (1..SEEDS).firstNotNullOfOrNull { seed -> CoxLayouts.normal(Random(seed)).takeIf { layout -> layout.floors.any { floor -> floor.any { it.room == room } } } }

    private fun cox(player: Player, room: CoxRoom): Boolean {
        val raid = CoxRaids.enter(player, layoutWith(room) ?: return false) ?: return false
        if (!raid.started && !CoxRaids.begin(player, raid)) return false
        for ((floor, rooms) in raid.layout.floors.withIndex()) {
            val laid = rooms.firstOrNull { it.room == room } ?: continue
            val middle = CoxMap.roomTile(raid.map, floor, laid, Tile(laid.sourceChunkX * 8 + 16, room.chunkZ * 8 + 16))
            player.teleportTo(CoxRaids.nearestOpen(player.world, middle, 10))
            return true
        }
        return false
    }

    private const val SEEDS = 20_000
    private const val WAKE_AFTER = 4
}
