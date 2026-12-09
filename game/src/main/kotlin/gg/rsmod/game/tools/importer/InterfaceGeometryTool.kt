package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * INTERFACES-OSRS-GROOTTE (09-12, besluit eigenaar 'Alleen maat goed'): sets the stored position/size of components of an EXISTING
 * 667 interface (index 3, group = interface, file = component) in both caches with one [CacheTransaction] - our own window keeps its
 * own look, only its box changes to the OSRS size. Every other byte stays as it is.
 *
 * Component header (InterfaceHookProbeTool.decodeComponent): version (1), type (1, bit 0x80 = a 0-terminated name follows),
 * clientcode (2), x (2 signed), y (2 signed), width (2), height (2), then the size/position modes - those are not touched.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.InterfaceGeometryTool <interface> <comp>=<x>,<y>,<w>,<h> ... [--apply]`
 *   a value '-' keeps the stored one, e.g. `667 1=-,-,500,- 2=-,-,500,-`.
 */
object InterfaceGeometryTool {
    data class Box(val x: Int?, val y: Int?, val width: Int?, val height: Int?)

    /** Byte offset of the x field in a component definition. */
    fun geometryOffset(data: ByteArray): Int {
        var pos = 2
        if ((data[1].toInt() and 0x80) != 0) {
            while (data[pos++].toInt() != 0) { /* the name */ }
        }
        return pos + 2 // clientcode
    }

    fun read(data: ByteArray): IntArray {
        val o = geometryOffset(data)
        fun u2(at: Int) = ((data[at].toInt() and 0xFF) shl 8) or (data[at + 1].toInt() and 0xFF)
        return intArrayOf(u2(o).toShort().toInt(), u2(o + 2).toShort().toInt(), u2(o + 4), u2(o + 6))
    }

    /** widthMode, heightMode, xPosMode, yPosMode (0 = absolute; the client derives the real box from these). */
    fun modes(data: ByteArray): IntArray = geometryOffset(data).let { o -> IntArray(4) { data[o + 8 + it].toInt() } }

    fun patch(data: ByteArray, box: Box): ByteArray {
        val out = data.copyOf()
        val o = geometryOffset(out)
        fun put(at: Int, value: Int) {
            out[at] = (value shr 8).toByte()
            out[at + 1] = value.toByte()
        }
        box.x?.let { require(it in Short.MIN_VALUE..Short.MAX_VALUE); put(o, it) }
        box.y?.let { require(it in Short.MIN_VALUE..Short.MAX_VALUE); put(o + 2, it) }
        box.width?.let { require(it in 0..0xFFFF); put(o + 4, it) }
        box.height?.let { require(it in 0..0xFFFF); put(o + 6, it) }
        return out
    }

    fun parse(arg: String): Pair<Int, Box> {
        val (comp, values) = arg.split('=', limit = 2).also { require(it.size == 2) { "expected <comp>=<x>,<y>,<w>,<h>: $arg" } }
        val v = values.split(',').map { if (it == "-") null else it.toInt() }
        require(v.size == 4) { "expected 4 values: $arg" }
        return comp.toInt() to Box(v[0], v[1], v[2], v[3])
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = args.contains("--apply")
        val rest = args.filter { it != "--apply" }
        require(rest.size >= 2) { "Usage: <interface> <comp>=<x>,<y>,<w>,<h> ... [--apply]" }
        val iface = rest[0].toInt()
        val mutations = rest.drop(1).map(::parse).map { (comp, box) ->
            val current = OsrsItemImportTool.TARGETS.map { target ->
                val library = CacheLibrary(target)
                try { library.data(3, iface, comp) } finally { library.close() }
            }
            val first = current[0] ?: error("$iface:$comp is absent in ${OsrsItemImportTool.TARGETS[0]}")
            check(current.all { it != null && it.contentEquals(first) }) { "the caches differ at $iface:$comp; refusing" }
            val before = read(first)
            val bytes = patch(first, box)
            val after = read(bytes)
            println("COMP $iface:$comp ${before.joinToString(",")} -> ${after.joinToString(",")} modes=${modes(first).joinToString(",")}")
            CacheMutation(3, iface, comp, bytes, "geometry $iface:$comp ${after.joinToString(",")}", CacheItemProbeTool.sha1(first))
        }
        val transaction = CacheTransaction(OsrsItemImportTool.TARGETS, mutations)
        val preflight = transaction.preflight()
        preflight.forEach { println("PREFLIGHT $it") }
        val errors = transaction.blockingErrors(preflight)
        errors.forEach { println("BLOCKED $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) { println("DRY_RUN_OK no cache writes"); return }
        val result = transaction.apply(preflight)
        check(transaction.verify().isEmpty()) { "verify failed: ${transaction.journalDir}" }
        println("APPLIED ${result.applied} skipped=${result.skipped} journal=${result.journalDir}")
    }
}
