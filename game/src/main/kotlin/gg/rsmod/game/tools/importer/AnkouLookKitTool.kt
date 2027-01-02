package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream

/**
 * INTRO-NIEUW/17 (Character Creator v3.1, goedgekeurd 11-12; punt 28/29): de Legendary Looks als EIGEN lichaamsdelen (identity
 * kits, config-archief 2 groep 3), GEEN item. Een kit per lichaamsdeel, zodat uitrusting alleen zijn eigen deel bedekt (helm = kop,
 * platebody = romp (+ armen als het item ze weghaalt), enz.) en de rest van de look blijft. Kaak = lege kit (geen model:
 * IDKType.model() geeft null, isModelLoaded true) zodat er geen baard door het masker/de kap steekt. Alle kits 'niet kiesbaar'
 * (code 3), zodat het oude 1028-venster ze niet toont.
 *
 * Sets (CHARCUST-SETS-1912, eigenaar 19-12: "bij special naast de Ankou-set meer unieke stijlen, mummy-set, ghost-set, diverse
 * kleuren, goed gedragen zoals de Ankou-set"):
 * - ANKOU = de Ankou-set uit onze cache (OSRS-import 23432-23440): masker 48871/48949 (chathead 48956), top 48995+29538 / 49011,
 *   mouwen 49005 / 49019, handschoenen 48799/48803, broek 49022/49036, sokken 48982/48990. Kleur: elke bronkleur krijgt de
 *   tint/verzadiging van de look, lichtheid x1.08 + 5 (make_looks_v31.render_look); de doorzichtigheid (alpha 150) zit al in de
 *   modellen. DEZE kits (looks 0-3, 652-707) blijven byte-gelijk.
 * - MUMMY = Mummy's head/body/hands/legs/feet (OSRS 20080-20092, bij ons 23546/23540/23544/23548/23542, zelfde opbouw als Ankou:
 *   romp + aparte mouwen + nekvuller 29538). De nekvuller (huid 4550) krijgt de windselkleur 8381.
 * - GHOST = de 667 Ghostly robes 6106-6110 (kap 8391+8381 / 8392+8387, chathead 39614/39130; doorzichtig, alpha 137). De robe-top
 *   8383/8389 heeft de mouwen in hetzelfde model: [GHOST_SPLIT] knipt hem in een romp- en een mouwenmodel (vlakken op de armlabels
 *   17-26 = mouw), anders zou een top die de armen laat staan kale/lege armen geven. Het gezicht in de kap blijft huid (4550/4540),
 *   die krijgt via [gg.rsmod.game.model.LegendaryLooks.Look.skin] de spookkleur.
 *
 * - SKELETON, ZOMBIE, PHANTOM, WITCHDOCTOR (owner 1-1-2027: 'en meer special looks') = the costumes 9921-9925, 7592-7596, 15422-15425
 *   (Christmas ghost, here a dark Reaper), and 20044-20046 as the game wears them; a part the costume does not have is the plain
 *   arm, hand or boot of the makeover mage in its colours.
 *
 * The hood of the ghost and the skull leave the jaw open and the witch doctor's mask is only a front (SPELER-20270102-6, -7, -8): the men get
 * the clean-shaven jaw of the game, in bone for the skeletons, and the witch doctor a head with short hair behind his mask ([SetModels.jaw], [SetModels.behind]).
 *
 * Kit-id = LegendaryLooks.kitId (deel 0 kop, 1 kaak, 2 romp, 3 armen, 4 handen, 5 benen, 6 voeten).
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.AnkouLookKitTool [--apply]` - beide caches, een transactie;
 * opnieuw draaien vervangt alleen zijn eigen kits/modellen (de bestaande kits 0-651 worden nooit aangeraakt).
 */
object AnkouLookKitTool {
    const val INDEX_CONFIG = 2
    const val GROUP_IDK = 3
    const val INDEX_MODELS = 7

    /** 11-12: de cache heeft kits 0-651 (gemeten in INTRO-NIEUW kopje 2). */
    const val FIRST_KIT = gg.rsmod.game.model.LegendaryLooks.FIRST_KIT
    const val PARTS = gg.rsmod.game.model.LegendaryLooks.PARTS

    enum class Set { ANKOU, MUMMY, GHOST, SKELETON, ZOMBIE, PHANTOM, WITCHDOCTOR }

