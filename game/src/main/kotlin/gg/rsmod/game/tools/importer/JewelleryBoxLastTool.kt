package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.VarbitDef
import io.netty.buffer.Unpooled
import java.io.ByteArrayOutputStream

/**
 * SPELER-20261220-6 (owner 20-12: 'rechtermuisknop op ornate jewelry box ... moet bijvoorbeeld grand exchange aangeven ipv last
 * destination'). OSRS shows the last destination by name: the jewellery box is a multiloc (OSRS 37520 'Ornate Jewellery Box'
 * [Teleport Menu, -, Remove] and one child per destination, 37521..37546 + 50712, each with op3 = the destination name, e.g. 37540
 * 'Grand Exchange'). Same here, on the house's ornate box (loc 62926, ops [-, Teleport Menu, Last-destination]):
 *  - one appended private varp (config group 16, like ClueStashCacheTool's control varp): 0 = no last destination yet, n = the
 *    n-th destination of [DESTINATIONS];
 *  - child 0 = the box without op3 (OSRS 37520), child n = the box with op3 = that destination's name;
 *  - the box itself keeps op3 'Last-destination' (the server binds option 3 on it - a transformed click falls back to the base id,
 *    ObjectPathAction.executeWithObjectIdFallback) and gains opcode 242 (wide multiloc, client LocType 242) over the varp.
 * The server finds varp + children from the cache itself (JewelleryBoxRecent.sync), so nothing is typed by hand.
 *
 * Usage (zetlive klaar-regel 'cache: JewelleryBoxLastTool'): no argument = plan, `--apply` = CacheTransaction on both caches.
 * Running it again after the apply only renames the children when [DESTINATIONS] changed; otherwise it is a no-op.
 */
object JewelleryBoxLastTool {
    const val LOC_INDEX = 16
    const val BOX = 62926
    const val OP3 = 32
    const val LAST_OPTION = "Last-destination"

    /** The jewellery box destinations in interface order (PohTeleportInterfaceImportTool.BOXES); varp value = index + 1. */
    val DESTINATIONS: List<String> get() = PohTeleportInterfaceImportTool.BOXES.flatMap { it.destinations }

    /** [bytes] (a rev-667 LocType) without its opcode-32 record (op3). */
    fun withoutOp3(id: Int, bytes: ByteArray): ByteArray {
        val def = Rev667LocType.decode(id, bytes)
        val at = def.opcodes.indexOf(OP3)
        if (at < 0) return bytes
        val start = def.opcodeOffsets[at]
        val end = def.opcodeOffsets.getOrNull(at + 1) ?: (bytes.size - 1)
        return bytes.copyOfRange(0, start) + bytes.copyOfRange(end, bytes.size)
    }

    /** [bytes] with [records] appended before the opcode-0 terminator. */
    fun append(bytes: ByteArray, records: ByteArray): ByteArray {
        check(bytes.last() == 0.toByte()) { "loc does not end with the opcode-0 terminator" }
        return bytes.copyOfRange(0, bytes.size - 1) + records + byteArrayOf(0)
    }

    fun op3(name: String): ByteArray = ByteArrayOutputStream().use { out ->
        out.write(OP3)
        name.forEach { out.write(it.code) }
        out.write(0)
        out.toByteArray()
    }

    /** Opcode 242: varbit g2 (65535 = none), varp g2, fallback g4 (-1), count g1, then count + 1 destinations g4. */
    fun multiloc(varp: Int, children: List<Int>): ByteArray = ByteArrayOutputStream().use { out ->
        require(varp in 0 until 65535 && children.size in 1..256)
        fun g2(v: Int) { out.write(v ushr 8 and 255); out.write(v and 255) }
        fun g4(v: Int) { out.write(v ushr 24 and 255); out.write(v ushr 16 and 255); out.write(v ushr 8 and 255); out.write(v and 255) }
        out.write(242)
        g2(65535)
        g2(varp)
        g4(-1)
        out.write(children.size - 1)
        children.forEach { g4(it) }
        out.toByteArray()
    }

    /** op3 per child (first child = none) for [count] children: today's destinations in order; a child too many shows no op3. */
    fun childNames(count: Int): List<String?> {
        val names = listOf<String?>(null) + DESTINATIONS
        require(names.size <= count) { "${names.size - 1} destinations do not fit the box's $count children" }
        return names + List(count - names.size) { null }
    }

    /**
     * The destinations changed after the box became a multiloc (25-12: the ring of dueling goes to the Ferox Enclave instead of
     * Mobilising Armies / Fist of Guthix): only the children's op3 change, the varp and the box itself stay. The server finds a
     * child by its op3 name, so a player's stored destination keeps its meaning.
     */
    private fun renamed(libraries: List<CacheLibrary>, box: ByteArray): List<CacheMutation> {
        val def = gg.rsmod.game.fs.def.ObjectDef(BOX).also { it.decode(Unpooled.wrappedBuffer(box)) }
        val children = checkNotNull(def.transforms) { "loc $BOX has no children" }.toList().dropLast(1)
        return children.zip(childNames(children.size)).mapNotNull { (id, name) ->
            val now = libraries[0].data(LOC_INDEX, id ushr 8, id and 255) ?: error("loc $id absent")
            check(Rev667LocType.decode(id, now).name == "Ornate Jewellery Box") { "loc $id is no jewellery box child; refusing" }
            libraries.drop(1).forEach { check(it.data(LOC_INDEX, id ushr 8, id and 255)?.contentEquals(now) == true) { "loc $id differs between the two caches; refusing" } }
            val old = Rev667LocType.decode(id, now).options.toList()[2]
            if (old == name) return@mapNotNull null
            val stripped = withoutOp3(id, now)
            val bytes = if (name == null) stripped else append(stripped, op3(name))
            check(Rev667LocType.decode(id, bytes).options.toList() == listOf(null, "Teleport Menu", name, null, null)) { "child $id '$name' re-decode mismatch" }
            println("RENAME child $id: '$old' -> '$name'")
            CacheMutation(LOC_INDEX, id ushr 8, id and 255, bytes, "jewellery box child $id = ${name ?: "(no destination)"}", CacheItemProbeTool.sha1(now))
        }
    }

