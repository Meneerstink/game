package gg.rsmod.game.tools.importer

import kotlin.math.roundToInt

/**
 * Where an imported OSRS weapon or shield sits in the hand of a FEMALE player (owner 2026-12-12, "de osrs wapens houdt me character
 * niet goed": the sword floats beside the woman's hand, VROUW-WAPEN-NAAST-HAND).
 *
 * The 2007 OSRS woman holds an item 24 units LOWER than the man (item worn offset 6, or a separate female mesh that is 24 lower: 283 of
 * 349 weapons both caches have); the 2010 rev-667 woman holds it (12, 44, 24) inwards / HIGHER / forwards: rev-667 items carry
 * opcode 126 = (3, -11, 6) (weapons, 1494 of 1719) or (-3, -11, 6) (shields, 109 of 118). The importer copied the OSRS byte, so every
 * imported weapon hung 68 units below the woman's hand. The rev-667 byte is therefore the OSRS one plus (3, -17, 6), mirrored for the
 * left hand. Measured with work/claude-scripts/probes wapen_greep_osrs.py, wapen_schild_alles.py and wapen_houding.py.
 *
 * A newer OSRS item has its own female mesh that already sits up to 16 units further inwards; that part is not added twice. An item
 * with a piece in each hand (claws, dual macuahuitl) cannot move both inwards with one offset and gets none on that axis.
 */
object OsrsGripFit {
    const val WEAPON_SLOT = 3
    const val SHIELD_SLOT = 5
    private const val INWARD = 3
    private const val UP = -17
    private const val FORWARD = 6

    /** Vertex labels of an item in the right / left hand: the grip itself, or the hand it hangs on. */
    val RIGHT_LABELS = setOf(50, 27)
    val LEFT_LABELS = setOf(161, 28)

    /** Opcode 126 payload of a hand item, or null when [slot] / the meshes do not hang in a hand. [male] and [female] are converted meshes. */
    fun femaleOffset(
        slot: Int,
        osrsOffset: Int,
        male: ModelData,
        female: ModelData,
    ): ByteArray? {
        if (slot != WEAPON_SLOT && slot != SHIELD_SLOT) return null
        val right = centreX(female, RIGHT_LABELS)
        val left = centreX(female, LEFT_LABELS)
        val x =
            when {
                right != null && left != null -> 0
                right != null -> inward(right - (centreX(male, RIGHT_LABELS) ?: right))
                left != null -> -inward((centreX(male, LEFT_LABELS) ?: left) - left)
                else -> return null
            }
        val y = osrsOffset + UP
        require(y in -128..127) { "worn offset $osrsOffset does not fit the 667 signed byte" }
        return byteArrayOf(x.toByte(), y.toByte(), FORWARD.toByte())
    }

    /** The inward byte still missing when the female mesh itself already sits [alreadyInMesh] units further inwards than the male one. */
    private fun inward(alreadyInMesh: Double): Int = ((INWARD * 4 - alreadyInMesh) / 4).roundToInt().coerceIn(0, INWARD)

    private fun centreX(
        model: ModelData,
        labels: Set<Int>,
    ): Double? {
        val own = model.vertexLabel ?: return null
        val xs = (0 until model.vertexCount).filter { own[it] in labels }.map { model.vertexX[it] }
        return if (xs.isEmpty()) null else (xs.minOf { it } + xs.maxOf { it }) / 2.0
    }
}
