package gg.rsmod.plugins.content.mechanics.music

import kotlin.test.Test
import kotlin.test.assertEquals

/** SPELER-20270102-22: shuffle without a playlist plays what the player has unlocked. */
class PlaylistShuffleTests {
    private fun track(index: Int, varp: Int, bit: Int) = RegionMusicService.MusicTrack("t$index", index, emptyList(), varp, bit)

    private val tracks = listOf(track(0, 20, 0), track(1, 20, 1), track(31, 20, 31), track(900, -1, 4))

    @Test
    fun `only unlocked tracks with an unlock varp count`() {
        assertEquals(listOf(1, 31), Playlist.unlocked(tracks) { (1 shl 1) or (1 shl 31) })
        assertEquals(emptyList(), Playlist.unlocked(tracks) { 0 })
    }

    @Test
    fun `another song than the one that just played, unless it is the only one`() {
        assertEquals(31, Playlist.pickOther(listOf(1, 31), playing = 1) { 0 })
        assertEquals(1, Playlist.pickOther(listOf(1), playing = 1) { 0 })
        assertEquals(null, Playlist.pickOther(emptyList(), playing = 1) { 0 })
    }
}
