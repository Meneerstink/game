package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.ItemDef
import io.netty.buffer.Unpooled

/**
 * SPELER-20261226-14 / -15 (owner: "bij dragen masori body f is de nek onzichtbaar", "bij t dragen van eclipse body ook gedeelte van de nek
 * onzichtbaar"). An OSRS body ends at the OSRS head, whose neck reaches further down than the rev-667 head: the 667 woman's head stops at
 * y -676/-692 and the man's at -664/-684, the imported bodies at -672 and -660, so the player saw straight through his neck. A 667 body
 * carries that piece of skin itself (kit 56 model 456, kit 18 model 292).
 *
 * Two small skin models ([neck]) hang exactly on the lower edge of the 667 heads, follow the same vertex labels as the 667 torso (2 at the
 * head, 8 at the chest) and disappear inside the body. They fill the first free worn-model slot of the bodies: the client draws the third
 * one (item opcode 79 woman, 78 man) only when the second (26, 24) is there, so a body with one model gets the neck as its second. The five
 * robes whose third man's slot already holds the bare upper arms (model 29538) get both in one model.
 * Measured and judged per body on work/run-2712/fotos/hals*.png (halsmeet.py: the depth of every back).
 *
 * Usage: NeckFillTool plan|apply
 */
object NeckFillTool {
    /** Fixed ids behind the 12 pets of the same night (models up to 74871); refused when something else holds them. */
    const val WOMAN = 74900
    const val MAN = 74901
    const val MAN_WITH_ARMS = 74902
    const val ARMS = 29538

    private const val SKIN = 4550
    private const val ITEM_INDEX = 19
    private const val HEAD_LABEL = 2
    private const val CHEST_LABEL = 8

    /** Every imported body whose woman's neckline lies below the 667 head. */
    val WOMAN_BODIES =
        listOf(22374, 22380, 22739, 22740, 22853, 22856, 22862, 22869, 22874, 22878, 22884, 23093, 23096, 23099, 23102, 23105, 23108, 23112, 23118,
            23124, 23141, 23151, 23438, 23450, 23452, 23474, 23488, 23492, 23530, 23540, 23568, 23574, 23578, 23672, 23680, 23838, 25027, 25029, 25031,
            25033, 25180, 25184, 25794, 25795, 25800, 25801, 25806, 25807, 25812, 25813, 25818, 25819, 25824, 25825, 25830, 25831)

    /**
     * 28-12 (owner: "kijk of ze bij meer items spelen"): the bodies imported after the first list, measured by looking through the drawn player
     * from four sides (work/run-2812/soorten/gaten.py): the woman's neck was open in every one of them.
     */
    val WOMAN_BODIES_2 =
        listOf(
            24950, 25002, 25003, 25043, 25045, 25051, 25053, 25055, 25057, 25059, 25063, 25067, 25071, 25076, 25078, 25088, 25098,
            25108, 25126, 25128, 25130, 25140, 25168, 25188, 25192, 25196, 25226, 25228, 25234, 25236, 25238, 25242, 25246, 25250,
            25303, 25313, 25323, 25329, 25338, 25396, 25398, 25400, 25402, 25404, 25418, 25420, 25422, 25424, 25426, 25428, 25432,
            25434, 25436, 25438, 25440, 25498, 25699, 25760, 25763, 26019, 26033, 26036, 26098, 26106, 26109, 26114, 26117, 26132,
            26141, 26145, 26146, 26392, 26406,
        )

    /** The same for the man; the Musketeer tabard (23554) shows its own neck. */
    val MAN_BODIES =
        listOf(22374, 22380, 22739, 22740, 22874, 23093, 23096, 23099, 23102, 23105, 23108, 23112, 23118, 23124, 23141, 23151, 23450, 23452,
            23492, 25027, 25029, 25031, 25033, 25180, 25184, 25794, 25795, 25800, 25801, 25806, 25807, 25812, 25813, 25818, 25819, 25824, 25825,
            25830, 25831)

    /**
     * Light/dark infinity, (twisted) ancestral, the mummy's body, the Elder chaos top and the Rangers' tunic: the man's third slot holds [ARMS].
     * The last two lost their bare forearm to the neck on 27-12 (WornArmsTests, 28-12).
     */
    val MAN_BODIES_WITH_ARMS = listOf(22853, 22856, 22862, 22878, 22884, 23540, 23568)

    /** The body of the Ancient, Armadyl and Bandos platebody (25234 / 25236 / 25238): its bare forearm is part of the model. */
    const val GOD_PLATEBODY = 67017
    private const val SLEEVE_END = -500
    private val SHORT_FOREARM = -464..-460

