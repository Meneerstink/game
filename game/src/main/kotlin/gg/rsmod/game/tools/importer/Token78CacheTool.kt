package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream

/**
 * TOKEN78-2612 (owner 2026-12-26, "78 TOKENS DEFINITIEF ONTWERP"): the premium currency as an item. Its look is his approved
 * 78-store-ijsblauw-token.svg and the stacks of 78-store-ijsblauw.html, made into six models by tools/tokens78; the model colours are
 * fitted through the client's own icon light, so the icon shows the SVG's colours.
 *
 * The balance stays on the account (StoreCatalogue.Currency.DONATOR); this item is only what a 78 Token looks like. Nothing gives,
 * takes or sells it.
 *
 * Writes six models, item [TOKEN] with its five stack pictures behind it, and the store's currency icon ([StoreArtTool.ICON_FIRST]).
 * Usage: `Token78CacheTool` (plan, writes nothing) or `Token78CacheTool --apply`, both caches through one [CacheTransaction].
 */
object Token78CacheTool {
    const val NAME = "78 Token"

    /** Right behind the last item and the last wide model of the cache; [main] refuses when something else took them. */
    const val TOKEN = 26429
    const val FIRST_MODEL = 74846

    /** From this amount on the next picture shows: 250, 550, 1,200 and 3,250 look as those packages do on the website, 900 is a month of 78 Legendary. */
    val STACKS = listOf(1, 2, 550, 900, 1200, 3250)

    /** The camera sees the top 0.84 as deep as it is wide, as the SVG does. */
    private const val XAN = 325

    /** Opcodes 113 and 114: enough light for the SVG's near-white shine. */
    private const val AMBIENT = 32
    private const val CONTRAST = 100
    private const val ITEMS = 19

    class Picture(val zoom: Int, val xOffset: Int, val model: ModelData)

    private val lines by lazy {
        Token78CacheTool::class.java.getResourceAsStream("/importer/token78.txt")!!.bufferedReader().readLines().filterNot { it.startsWith("#") }.map { it.split(' ') }
    }

    val pictures: List<Picture> by lazy {
        val starts = lines.indices.filter { lines[it][0] == "model" }
        starts.mapIndexed { i, start ->
            val own = lines.subList(start + 1, starts.getOrElse(i + 1) { lines.size })
            val vertices = own.filter { it[0] == "v" }
            val faces = own.filter { it[0] == "f" }
            val model = ModelData(vertices.size, faces.size, 0)
            model.version = 13
            model.shadingType = ByteArray(faces.size) { 1 }
            vertices.forEachIndexed { v, line ->
                model.vertexX[v] = line[1].toInt()
                model.vertexY[v] = line[2].toInt()
                model.vertexZ[v] = line[3].toInt()
            }
            faces.forEachIndexed { f, line ->
                model.faceA[f] = line[1].toInt()
                model.faceB[f] = line[2].toInt()
                model.faceC[f] = line[3].toInt()
                model.faceColour[f] = line[4].toInt().toShort()
            }
            Picture(lines[start][1].toInt(), lines[start][2].toInt(), model)
        }
    }

    /** The token at the store's 16 x 16, pixel for pixel as the client draws the item. */
    fun icon(): BufferedImage {
        val rows = lines.filter { it[0] == "icon" }.map { it.drop(1) }
        val image = BufferedImage(rows[0].size, rows.size, BufferedImage.TYPE_INT_ARGB)
        rows.forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c != "-") image.setRGB(x, y, 0xFF000000.toInt() or c.toInt(16)) } }
        return image
    }

    fun item(picture: Int): ByteArray {
        val out = ByteArrayOutputStream()
        fun u8(v: Int) = out.write(v and 0xFF)
        fun u16(v: Int) {
            u8(v ushr 8)
            u8(v)
        }
        val model = FIRST_MODEL + picture
        u8(ModelArchive.OBJ_WIDE_MODEL); u8(1); u16(model ushr 16); u16(model)
        if (picture == 0) {
            u8(2)
            out.write(NAME.toByteArray(Charsets.ISO_8859_1))
            u8(0)
        }
        u8(4); u16(pictures[picture].zoom)
        u8(5); u16(XAN)
        u8(7); u16(pictures[picture].xOffset)
        u8(11)
        u8(12); u16(0); u16(0) // no value in coins
        if (picture == 0) {
            for (i in 1 until STACKS.size) {
                u8(100 + i - 1); u16(TOKEN + i); u16(STACKS[i])
            }
        }
        u8(113); u8(AMBIENT)
        u8(114); u8(CONTRAST)
        u8(0)
        return out.toByteArray()
    }

    fun model(picture: Int): ByteArray {
        val source = pictures[picture].model
        val bytes = Rev667ModelEncoder.encode(source)
        val differences = ModelConvertTool.compare(source, Rev667ModelDecoder.decode(bytes))
        check(differences.isEmpty()) { "token model $picture round trip: $differences" }
        return bytes
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val gameCache = RspsPaths.data("cache")
        val library = CacheLibrary(gameCache)
        val mutations = ArrayList<CacheMutation>()
        try {
            fun put(
                index: Int,
                group: Int,
                file: Int,
                current: ByteArray?,
                bytes: ByteArray,
                label: String,
            ) {
                if (current != null && current.contentEquals(bytes)) return
                mutations += CacheMutation(index, group, file, bytes, label, current?.let(CacheItemProbeTool::sha1))
            }
            val name = library.data(ITEMS, TOKEN ushr 8, TOKEN and 0xFF)?.let(ItemDefCodec::readName)
            if (name == null) {
                val last = CacheItemProbeTool.maxContiguousItemId(library)
                check(last == TOKEN - 1) { "item $TOKEN is not the first free one (last item is $last)" }
                for (i in STACKS.indices) check(ModelArchive.read(library, FIRST_MODEL + i) == null) { "model ${FIRST_MODEL + i} is taken" }
            } else {
                check(name == NAME) { "item $TOKEN is '$name'" }
            }
            for (i in STACKS.indices) {
                val model = FIRST_MODEL + i
                put(ModelArchive.MODELS, model, 0, ModelArchive.read(library, model), model(i), "model $model: 78 Token from ${STACKS[i]}")
                val item = TOKEN + i
                put(ITEMS, item ushr 8, item and 0xFF, library.data(ITEMS, item ushr 8, item and 0xFF), item(i), "item $item: $NAME from ${STACKS[i]}")
            }
            val sprite = StoreArtTool.ICON_FIRST
            val sprites = LootKeyInterfaceImportTool.INDEX_SPRITES
            put(sprites, sprite, 0, library.data(sprites, sprite, 0), StoreArtTool.encode(icon()), "sprite $sprite: the store's 78 Token icon")
        } finally {
            library.close()
        }
        mutations.forEach { println("MUTATION idx${it.indexId}/${it.groupId}/${it.fileId} ${it.label}") }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO the 78 Token is in the cache")
        val tx = CacheTransaction(listOf(gameCache, RspsPaths.root("file-server/cache")), mutations)
        val preflight = tx.preflight()
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (!apply) return println("PLAN_ONLY transaction=${tx.id} mutations=${mutations.size} (nothing written)")
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
    }
}
