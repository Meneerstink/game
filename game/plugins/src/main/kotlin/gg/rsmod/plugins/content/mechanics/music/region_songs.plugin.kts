package gg.rsmod.plugins.content.mechanics.music

import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT
import gg.rsmod.game.model.attr.LAST_SONG_END
import gg.rsmod.game.model.attr.OTHER_ITEM_SLOT_ATTR
import gg.rsmod.plugins.content.areas.poh.PlayerHouse
import gg.rsmod.plugins.content.areas.watson.MimicEncounter

/**
 * @author Alycia <https://github.com/alycii>
 * @author vl1 <https://github.com/vl1>
 * @author Ilwyd <https://github.com/ilwyd>
 */

load_service(RegionMusicService())

val REMOVE_FROM_PLAYLIST_2 = 2
val PLAY_SONG = 3
val ADD_TO_PLAYLIST = 4
val REMOVE_FROM_PLAYLIST_5 = 5

val PLAYLIST_VARBITS = 7081..7092
val PLAYLIST_ENABLED = 7078
val PLAYLIST_SHUFFLE_ENABLED = 7079

fun playlistSongs(p: gg.rsmod.game.model.entity.Player): List<Int> = Playlist.songs(PLAYLIST_VARBITS.map { p.getVarbit(it) })

fun playlistActive(p: gg.rsmod.game.model.entity.Player): Boolean =
    Playlist.active(p.getVarbit(PLAYLIST_ENABLED) == 1, PLAYLIST_VARBITS.map { p.getVarbit(it) })

on_world_init {
    world.getService(RegionMusicService::class.java)!!.let { service ->
        service.musicTrackList.forEach { music ->
            music.areas.forEach { area ->
                val id = getTrackIdFromIndex(music.index)
                val name = getTrackNameFromIndex(music.index)
                val polygonVertices = mutableListOf<Tile>()
                for (i in area.x.indices) polygonVertices.add(Tile(area.x[i], area.y[i]))
                on_enter_region(regionId = area.region) {
                    if (PlayerHouse.isInHouse(player)) return@on_enter_region
                    if (id == MimicEncounter.BOX_OF_DELIGHTS && !MimicEncounter.inArena(player)) return@on_enter_region
                    player.unlockSong(music.index)
                    if (playerChoosesMusic(player)) return@on_enter_region
                    val shuffled = service.shuffleOf(area.region)
                    if (shuffled.isNotEmpty()) {
                        // A place with a shuffle (Karuulm): the first of its tracks picks one, and a track of the same shuffle plays on.
                        if (music !== shuffled.first() || player.getVarbit(Varbits.CURRENT_SONG_INDEX) in shuffled.map { it.index }) return@on_enter_region
                        val pick = shuffled[world.random(shuffled.size - 1)]
                        player.playSong(getTrackIdFromIndex(pick.index), getTrackNameFromIndex(pick.index))
                        return@on_enter_region
                    }

                    player.playSong(id, name)
                }

                if (polygonVertices.size != 0) {
                    on_enter_simple_polygon_area(SimplePolygonArea(polygonVertices.toTypedArray())) {
                        if (PlayerHouse.isInHouse(player)) return@on_enter_simple_polygon_area
                        if (id == MimicEncounter.BOX_OF_DELIGHTS && !MimicEncounter.inArena(player)) return@on_enter_simple_polygon_area
                        player.unlockSong(music.index)
                        if (playerChoosesMusic(player)) return@on_enter_simple_polygon_area

                        player.playSong(id, name)
                    }
                }
            }
        }
    }
}

/**
 * SPELER-20270102-22 (owner: "music playlist shuffle off shuffle on lijkt niks te doen... elke keer als ik andere area bezoek start
 * geforceerd die area song"): the 667 tab has a playlist switch and a shuffle switch. Shuffle without a playlist did nothing. OSRS Wiki
 * "Music Player": Area Mode plays the songs of the current area; "Shuffle Mode, playing songs randomly", picked from what the player has
 * unlocked. So: shuffle on = random unlocked songs and no area music (with a playlist on: random from the playlist, as before).
 */
fun shuffleActive(p: gg.rsmod.game.model.entity.Player): Boolean =
    !playlistActive(p) && p.getVarbit(PLAYLIST_SHUFFLE_ENABLED) == 1 && unlockedSongs(p).isNotEmpty()