    /** HUE = tint/verzadiging van de look op elke bronkleur (Ankou-rekensom); FIXED = elke kledingkleur wordt [fixed]; NONE = eigen kleuren. */
    enum class Paint { HUE, FIXED, NONE }

    data class Look(
        val name: String,
        /** tint 0-1 (zoals make_looks_v31.LOOKS) */
        val hue: Double,
        val sat: Double,
        /** true = alleen kandidaat (nog niet gekozen door de eigenaar): wel in de cache, niet te koop */
        val candidate: Boolean,
        val set: Set = Set.ANKOU,
        val paint: Paint = Paint.HUE,
        /** [Paint.FIXED]: de hsl16-kleur van alle kleding */
        val fixed: Int = 0,
        /** colours of this look alone; they go before those of its set */
        val swaps: Map<Int, Int> = emptyMap(),
    )

    fun hsl16(
        h: Int,
        s: Int,
        l: Int,
    ): Int = (h shl 10) or (s shl 7) or l

    /** every colour of the Christmas ghost but the black of its face (37890) */
    private val PHANTOM_COLOURS =
        listOf(
            37898, 37918, 37923, 37928, 37933, 37938, 37943, 37945, 37946, 37948, 37949, 37951, 37952, 37953, 37954, 37955, 37956, 37957, 37958, 37960,
            37961, 37963, 37964, 37965, 37966, 37967, 37968, 37969, 37971, 37973, 37974, 37977, 43028, 43038, 43044, 43048, 43053, 43058, 43078,
        )

    val LOOKS =
        listOf(
            Look("Toxic Ankou", 0.30, 0.85, false),
            Look("Frost Ankou", 0.50, 0.80, false),
            Look("Void Ankou", 0.77, 0.80, true),
            Look("Gilded Ankou", 0.13, 0.85, true),
            Look("Mummy", 0.125, 0.15, false, Set.MUMMY, Paint.NONE),
            Look("Pharaoh Mummy", 0.11, 0.85, false, Set.MUMMY, Paint.HUE),
            Look("Ghost", 0.56, 0.1, false, Set.GHOST, Paint.FIXED, hsl16(36, 1, 104)),
            Look("Ecto Ghost", 0.30, 0.9, false, Set.GHOST, Paint.FIXED, hsl16(19, 6, 74)),
            Look("Shadow Ghost", 0.70, 0.4, false, Set.GHOST, Paint.FIXED, hsl16(45, 3, 30)),
            Look("Skeleton", 0.0, 0.0, false, Set.SKELETON, Paint.NONE),
            Look("Blood Skeleton", 0.0, 1.0, false, Set.SKELETON, Paint.NONE,
                swaps = mapOf(127 to hsl16(0, 7, 48), 123 to hsl16(0, 7, 46), 121 to hsl16(0, 7, 44), 70 to hsl16(0, 7, 26), 59515 to hsl16(0, 7, 48))),
            Look("Zombie", 0.2, 1.0, false, Set.ZOMBIE, Paint.NONE),
            // 4550 = the wrist (29538), not see-through like the rest: darker, so that it does not stand out
            Look("Crimson Ankou", 0.985, 0.9, false, swaps = mapOf(4550 to hsl16(63, 6, 28))),
            Look("Reaper", 0.66, 0.1, false, Set.PHANTOM, Paint.NONE, swaps = PHANTOM_COLOURS.associateWith { hsl16(42, 1, maxOf(4, (it and 127) * 24 / 100)) }),
            Look("Witch Doctor", 0.0, 0.0, false, Set.WITCHDOCTOR, Paint.NONE),
        )

    /** een kit-deel: modellen of null (lege kit); negatief model = [GHOST_SPLIT]-model (zie [splitModel]) */
    class SetModels(
        val male: List<IntArray?>,
        val female: List<IntArray?>,
        val chatheadMale: Int,
        val chatheadFemale: Int,
        /** bronkleuren die de look verft; de rest (huid, ogen) blijft */
        val sourceColours: IntArray,
        /** vaste vervangingen voor elke look van deze set (bv. nekvuller-huid -> windsel) */
        val fixedSwaps: Map<Int, Int> = emptyMap(),
        /** the men of this set need a jaw of their own: nothing of their head covers it */
        val jaw: Boolean = false,
        /** the colour of the skull (before [Look.swaps]); its jaw gets it too. -1 = a jaw of skin */
        val bone: Int = -1,
        /** chathead per sex that goes with the second model of the head */
        val behind: IntArray = intArrayOf(),
    )

