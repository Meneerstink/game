package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * SPELER-20261210-9/04 (owner 2026-12-10: "voeg ook deadeye + mystic vigour prayer ... precieze werking net als osrs en hun scrolls").
 * OSRS: Deadeye replaces Eagle Eye and Mystic Vigour replaces Mystic Might in the prayer book once their scroll is read.
 *
 * The normal book (see [RuinousPowersCacheTool] for how the 667 tab draws one) takes its cells from enum 2279, slot -> struct. Two
 * unlock varbits on a varp of their own choose between that enum and three copies with the struct of slot 20 and / or 21 replaced
 * ([ENUM_SCRIPT]); the four scripts that read the cell from 2279 now ask that script. Scripts 2296 / 2297 (struct -> varbit) look the
 * struct up in 2279 themselves and stay as they are, so active state and quick prayers keep their varbits. The "Show stat
 * adjustments" script 1709 asks three more small scripts for 15 or 18 % and for the 5 % Defence.
 *
 * One [CacheTransaction] over both production caches. Usage: `java -cp <game classpath> ...PrayerUpgradeCacheTool [--apply]`.
 */
object PrayerUpgradeCacheTool {
    private const val CONFIG_INDEX = 2
    private const val SPRITE_INDEX = 8
    private const val SCRIPT_INDEX = 12
    private const val ENUM_INDEX = 17
    private const val VARBIT_INDEX = 22
    private const val VARP_GROUP = 16
    private const val STRUCT_GROUP = 26

    // First free ids in the 667 cache on 2026-12-13; [mutations] refuses when one of them is taken.
    const val UNLOCK_VARP = 2412
    const val DEADEYE_VARBIT = 10002
    const val VIGOUR_VARBIT = 10003
    const val STRUCT_BASE = 2792
    const val ENUM_BASE = 5203
    const val SPRITE_BASE = 17944
    const val ENUM_SCRIPT = 9813
    const val DEADEYE_PERCENT_SCRIPT = 9814
    const val VIGOUR_PERCENT_SCRIPT = 9815
    const val DEFENCE_SCRIPT = 9816

    const val NORMAL_ENUM = 2279
    const val STAT_SCRIPT = 1709
    private const val EAGLE_EYE_VARBIT = 5964
    private const val MYSTIC_MIGHT_VARBIT = 5965
    private const val STEEL_SKIN_VARBIT = 5951

    private const val PUSH_INT = 0
    private const val BRANCH = 6
    private const val RETURN = 21
    private const val GET_VARBIT = 25
    private const val PUSH_LOCAL = 33
    private const val GOSUB = 40
    private const val BRANCH_IF_TRUE = 86
    private const val BRANCH_IF_FALSE = 87
    private const val ADD = 4000

    class Cell(val slot: Int, val oldStruct: Int, val name: String, val level: Int, val osrsColour: Int, val osrsGrey: Int, val text: String)

    /** Sprite ids: RuneLite gameval SpriteID (Prayeron / Prayeroff _30 and _31). */
    val CELLS =
        listOf(
            Cell(20, 682, "Deadeye", 62, 1422, 1426, "Increases your Ranged by 18%<br>and Defence by 5%"),
            Cell(21, 683, "Mystic Vigour", 63, 1423, 1427, "Increases your Magic by 18%<br>and Defence by 5%"),
        )

    /** The enum copies in order: only Deadeye, only Mystic Vigour, both. */
    val VARIANTS = listOf(listOf(0), listOf(1), listOf(0, 1))

    private class Out {
        val b = ByteArrayOutputStream()

        fun p1(v: Int) = b.write(v and 0xFF)

        fun p2(v: Int) {
            p1(v ushr 8)
            p1(v)
        }

        fun p3(v: Int) {
            p1(v ushr 16)
            p2(v)
        }

        fun p4(v: Int) {
            p2(v ushr 16)
            p2(v)
        }

        fun str(s: String) {
            b.write(s.toByteArray(Charsets.ISO_8859_1))
            p1(0)
        }

        fun bytes(): ByteArray = b.toByteArray()
    }

    fun colourSprite(cell: Int) = SPRITE_BASE + cell

    fun greySprite(cell: Int) = SPRITE_BASE + CELLS.size + cell

    fun struct(index: Int): ByteArray {
        val cell = CELLS[index]
        return Out().apply {
            p1(249)
            p1(5)
            p1(0); p3(737); p4(cell.level)
            p1(1); p3(738); str("You need a Prayer level of at least ${cell.level} to use ${cell.name}.")
            p1(0); p3(735); p4(colourSprite(index))
            p1(0); p3(736); p4(greySprite(index))
            p1(1); p3(734); str("Level ${cell.level}<br>${cell.name}<br>${cell.text}")
            p1(0)
        }.bytes()
    }