/** True when the area the player walks into does not decide what plays. */
fun playerChoosesMusic(p: gg.rsmod.game.model.entity.Player): Boolean = playlistActive(p) || shuffleActive(p)

fun unlockedSongs(p: gg.rsmod.game.model.entity.Player): List<Int> =
    Playlist.unlocked(world.getService(RegionMusicService::class.java)?.musicTrackList.orEmpty()) { p.getVarp(it) }

fun playRandomUnlocked(p: gg.rsmod.game.model.entity.Player) {
    val index = Playlist.pickOther(unlockedSongs(p), p.getVarbit(Varbits.CURRENT_SONG_INDEX)) { world.random(it - 1) } ?: return
    p.playSong(getTrackIdFromIndex(index), getTrackNameFromIndex(index))
}

fun playAreaMusic(p: gg.rsmod.game.model.entity.Player) {
    val index = world.getService(RegionMusicService::class.java)?.tracksAt(p).orEmpty().randomOrNull()?.index ?: return
    p.playSong(getTrackIdFromIndex(index), getTrackNameFromIndex(index))
}

on_button(187, 1) {
    val slot = player.getInteractingSlot()
    val trackIndex = slot / 2
    val option = player.getInteractingOption()
    val trackId = getTrackIdFromIndex(trackIndex)
    val trackName = getTrackNameFromIndex(trackIndex)

    when (option) {
        PLAY_SONG -> player.playSong(trackId, trackName)
        ADD_TO_PLAYLIST -> player.addSongToPlaylist(slot)
        REMOVE_FROM_PLAYLIST_5 -> player.removeSongFromPlaylist(slot, true)
    }
}

on_button(187, 9) {
    val trackSlot = player.getInteractingSlot()
    val option = player.getInteractingOption()
    val trackIndex = player.getVarbit(PLAYLIST_VARBITS.first + trackSlot)
    val trackId = getTrackIdFromIndex(trackIndex)
    val trackName = getTrackNameFromIndex(trackIndex)

    when (option) {
        PLAY_SONG -> player.playSong(trackId, trackName)
        REMOVE_FROM_PLAYLIST_2 -> player.removeSongFromPlaylist(trackSlot)
    }
}

on_button(187, 11) {
    player.clearPlaylist()
}

on_button(187, 10) {
    player.togglePlaylist()
    // Switched on with songs in it: the playlist starts at once. Switched off (or on while empty): back to the music of this place.
    val songs = playlistSongs(player)
    val index =
        if (playlistActive(player)) {
            songs.first()
        } else if (shuffleActive(player)) {
            playRandomUnlocked(player)
            return@on_button
        } else {
            world.getService(RegionMusicService::class.java)?.tracksAt(player).orEmpty().randomOrNull()?.index ?: return@on_button
        }
    player.playSong(getTrackIdFromIndex(index), getTrackNameFromIndex(index))
}

on_button(187, 13) {
    player.togglePlaylistShuffle()
    // With a playlist playing the switch only changes the order of what comes next; without one it changes what plays now.
    if (!playlistActive(player)) {
        if (shuffleActive(player)) playRandomUnlocked(player) else playAreaMusic(player)
    }
}

on_component_to_component_item_swap(187, 9, 187, 9) {
    val fromSlot = player.attr[INTERACTING_ITEM_SLOT]!!
    var toSlot = player.attr[OTHER_ITEM_SLOT_ATTR]!!

    // Converting the toSlot number to align with the button slots
    if (toSlot <= -16) {
        toSlot += 16
    }
    toSlot += 12

    val trackFrom = player.getVarbit(PLAYLIST_VARBITS.first + fromSlot)
    val trackTo = player.getVarbit(PLAYLIST_VARBITS.first + toSlot)

    player.setVarbit(PLAYLIST_VARBITS.first + toSlot, trackFrom)
    player.setVarbit(PLAYLIST_VARBITS.first + fromSlot, trackTo)
}