    /** The clean-shaven jaw of the game (kit 14): body model and chathead. */
    const val JAW = 246
    const val JAW_CHATHEAD = 39223
    private val SKIN = intArrayOf(4550, 4540)

    /** modellen per deel [kop, kaak, romp, armen, handen, benen, voeten]; null = lege kit */
    private val ANKOU_MODELS =
        SetModels(
            male = listOf(intArrayOf(48871), null, intArrayOf(48995, 29538), intArrayOf(49005), intArrayOf(48799), intArrayOf(49022), intArrayOf(48982)),
            female = listOf(intArrayOf(48949), null, intArrayOf(49011), intArrayOf(49019), intArrayOf(48803), intArrayOf(49036), intArrayOf(48990)),
            chatheadMale = 48956,
            chatheadFemale = 48956,
            // alle bronkleuren in deze modellen (modelfaces.py 11-12); 4550 = de huid-bron (4,3,70) in de nekvuller 29538
            sourceColours = intArrayOf(960, 13541, 14554, 12500, 12492, 13532, 4550),
        )

    private val MUMMY_MODELS =
        SetModels(
            male = listOf(intArrayOf(50563), null, intArrayOf(50448, 29538), intArrayOf(50449), intArrayOf(50555), intArrayOf(50571), intArrayOf(50525)),
            female = listOf(intArrayOf(50564), null, intArrayOf(50459), intArrayOf(50460), intArrayOf(50557), intArrayOf(50572), intArrayOf(50534)),
            chatheadMale = 50565,
            chatheadFemale = 50565,
            // modelfaces.py 19-12 over alle mummy-modellen; 24 en 920 = de donkere ogen/naden in de kop (blijven)
            sourceColours = intArrayOf(14387, 7510, 7502, 7506, 8381, 9686, 8084, 103),
            fixedSwaps = mapOf(4550 to 8381),
        )

    /** [GHOST_SPLIT] index -> (bronmodel, mouw?) */
    val GHOST_SPLIT_SOURCES = listOf(8383 to false, 8383 to true, 8389 to false, 8389 to true)

    private val GHOST_MODELS =
        SetModels(
            male = listOf(intArrayOf(8391, 8381), null, intArrayOf(-1), intArrayOf(-2), intArrayOf(8379), intArrayOf(8382), intArrayOf(8380)),
            female = listOf(intArrayOf(8392, 8387), null, intArrayOf(-3), intArrayOf(-4), intArrayOf(8385), intArrayOf(8388), intArrayOf(8386)),
            chatheadMale = 39614,
            chatheadFemale = 39130,
            // 10266 = de robe (alle delen), 40099 = de rand van de vrouwenkap; 38015 = de kaprand in de chatheads
            sourceColours = intArrayOf(10266, 40099, 38015),
            jaw = true,
        )

    private fun parts(vararg models: Int): List<IntArray?> = models.mapIndexed { part, model -> if (part == 1) null else intArrayOf(model) }

    /** the plain hands and boots of the makeover mage (kits 34, 68, 42 and 80), for a costume without */
    private const val HANDS_M = 10218
    private const val HANDS_F = 10706
    private const val BOOTS_M = 181
    private const val BOOTS_F = 360
    private const val BOOT = 4626

    private fun costume(
        male: List<IntArray?>,
        female: List<IntArray?>,
        chatheadMale: Int,
        chatheadFemale: Int,
        vararg swaps: Pair<Int, Int>,
        jaw: Boolean = false,
        bone: Int = -1,
        behind: IntArray = intArrayOf(),
    ) = SetModels(male, female, chatheadMale, chatheadFemale, intArrayOf(), swaps.toMap(), jaw, bone, behind)

    // the skin behind the mask and in the neck is black, like the rest of the suit
    private val SKELETON_MODELS =
        costume(parts(19178, -1, 19183, 19172, 19176, 19180, 19174), parts(19194, -1, 19199, 19188, 19192, 19196, 19190), 39956, 38911, 4550 to 0, 4540 to 0,
            jaw = true, bone = 121)

