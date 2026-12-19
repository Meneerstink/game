package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * STATS-OSRS-IMPORT-1812 (eigenaar 19-12 'Constitution -> Hitpoints'): the 667 cache calls the skill "Constitution"; OSRS calls it
 * "Hitpoints". Next to the skill guide (SkillGuideOsrsTool) the stats-tab tooltip (script 547 -> enum 680), level-up texts, XP lamps,
 * the skill-name enums the server reads (Skills.getSkillName = enum 680) and the skillcape names still said Constitution.
 *
 * Every string in these files is a null-terminated cp1252 string (enum values, interface texts/ops, clientscript string operands,
 * item name), so a byte-level swap of the word keeps the format intact. Titan's Constitution (summoning scroll, enum 1187) is a
 * real item name and stays.
 */
object HitpointsNameTool {
    const val INDEX_INTERFACES = 3
    const val INDEX_CLIENTSCRIPTS = 12
    const val INDEX_ENUMS = 17
    const val INDEX_ITEMS = 19

    private val OLD = "Constitution".toByteArray(Charsets.ISO_8859_1)
    private val NEW = "Hitpoints".toByteArray(Charsets.ISO_8859_1)

    val ENUMS = listOf(108, 380, 680, 1477, 1513, 1517, 2215, 3645, 3690, 3704, 3966)
    val INTERFACES = listOf(1011, 1139)
    val SCRIPTS = listOf(463, 1617)
    val ITEMS = listOf(9768, 9769, 9770)

    /** [bytes] with every "Constitution" replaced by "Hitpoints"; the same array when there is none. */
    fun rename(bytes: ByteArray): ByteArray {
        var at = indexOf(bytes, 0)
        if (at < 0) return bytes
        val out = java.io.ByteArrayOutputStream(bytes.size)
        var from = 0
        while (at >= 0) {
            out.write(bytes, from, at - from)
            out.write(NEW)
            from = at + OLD.size
            at = indexOf(bytes, from)
        }
        out.write(bytes, from, bytes.size - from)
        return out.toByteArray()
    }

    private fun indexOf(bytes: ByteArray, from: Int): Int {
        outer@ for (i in from..bytes.size - OLD.size) {
            for (j in OLD.indices) if (bytes[i + j] != OLD[j]) continue@outer
            return i
        }
        return -1
    }

    /** (index, group, file) -> new bytes for every listed file that still holds the word. */
    fun plan(library: CacheLibrary): List<CacheMutation> {
        val out = ArrayList<CacheMutation>()
        fun add(index: Int, group: Int, file: Int, label: String) {
            val bytes = library.data(index, group, file) ?: error("$label missing")
            val renamed = rename(bytes)
            if (renamed !== bytes) out += CacheMutation(index, group, file, renamed, "$label: Constitution -> Hitpoints", CacheItemProbeTool.sha1(bytes))
        }
        ENUMS.forEach { add(INDEX_ENUMS, it ushr 8, it and 0xFF, "enum $it") }
        for (inter in INTERFACES) {
            val files = library.index(INDEX_INTERFACES).archive(inter)?.fileIds() ?: error("interface $inter missing")
            files.forEach { add(INDEX_INTERFACES, inter, it, "interface $inter:$it") }
        }
        SCRIPTS.forEach { add(INDEX_CLIENTSCRIPTS, it, 0, "clientscript $it") }
        ITEMS.forEach { add(INDEX_ITEMS, it ushr 8, it and 0xFF, "item $it") }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val targets = args.firstOrNull { it.startsWith("--targets=") }?.substringAfter('=')?.split(';') ?: LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets[0])
        val mutations =
            try {
                plan(library)
            } finally {
                library.close()
            }
        mutations.forEach { println("RENAME ${it.label}") }
        if (mutations.isEmpty()) {
            println("ALREADY_DONE no Constitution left in the listed files")
            return
        }
        val transaction = CacheTransaction(targets = targets, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} files=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write ${mutations.size} files")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
