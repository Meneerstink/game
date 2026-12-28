package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * GEARPETS-BOOG-ANIMATIE (owner 2026-12-28): the launch graphics of the Bow of Faerdhinen for a pet of 80/128. A graphic is drawn at its own size
 * whoever plays it, and its sequence (15390) lifts the arrow to a man's shoulder; a copy with the size opcodes (4 across, 5 up) shrinks both the
 * arrow and the way it goes. The rest of the definition stays byte for byte.
 *
 * Usage: `[--apply]`
 */
object PetArrowTool {
    const val SCALE = 80

    /** The first free graphic after the last import (3684); PetArrows.kt has the same numbers. */
    private const val FIRST = 3685

    /** Plain (Meilyr, Annihilation), Iorwerth, Trahaearn, Cadarn, Crwys, Amlodd: OSRS 1888, 1927, 1929, 1931, 1933, 1935. */
    private val SOURCES = listOf(3009, 3565, 3567, 3569, 3571, 3573)

    fun shrunk(source: ByteArray): ByteArray {
        check(source[0].toInt() == 1 && source.last().toInt() == 0) { "not a graphic of a model" }
        return byteArrayOf(4, 0, SCALE.toByte(), 5, 0, SCALE.toByte()) + source
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val index = OsrsFxImportTool.INDEX_SPOTANIM
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations =
            try {
                SOURCES.mapIndexedNotNull { i, source ->
                    val id = FIRST + i
                    val bytes = shrunk(requireNotNull(library.data(index, source ushr 8, source and 0xFF)) { "graphic $source missing" })
                    val now = library.data(index, id ushr 8, id and 0xFF)
                    check(now == null || now.contentEquals(bytes)) { "graphic $id is taken by something else" }
                    println("PLAN graphic $id = $source at $SCALE/128")
                    if (now == null) CacheMutation(index, id ushr 8, id and 0xFF, bytes, "GEARPETS-BOOG graphic $id (copy of $source at $SCALE/128)") else null
                }
            } finally {
                library.close()
            }
        DonatorPetTool.commit(mutations, "--apply" in args, "PET_ARROWS")
    }
}