    /**
     * 28-12: that forearm begins at y -460 while the sleeve of the same armour (66910) ends at -483, so one looked through the arm above both
     * wrists. Up to [SLEEVE_END], as [ARMS] has it. Null when nothing is left to do.
     */
    fun closeWrist(model: ModelData): ModelData? {
        val labels = model.vertexLabel ?: return null
        val short = (0 until model.vertexCount).filter { labels[it] in setOf(19, 22) && model.vertexY[it] in SHORT_FOREARM && Math.abs(model.vertexX[it]) >= 100 }
        if (short.isEmpty()) return null
        short.forEach { model.vertexY[it] = SLEEVE_END }
        return model
    }

    /** Three rings of x, y, z: the head's edge (front, right, back, left), just above the necklines, and hidden in the chest. */
    private val WOMAN_RINGS =
        listOf(
            listOf(0, -676, 0, 16, -688, 20, 0, -692, 40, -16, -688, 20),
            listOf(0, -671, -4, 16, -672, -2, 22, -673, 8, 14, -673, 19, 0, -673, 20, -14, -673, 19, -22, -673, 8, -16, -672, -2),
            listOf(0, -645, -7, 18, -645, -5, 24, -645, 10, 18, -645, 25, 0, -645, 28, -18, -645, 25, -24, -645, 10, -18, -645, -5),
        )
    private val MAN_RINGS =
        listOf(
            listOf(0, -664, -24, 32, -684, 4, 0, -684, 36, -32, -684, 4),
            listOf(0, -660, -22, 22, -666, -14, 32, -672, 4, 20, -672, 26, 0, -672, 29, -20, -672, 26, -32, -672, 4, -22, -666, -14),
            listOf(0, -638, -28, 22, -638, -22, 34, -638, 4, 22, -638, 34, 0, -638, 39, -22, -638, 34, -34, -638, 4, -22, -638, -22),
        )

    /** The neck in fine (version 13) units, with [arms] in front of it when the slot must hold both. */
    fun neck(woman: Boolean, arms: ModelData? = null): ModelData {
        val points = (if (woman) WOMAN_RINGS else MAN_RINGS).flatten().chunked(3)
        val faces = ArrayList<IntArray>()
        for (k in 0 until 4) {
            val a = k
            val a2 = (k + 1) % 4
            val b = 4 + 2 * k
            val b2 = 4 + (2 * k + 2) % 8
            faces += intArrayOf(a, b, b + 1)
            faces += intArrayOf(a, b + 1, a2)
            faces += intArrayOf(a2, b + 1, b2)
        }
        for (k in 0 until 8) {
            val a = 4 + k
            val b = 4 + (k + 1) % 8
            faces += intArrayOf(a, a + 8, b + 8)
            faces += intArrayOf(a, b + 8, b)
        }
        val firstPoint = arms?.vertexCount ?: 0
        val firstFace = arms?.faceCount ?: 0
        val model = ModelData(firstPoint + points.size, firstFace + faces.size, 0)
        model.version = 13
        val labels = IntArray(model.vertexCount)
        if (arms != null) {
            require(arms.texSpaceCount == 0 && arms.faceTexture == null && arms.faceAlpha == null && arms.facePriority == null) { "the arms are more than plain skin" }
            val scale = if (arms.version < 13) 4 else 1
            for (v in 0 until arms.vertexCount) {
                model.vertexX[v] = arms.vertexX[v] * scale
                model.vertexY[v] = arms.vertexY[v] * scale
                model.vertexZ[v] = arms.vertexZ[v] * scale
                labels[v] = requireNotNull(arms.vertexLabel) { "the arms have no labels" }[v]
            }
            for (f in 0 until arms.faceCount) {
                model.faceA[f] = arms.faceA[f]
                model.faceB[f] = arms.faceB[f]
                model.faceC[f] = arms.faceC[f]
                model.faceColour[f] = arms.faceColour[f]
            }
            model.globalPriority = arms.globalPriority
        }
        points.forEachIndexed { i, (x, y, z) ->
            model.vertexX[firstPoint + i] = x
            model.vertexY[firstPoint + i] = y
            model.vertexZ[firstPoint + i] = z
            labels[firstPoint + i] = if (i < 4) HEAD_LABEL else CHEST_LABEL
        }
        faces.forEachIndexed { i, (a, b, c) ->
            model.faceA[firstFace + i] = firstPoint + a
            model.faceB[firstFace + i] = firstPoint + b
            model.faceC[firstFace + i] = firstPoint + c
            model.faceColour[firstFace + i] = SKIN.toShort()
        }
        model.vertexLabel = labels
        return model
    }

