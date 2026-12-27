package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * SPELER-20261225-26 (owner: "gedeelte van handen onzichtbaar bij t dragen van handcannon"). An OSRS glove ends its cuff a little above the
 * hand; OSRS arms reach further down, a rev-667 sleeve does not. So the hand hung loose under the cuff: 6 units for the man, 21 for the
 * woman, and wider in every stance that bends the wrist (the hand cannon does). Every rev-667 glove carries that piece of wrist itself.
 *
 * One small wrist per side ([wrist]) runs from inside the cuff (vertex labels 22 / 19, the forearm) into the hand (28 / 27), so it bends
 * along with both. It takes the colour of the hand and fills the second worn-model slot, which none of these gloves uses. The list and the
 * colours come from work/run-2712/pols3.py (gap of 5 units or more), judged on pt/pols3.png.
 *
 * The Void knight gloves (or) showed the woman's model on the man: the import kept one copy of OSRS model 179, fitted to the woman. The
 * rev-667 cache has the man's own ([VOID_MAN], the plain Void knight gloves).
 *
 * Usage: WristFillTool plan|apply
 */
object WristFillTool {
    /** Behind the three necks of [NeckFillTool]; refused when something else holds them. */
    const val FIRST_MODEL = 74910
    const val VOID_MAN = 179
    private const val VOID_MAN_WRONG = 29488
    private const val ITEM_INDEX = 19
    private const val SKIN = 4550
    private const val RING = 8

    class Glove(val colour: Int, val man: Boolean = true)

    /** Item id -> the colour of its hand; [Glove.man] = false when only the woman's hand hangs loose. */
    val GLOVES: Map<Int, Glove> =
        listOf(22351, 22364, 23472, 23496, 23528, 24627, 24628, 25061, 25065, 25069, 25240, 25244, 25248, 25640, 25642, 25690, 25879, 25881, 25883, 25917,
            25919, 25921).associateWith { Glove(SKIN) } +
            mapOf(
                22355 to Glove(SKIN, man = false), // Tormented bracelet (or)
                22361 to Glove(16), // Ferocious gloves
                23145 to Glove(6587), // Swampbark gauntlets
                23155 to Glove(6315), // Bloodbark gauntlets
                23432 to Glove(4922), // Ankou gloves
                23502 to Glove(54546), // Gloves of darkness
                23508 to Glove(SKIN, man = false), // Holy wraps
                23544 to Glove(7510), // Mummy's hands
                23564 to Glove(15252), // Ranger gloves
                23586 to Glove(22), // Samurai gloves
                25500 to Glove(33071), // Hueycoatl hide vambraces
                26102 to Glove(31178), // Mystic gloves (dusk)
                26108 to Glove(43150, man = false), // Void knight gloves (or)
                26116 to Glove(43150, man = false), // Void knight gloves (l)(or)
                26134 to Glove(43156), // Mystic gloves (or)
                26254 to Glove(10283), // Granite gloves
                26394 to Glove(8417), // Graceful gloves
            )

    /** The wrists there are, in a fixed order: the position is the model id behind [FIRST_MODEL]. */
    private val WRISTS: List<Pair<Boolean, Int>> =
        GLOVES.values.flatMap { g -> listOfNotNull(true to g.colour, if (g.man) false to g.colour else null) }.distinct()
            .sortedWith(compareBy({ !it.first }, { it.second }))

    fun modelId(woman: Boolean, colour: Int): Int = FIRST_MODEL + WRISTS.indexOf(woman to colour).also { require(it >= 0) { "no wrist for $woman $colour" } }

    /** Centre x, centre z, radius, height of the four rings of the right wrist: two inside the cuff, two at and in the hand. */
    private val MAN_RINGS = listOf(listOf(142, 4, 9, -412), listOf(138, 1, 11, -399), listOf(126, -4, 11, -391), listOf(126, -4, 10, -380))
    private val WOMAN_RINGS = listOf(listOf(98, 12, 9, -476), listOf(100, 14, 11, -461), listOf(107, 20, 12, -441), listOf(110, 21, 11, -428))
    private val CIRCLE = listOf(-1.0 to -0.45, -0.45 to -1.0, 0.45 to -1.0, 1.0 to -0.45, 1.0 to 0.45, 0.45 to 1.0, -0.45 to 1.0, -1.0 to 0.45)

