package gg.rsmod.plugins.content.mechanics.music

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import gg.rsmod.game.Server
import gg.rsmod.game.fs.def.EnumDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.service.Service
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.playSong
import gg.rsmod.plugins.api.ext.unlockSong
import gg.rsmod.plugins.content.areas.poh.PlayerHouse
import gg.rsmod.plugins.content.areas.watson.MimicEncounter
import gg.rsmod.util.ServerProperties
import it.unimi.dsi.fastutil.objects.ObjectArrayList
import mu.KLogging
import java.io.File
import java.io.FileNotFoundException

class RegionMusicService : Service {
    private val houseTrackIndex = 385

    fun playHouseMusic(player: Player) {
        player.unlockSong(houseTrackIndex)
        // The player's own playlist or shuffle plays on in the house too; an empty playlist decides nothing (Playlist).
        if (player.getVarbit(Varbits.TOGGLE_PLAYLIST_SHUFFLE) == 1) return
        if (Playlist.active(player.getVarbit(Varbits.TOGGLE_PLAYLIST) == 1, (7081..7092).map { player.getVarbit(it) })) return
        val group = player.world.definitions.get(EnumDef::class.java, 1351).getInt(houseTrackIndex)
        val name = player.world.definitions.get(EnumDef::class.java, 1345).getString(houseTrackIndex)
        player.playSong(group, name)
    }

    val musicTrackList = ObjectArrayList<MusicTrack>()
    val musicTrackVarps =
        arrayOf(
            Varps.MUSIC_TRACKS_1,
            Varps.MUSIC_TRACKS_2,
            Varps.MUSIC_TRACKS_3,
            Varps.MUSIC_TRACKS_4,
            Varps.MUSIC_TRACKS_5,
            Varps.MUSIC_TRACKS_6,
            Varps.MUSIC_TRACKS_7,
            Varps.MUSIC_TRACKS_8,
            Varps.MUSIC_TRACKS_9,
            Varps.MUSIC_TRACKS_10,
            Varps.MUSIC_TRACKS_11,
            Varps.MUSIC_TRACKS_12,
            Varps.MUSIC_TRACKS_13,
            Varps.MUSIC_TRACKS_14,
            Varps.MUSIC_TRACKS_15,
            Varps.MUSIC_TRACKS_16,
            Varps.MUSIC_TRACKS_17,
            Varps.MUSIC_TRACKS_18,
            Varps.MUSIC_TRACKS_19,
            Varps.MUSIC_TRACKS_20,
            Varps.MUSIC_TRACKS_21,
            Varps.MUSIC_TRACKS_22,
            Varps.MUSIC_TRACKS_23,
            Varps.MUSIC_TRACKS_24,
            Varps.MUSIC_TRACKS_25,
            Varps.MUSIC_TRACKS_26,
            Varps.MUSIC_TRACKS_27,
            -1, // Adding -1 here because songs 864 - 895 are unused
            Varps.MUSIC_TRACKS_28,
            Varps.MUSIC_TRACKS_29,
            Varps.MUSIC_TRACKS_30,
            Varps.MUSIC_TRACKS_31,
        )

    data class MusicTrack(
        val name: String,
        val index: Int,
        val areas: List<MusicTrackArea>,
        val varp: Int,
        val bitNum: Int,
    )

    data class MusicTrackArea(
        val region: Int = -1,
        val x: List<Int> = emptyList(),
        val y: List<Int> = emptyList(),
        val plane: Int = 0,
    )

    /** Resolve copied rooms for every automatic play, including on_song_end (ToA has twelve source squares). */
    fun tracksAt(player: Player): List<MusicTrack> {
        // A house combines room templates from different source squares and styles.
        if (PlayerHouse.isInHouse(player)) return musicTrackList.filter { it.index == houseTrackIndex }
        val tile = player.world.instanceAllocator.getMap(player.tile)?.sourceTile(player.tile) ?: player.tile
        return musicTrackList.filter { track -> (track.name != "box_of_delights" || MimicEncounter.inArena(player)) && track.areas.any { area ->
            area.region == tile.regionId || (area.x.isNotEmpty() &&
                gg.rsmod.game.model.SimplePolygonArea((area.x zip area.y).map { (x, z) -> gg.rsmod.game.model.Tile(x, z) }.toTypedArray()).containsTile(tile))
        } }
    }

    /**
     * The tracks OSRS shuffles between in [region], empty where one track belongs to the square. OSRS Wiki "Way of the Wyrm": "Inside the
     * dungeon, the music player will also shuffle between playing Ful to the Brim and Kanon of Kahlith."
     */
    fun shuffleOf(region: Int): List<MusicTrack> =
        if (region !in SHUFFLED) emptyList() else musicTrackList.filter { track -> track.areas.any { it.region == region } }

    override fun init(
        server: Server,
        world: World,
        serviceProperties: ServerProperties,
    ) {
        val files = File("./data/cfg/music/music_by_region.yaml")
        if (!files.exists()) {
            throw FileNotFoundException("Path does not exist $files.")
        }
        files.bufferedReader().use { reader ->
            val rawMusic = ObjectMapper(YAMLFactory()).readValue(reader, Map::class.java)
            rawMusic.forEach { (key, value) ->
                val index = (value as Map<*, *>).getOrDefault("index", -1) as Int
                // N462: OSRS tracks imported above index 1023 have no 667 unlock varp (the table ends at MUSIC_TRACKS_31); they play
                // through their enum entries, the unlock is skipped (-1, see unlockSong).
                val varp = musicTrackVarps.getOrElse(index.floorDiv(32)) { -1 }
                val bitNum = index - index.floorDiv(32) * 32
                val areas =
                    when (val areasValue = value["areas"]) {
                        is List<*> -> {
                            areasValue.mapNotNull { area ->
                                when (area) {
                                    is Int -> MusicTrackArea(region = area.toInt())
                                    is Map<*, *> -> {
                                        val region = area["region"] as? Int ?: -1
                                        val x = area["x"] as? List<*> ?: emptyList<Int>()
                                        val y = area["y"] as? List<*> ?: emptyList<Int>()
                                        val plane = area["plane"] as? Int ?: 0
                                        MusicTrackArea(
                                            region = region,
                                            x = x.filterIsInstance<Int>(),
                                            y = y.filterIsInstance<Int>(),
                                            plane = plane,
                                        )
                                    }
                                    else -> null
                                }
                            }
                        }
                        else -> emptyList()
                    }
                val track = MusicTrack(name = key as String, index = index, areas = areas, varp = varp, bitNum = bitNum)
                musicTrackList.add(track)
            }
        }
        // Adding tracks that aren't present in the music file but are in the cache
        world.definitions
            .get(
                EnumDef::class.java,
                1345,
            ).values
            .filter { it.key !in musicTrackList.map { it.index } }
            .forEach {
                val varp = musicTrackVarps.getOrElse(it.key.floorDiv(32)) { -1 }
                val bitNum = it.key - it.key.floorDiv(32) * 32
                val track =
                    MusicTrack(
                        name = it.value as String,
                        index = it.key,
                        areas = listOf(),
                        varp = varp,
                        bitNum = bitNum,
                    )
                musicTrackList.add(track)
            }
    }

    override fun postLoad(
        server: Server,
        world: World,
    ) {
    }

    override fun bindNet(
        server: Server,
        world: World,
    ) {
    }

    override fun terminate(
        server: Server,
        world: World,
    ) {
    }

    companion object : KLogging() {
        /** The Karuulm Slayer Dungeon. */
        val SHUFFLED = setOf(5022, 5023, 5278, 5279, 5280)
    }
}
