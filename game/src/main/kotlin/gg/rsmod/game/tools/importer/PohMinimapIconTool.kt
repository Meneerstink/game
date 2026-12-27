package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * Fixed minimap icons for the player-owned house (owner 2026-10-10: "controleer ook gelijk de minimap iconen in de poh";
 * answer "Alleen POH vast").
 *
 * WHY THE HOUSE ICONS WANDERED. The client collects a loc's map element in `Minimap.drawLevel` and, when the element's
 * MapElementType has `randomise` set (opcode 8 = 1), walks the icon up to 3 tiles onto free neighbouring tiles at random,
 * on every minimap rebuild. The altar (575), transport arrow (612) and portal (621) elements all carry `08 01`, so in the
 * small, furnished house rooms their icons landed beside the obelisk, in doorways and in the wrong room. Only 30 of the
 * cache's 1113 element types are fixed, and none of them is one of these three pictures.
 *
 * WHAT THIS WRITES (house only - the world keeps Jagex's wandering icons). Three element types, byte-for-byte copies of
 * 575 / 612 / 621 with `08 01` turned into `08 00` ([FIXED_ELEMENTS]), and three invisible marker locs, copies of Jagex's
 * own markers 2752 / 7389 / 15531 with their map element (loc opcode 107, one short) pointing at the copy ([MARKERS]).
 * `PlayerHouse` places these markers instead of Jagex's.
 *
 * The mounted glory (SPELER-20261227-3, owner: "glory in poh wordt niet getoond als glory icoon op de minimap"): this revision has a ring
 * icon but no amulet, so [GLORY_ART] is drawn on the disc of Jagex's ring icon (sprite 1304) in its own palette, with an element and an
 * invisible marker of its own ([GLORY_SPRITE], [GLORY_ELEMENT], [GLORY_MARKER]).
 *
 * One [CacheTransaction] over both production caches (servers stopped). Re-running writes the same bytes (NO_OP).
 * Usage: `./gradlew :game:runPohMinimapIconTool --args="plan|apply"`
 */
object PohMinimapIconTool {
    val TARGETS = OsrsItemImportTool.TARGETS

    private const val CONFIG_INDEX = 2
    private const val MAP_ELEMENT_GROUP = 36
    private const val LOC_INDEX = 16
    private const val LOC_OP_MAP_ELEMENT = 107

    /** Jagex element -> its fixed copy (the first ids after the cache's last element, 1112). */
    val FIXED_ELEMENTS = linkedMapOf(575 to 1113, 612 to 1114, 621 to 1115)

    /** Jagex marker loc -> the house's marker loc (the first ids after the OSRS "poh-house" locs, 62927). */
    val MARKERS = linkedMapOf(2752 to 62928, 7389 to 62929, 15531 to 62930)

    private const val SPRITE_INDEX = 8

    /** First free ids of the live cache on 2026-12-27 (sprite group, map element, loc). */
    const val GLORY_SPRITE = 8251
    const val GLORY_ELEMENT = 1281
    const val GLORY_MARKER = 74306

    private val GLORY_PALETTE =
        linkedMapOf('#' to 0x000001, 'o' to 0xC0C0C0, 's' to 0xA0A0A0, 'Y' to 0xF5F96D, 'y' to 0xE9DD04, 'd' to 0xB5A146, 'k' to 0xC49A2B,
            'P' to 0xD060F0, 'p' to 0x9030B8, 'L' to 0xF0B0FF)

    /** 15x15 like every map icon: a gold chain with a dragonstone on Jagex's grey disc; '.' is transparent. */
    val GLORY_ART =
        listOf(
            ".....#####.....",
            "...##ooooo##...",
            "..#ooooooooo#..",
            ".#ooyoooooyoo#.",
            ".#oYdoooooydo#.",
            "#ooysoooooysoo#",
            "#ooydoooooydoo#",
            "#oooydoooydsoo#",
            "#oooYydoyydsoo#",
            "#ooosYyyyddsoo#",
            ".#oooyLPpkooo#.",
            ".#oooyPPpksoo#.",
            "..#oooypksoo#..",
            "...##ookso##...",
            ".....#####.....",
        )

    /** The glory icon as a 667 sprite group: one frame, row-major, palette, no alpha channel (as Jagex's own icons). */
    fun glorySprite(): ByteArray {
        val size = GLORY_ART.size
        require(GLORY_ART.all { it.length == size }) { "the icon must be square" }
        val index = GLORY_PALETTE.keys.withIndex().associate { (i, c) -> c to i + 1 }
        val out = java.io.ByteArrayOutputStream()
        out.write(0)
        GLORY_ART.forEach { row -> row.forEach { out.write(if (it == '.') 0 else index.getValue(it)) } }
        GLORY_PALETTE.values.forEach { c -> out.write(c shr 16); out.write(c shr 8); out.write(c) }
        fun p2(v: Int) { out.write(v shr 8); out.write(v) }
        p2(size); p2(size); out.write(GLORY_PALETTE.size)
        p2(0); p2(0); p2(size); p2(size); p2(1)
        return out.toByteArray()
    }

    /** An element stream that starts with its sprite (opcode 1, one short), with another sprite. */
    fun withSprite(bytes: ByteArray, sprite: Int): ByteArray {
        check(bytes[0].toInt() == 1) { "the element does not start with its sprite" }
        return bytes.copyOf().also {
            it[1] = (sprite ushr 8).toByte()
            it[2] = sprite.toByte()
        }
    }

    /** Jagex's element stream with its randomise flag (`08 01`) set to fixed (`08 00`); exactly one such pair must exist. */
    fun fixedElement(bytes: ByteArray): ByteArray {
        val at = (0 until bytes.size - 1).filter { (bytes[it].toInt() and 0xFF) == 8 && bytes[it + 1].toInt() == 1 }
        check(at.size == 1) { "expected one randomise pair 08 01, found ${at.size}" }
        return bytes.copyOf().also { it[at.single() + 1] = 0 }
    }

    /** The marker loc stream with its map element short (after opcode 107) replaced; exactly one must exist. */
    fun withMapElement(
        bytes: ByteArray,
        from: Int,
        to: Int,
    ): ByteArray {
        val at =
            (0 until bytes.size - 2).filter {
                (bytes[it].toInt() and 0xFF) == LOC_OP_MAP_ELEMENT &&
                    (((bytes[it + 1].toInt() and 0xFF) shl 8) or (bytes[it + 2].toInt() and 0xFF)) == from
            }
        check(at.size == 1) { "expected one map element $from after opcode $LOC_OP_MAP_ELEMENT, found ${at.size}" }
        return bytes.copyOf().also {
            it[at.single() + 1] = (to ushr 8).toByte()
            it[at.single() + 2] = (to and 0xFF).toByte()
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = args.getOrNull(0) ?: "plan"
        require(mode in setOf("plan", "apply")) { "Usage: plan|apply" }
        val library = CacheLibrary(TARGETS[0])
        val mutations =
            try {
                val elementOf = mapOf(2752 to 575, 7389 to 612, 15531 to 621)
                val elements =
                    FIXED_ELEMENTS.map { (jagex, copy) ->
                        val current = library.data(CONFIG_INDEX, MAP_ELEMENT_GROUP, jagex) ?: error("element $jagex missing")
                        val existing = library.data(CONFIG_INDEX, MAP_ELEMENT_GROUP, copy)
                        val bytes = fixedElement(current)
                        check(existing == null || existing.contentEquals(bytes)) { "element $copy already holds something else; refusing" }
                        println("ELEMENT $jagex -> $copy randomise off (${current.size} bytes)")
                        CacheMutation(CONFIG_INDEX, MAP_ELEMENT_GROUP, copy, bytes, "poh fixed map element $jagex -> $copy", existing?.let(CacheItemProbeTool::sha1))
                    }
                val locs =
                    MARKERS.map { (jagex, copy) ->
                        val current = library.data(LOC_INDEX, jagex ushr 8, jagex and 0xFF) ?: error("loc $jagex missing")
                        val existing = library.data(LOC_INDEX, copy ushr 8, copy and 0xFF)
                        val element = elementOf.getValue(jagex)
                        val bytes = withMapElement(current, element, FIXED_ELEMENTS.getValue(element))
                        check(existing == null || existing.contentEquals(bytes)) { "loc $copy already holds something else; refusing" }
                        check(Rev667LocType.decode(copy, bytes).allModels == Rev667LocType.decode(jagex, current).allModels) { "loc $copy model mismatch" }
                        println("MARKER $jagex -> $copy element $element -> ${FIXED_ELEMENTS.getValue(element)}")
                        CacheMutation(LOC_INDEX, copy ushr 8, copy and 0xFF, bytes, "poh marker loc $jagex -> $copy", existing?.let(CacheItemProbeTool::sha1))
                    }
                fun mutation(index: Int, group: Int, file: Int, bytes: ByteArray, label: String): CacheMutation {
                    val existing = library.data(index, group, file)
                    check(existing == null || existing.contentEquals(bytes)) { "$label: $index/$group/$file already holds something else; refusing" }
                    println("GLORY $label")
                    return CacheMutation(index, group, file, bytes, label, existing?.let(CacheItemProbeTool::sha1))
                }
                val altar = library.data(CONFIG_INDEX, MAP_ELEMENT_GROUP, 575) ?: error("element 575 missing")
                val marker = library.data(LOC_INDEX, 2752 ushr 8, 2752 and 0xFF) ?: error("loc 2752 missing")
                val glory =
                    listOf(
                        mutation(SPRITE_INDEX, GLORY_SPRITE, 0, glorySprite(), "poh glory icon sprite $GLORY_SPRITE"),
                        mutation(CONFIG_INDEX, MAP_ELEMENT_GROUP, GLORY_ELEMENT, withSprite(fixedElement(altar), GLORY_SPRITE), "poh glory map element $GLORY_ELEMENT"),
                        mutation(LOC_INDEX, GLORY_MARKER ushr 8, GLORY_MARKER and 0xFF, withMapElement(marker, 575, GLORY_ELEMENT), "poh glory marker loc $GLORY_MARKER"),
                    )
                elements + locs + glory
            } finally {
                library.close()
            }

        val transaction = CacheTransaction(targets = TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        plan.forEach { println("PREFLIGHT $it") }
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (mode == "plan") {
            println("PLAN_ONLY transaction=${transaction.id} mutations=${mutations.size} (nothing written)")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        if (problems.isEmpty()) {
            println("VERIFY_OK transaction=${transaction.id}")
        } else {
            problems.forEach { println("  VERIFY_PROBLEM: $it") }
            error("verify failed")
        }
    }
}
