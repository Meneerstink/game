package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * PET-SPEC-ICOON (owner 2026-12-31 "akkoord" on screens/PET-SPEC-ICOON/1-naast-jouw-foto.png and 2-alle-48-scrolls.png): the special move scroll in the
 * tooltip of every battle pet. The sheet is the familiars' own scroll (Steel of legends, model 30611); its drawing (priority 2, flat at y -8) makes way for
 * the pet's, whose faces stand in [DRAWINGS]. The scrolls are pictures only: nobody can hold one. The numbers go to [IDS], which the server reads.
 *
 * Usage: `[--apply]`. Idempotent: a scroll that already has numbers is compared, and redrawn in place when its drawing changed.
 */
object PetSpecialScrollTool {
    const val SOURCE_ITEM = 12825
    const val DRAWING_PRIORITY = 2
    const val DRAWING_HEIGHT = -8
    private const val ITEMS = 19

    /** The source scroll's own light; without it the sheet is darker than a familiar's. */
    private const val AMBIENT = 25

    private val PETS_DIR = File(DonatorPetTool.CLASSIC_PETS_TABLE).absoluteFile.parentFile
    val DRAWINGS = File(PETS_DIR, "pet_special_scrolls.tsv")
    val IDS = File(PETS_DIR, "pet_special_scroll_ids.tsv")

    class Drawing(
        val pet: String,
        val move: String,
        /** hsl, x, z, x, z, x, z. */
        val faces: List<IntArray>,
    )