    /** [normal] (enum 2279's bytes) with the structs of [cells] (indices in [CELLS]) instead of the old ones. */
    fun enumVariant(
        normal: ByteArray,
        cells: List<Int>,
    ): ByteArray {
        val bytes = normal.copyOf()
        cells.forEach { index ->
            val cell = CELLS[index]
            val entry = Out().apply { p2(cell.slot); p4(cell.oldStruct) }.bytes()
            val at = (0..bytes.size - entry.size).filter { start -> entry.indices.all { bytes[start + it] == entry[it] } }
            check(at.size == 1) { "enum $NORMAL_ENUM: slot ${cell.slot} -> struct ${cell.oldStruct} found ${at.size} times" }
            Out().apply { p4(STRUCT_BASE + index) }.bytes().copyInto(bytes, at.single() + 2)
        }
        return bytes
    }

    fun enumScript(): ByteArray =
        RuinousPowersCacheTool.script(
            listOf(
                GET_VARBIT to DEADEYE_VARBIT, BRANCH_IF_TRUE to 4,
                GET_VARBIT to VIGOUR_VARBIT, BRANCH_IF_TRUE to 6,
                PUSH_INT to NORMAL_ENUM, RETURN to 0,
                GET_VARBIT to VIGOUR_VARBIT, BRANCH_IF_TRUE to 4,
                PUSH_INT to ENUM_BASE, RETURN to 0,
                PUSH_INT to ENUM_BASE + 1, RETURN to 0,
                PUSH_INT to ENUM_BASE + 2, RETURN to 0,
            ),
        )

    fun percentScript(varbit: Int): ByteArray =
        RuinousPowersCacheTool.script(
            listOf(GET_VARBIT to varbit, BRANCH_IF_TRUE to 2, PUSH_INT to 15, RETURN to 0, PUSH_INT to 18, RETURN to 0),
        )

    /** 5 while a learned Deadeye or Mystic Vigour is active, otherwise 0. */
    fun defenceScript(): ByteArray =
        RuinousPowersCacheTool.script(
            listOf(
                GET_VARBIT to DEADEYE_VARBIT, BRANCH_IF_FALSE to 2,
                GET_VARBIT to EAGLE_EYE_VARBIT, BRANCH_IF_TRUE to 6,
                GET_VARBIT to VIGOUR_VARBIT, BRANCH_IF_FALSE to 2,
                GET_VARBIT to MYSTIC_MIGHT_VARBIT, BRANCH_IF_TRUE to 2,
                PUSH_INT to 0, RETURN to 0,
                PUSH_INT to 5, RETURN to 0,
            ),
        )

    /** The four scripts that read a normal-book cell: "push 2279" becomes "gosub [ENUM_SCRIPT]". */
    val ENUM_USERS = listOf(1237, 2294, 2295, 5401)

    fun patchEnum(editor: ClientScriptEditor): Int {
        val hits = editor.code.filter { it.opcode == PUSH_INT && it.int == NORMAL_ENUM }
        hits.forEach {
            it.opcode = GOSUB
            it.int = ENUM_SCRIPT
        }
        return hits.size
    }

    /**
     * Script 1709: inside the Eagle Eye and the Mystic Might block both "push 15" (with and without the worn-item extra) ask the
     * percent script, and the Defence block's "push total, return" adds [DEFENCE_SCRIPT].
     */
    fun patchStats(editor: ClientScriptEditor): Int {
        val code = editor.code
        var changes = 0
        listOf(EAGLE_EYE_VARBIT to DEADEYE_PERCENT_SCRIPT, MYSTIC_MIGHT_VARBIT to VIGOUR_PERCENT_SCRIPT).forEach { (varbit, script) ->
            val start = code.indexOfFirst { it.opcode == GET_VARBIT && it.int == varbit }
            check(start >= 0) { "script $STAT_SCRIPT: varbit $varbit is not read" }
            code.subList(start, start + BLOCK).filter { it.opcode == PUSH_INT && it.int == 15 }.forEach {
                it.opcode = GOSUB
                it.int = script
                changes++
            }
        }
        val steel = code.indexOfFirst { it.opcode == GET_VARBIT && it.int == STEEL_SKIN_VARBIT }
        check(steel >= 0) { "script $STAT_SCRIPT: varbit $STEEL_SKIN_VARBIT is not read" }
        val end = (steel until code.size - 1).first { code[it].opcode == PUSH_LOCAL && code[it + 1].opcode == RETURN }
        code.add(end + 1, Ins(GOSUB, int = DEFENCE_SCRIPT))
        code.add(end + 2, Ins(ADD))
        return changes + 1
    }

