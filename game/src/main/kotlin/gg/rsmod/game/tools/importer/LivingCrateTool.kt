package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.NpcDef
import io.netty.buffer.Unpooled
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * LEVENDE-CRATES-2912 (owner 29-12: "t moet echt speciaal zijn"): the three Store boxes as little monsters. Each is the cache's own Mimic (npc
 * 14402: its mesh, stance and light) made small, in the colours of its box, with no options and no combat level. The Mimic itself is not
 * touched. It has no dialogue head, so its chest without the tentacles becomes one, shared by the three.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.LivingCrateTool [--apply]` - both caches, one transaction; a re-run replaces only its own
 * npcs and head.
 */
object LivingCrateTool {
    const val MIMIC_MODEL = 58606
    private const val BAS = 2208
    private const val AMBIENT = 7
    private const val CONTRAST = 100

    /** Of 128: the Mimic is 120 and five tiles wide. */
    private const val SCALE = 36
    private const val INDEX_NPC = NpcOptionsTool.INDEX_NPC
    private const val HEAD_IDENTITY = "living-crate-head"

    /** The chest of the Mimic ends here (y grows downwards); below it are only tentacles. */
    private const val CHEST_BOTTOM = -860

    class Crate(val npc: Int, val name: String, val colours: Map<Int, Int>)

    val CRATES =
        listOf(
            Crate(
                16210,
                "Dead Rich Crate",
                mapOf(
                    7060 to 12, 7054 to 9, 7062 to 13, 5006 to 9, 6034 to 11, 7064 to 14, 6036 to 12, 7068 to 16,
                    5002 to 7, 43063 to 7987, 43053 to 7977, 43049 to 7973, 43072 to 7996, 43059 to 7983, 43045 to 7969, 43067 to 7991,
                    20416 to 950, 10035 to 942, 11195 to 945, 33666 to 5, 33668 to 7, 33672 to 11,
                ),
            ),
            Crate(
                16211,
                "Death Crate",
                mapOf(
                    7060 to 13, 7054 to 10, 7062 to 14, 5006 to 10, 6034 to 12, 7064 to 15, 6036 to 13, 7068 to 17,
                    5002 to 8, 43063 to 799, 43053 to 794, 43049 to 792, 43072 to 804, 43059 to 797, 43045 to 790, 43067 to 801,
                    20416 to 109, 10035 to 96, 11195 to 104, 33666 to 647, 33668 to 649, 33672 to 653, 58904 to 792, 58780 to 796,
                    54678 to 790, 58646 to 790, 58642 to 786, 58900 to 788,
                ),
            ),
            Crate(
                16212,
                "Dead Cold Chest",
                mapOf(
                    7060 to 34379, 7054 to 34367, 7062 to 34383, 5006 to 34367, 6034 to 34375, 7064 to 34387, 6036 to 34379, 7068 to 34395,
                    5002 to 34359, 43063 to 36331, 43053 to 36321, 43049 to 36317, 43072 to 36340, 43059 to 36327, 43045 to 36313, 43067 to 36335,
                    20416 to 35776, 10035 to 35763, 11195 to 35771, 33666 to 35488, 33668 to 35490, 33672 to 35494, 9544 to 34022, 9560 to 34038,
                    9552 to 34030, 58904 to 37536, 58780 to 37540, 54678 to 37534, 58646 to 37534, 58642 to 37530, 58900 to 37532,
                ),
            ),
        )

    fun encode(
        crate: Crate,
        head: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        fun p1(v: Int) = out.write(v and 0xFF)
        fun p2(v: Int) {
            p1(v shr 8)
            p1(v)
        }
        p1(1)
        p1(1)
        p2(MIMIC_MODEL)
        p1(2)
        out.write(crate.name.toByteArray(Charsets.ISO_8859_1))
        p1(0)
        p1(12)
        p1(1)
        p1(40)
        p1(crate.colours.size)
        crate.colours.forEach { (from, to) ->
            p2(from)
            p2(to)
        }
        if (head > 0xFFFF) {
            p1(242)
            p1(1)
            p2(head ushr 16)
            p2(head)
        } else {
            p1(60)
            p1(1)
            p2(head)
        }
        p1(95)
        p2(0) // no combat level shown
        p1(97)
        p2(SCALE)
        p1(98)
        p2(SCALE)
        p1(100)
        p1(AMBIENT)
        p1(101)
        p1(CONTRAST)
        p1(127)
        p2(BAS)
        p1(0)
        return out.toByteArray()
    }

    private fun headMesh(library: CacheLibrary): ByteArray {
        val mimic = PetMeshes.fine(TexturedMesh667.decode(requireNotNull(ModelArchive.read(library, MIMIC_MODEL)) { "model $MIMIC_MODEL missing" }))
        return PetMeshes.head(PetMeshes.cut(mimic) { mimic.vertices[it][1] <= CHEST_BOTTOM }).encode()
    }

    /** The model id of the head written before, from the asset map. */
    private fun madeHead(map: File): Int? =
        Regex("upstream_id: $HEAD_IDENTITY\\s+local_id: (\\d+)").find(map.readText())?.groupValues?.get(1)?.toInt()

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val assetMap = File(OsrsItemImportTool.ASSET_MAP)
        val mutations = ArrayList<CacheMutation>()
        val made = madeHead(assetMap)
        val head: Int
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            val mesh = headMesh(library)
            head =
                made ?: ModelNamespaceCensusTool.census(OsrsItemImportTool.TARGETS[0], OsrsItemImportTool.TARGETS[1], assetMap).let { census ->
                    check(census.physicalDivergentIds.isEmpty() && census.referencedDivergentIds.isEmpty()) { "target caches diverge" }
                    ModelIdAllocator.resolveFromCandidates(HEAD_IDENTITY, "head", emptyMap(), OsrsItemImportTool.meshModelCandidates(census), HashSet())
                }
            val current = if (made == null) null else ModelArchive.read(library, head)
            if (current == null || !current.contentEquals(mesh)) {
                mutations += CacheMutation(ModelArchive.MODELS, head, 0, mesh, "LEVENDE-CRATES-2912 head model $head", current?.let(CacheItemProbeTool::sha1))
            }
            for (crate in CRATES) {
                val bytes = encode(crate, head)
                val check = NpcDef(crate.npc).also { it.decode(Unpooled.wrappedBuffer(bytes)) }
                check(check.name == crate.name && check.basId == BAS && check.size == 1) { "re-decode mismatch of ${crate.name}" }
                val group = crate.npc ushr 7
                val file = crate.npc and 0x7F
                val old = library.data(INDEX_NPC, group, file)
                if (old != null) {
                    val name = NpcDef(crate.npc).also { it.decode(Unpooled.wrappedBuffer(old)) }.name
                    check(name == crate.name) { "npc ${crate.npc} already holds '$name' - refusing to overwrite another npc" }
                    if (old.contentEquals(bytes)) continue
                }
                mutations += CacheMutation(INDEX_NPC, group, file, bytes, "LEVENDE-CRATES-2912 npc ${crate.npc} ${crate.name}", old?.let(CacheItemProbeTool::sha1))
            }
        } finally {
            library.close()
        }
        println("PLAN head model $head (${if (made == null) "new" else "made before"}), npcs ${CRATES.map { it.npc }}")
        if (DonatorPetTool.commit(mutations, apply, "LIVING_CRATES") && made == null) {
            val text = assetMap.readText()
            assetMap.appendText(
                (if (text.endsWith("\n")) "" else "\n") +
                    "  - name: dialogue head of the living Store boxes (LivingCrateTool)\n    status: IMPORTED_BY_PET_TOOL\n    models:\n" +
                    "      - role: head\n        upstream_id: $HEAD_IDENTITY\n        local_id: $head\n",
            )
        }
    }
}
