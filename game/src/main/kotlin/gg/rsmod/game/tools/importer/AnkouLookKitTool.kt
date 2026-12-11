package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream

/**
 * INTRO-NIEUW/17 (Character Creator v3.1, goedgekeurd 11-12; punt 28/29): de Legendary Looks (Toxic/Frost Ankou + kandidaten
 * Void/Gilded) als EIGEN lichaamsdelen (identity kits, config-archief 2 groep 3), GEEN item. Modellen = de Ankou-set uit onze
 * cache (OSRS-import 23432-23440): masker 48871/48949 (chathead 48956), top 48995+29538 / 49011, mouwen 49005 / 49019,
 * handschoenen 48799/48803, broek 49022/49036, sokken 48982/48990. Een kit per lichaamsdeel, zodat uitrusting alleen zijn
 * eigen deel bedekt (helm = kop, platebody = romp (+ armen als het item ze weghaalt), enz.) en de rest van de look blijft.
 * Kaak = lege kit (geen model: IDKType.model() geeft null, isModelLoaded true) zodat er geen baard door het masker steekt.
 * Kleur: elke bronkleur krijgt de tint/verzadiging van de look, lichtheid x1.08 + 5 (zelfde rekensom als ontwerp-looks-v31.png,
 * make_looks_v31.render_look); de doorzichtigheid (alpha 150) zit al in de modellen. Alle kits 'niet kiesbaar' (code 3), zodat
 * het oude 1028-venster ze niet toont.
 *
 * Kit-id = FIRST_KIT + (look * 2 + gender) * 7 + deel (deel 0 kop, 1 kaak, 2 romp, 3 armen, 4 handen, 5 benen, 6 voeten).
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.AnkouLookKitTool [--apply]` - beide caches, een transactie;
 * opnieuw draaien vervangt alleen zijn eigen kits (de bestaande 0-651 worden nooit aangeraakt).
 */
object AnkouLookKitTool {
    const val INDEX_CONFIG = 2
    const val GROUP_IDK = 3
    /** 11-12: de cache heeft kits 0-651 (gemeten in INTRO-NIEUW kopje 2). */
    const val FIRST_KIT = gg.rsmod.game.model.LegendaryLooks.FIRST_KIT
    const val PARTS = gg.rsmod.game.model.LegendaryLooks.PARTS

    data class Look(
        val name: String,
        /** tint 0-1 (zoals make_looks_v31.LOOKS) */
        val hue: Double,
        val sat: Double,
        /** true = alleen kandidaat (nog niet gekozen door de eigenaar): wel in de cache, niet in het venster */
        val candidate: Boolean,
    )

    val LOOKS =
        listOf(
            Look("Toxic Ankou", 0.30, 0.85, false),
            Look("Frost Ankou", 0.50, 0.80, false),
            Look("Void Ankou", 0.77, 0.80, true),
            Look("Gilded Ankou", 0.13, 0.85, true),
        )

    /** modellen per deel [kop, kaak, romp, armen, handen, benen, voeten]; null = lege kit */
    private val MALE: List<IntArray?> =
        listOf(intArrayOf(48871), null, intArrayOf(48995, 29538), intArrayOf(49005), intArrayOf(48799), intArrayOf(49022), intArrayOf(48982))
    private val FEMALE: List<IntArray?> =
        listOf(intArrayOf(48949), null, intArrayOf(49011), intArrayOf(49019), intArrayOf(48803), intArrayOf(49036), intArrayOf(48990))
    const val CHATHEAD = 48956

    /** alle bronkleuren in deze modellen (modelfaces.py 11-12); 4550 = de huid-bron (4,3,70) in de nekvuller 29538 */
    val SOURCE_COLOURS = intArrayOf(960, 13541, 14554, 12500, 12492, 13532, 4550)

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
        val s = (src shr 7) and 7
        val l = src and 127
        val h2 = ((look.hue * 64).let { Math.round(it).toInt() }) and 63
        val satFrac = minOf(1.0, look.sat * (0.55 + 0.45 * (s / 7.0)) + 0.15)
        val s2 = minOf(7, (satFrac * 8).toInt())
        val l2 = minOf(120, Math.round(l * 1.08 + 5).toInt())
        return (h2 shl 10) or (s2 shl 7) or l2
    }

    fun encode(
        lookIndex: Int,
        female: Boolean,
        part: Int,
    ): ByteArray {
        val look = LOOKS[lookIndex]
        val out = ByteArrayOutputStream()
        fun p1(v: Int) = out.write(v and 0xFF)
        fun p2(v: Int) {
            p1(v shr 8)
            p1(v)
        }
        p1(1)
        p1(part + if (female) 7 else 0)
        val models = (if (female) FEMALE else MALE)[part]
        if (models != null) {
            p1(2)
            p1(models.size)
            models.forEach { p2(it) }
        }
        p1(3) // niet kiesbaar in het oude 1028-venster
        p1(40)
        p1(SOURCE_COLOURS.size)
        SOURCE_COLOURS.forEach {
            p2(it)
            p2(recolour(it, look))
        }
        if (part == 0) {
            p1(60)
            p2(CHATHEAD)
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

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations = ArrayList<CacheMutation>()
        try {
            val existing = library.index(INDEX_CONFIG).archive(GROUP_IDK)?.fileIds()?.toList() ?: emptyList()
            val ours = FIRST_KIT..LAST_KIT
            val foreign = existing.filter { it >= FIRST_KIT && it !in ours }
            check(foreign.isEmpty()) { "kits $foreign above $FIRST_KIT are not ours - refusing" }
            println("cache kits: ${existing.size} (max ${existing.maxOrNull()}); ours $FIRST_KIT..$LAST_KIT")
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
        println("PREFLIGHT transaction=${transaction.id} kits=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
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
