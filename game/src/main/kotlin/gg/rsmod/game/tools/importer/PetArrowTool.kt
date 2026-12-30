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

    /** The three birds of the gods are drawn at their own 128, half as high as a man. */
    const val BIRD = 64

    /** The first free graphic after the last import (3684); PetArrows.kt has the same numbers. */
    private const val FIRST = 3685

    /** Plain (Meilyr, Annihilation), Iorwerth, Trahaearn, Cadarn, Crwys, Amlodd: OSRS 1888, 1927, 1929, 1931, 1933, 1935. */
    private val SOURCES = listOf(3009, 3565, 3567, 3569, 3571, 3573)

    /** OSRS 3603, VFX_HUMAN_COWBOSS_TELEPORT01. */
    private const val COW = 3718
    private const val COW_COPY = 3722

    /**
     * SPELER-20261228-1 (owner 2026-12-28: "elke range en mage combat pet controleren"): what the other pets show on themselves - copy, source and the
     * size of the pet it is for (PetArrows.kt has the same ids). 2113 is the Judgement of the Crazy Gnome, drawn at 65.
     */
    private val OTHERS =
        listOf(
            Triple(3691, 2113, 65), Triple(3692, 2118, SCALE), Triple(3693, 252, SCALE), Triple(3694, 2982, SCALE), Triple(3695, 3000, SCALE),
            Triple(3696, 2138, SCALE), Triple(3697, 2141, SCALE), Triple(3698, 3006, SCALE), Triple(3699, 3151, SCALE), Triple(3700, 1853, SCALE),
            Triple(3701, 366, SCALE), Triple(3702, 398, SCALE), Triple(3703, 3075, SCALE),
            // PETSPEC-2912: the Powershot, the Snapshot, Turmoil; the two godswords beside a bird no higher than a man's hip.
            Triple(3704, 250, SCALE), Triple(3705, 256, SCALE), Triple(3706, 2226, SCALE), Triple(3707, 2109, BIRD), Triple(3708, 1221, BIRD),
            // GEKKEPETS-2912: Quick Smash, Fire Blast; 3715 is [CLOUD].
            Triple(3716, 340, SCALE), Triple(3717, 3113, SCALE),
            // PETS-TIERS-3012: Sap Warrior for Knockout Bob, Berserker for Death.
            Triple(3719, 2214, SCALE), Triple(3720, 2266, SCALE),
            // The puff of smoke of the Bank Robber; the cow of Cow1337, which OsrsFxImportTool brings in (`pets-tier2-fx`): run that one first.
            Triple(3721, 86, SCALE), Triple(COW_COPY, COW, SCALE),
            // Deflect Magic, Missiles and Melee, for the Witch.
            Triple(3723, 2228, SCALE), Triple(3724, 2229, SCALE), Triple(3725, 2230, SCALE),
        )

    /** Every copy: its id, the graphic it is made of and its size of 128. */
    val COPIES: List<Triple<Int, Int, Int>> = SOURCES.mapIndexed { i, source -> Triple(FIRST + i, source, SCALE) } + OTHERS

    /** [source] drawn at [scale] of 128: a size of its own (opcodes 4 across, 5 up) is taken out and counted in. */
    fun shrunk(
        source: ByteArray,
        scale: Int = SCALE,
    ): ByteArray {
        fun u16(at: Int) = ((source[at].toInt() and 0xFF) shl 8) or (source[at + 1].toInt() and 0xFF)
        val rest = java.io.ByteArrayOutputStream()
        var across = 128
        var up = 128
        var at = 0
        while (true) {
            val opcode = source[at].toInt() and 0xFF
            val length =
                when (opcode) {
                    0 -> 0
                    1, 2, 4, 5, 6 -> 2
                    7, 8 -> 1
                    // 242: how an imported OSRS graphic layers its see-through faces; 241: a model number above 65535.
                    9, 10, 11, 12, 13, 242 -> 0
                    241 -> 4
                    40, 41 -> 1 + 4 * (source[at + 1].toInt() and 0xFF)
                    else -> error("graphic opcode $opcode is not known here")
                }
            when (opcode) {
                4 -> across = u16(at + 1)
                5 -> up = u16(at + 1)
                else -> rest.write(source, at, 1 + length)
            }
            at += 1 + length
            if (opcode == 0) break
        }
        check(at == source.size) { "bytes behind the end of the graphic" }

        fun size(opcode: Int, own: Int) = (own * scale / 128).let { byteArrayOf(opcode.toByte(), (it shr 8).toByte(), it.toByte()) }
        return size(4, across) + size(5, up) + rest.toByteArray()
    }

    /** DUOPETS-2912: Knockout Bob's cloud (BarrowsPets.FART_GRAPHIC), the smoke of the OSRS smoke devil (3051) in a sickly green. */
    const val CLOUD = 3715
    private const val CLOUD_SOURCE = 3051
    private const val GREEN = 17

    /** The same shade in [GREEN]: hue 0-63, saturation 0-7, lightness 0-127. */
    fun green(colour: Int): Int = (GREEN shl 10) or (6 shl 7) or (colour and 0x7F).coerceIn(28, 70)

    /** [source] with every one of [colours] turned [green]. */
    fun greened(
        source: ByteArray,
        colours: Collection<Int>,
    ): ByteArray {
        check(source.last() == 0.toByte() && colours.size in 1..255) { "no plain graphic, or ${colours.size} colours" }
        fun u16(value: Int) = listOf((value shr 8).toByte(), value.toByte())
        return source.copyOf(source.size - 1) + byteArrayOf(40, colours.size.toByte()) + colours.flatMap { u16(it) + u16(green(it)) } + byteArrayOf(0)
    }

    private fun cloud(library: CacheLibrary): ByteArray {
        val source = requireNotNull(library.data(OsrsFxImportTool.INDEX_SPOTANIM, CLOUD_SOURCE ushr 8, CLOUD_SOURCE and 0xFF)) { "graphic $CLOUD_SOURCE missing" }
        check(source[0].toInt() == 1 && source[3].toInt() == 2 && source.size == 7) { "graphic $CLOUD_SOURCE is not only a model and a sequence" }
        val id = ((source[1].toInt() and 0xFF) shl 8) or (source[2].toInt() and 0xFF)
        val model = Rev667ModelDecoder.decode(requireNotNull(ModelArchive.read(library, id)) { "model $id missing" })
        check(model.faceTexture == null) { "model $id has textures" }
        return greened(source, model.faceColour.map { it.toInt() and 0xFFFF }.toSortedSet())
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val index = OsrsFxImportTool.INDEX_SPOTANIM
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations =
            try {
                COPIES.mapNotNull { (id, source, scale) ->
                    val bytes = shrunk(requireNotNull(library.data(index, source ushr 8, source and 0xFF)) { "graphic $source missing" }, scale)
                    val now = library.data(index, id ushr 8, id and 0xFF)
                    check(now == null || now.contentEquals(bytes)) { "graphic $id is taken by something else" }
                    println("PLAN graphic $id = $source at $scale/128")
                    if (now == null) CacheMutation(index, id ushr 8, id and 0xFF, bytes, "GEARPETS-BOOG graphic $id (copy of $source at $scale/128)") else null
                } +
                    listOfNotNull(
                        cloud(library).let { bytes ->
                            val now = library.data(index, CLOUD ushr 8, CLOUD and 0xFF)
                            println("PLAN graphic $CLOUD = $CLOUD_SOURCE in green, ${(bytes.size - 9) / 4} colours")
                            if (now?.contentEquals(bytes) == true) {
                                null
                            } else {
                                CacheMutation(index, CLOUD ushr 8, CLOUD and 0xFF, bytes, "DUOPETS-2912 graphic $CLOUD (green copy of $CLOUD_SOURCE)")
                            }
                        },
                    )
            } finally {
                library.close()
            }
        DonatorPetTool.commit(mutations, "--apply" in args, "PET_ARROWS")
    }
}