    // the shirt has no sleeves of its own: plain short ones (kits 26 and 61) in its cloth, with green arms
    private val ZOMBIE_MODELS =
        costume(parts(13924, -1, 13926, 151, 13331, 13925, 13332), parts(13928, -1, 13348, 332, 13338, 13347, 13340), 39704, 39148, 8741 to 12, 4550 to 14228)

    private val PHANTOM_MODELS =
        costume(parts(51306, -1, 51309, 51305, HANDS_M, 51307, BOOTS_M), parts(51319, -1, 51321, 51318, HANDS_F, 51320, BOOTS_F), 51153, 51153,
            4550 to hsl16(42, 1, 16), BOOT to hsl16(42, 1, 10))

    private val WITCHDOCTOR_MODELS =
        costume(parts(62088, -1, 62091, 62087, HANDS_M, 62089, BOOTS_M).withHead(215), parts(62095, -1, 62097, 62094, HANDS_F, 62096, BOOTS_F).withHead(391), 62084, 61571,
            BOOT to 12607, jaw = true, behind = intArrayOf(39836, 39014))

    /** [hair] = a head with short hair of the game (kits 5 and 51) behind the mask. */
    private fun List<IntArray?>.withHead(hair: Int): List<IntArray?> = mapIndexed { part, models -> if (part == 0) models!! + hair else models }

    fun models(set: Set): SetModels =
        when (set) {
            Set.ANKOU -> ANKOU_MODELS
            Set.MUMMY -> MUMMY_MODELS
            Set.GHOST -> GHOST_MODELS
            Set.SKELETON -> SKELETON_MODELS
            Set.ZOMBIE -> ZOMBIE_MODELS
            Set.PHANTOM -> PHANTOM_MODELS
            Set.WITCHDOCTOR -> WITCHDOCTOR_MODELS
        }

    /**
     * De vier model-ids voor de geknipte ghost-robe (man romp, man mouwen, vrouw romp, vrouw mouwen). Kit-code 2 is een u16
     * (IDKType.decode: meshes[i] = g2), maar de census van 19-12 vond GEEN vrij gat <= 0xFFFF (0..71223 allemaal bezet). Daarom
     * vier oude 667-modellen die nergens meer gebruikt worden: in beide caches door geen enkele definitie verwezen
     * (ModelNamespaceCensusTool physical-but-unreferenced), niet in OSRS_IMPORT_MASTER, niet in een import-journal, hun nummer
     * staat nergens in server/data/client-bron. Het hulpmiddel overschrijft zo'n id alleen als hij nog byte-gelijk is aan het
     * origineel in [ORIGINAL_667] (of al ons eigen model is); de journal bewaart het origineel (terugzetten kan).
     */
    val GHOST_SPLIT = intArrayOf(64090, 63796, 63795, 63794)

    val ORIGINAL_667: String get() = gg.rsmod.game.RspsPaths.root("reference/openrs2_667/cache")

    /** de 667 armlabels (mouwen 17-26, gemeten in 49005 = Ankou-mouwen) */
    val ARM_LABELS = 17..26

    const val CHATHEAD = 48956

    /** Ankou: alle bronkleuren (oude naam, tests) */
    val SOURCE_COLOURS: IntArray get() = ANKOU_MODELS.sourceColours

    fun kitId(
        look: Int,
        female: Boolean,
        part: Int,
    ): Int = gg.rsmod.game.model.LegendaryLooks.kitId(look, female, part)

    val LAST_KIT = gg.rsmod.game.model.LegendaryLooks.LAST_KIT

    fun recolour(
        src: Int,
        look: Look,
    ): Int {
        if (look.paint == Paint.FIXED) return look.fixed
        val s = (src shr 7) and 7
        val l = src and 127
        val h2 = ((look.hue * 64).let { Math.round(it).toInt() }) and 63
        val satFrac = minOf(1.0, look.sat * (0.55 + 0.45 * (s / 7.0)) + 0.15)
        val s2 = minOf(7, (satFrac * 8).toInt())
        val l2 = minOf(120, Math.round(l * 1.08 + 5).toInt())
        return (h2 shl 10) or (s2 shl 7) or l2
    }

