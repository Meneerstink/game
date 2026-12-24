package gg.rsmod.plugins.content.npcs.musicians

import gg.rsmod.game.fs.def.EnumDef
import gg.rsmod.game.message.impl.MidiSongMessage
import gg.rsmod.game.model.AvTrace
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.getVarp
import gg.rsmod.plugins.api.ext.playSong
import gg.rsmod.plugins.content.mechanics.music.RegionMusicService

/**
 * SPELER-20261224-13 (owner: "listen to ghostly piper doet niks"): Listen-to sat the player down in silence. A musician plays his
 * own tune while you rest and the music of the place returns when you get up - donor Darkan RestMusician.java (player.musicTrack
 * per musician, nextAmbientSong on stop). The ids are the 667 cache's own rest tracks (index 6: rest_bagpipes 656, rest_violin
 * 657, rest_lute 661, rest_lyre 662, rest_drunken 664, rest_drum 665). Musicians the donor does not list follow donor Void's
 * musicians.npcs.toml grouping (the Sophanem ones with the desert flute, the drummers with the goblin drum, Fenkenstrain's with
 * the lute); Bill Blakey, Boris Barrington and Bard Roberts have no sourced track and stay silent.
 */
object MusicianSongs {
    const val BAGPIPES = 656
    const val VIOLIN = 657
    const val ELVEN = 659
    const val DOUBLE_FLUTE = 660
    const val LUTE = 661
    const val LYRE = 662
    const val DRUNKEN = 664
    const val DRUM = 665

    val SONGS: Map<Int, Int> =
        listOf(
            LUTE to listOf(5439, 8705, Npcs.MUSICIAN_LUMBRIDGE, 8702, 8703, 5442, 30, 3463, 8721),
            VIOLIN to listOf(8698, 8706, 8704, 8699, 8701, 8700),
            DOUBLE_FLUTE to listOf(8709, 8708, 8707, 8710, 8711),
            DRUNKEN to listOf(Npcs.DRUNKEN_MUSICIAN),
            ELVEN to listOf(Npcs.ELF_MUSICIAN),
            DRUM to listOf(Npcs.GOBLIN_MUSICIAN, Npcs.DRUMMER, Npcs.DRUMMER_8720),
            LYRE to listOf(8716, 8717, 8718),
            BAGPIPES to listOf(Npcs.GHOSTLY_PIPER),
        ).flatMap { (song, npcs) -> npcs.map { it to song } }.toMap()

    /** The tune the player is resting to; absent when he is not listening to a musician. */
    val LISTENING = AttributeKey<Int>()

    /** Varp 173 while resting at a musician (Resting.rest). */
    const val RESTING_AT_MUSICIAN = 4

    fun start(
        player: Player,
        song: Int,
    ) {
        player.attr[LISTENING] = song
        send(player, song)
    }

    /** The tune ended: plays it again while the player still sits there. False = not listening (any more). */
    fun replay(player: Player): Boolean {
        val song = player.attr[LISTENING] ?: return false
        if (player.getVarp(Varps.RUN_STATE) != RESTING_AT_MUSICIAN) {
            player.attr.remove(LISTENING)
            return false
        }
        send(player, song)
        return true
    }

    /** The player got up: back to the song that played before, else the music of this place. */
    fun stop(player: Player) {
        if (player.attr[LISTENING] == null) return
        player.attr.remove(LISTENING)
        val defs = player.world.definitions
        val ids = defs.get(EnumDef::class.java, TRACK_IDS)
        val previous = player.getVarbit(Varbits.CURRENT_SONG_INDEX)
        val index =
            if (ids.values.containsKey(previous)) {
                previous
            } else {
                player.world.getService(RegionMusicService::class.java)?.tracksAt(player).orEmpty().randomOrNull()?.index ?: return
            }
        player.playSong(ids.getInt(index), defs.get(EnumDef::class.java, TRACK_NAMES).getString(index))
    }

    // The tune is not a music-player track: the "Playing" line and the current-song varbit keep the song it interrupted.
    private fun send(
        player: Player,
        song: Int,
    ) {
        AvTrace.log { "song player=${player.username} id=$song musician at=${player.tile.x},${player.tile.z}" }
        player.write(MidiSongMessage(10, song, 255))
    }

    private const val TRACK_IDS = 1351
    private const val TRACK_NAMES = 1345
}
