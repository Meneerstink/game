package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * GE-SETS-3112 (owner 31-12: "Ja, allemaal" to Proselyte, Initiate, Obsidian, Justiciar, Ancestral, Masori and Inquisitor sets at the
 * Grand Exchange clerk; "alleen sets waarvan de losse stukken al in het spel zitten"): six sets more in the 667 item sets window. The window
 * (clientscript 676) walks enum 1087 (place -> set item) up to the first empty place, "Components" prints the text of enum 1088, so a set is
 * one entry in each. The harnesses are 667 items; the other three come from `OsrsItemImportTool ge-sets`, which has to run first: their
 * local ids are read from the import ledger. Obsidian and Inquisitor's armour are not in this cache, so they are not here.
 *
 * Usage: `GeSetsCacheTool` (plan, writes nothing) or `GeSetsCacheTool --apply`, both caches through one [CacheTransaction].
 */
object GeSetsCacheTool {
    const val ROSTER_ENUM = 1087
    const val TEXT_ENUM = 1088
    private const val INDEX_ENUMS = 17
    private const val INDEX_ITEMS = 19

    /** [local] = the 667 item, or [osrs] = the OSRS item the ledger knows. [pieces] = the words of the window, as many as the set has items. */
    class SetRow(val name: String, val pieces: String, val local: Int? = null, val osrs: Int? = null)

    val SETS =
        listOf(
            SetRow("Initiate harness m", "an initiate sallet, hauberk and cuisse", local = 9668),
            SetRow("Pros'yte harness m", "a proselyte sallet, hauberk and cuisse", local = 9666),
            SetRow("Pros'yte harness f", "a proselyte sallet, hauberk and tasset", local = 9670),
            SetRow("Ancestral robes set", "an ancestral hat, robe top and robe bottom", osrs = 21049),
            SetRow("Justiciar armour set", "a Justiciar faceguard, chestguard and legguards", osrs = 22438),
            SetRow("Masori armour set (f)", "a fortified Masori mask, body and chaps", osrs = 27355),
        )

    fun text(row: SetRow) = "This item set is made up of ${row.pieces}."

    /** Enum 1087 with [ids] behind its last place; ids that are in it already are left where they are. */
    fun withSets(
        current: ByteArray,
        ids: List<Int>,
    ): ByteArray {
        val data = OsrsMusicImportTool.decode(current)
        val known = data.entries.values.map { v -> v.fold(0) { n, b -> (n shl 8) or (b.toInt() and 0xFF) } }.toSet()
        val last = data.entries.keys.maxOrNull()!!
        check(data.entries.keys == (1..last).toSet()) { "enum $ROSTER_ENUM has a hole: the window stops at the first empty place" }
        return ids.filter { it !in known }.foldIndexed(current) { i, bytes, id ->
            OsrsMusicImportTool.withEntry(bytes, last + 1 + i, OsrsMusicImportTool.intValue(id))
        }
    }

    /** Enum 1088 (sparse strings, opcode 5: count, then int key + text) with [texts] behind its entries; an entry that is there must be the same. */
    fun withTexts(
        current: ByteArray,
        texts: Map<Int, String>,
    ): ByteArray {
        var p = 0
        fun u8() = current[p++].toInt() and 0xFF
        fun string(): String {
            val start = p
            while (current[p].toInt() != 0) p++
            return String(current, start, p++ - start, Charsets.ISO_8859_1)
        }
        var table = -1
        var end = -1
        val entries = linkedMapOf<Int, String>()
        while (true) {
            when (val op = u8()) {
                0 -> break
                1, 2 -> u8()
                3 -> string()
                5 -> {
                    check(table < 0) { "two text tables" }
                    table = p
                    repeat((u8() shl 8) or u8()) {
                        val key = (u8() shl 24) or (u8() shl 16) or (u8() shl 8) or u8()
                        entries[key] = string()
                    }
                    end = p
                }
                else -> error("enum opcode $op is not one of a text enum")
            }
        }
        check(p == current.size && table >= 0) { "enum $TEXT_ENUM is not a plain text enum" }
        texts.forEach { (id, text) -> check(entries[id] == null || entries[id] == text) { "item $id has another text: ${entries[id]}" } }
        val added = texts.filterKeys { it !in entries }
        if (added.isEmpty()) return current
        val out = ByteArrayOutputStream()
        out.write(current, 0, table)
        val count = entries.size + added.size
        out.write(count ushr 8)
        out.write(count)
        out.write(current, table + 2, end - table - 2)
        added.forEach { (id, text) ->
            out.write(OsrsMusicImportTool.intValue(id))
            out.write(OsrsMusicImportTool.stringValue(text))
        }
        out.write(current, end, current.size - end)
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val gameCache = RspsPaths.data("cache")
        val ledger = ImportBatchOrchestrator.readExistingMapping(File(OsrsItemImportTool.ASSET_MAP)).itemLocalIdBySourceIdentity
        val ids =
            SETS.associate { row ->
                (row.local ?: ledger["upstream_item:${row.osrs}"] ?: error("${row.name}: run 'OsrsItemImportTool ge-sets --apply' first")) to row
            }
        val library = CacheLibrary(gameCache)
        val mutations = mutableListOf<CacheMutation>()
        try {
            ids.forEach { (id, row) ->
                val name = ItemDefCodec.readName(library.data(INDEX_ITEMS, id ushr 8, id and 0xFF) ?: error("item $id missing"))
                check(name == row.name) { "item $id is '$name', not '${row.name}'" }
            }
            fun change(
                enum: Int,
                edit: (ByteArray) -> ByteArray,
            ) {
                val current = library.data(INDEX_ENUMS, enum ushr 8, enum and 0xFF) ?: error("enum $enum missing")
                val next = edit(current)
                if (!next.contentEquals(current)) {
                    mutations += CacheMutation(INDEX_ENUMS, enum ushr 8, enum and 0xFF, next, "enum $enum: item sets ${ids.keys}", CacheItemProbeTool.sha1(current))
                }
            }
            change(ROSTER_ENUM) { withSets(it, ids.keys.toList()) }
            change(TEXT_ENUM) { withTexts(it, ids.mapValues { (_, row) -> text(row) }) }
        } finally {
            library.close()
        }
        ids.forEach { (id, row) -> println("SET $id ${row.name}: ${text(row)}") }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO the sets are in the window")
            return
        }
        val tx = CacheTransaction(listOf(gameCache, RspsPaths.root("file-server/cache")), mutations)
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
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
    }
}