    fun parse(lines: List<String>): List<Drawing> =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val (pet, move, faces) = line.split('\t')
            Drawing(pet, move, faces.split(' ').map { f -> f.split(',').map { it.toInt() }.toIntArray().also { require(it.size == 7) { "$pet: $f" } } })
        }

    /** The empty sheet of [source] with [drawing] on it. */
    fun scroll(
        source: TexturedMesh667,
        drawing: Drawing,
    ): TexturedMesh667 {
        val keep = source.faces.indices.filter { source.priority[it].toInt() != DRAWING_PRIORITY }
        val old = source.faces.indices - keep.toSet()
        check(old.isNotEmpty() && old.all { f -> source.faces[f].all { source.vertices[it][1] == DRAWING_HEIGHT } }) { "the sheet's own drawing is not the flat one" }
        check(source.shading == null && source.alpha == null && source.spaces.isEmpty()) { "the sheet has more than plain faces" }
        val used = keep.flatMap { source.faces[it].toList() }.distinct().sorted()
        val place = used.withIndex().associate { (at, vertex) -> vertex to at }
        val vertices = used.map { source.vertices[it] }.toMutableList()
        val points = HashMap<Pair<Int, Int>, Int>()

        fun point(
            x: Int,
            z: Int,
        ) = points.getOrPut(x to z) { vertices.add(intArrayOf(x, DRAWING_HEIGHT, z)); vertices.size - 1 }
        val faces = keep.map { f -> IntArray(3) { place.getValue(source.faces[f][it]) } } + drawing.faces.map { d -> IntArray(3) { point(d[1 + it * 2], d[2 + it * 2]) } }
        val priority = keep.map { source.priority[it] } + drawing.faces.map { DRAWING_PRIORITY.toByte() }
        val colour = keep.map { source.colour[it] } + drawing.faces.map { it[0] }
        return TexturedMesh667(
            source.version, vertices, faces, null, priority.toByteArray(), null, IntArray(faces.size), IntArray(faces.size), colour.toIntArray(), emptyList(),
        )
    }

    /** The source scroll's camera with [model]; not tradeable, no options, no value. */
    fun item(
        name: String,
        model: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()

        fun u8(v: Int) = out.write(v and 0xFF)

        fun u16(v: Int) {
            u8(v ushr 8)
            u8(v)
        }
        if (ModelArchive.isWide(model)) {
            u8(ModelArchive.OBJ_WIDE_MODEL)
            u8(1)
            u16(model ushr 16)
        } else {
            u8(1)
        }
        u16(model)
        u8(2)
        out.write(name.toByteArray(Charsets.ISO_8859_1))
        u8(0)
        for ((opcode, value) in listOf(4 to 1049, 5 to 545, 6 to 1033, 7 to 1, 8 to 3)) {
            u8(opcode)
            u16(value)
        }
        u8(113)
        u8(AMBIENT)
        u8(0)
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val drawings = parse(DRAWINGS.readLines())
        val known = if (IDS.exists()) DonatorPetTool.rows(IDS.path).associate { it[0] to (it[1].trim().toInt() to it[2].trim().toInt()) } else emptyMap()
        val mutations = ArrayList<CacheMutation>()
        val numbers = LinkedHashMap<String, Pair<Int, Int>>()
        val fresh = ArrayList<Pair<String, Int>>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            val sourceItem = requireNotNull(library.data(ITEMS, SOURCE_ITEM ushr 8, SOURCE_ITEM and 0xFF)) { "item $SOURCE_ITEM missing" }
            val sheet = TexturedMesh667.decode(requireNotNull(ModelArchive.read(library, ((sourceItem[1].toInt() and 0xFF) shl 8) or (sourceItem[2].toInt() and 0xFF))))
            check(sourceItem[0].toInt() == 1) { "item $SOURCE_ITEM does not start with its model" }
            var nextItem = library.index(ITEMS).archives().filter { it.fileIds().isNotEmpty() }.maxOf { (it.id shl 8) + it.fileIds().maxOrNull()!! } + 1
            val candidates: List<Int> by lazy {
                val census = ModelNamespaceCensusTool.census(OsrsItemImportTool.TARGETS[0], OsrsItemImportTool.TARGETS[1], File(OsrsItemImportTool.ASSET_MAP))
                check(census.physicalDivergentIds.isEmpty() && census.referencedDivergentIds.isEmpty()) { "target caches diverge" }
                OsrsItemImportTool.meshModelCandidates(census)
            }
            val reserved = HashSet<Int>()
            for (drawing in drawings) {
                val mesh = scroll(sheet, drawing)
                val bytes = mesh.encode()
                check(TexturedMesh667.decode(bytes).sameAs(mesh)) { "${drawing.pet}: the scroll does not read back" }
                val identity = "pet_special_scroll:${drawing.pet.lowercase()}"
                val (item, model) =
                    known[drawing.pet] ?: (nextItem++ to ModelIdAllocator.resolveFromCandidates(identity, "item", emptyMap(), candidates, reserved)).also { fresh += identity to it.second }
                reserved += model
                numbers[drawing.pet] = item to model
                val currentModel = ModelArchive.read(library, model)
                if (currentModel == null || !currentModel.contentEquals(bytes)) {
                    check(currentModel == null || drawing.pet in known) { "model $model is taken" }
                    mutations += CacheMutation(ModelArchive.MODELS, model, 0, bytes, "PET-SPEC-ICOON $identity", currentModel?.let { CacheItemProbeTool.sha1(it) })
                }
                val definition = item("${drawing.move} scroll", model)
                val currentItem = library.data(ITEMS, item ushr 8, item and 0xFF)
                val scrollName = " scroll".toByteArray(Charsets.ISO_8859_1).toList()
                check(currentItem == null || currentItem.contentEquals(definition) || drawing.pet in known && currentItem.toList().windowed(scrollName.size).any { it == scrollName }) {
                    "item $item is something else"
                }
                if (currentItem == null || !currentItem.contentEquals(definition)) {
                    mutations +=
                        CacheMutation(ITEMS, item ushr 8, item and 0xFF, definition, "PET-SPEC-ICOON item $item (${drawing.move} scroll)", currentItem?.let { CacheItemProbeTool.sha1(it) })
                }
                println("PLAN ${drawing.pet} item $item model $model faces ${mesh.faces.size} bytes ${bytes.size}")
            }
        } finally {
            library.close()
        }
        if (!DonatorPetTool.commit(mutations, "--apply" in args, "PET_SPECIAL_SCROLLS")) return
        IDS.writeText("# The special move scroll of every battle pet (PetSpecialScrollTool): pet<TAB>item<TAB>model\n" + numbers.entries.joinToString("") { "${it.key}\t${it.value.first}\t${it.value.second}\n" })
        if (fresh.isEmpty()) return
        val ledger = File(OsrsItemImportTool.ASSET_MAP)
        val rows = StringBuilder("  - name: battle pet special move scrolls (PetSpecialScrollTool)\n    status: IMPORTED_BY_PET_TOOL\n    models:\n")
        fresh.forEach { (identity, model) -> rows.append("      - role: item\n        upstream_id: $identity\n        local_id: $model\n") }
        ledger.appendText((if (ledger.readText().endsWith("\n")) "" else "\n") + rows)
    }
}