    /** de kleurvervangingen (bron -> doel) van een look, in vaste volgorde */
    fun swaps(look: Look): List<Pair<Int, Int>> {
        val m = models(look.set)
        val painted = if (look.paint == Paint.NONE) emptyList() else m.sourceColours.map { it to recolour(it, look) }
        val fixed = m.fixedSwaps.map { (src, dst) -> src to if (look.paint == Paint.NONE) dst else recolour(dst, look) }
        val all = fixed.filter { (src, _) -> painted.none { it.first == src } } + painted
        return if (look.swaps.isEmpty()) all else all.filter { it.first !in look.swaps } + look.swaps.toList()
    }

    fun encode(
        lookIndex: Int,
        female: Boolean,
        part: Int,
    ): ByteArray {
        val look = LOOKS[lookIndex]
        val set = models(look.set)
        val out = ByteArrayOutputStream()
        fun p1(v: Int) = out.write(v and 0xFF)
        fun p2(v: Int) {
            p1(v shr 8)
            p1(v)
        }
        p1(1)
        p1(part + if (female) 7 else 0)
        val jaw = part == 1 && !female && set.jaw
        val models = if (jaw) intArrayOf(JAW) else (if (female) set.female else set.male)[part]
        if (models != null) {
            p1(2)
            p1(models.size)
            models.forEach { p2(if (it < 0) GHOST_SPLIT[-it - 1] else it) }
        }
        p1(3) // niet kiesbaar in het oude 1028-venster
        val swaps = if (!jaw) swaps(look) else if (set.bone < 0) emptyList() else SKIN.map { it to (look.swaps[set.bone] ?: set.bone) }
        if (swaps.isNotEmpty()) {
            p1(40)
            p1(swaps.size)
            swaps.forEach { (src, dst) ->
                p2(src)
                p2(dst)
            }
        }
        if (part == 0) {
            p1(60)
            p2(if (female) set.chatheadFemale else set.chatheadMale)
            if (set.behind.isNotEmpty()) {
                p1(61)
                p2(set.behind[if (female) 1 else 0])
            }
        } else if (jaw) {
            p1(60)
            p2(JAW_CHATHEAD)
        }
        p1(0)
        return out.toByteArray()
    }

    /** Leest de body-part byte (code 1) en het aantal modellen (code 2) terug - controle op het eigen formaat. */
    fun decodeCheck(bytes: ByteArray): Pair<Int, Int> {
        var p = 0
        var bodyPart = -1
        var models = 0
        while (true) {
            val code = bytes[p++].toInt() and 0xFF
            when (code) {
                0 -> return bodyPart to models
                1 -> bodyPart = bytes[p++].toInt() and 0xFF
                2 -> {
                    models = bytes[p++].toInt() and 0xFF
                    p += 2 * models
                }
                3 -> Unit
                40 -> p += 1 + 4 * (bytes[p].toInt() and 0xFF)
                in 60..69 -> p += 2
                else -> error("unknown idk code $code")
            }
        }
    }