    /** One prayer's block in script 1709: read varbit .. store the total. */
    private const val BLOCK = 20

    fun mutations(): List<CacheMutation> {
        val mutations = ArrayList<CacheMutation>()
        val sprites =
            ModernCacheReader(File(RuinousPowersCacheTool.SOURCE_CACHE)).use { source ->
                (CELLS.map { it.osrsColour } + CELLS.map { it.osrsGrey }).map { source.file(SPRITE_INDEX, it, 0) ?: error("OSRS sprite $it missing") }
            }
        val library = CacheLibrary(RuinousPowersCacheTool.TARGETS[0])
        try {
            fun add(
                index: Int,
                group: Int,
                file: Int,
                bytes: ByteArray,
                label: String,
            ) {
                // Already there with exactly these bytes = a second run; anything else in the way stops the tool.
                val current = library.data(index, group, file)
                check(current == null || current.contentEquals(bytes)) { "idx$index grp$group file$file is not free ($label)" }
                mutations += CacheMutation(index, group, file, bytes, label)
            }
            sprites.forEachIndexed { i, bytes -> add(SPRITE_INDEX, SPRITE_BASE + i, 0, bytes, "sprite ${SPRITE_BASE + i}: ${CELLS[i % CELLS.size].name}") }
            add(CONFIG_INDEX, VARP_GROUP, UNLOCK_VARP, byteArrayOf(0), "varp $UNLOCK_VARP (Deadeye / Mystic Vigour learned)")
            listOf(DEADEYE_VARBIT, VIGOUR_VARBIT).forEachIndexed { bit, id ->
                add(VARBIT_INDEX, id ushr 10, id and 0x3FF, RuinousPowersCacheTool.varbit(UNLOCK_VARP, bit), "varbit $id: ${CELLS[bit].name} learned")
            }
            CELLS.indices.forEach { add(CONFIG_INDEX, STRUCT_GROUP, STRUCT_BASE + it, struct(it), "struct ${STRUCT_BASE + it}: ${CELLS[it].name}") }
            val normal = requireNotNull(library.data(ENUM_INDEX, NORMAL_ENUM ushr 8, NORMAL_ENUM and 0xFF)) { "enum $NORMAL_ENUM missing" }
            VARIANTS.forEachIndexed { i, cells ->
                val id = ENUM_BASE + i
                add(ENUM_INDEX, id ushr 8, id and 0xFF, enumVariant(normal, cells), "enum $id: normal book with ${cells.joinToString { CELLS[it].name }}")
            }
            listOf(
                ENUM_SCRIPT to enumScript(),
                DEADEYE_PERCENT_SCRIPT to percentScript(DEADEYE_VARBIT),
                VIGOUR_PERCENT_SCRIPT to percentScript(VIGOUR_VARBIT),
                DEFENCE_SCRIPT to defenceScript(),
            ).forEach { (id, bytes) -> add(SCRIPT_INDEX, id, 0, bytes, "clientscript $id (Deadeye / Mystic Vigour helper)") }
            (ENUM_USERS.map { it to ::patchEnum } + (STAT_SCRIPT to ::patchStats)).forEach { (id, patch) ->
                val current = requireNotNull(library.data(SCRIPT_INDEX, id, 0)) { "clientscript $id missing" }
                val editor = ClientScriptEditor.decode(current)
                check(editor.encode().contentEquals(current)) { "clientscript $id does not round-trip" }
                if (editor.code.any { it.opcode == GOSUB && it.int in ENUM_SCRIPT..DEFENCE_SCRIPT }) return@forEach
                val changed = patch(editor)
                val expected = if (id == STAT_SCRIPT) 5 else 1
                check(changed == expected) { "clientscript $id: $changed changes, expected $expected" }
                mutations += CacheMutation(SCRIPT_INDEX, id, 0, editor.encode(), "clientscript $id: Deadeye / Mystic Vigour", expectedCurrentSha1 = CacheItemProbeTool.sha1(current))
            }
        } finally {
            library.close()
        }
        return mutations
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val transaction = CacheTransaction(targets = RuinousPowersCacheTool.TARGETS, mutations = mutations())
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${transaction.mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if ("--apply" !in args) {
            println("DRY_RUN")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("APPLIED transaction=${applied.transactionId} writes=${applied.applied} skipped=${applied.skipped} VERIFY_OK")
    }
}
