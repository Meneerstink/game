package gg.rsmod.plugins.content.mechanics.photo

import java.io.File

/**
 * PETTOOL-2712 (owner 2026-12-27: "meerdere prachtige plekken om de pets te fotograferen", "plekken in de woestijn langs het water"): the places
 * of the Photo Studio tab "Pet", in data/cfg/photo-pet-places.txt. Written like the ready-made scenes ([PhotoScenes.parse]) and read again as soon
 * as the file changes, so a place can be moved a tile while looking at it.
 */
object PhotoPetPlaces {
    const val PATH = "./data/cfg/photo-pet-places.txt"

    private var stamp = -1L
    private var read: List<PhotoScenes.PhotoScene> = emptyList()

    /** The places as they are in the file now. A mistake in the file keeps the last good ones. */
    @Synchronized
    fun places(file: File = File(PATH)): List<PhotoScenes.PhotoScene> {
        val now = file.lastModified()
        if (now != stamp && file.exists()) {
            stamp = now
            runCatching { PhotoScenes.parse(file.readLines()).scenes.onEach { requireNotNull(it.at) { "${it.key} has no at=" } } }
                .onSuccess { read = it }.onFailure { println("[photo] PROBLEM in ${file.path}: $it") }
        }
        return read
    }

    val ALL: List<PhotoScenes.PhotoScene> get() = places()

    private val OWN = Regex("at:(\\d{1,5}):(\\d{1,5}):([0-3]):(-?\\d{1,2}):(-?\\d{1,2})")

    /** A spot he saved himself, "at:<x>:<z>:<height>:<camera dx>:<camera dz>": owner, monster and walk come where they belong for that camera. */
    fun own(text: String): PhotoScenes.PhotoScene? {
        val (x, z, height, dx, dz) = OWN.matchEntire(text)?.destructured ?: return null
        val camera = Math.atan2(dz.toDouble(), dx.toDouble())
        fun beside(degrees: Int, far: Double): String = (camera + Math.toRadians(degrees.toDouble())).let { "${Math.round(Math.cos(it) * far)} ${Math.round(Math.sin(it) * far)}" }
        return PhotoScenes.parse(
            listOf("[own]", "name=My spot", "at=$x $z $height", "view=$dx $dz", "foe=${beside(80, 4.0)}", "walk=${beside(80, 7.0)}"),
        ).scenes.single()
    }

    /**
     * Where his owner stands when the camera is on the side of [view]: right beside the pet and never at a corner, because a follower steps to a
     * side of his owner. The nearest side to the camera, so the pet looks almost into it.
     */
    fun beside(view: Pair<Int, Int>): Pair<Int, Int> =
        if (Math.abs(view.first) >= Math.abs(view.second)) (if (view.first < 0) -1 else 1) to 0 else 0 to (if (view.second < 0) -1 else 1)

    fun place(key: String?): PhotoScenes.PhotoScene? = ALL.firstOrNull { it.key.equals(key, ignoreCase = true) }
}
