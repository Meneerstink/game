package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File

/** Lets the native fixed and resizable tab redraw use the active spellbook (667 varbit 357). */
object SpellbookTabIconCacheTool {
    const val STANDARD_SPRITE = 17940
    const val ANCIENT_SPRITE = 17941
    const val LUNAR_SPRITE = 17942
    const val FIXED_ICON = 145
    const val RESIZABLE_ICON = 30

    private const val SPRITE_INDEX = 8
    private const val OLD_SPRITE = 1824
    private const val SCRIPT = QuestTabIconScriptPatchTool.SCRIPT_ID
    private const val SCRIPT_INDEX = QuestTabIconScriptPatchTool.CLIENTSCRIPT_INDEX
    internal const val ICON_PROCEDURE = 9810
    private const val BOOK_VARBIT = 357
    private const val PUSH_VARBIT = 25
    private const val BRANCH_EQUALS = 8
    private const val INVOKE = 40
    private const val SET_GRAPHIC = 2105
    private const val PUSH = ClientScriptEditor.PUSH_CONSTANT_INT

    fun patch(current: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(current)
        val components = listOf((548 shl 16) or FIXED_ICON, (746 shl 16) or RESIZABLE_ICON)
        for (component in components) {
            val positions = script.find(PUSH to OLD_SPRITE, PUSH to component, SET_GRAPHIC to null)
            if (positions.isEmpty()) {
                check(script.find(INVOKE to ICON_PROCEDURE, PUSH to component, SET_GRAPHIC to null).size == 1) {
                    "No spellbook icon assignment to ${component ushr 16}:${component and 0xffff} in script $SCRIPT"
                }
                continue
            }
            val original = script.code[positions.single()]
            original.opcode = INVOKE
            original.int = ICON_PROCEDURE
        }
        return script.encode()
    }

    /** A zero-argument 667 subroutine that leaves exactly one sprite ID on the int stack. */
    internal fun iconProcedure(): ByteArray {
        val instructions = listOf(
            PUSH_VARBIT to BOOK_VARBIT, PUSH to 1, BRANCH_EQUALS to 5,
            PUSH_VARBIT to BOOK_VARBIT, PUSH to 2, BRANCH_EQUALS to 4,
            PUSH to STANDARD_SPRITE, ClientScriptEditor.RETURN to 0,
            PUSH to ANCIENT_SPRITE, ClientScriptEditor.RETURN to 0,
            PUSH to LUNAR_SPRITE, ClientScriptEditor.RETURN to 0,
        )
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeByte(0) // unnamed script
            for ((opcode, operand) in instructions) {
                out.writeShort(opcode)
                if (opcode == ClientScriptEditor.RETURN) out.writeByte(operand) else out.writeInt(operand)
            }
            out.writeInt(instructions.size)
            repeat(6) { out.writeShort(0) } // local and argument counts
            out.writeShort(0) // no switch tables
        }
        return bytes.toByteArray()
    }

    private fun blueStandard(bytes: ByteArray): ByteArray {
        val codec = ProtectItemDeadmanIconCacheTool
        val sprite = codec.decode(bytes)
        for (i in sprite.argb.indices) {
            val pixel = sprite.argb[i]
            val r = pixel ushr 16 and 255
            val g = pixel ushr 8 and 255
            val b = pixel and 255
            // Recolour the brown cover, keeping the light edge, page highlights and transparency.
            if (pixel ushr 24 != 0 && r - b >= 22 && r < 170) {
                sprite.argb[i] = (pixel and 0xff000000.toInt()) or (b shl 16) or (g shl 8) or r
            }
        }
        return codec.encode(sprite)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.isEmpty() || args.contentEquals(arrayOf("--apply"))) { "Usage: SpellbookTabIconCacheTool [--apply]" }
        val targets = LootKeyInterfaceImportTool.TARGETS
        val sprites = ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { source ->
            mapOf(STANDARD_SPRITE to 780, ANCIENT_SPRITE to 1583, LUNAR_SPRITE to 1584).map { (id, donor) ->
                val bytes = requireNotNull(source.file(SPRITE_INDEX, donor, 0)) { "OSRS sprite $donor missing" }
                val output = if (id == STANDARD_SPRITE) blueStandard(bytes) else bytes
                CacheMutation(SPRITE_INDEX, id, 0, output, "Spellbook icon from OSRS $donor")
            }
        }
        val library = CacheLibrary(targets.first())
        val current = try {
            requireNotNull(library.data(SCRIPT_INDEX, SCRIPT, 0)) { "Missing fixed/resizable tab redraw $SCRIPT" }
        } finally {
            library.close()
        }
        val oldHash = CacheItemProbeTool.sha1(current)
        println("script $SCRIPT: sprite $OLD_SPRITE -> active book (sha1=$oldHash)")
        val redraw = CacheMutation(SCRIPT_INDEX, SCRIPT, 0, patch(current), "Magic tab icon follows varbit $BOOK_VARBIT", expectedCurrentSha1 = oldHash)
        val procedure = CacheMutation(SCRIPT_INDEX, ICON_PROCEDURE, 0, iconProcedure(), "Active magic tab icon by spellbook")
        val transaction = CacheTransaction(targets, sprites + listOf(procedure, redraw))
        val plan = transaction.preflight()
        println(plan.joinToString("\n"))
        val errors = transaction.blockingErrors(plan)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if ("--apply" !in args) return
        val result = transaction.apply(plan)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        println("transaction=${result.transactionId} applied=${result.applied} verified=true journal=${result.journalDir}")
    }
}
