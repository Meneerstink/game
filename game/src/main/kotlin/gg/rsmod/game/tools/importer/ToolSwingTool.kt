package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * SPELER-20270102-33 (owner 2-1-2027: "third age axe in me inventory maar als ik cut dan laat die dragon axe zien is dit bij meer zo"). A 667
 * gathering sequence names the tool it shows (opcodes 6 and 7, `SeqType` left / right hand item), so a tool that borrows another tool's sequence
 * turns into that tool while it works. Every imported tool gets the sequence it borrowed with its own item in it; OSRS has such a sequence per
 * tool too. Nothing else in the sequence changes.
 *
 * Usage: `[--apply]`
 */
object ToolSwingTool {
    /** The first free sequence after the last import (18585); ToolSwings.kt has the same numbers. */
    private const val FIRST = 18586

    private const val RUNE_CHOP = 867
    private const val DRAGON_CHOP = 2846
    private const val RUNE_IVY = 872
    private const val DRAGON_IVY = 870
    private const val RUNE_MINE = 624
    private const val DRAGON_MINE = 12189
    private const val HARPOON = 618
    private const val DRAGON_HARPOON = 26206

    /** Sequence to copy, item to show. */
    private val SOURCES: List<Pair<Int, Int>> =
        listOf(
            RUNE_CHOP to 23630, RUNE_IVY to 23630, // Gilded axe
            DRAGON_CHOP to 23618, DRAGON_IVY to 23618, // 3rd Age axe
            RUNE_MINE to 23632, // Gilded pickaxe
            DRAGON_MINE to 23620, // 3rd Age pickaxe
            DRAGON_MINE to 23807, DRAGON_MINE to 23810, // both Dragon pickaxes (or)
            HARPOON to 26341, HARPOON to 26342, // Crystal harpoon, inactive
            HARPOON to 26343, HARPOON to 26344, // Infernal harpoon, uncharged
            HARPOON to DRAGON_HARPOON, HARPOON to 10129, // Dragon harpoon, Barb-tail harpoon
        )

    /** Every copy: its id, the sequence it is made of, the item it shows. */
    val COPIES: List<Triple<Int, Int, Int>> = SOURCES.mapIndexed { i, (source, item) -> Triple(FIRST + i, source, item) }

    private const val NO_ITEM = 0xFFFF

    /** [source] with [item] in the hand that holds the tool; the empty hand (65535) stays empty. */
    fun showing(
        source: ByteArray,
        item: Int,
    ): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        var hands = 0
        Look667Tool.seqSegments(source).forEach { (opcode, bytes) ->
            val held = if (opcode == 6 || opcode == 7) ((bytes[1].toInt() and 0xFF) shl 8) or (bytes[2].toInt() and 0xFF) else NO_ITEM
            if (held == NO_ITEM) {
                out.write(bytes)
            } else {
                out.write(byteArrayOf(opcode.toByte(), (item shr 8).toByte(), item.toByte()))
                hands++
            }
        }
        check(hands == 1) { "the sequence shows $hands tools" }
        out.write(0)
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val index = 20
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations =
            try {
                COPIES.mapNotNull { (id, source, item) ->
                    val bytes = showing(requireNotNull(library.data(index, source ushr 7, source and 0x7F)) { "sequence $source missing" }, item)
                    val now = library.data(index, id ushr 7, id and 0x7F)
                    check(now == null || now.contentEquals(bytes)) { "sequence $id is taken by something else" }
                    println("PLAN sequence $id = $source with item $item")
                    if (now == null) CacheMutation(index, id ushr 7, id and 0x7F, bytes, "ToolSwing sequence $id (copy of $source, item $item)") else null
                }
            } finally {
                library.close()
            }
        DonatorPetTool.commit(mutations, "--apply" in args, "TOOL_SWINGS")
    }
}