    /**
     * Knipt een robe-top met ingebouwde mouwen: [sleeves] = alleen de vlakken waarvan alle drie hoekpunten een armlabel hebben,
     * anders de rest. Alle hoekpunten blijven (ongebruikte hoekpunten tekent de client niet), labels/alpha/prioriteit per vlak mee.
     */
    fun splitModel(
        model: ModelData,
        sleeves: Boolean,
    ): ModelData {
        val labels = requireNotNull(model.vertexLabel) { "model without vertex labels" }
        require(model.texSpaceCount == 0 && (model.faceTexture?.all { it.toInt() == -1 } != false)) { "textured robe: not supported" }
        val keep =
            (0 until model.faceCount).filter { f ->
                val arm = listOf(model.faceA[f], model.faceB[f], model.faceC[f]).all { labels[it] in ARM_LABELS }
                arm == sleeves
            }
        val out = ModelData(model.vertexCount, keep.size, 0)
        // 667 mesh version 14/15 only changes the texture-space sizes (Mesh.decodeNew); untextured (checked above) = same bytes as 13
        out.version = if (model.version >= 14) 13 else model.version
        for (v in 0 until model.vertexCount) {
            out.vertexX[v] = model.vertexX[v]
            out.vertexY[v] = model.vertexY[v]
            out.vertexZ[v] = model.vertexZ[v]
        }
        keep.forEachIndexed { i, f ->
            out.faceA[i] = model.faceA[f]
            out.faceB[i] = model.faceB[f]
            out.faceC[i] = model.faceC[f]
            out.faceColour[i] = model.faceColour[f]
        }
        out.vertexLabel = labels.clone()
        out.shadingType = model.shadingType?.let { s -> ByteArray(keep.size) { s[keep[it]] } }
        out.faceAlpha = model.faceAlpha?.let { a -> ByteArray(keep.size) { a[keep[it]] } }
        out.faceLabel = model.faceLabel?.let { l -> IntArray(keep.size) { l[keep[it]] } }
        out.facePriority = model.facePriority?.let { p -> ByteArray(keep.size) { p[keep[it]] } }
        out.globalPriority = model.globalPriority
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations = ArrayList<CacheMutation>()
        try {
            val existing = library.index(INDEX_CONFIG).archive(GROUP_IDK)?.fileIds()?.toList() ?: emptyList()
            val bare = gg.rsmod.game.model.BareKits.run { FIRST until FIRST + COUNT }
            val foreign = existing.filter { it >= FIRST_KIT && it !in bare && it !in gg.rsmod.game.model.LegendaryLooks.RETIRED_KITS && !gg.rsmod.game.model.LegendaryLooks.isLegendaryKit(it) }
            check(foreign.isEmpty()) { "kits $foreign above $FIRST_KIT are not ours - refusing" }
            println("cache kits: ${existing.size} (max ${existing.maxOrNull()}); ours $FIRST_KIT..$LAST_KIT")
            // de geknipte ghost-robe
            val split =
                GHOST_SPLIT_SOURCES.map { (src, sleeves) ->
                    val model = Rev667ModelDecoder.decode(requireNotNull(ModelArchive.read(library, src)) { "model $src missing" })
                    val cut = splitModel(model, sleeves)
                    val bytes = Rev667ModelEncoder.encode(cut)
                    check(ModelConvertTool.compare(cut, Rev667ModelDecoder.decode(bytes)).isEmpty()) { "split $src round-trip" }
                    println("SPLIT $src ${if (sleeves) "sleeves" else "torso"}: faces ${cut.faceCount}/${model.faceCount}")
                    bytes
                }
            if (GHOST_SPLIT.any { it < 0 }) {
                val targets = OsrsItemImportTool.TARGETS
                val census = ModelNamespaceCensusTool.census(targets[0], targets[1], java.io.File(OsrsItemImportTool.ASSET_MAP))
                val pick = OsrsItemImportTool.meshModelCandidates(census).filter { it <= 0xFFFF }.take(4)
                println("PICK GHOST_SPLIT = $pick (zet ze in GHOST_SPLIT en draai opnieuw)")
                check(!apply) { "GHOST_SPLIT not chosen yet" }
                return
            }
            val original = CacheLibrary(ORIGINAL_667)
            val originals = try { GHOST_SPLIT.map { ModelArchive.read(original, it) } } finally { original.close() }
            GHOST_SPLIT.forEachIndexed { i, id ->
                val current = ModelArchive.read(library, id)
                check(current == null || current.contentEquals(split[i]) || current.contentEquals(originals[i])) {
                    "model $id is not free, not ours and not the unused 667 original - refusing"
                }
                mutations += CacheMutation(INDEX_MODELS, id, 0, split[i], "ghost robe split ${GHOST_SPLIT_SOURCES[i]} -> $id",
                    expectedCurrentSha1 = current?.let(CacheItemProbeTool::sha1))
            }
            LOOKS.indices.forEach { li ->
                listOf(false, true).forEach { female ->
                    (0 until PARTS).forEach { part ->
                        val id = kitId(li, female, part)
                        val bytes = encode(li, female, part)
                        val (bp, n) = decodeCheck(bytes)
                        check(bp == part + if (female) 7 else 0) { "body part mismatch kit $id" }
                        val current = library.data(INDEX_CONFIG, GROUP_IDK, id)
                        mutations +=
                            CacheMutation(
                                INDEX_CONFIG,
                                GROUP_IDK,
                                id,
                                bytes,
                                "idk $id ${LOOKS[li].name} ${if (female) "female" else "male"} part $part ($n models)",
                                expectedCurrentSha1 = current?.let(CacheItemProbeTool::sha1),
                            )
                    }
                }
            }
        } finally {
            library.close()
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write kits $FIRST_KIT..$LAST_KIT")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