on_song_end {
    // Resting at a musician: his tune loops until the player gets up (MusicianSongs).
    if (gg.rsmod.plugins.content.npcs.musicians.MusicianSongs.replay(player)) return@on_song_end
    val finishedSongId = player.attr[LAST_SONG_END]!!
    val finishedSongIndex = getTrackIndexFromId(finishedSongId)
    // An empty playlist that is switched on decides nothing: region music keeps playing (Playlist).
    val playlistEnabled = playlistActive(player)
    val shuffleEnabled = player.getVarbit(PLAYLIST_SHUFFLE_ENABLED) == 1

    val songIndex: Int
    val playlistSongs = playlistSongs(player)

    if (playlistEnabled && shuffleEnabled) {
        // If the playlist is enabled and shuffle is enabled, play a random song from the playlist
        songIndex = playlistSongs[world.random(playlistSongs.size - 1)]
    } else if (playlistEnabled) {
        // If the playlist is enabled, but shuffle is not, play the next song in the list
        songIndex = Playlist.next(playlistSongs, finishedSongIndex)
    } else {
        // CoX floors share source templates and have no region-playlist entries. Keep their floor track playing.
        if (gg.rsmod.plugins.content.activity.cox.CoxMusic.resume(player)) return@on_song_end
        // CLUE/04: the Mimic arena is an instance too - keep Box of Delights playing while the player is inside.
        if (gg.rsmod.plugins.content.areas.watson.MimicEncounter.inArena(player)) {
            gg.rsmod.plugins.content.areas.watson.MimicEncounter.playMusic(player)
            return@on_song_end
        }
        if (shuffleActive(player)) {
            playRandomUnlocked(player)
            return@on_song_end
        }
        // If the playlist is off, find out if we're in any region / area that has any associated songs and play a
        // random one
        val songsToChoose = world.getService(RegionMusicService::class.java)?.tracksAt(player).orEmpty()

        if (songsToChoose.size == 0) return@on_song_end

        songIndex = songsToChoose[world.random(songsToChoose.size - 1)].index
    }

    val songId = getTrackIdFromIndex(songIndex)
    val songName = getTrackNameFromIndex(songIndex)
    player.playSong(songId, songName)
}

/**
 * When the player logs in we need to set the interface events for the main music tab and the playlist tab.
 * Setting is larger for the playlist tab because we need to enable dragging the playlist items.
 */
fun sendMusicTabEvents(p: gg.rsmod.game.model.entity.Player) {
    // Enabling clicking music in main tab
    p.setEvents(interfaceId = 187, component = 1, to = 2030, setting = 30)

    // Enabling clicking music in the playlist tab
    p.setEvents(interfaceId = 187, component = 9, to = 23, setting = 0x24001E)
}

on_login {
    sendMusicTabEvents(player)
}

// Owner 2026-10-11 (tab audit): 187:1 / 187:9 have no events in the cache, and a re-mounted tab loses the server's - after a
// window-mode switch no track or playlist entry could be clicked until a relog. Sent again after every mount (TabEvents).
gg.rsmod.plugins.api.ext.PaneMountHooks.register(187) { p -> sendMusicTabEvents(p) }

/**
 * When the play logs in we need to unlock all of the default songs if they haven't already been
 */
on_login {
    val defaultTracks = // Taken from https://runescape.wiki/w/List_of_music_tracks
        arrayOf(
            0,
            5,
            9,
            17,
            23,
            35,
            47,
            48,
            52,
            60,
            63,
            84,
            89,
            90,
            93,
            103,
            105,
            106,
            110,
            113,
            114,
            131,
            143,
            145,
            146,
            150,
            151,
            152,
            153,
            159,
            160,
            161,
            163,
            165,
            166,
            170,
            175,
            185,
            188,
            190,
            191,
            196,
            200,
            257,
            316,
            318,
            321,
            323,
            336,
            340,
            341,
            350,
            360,
            361,
            377,
            411,
            412,
            479,
            482,
            514,
            517,
            518,
            519,
            520,
            555,
            602,
            611,
            650,
            717,
            931,
        )

    defaultTracks.forEach {
        player.unlockSong(it, false)
    }
}

fun getTrackIdFromIndex(songIndex: Int): Int {
    return world.definitions.get(EnumDef::class.java, 1351).getInt(songIndex)
}

fun getTrackNameFromIndex(songIndex: Int): String {
    return world.definitions.get(EnumDef::class.java, 1345).getString(songIndex)
}

fun getTrackIndexFromId(songId: Int): Int {
    return world.definitions.get(EnumDef::class.java, 1351).getKeyForValue(songId)
}
