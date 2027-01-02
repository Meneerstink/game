package gg.rsmod.plugins.content.mechanics.music

/**
 * The music tab's playlist (12 slot varbits, on/off varbit 7078). SPELER-20261224-12 / -25 (owner: "er speelt nu geen muziek af,
 * bij playing staat er playing......", "muziek lijkt niet meer af te spelen random in area"): with the playlist switched on, region
 * music is skipped - also when the playlist holds nothing, which left the game silent with an empty "Playing" line (his trace:
 * regions entered with a music handler, no song sent). And the next-song step counted modulo 12 whatever the list's length, so a
 * playlist of fewer than 12 songs threw after its last song and the music stopped there.
 */
object Playlist {
    /** A cleared slot (the 15-bit varbit set to -1). */
    const val EMPTY_SLOT = 32767

    /** The track indexes in the playlist. Twelve zeroes = an account whose slots were never written, not twelve times track 0. */
    fun songs(slots: List<Int>): List<Int> = if (slots.all { it == 0 }) emptyList() else slots.filter { it != EMPTY_SLOT }

    /** True when the playlist decides what plays: switched on and holding at least one song. */
    fun active(
        enabled: Boolean,
        slots: List<Int>,
    ): Boolean = enabled && songs(slots).isNotEmpty()

    /** The track indexes whose unlock bit is set. Tracks without an unlock varp never show in the tab, so they are not picked. */
    fun unlocked(
        tracks: List<RegionMusicService.MusicTrack>,
        varp: (Int) -> Int,
    ): List<Int> = tracks.filter { it.varp >= 0 && varp(it.varp) ushr it.bitNum and 1 == 1 }.map { it.index }

    /** A random one of [songs], not [playing] again unless it is the only one; null when there are none. */
    fun pickOther(
        songs: List<Int>,
        playing: Int,
        random: (Int) -> Int,
    ): Int? {
        val others = songs.filter { it != playing }.ifEmpty { songs }
        return if (others.isEmpty()) null else others[random(others.size)]
    }

    /** The song after [finished], wrapping to the first; the first one when [finished] is not in the list. */
    fun next(
        songs: List<Int>,
        finished: Int,
    ): Int = songs[(songs.indexOf(finished) + 1) % songs.size]
}