    /** The worn model of [slot] (24 / 78 man, 26 / 79 woman) set behind everything else in the definition; the client keeps the last one it reads. */
    fun withWornModel(item: ByteArray, slot: Int, model: Int): ByteArray {
        require(item.last() == 0.toByte() && slot in setOf(24, 26, 78, 79) && ModelArchive.isWide(model))
        val wide = byteArrayOf(ModelArchive.OBJ_WIDE_MODEL.toByte(), slot.toByte(), (model ushr 24).toByte(), (model ushr 16).toByte(), (model ushr 8).toByte(), model.toByte())
        return item.copyOf(item.size - 1) + wide + 0
    }

    private fun contains(item: ByteArray, piece: ByteArray) = (0..item.size - piece.size).any { at -> piece.indices.all { item[at + it] == piece[it] } }

    fun fill(item: ByteArray, slots: Map<Int, Int>): ByteArray =
        slots.entries.fold(item) { bytes, (slot, model) ->
            val next = withWornModel(bytes, slot, model)
            // Already there from an earlier run: the same six bytes.
            if (contains(bytes, next.copyOfRange(next.size - 7, next.size - 1))) bytes else next
        }

    /** The models body [id] gets, by slot; [item] = its definition, that tells which slot is the first free one. */
    fun slots(id: Int, item: ByteArray): Map<Int, Int> {
        val second = secondModels(item)
        fun free(slot: Int, third: Int, neck: Int) = if (second[slot].let { it == null || it == neck }) slot else third
        return linkedMapOf<Int, Int>().apply {
            if (id in MAN_BODIES) put(free(24, 78, MAN), MAN)
            if (id in MAN_BODIES_WITH_ARMS) put(78, MAN_WITH_ARMS)
            if (id in WOMAN_BODIES || id in WOMAN_BODIES_2) put(free(26, 79, WOMAN), WOMAN)
        }
    }

    /** The second worn models of an item definition: opcode 24 (man) and 26 (woman), as the wide opcode 240 too. */
    private fun secondModels(item: ByteArray): Map<Int, Int> {
        val def = ItemDef(0)
        def.decode(Unpooled.wrappedBuffer(item))
        return listOf(24 to def.maleSecondModel, 26 to def.femaleSecondModel).filter { it.second != -1 }.toMap()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.singleOrNull() in setOf("plan", "apply")) { "Usage: plan|apply" }
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            val arms = Rev667ModelDecoder.decode(ModelArchive.read(library, ARMS) ?: error("model $ARMS missing"))
            for ((id, model) in listOf(WOMAN to neck(true), MAN to neck(false), MAN_WITH_ARMS to neck(false, arms))) {
                val bytes = Rev667ModelEncoder.encode(model)
                val existing = if (id in ModelArchive.physicalIds(library)) ModelArchive.read(library, id) else null
                check(existing == null || existing.contentEquals(bytes)) { "model $id already holds something else; refusing" }
                if (existing == null) mutations += CacheMutation(ModelArchive.MODELS, id, 0, bytes, "neck model $id (${model.vertexCount} points, ${model.faceCount} faces)", null)
            }
            val body = ModelArchive.read(library, GOD_PLATEBODY) ?: error("model $GOD_PLATEBODY missing")
            closeWrist(Rev667ModelDecoder.decode(body))?.let {
                println("MODEL $GOD_PLATEBODY forearm up to the sleeve")
                mutations += CacheMutation(ModelArchive.MODELS, GOD_PLATEBODY, 0, Rev667ModelEncoder.encode(it), "forearm of the god platebodies up to the sleeve", CacheItemProbeTool.sha1(body))
            }
            for (id in (WOMAN_BODIES + WOMAN_BODIES_2 + MAN_BODIES + MAN_BODIES_WITH_ARMS).distinct().sorted()) {
                val current = library.data(ITEM_INDEX, id ushr 8, id and 0xFF) ?: error("item $id missing")
                val slots = slots(id, current)
                val wanted = fill(current, slots)
                if (wanted.contentEquals(current)) continue
                println("ITEM $id $slots")
                mutations += CacheMutation(ITEM_INDEX, id ushr 8, id and 0xFF, wanted, "neck under the head of body $id", CacheItemProbeTool.sha1(current))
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