    private fun commit(mutations: List<CacheMutation>, apply: Boolean) {
        val tx = CacheTransaction(OsrsItemImportTool.TARGETS, mutations)
        val preflight = tx.preflight()
        preflight.forEach { println("PREFLIGHT $it") }
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (!apply) {
            println("PLAN_ONLY transaction=${tx.id} (nothing written)")
            return
        }
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        if (verify.isNotEmpty()) { tx.rollback(); error("verify failed and rolled back; journal ${tx.journalDir}") }
        println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = args.any { it == "--apply" || it == "apply" }
        val libraries = OsrsItemImportTool.TARGETS.map { CacheLibrary(it) }
        val mutations = mutableListOf<CacheMutation>()
        try {
            val current = libraries[0].data(LOC_INDEX, BOX ushr 8, BOX and 255) ?: error("loc $BOX absent")
            val before = Rev667LocType.decode(BOX, current)
            println("CURRENT loc $BOX '${before.name}' options=${before.options.toList()} bytes=${current.size}")
            if (242 in before.opcodes || 77 in before.opcodes || 92 in before.opcodes) {
                mutations += renamed(libraries, current)
                if (mutations.isEmpty()) {
                    println("ALREADY loc $BOX is a multiloc over today's destinations - nothing to do")
                    return
                }
                commit(mutations, apply)
                return
            }
            check(before.name == "Ornate Jewellery Box" && before.options.toList() == listOf(null, "Teleport Menu", LAST_OPTION, null, null)) {
                "loc $BOX is '${before.name}' ${before.options.toList()} - expected the ornate box [-, Teleport Menu, $LAST_OPTION]; refusing"
            }
            libraries.drop(1).forEach { other ->
                check(other.data(LOC_INDEX, BOX ushr 8, BOX and 255)?.contentEquals(current) == true) { "loc $BOX differs between the two caches; refusing" }
            }
            fun highestLoc(cache: CacheLibrary): Int = cache.index(LOC_INDEX).archiveIds().maxOf { group ->
                cache.index(LOC_INDEX).archive(group)!!.fileIds().maxOfOrNull { (group shl 8) or it } ?: -1
            }
            val firstChild = libraries.maxOf(::highestLoc) + 1
            var varp = libraries.maxOf { it.index(2).archive(16)!!.fileIds().maxOrNull() ?: -1 } + 1
            libraries.forEach { cache -> cache.index(22).archiveIds().forEach { group ->
                val archive = cache.index(22).archive(group)!!
                archive.fileIds().forEach { file ->
                    val bytes = archive.file(file)!!.data ?: return@forEach
                    val def = VarbitDef((group shl 10) or file).also { it.decode(Unpooled.wrappedBuffer(bytes)) }
                    varp = maxOf(varp, def.varp + 1)
                }
            } }
            check(varp < 10000) { "no append-only varp below 10000" }
            val names = DESTINATIONS
            check(names.isNotEmpty() && names.distinct().size == names.size) { "destinations missing or duplicated: $names" }
            val stripped = withoutOp3(BOX, current)
            val children = (listOf<String?>(null) + names).mapIndexed { i, name ->
                val id = firstChild + i
                val bytes = if (name == null) stripped else append(stripped, op3(name))
                val decoded = Rev667LocType.decode(id, bytes)
                check(decoded.options.toList() == listOf(null, "Teleport Menu", name, null, null) && decoded.allModels == before.allModels &&
                    decoded.name == before.name && decoded.sizeX == before.sizeX && decoded.sizeZ == before.sizeZ) { "child $id '$name' re-decode mismatch" }
                libraries.forEach { check(it.data(LOC_INDEX, id ushr 8, id and 255) == null) { "loc $id already exists; refusing" } }
                mutations += CacheMutation(LOC_INDEX, id ushr 8, id and 255, bytes, "jewellery box child $id = ${name ?: "(no last destination)"} (SPELER-20261220-6)")
                id
            }
            val box = append(current, multiloc(varp, children))
            val after = Rev667LocType.decode(BOX, box)
            check(after.options.toList() == before.options.toList() && after.allModels == before.allModels) { "box re-decode mismatch" }
            val serverDef = gg.rsmod.game.fs.def.ObjectDef(BOX).also { it.decode(Unpooled.wrappedBuffer(box)) }
            check(serverDef.varp == varp && serverDef.varbit == -1 && serverDef.transforms?.toList()?.take(children.size) == children) {
                "server ObjectDef reads varp=${serverDef.varp} varbit=${serverDef.varbit} transforms=${serverDef.transforms?.toList()}"
            }
            libraries.forEach { check(it.data(2, 16, varp) == null) { "varp $varp already exists; refusing" } }
            mutations += CacheMutation(2, 16, varp, byteArrayOf(0), "jewellery box last-destination varp $varp (SPELER-20261220-6)")
            mutations += CacheMutation(LOC_INDEX, BOX ushr 8, BOX and 255, box, "jewellery box $BOX multiloc over varp $varp (SPELER-20261220-6)",
                CacheItemProbeTool.sha1(current))
            println("INTENDED varp=$varp children=${children.first()}..${children.last()} (${children.size}) destinations=${names.size}")
            commit(mutations, apply)
        } finally {
            libraries.forEach { it.close() }
        }
    }
}