    /** Both wrists in fine (version 13) units; every face looks outwards. */
    fun wrist(woman: Boolean, colour: Int): ModelData {
        val rings = if (woman) WOMAN_RINGS else MAN_RINGS
        val side = rings.size * RING
        val model = ModelData(2 * side, 2 * (rings.size - 1) * RING * 2, 0)
        model.version = 13
        val labels = IntArray(model.vertexCount)
        var face = 0
        for (left in listOf(false, true)) {
            val first = if (left) side else 0
            rings.forEachIndexed { r, (cx, cz, radius, y) ->
                CIRCLE.forEachIndexed { i, (dx, dz) ->
                    val v = first + r * RING + i
                    val x = Math.round(cx + dx * radius).toInt()
                    model.vertexX[v] = if (left) -x else x
                    model.vertexY[v] = y
                    model.vertexZ[v] = Math.round(cz + dz * radius).toInt()
                    labels[v] = if (r < 2) (if (left) 19 else 22) else if (left) 27 else 28
                }
            }
            for (r in 0 until rings.size - 1) {
                for (i in 0 until RING) {
                    val a = first + r * RING + i
                    val b = first + r * RING + (i + 1) % RING
                    // CIRCLE runs clockwise seen from above on the right arm; the mirrored left arm turns the other way.
                    val corners = if (left) listOf(intArrayOf(a, b, b + RING), intArrayOf(a, b + RING, a + RING)) else listOf(intArrayOf(a, b + RING, b), intArrayOf(a, a + RING, b + RING))
                    for ((p, q, s) in corners) {
                        model.faceA[face] = p
                        model.faceB[face] = q
                        model.faceC[face] = s
                        model.faceColour[face++] = colour.toShort()
                    }
                }
            }
        }
        model.vertexLabel = labels
        return model
    }

    fun slots(id: Int): Map<Int, Int> {
        val glove = GLOVES.getValue(id)
        return listOfNotNull(if (glove.man) 24 to modelId(false, glove.colour) else null, 26 to modelId(true, glove.colour)).toMap()
    }

    /** Opcode 23 (man's first worn model) from the wrong copy to the 667 model; the piece is unique in the two definitions. */
    fun voidMan(item: ByteArray): ByteArray {
        fun piece(model: Int) = byteArrayOf(23, (model ushr 8).toByte(), model.toByte())
        val wrong = piece(VOID_MAN_WRONG)
        val at = (0..item.size - 3).filter { p -> wrong.indices.all { item[p + it] == wrong[it] } }
        if (at.isEmpty()) return item
        require(at.size == 1) { "opcode 23 found ${at.size} times" }
        return item.copyOf().also { piece(VOID_MAN).copyInto(it, at.single()) }
    }

    fun fill(id: Int, item: ByteArray): ByteArray = NeckFillTool.fill(if (id in setOf(26108, 26116)) voidMan(item) else item, slots(id))

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.singleOrNull() in setOf("plan", "apply")) { "Usage: plan|apply" }
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for ((woman, colour) in WRISTS) {
                val id = modelId(woman, colour)
                val bytes = Rev667ModelEncoder.encode(wrist(woman, colour))
                val existing = if (id in ModelArchive.physicalIds(library)) ModelArchive.read(library, id) else null
                check(existing == null || existing.contentEquals(bytes)) { "model $id already holds something else; refusing" }
                if (existing == null) mutations += CacheMutation(ModelArchive.MODELS, id, 0, bytes, "wrist model $id (${if (woman) "woman" else "man"}, colour $colour)", null)
            }
            for (id in GLOVES.keys.sorted()) {
                val current = library.data(ITEM_INDEX, id ushr 8, id and 0xFF) ?: error("item $id missing")
                val wanted = fill(id, current)
                if (wanted.contentEquals(current)) continue
                println("ITEM $id ${slots(id)}")
                mutations += CacheMutation(ITEM_INDEX, id ushr 8, id and 0xFF, wanted, "wrist between cuff and hand of gloves $id", CacheItemProbeTool.sha1(current))
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO")
            return
        }
        val tx = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = tx.preflight()
        check(tx.blockingErrors(plan).isEmpty()) { tx.blockingErrors(plan).joinToString("\n") }
        if (args[0] == "plan") {
            println("PLAN_ONLY ${tx.id} mutations=${mutations.size} (nothing written)")
            return
        }
        val applied = tx.apply(plan)
        check(tx.verify().isEmpty()) { "verify failed ${tx.id}" }
        println("APPLIED ${applied.applied} skipped=${applied.skipped} VERIFY_OK transaction=${tx.id}")
    }
}
