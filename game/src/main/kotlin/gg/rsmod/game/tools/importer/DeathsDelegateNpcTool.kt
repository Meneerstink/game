package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.NpcDef
import io.netty.buffer.Unpooled
import java.io.ByteArrayOutputStream

/**
 * INTRO-NIEUW/07-08 (owner 06-12 04:0x: 'Death's Delegate ... ik wil die npc elke nieuwe speler die inlogt praat automatisch met
 * hem'). OSRS Wiki "Death's Delegate" (released 3 November 2026 with Hardcore Worlds): "a mini-sized reaper" on Tutorial Island.
 * Our pinned OSRS cache (openrs2-2686, 2 September 2026) is older than him, so he is not in it (searched every npc name for
 * 'delegate' 06-12). He is Death made small: Death's own imported model and chathead (DeathsOfficeIds.DEATH = 14479: model
 * 64577, head 64584, stance set 2260) at 80/128 of Death's size, one tile, "Talk-to" - keuze agent, eigenaar nakijken.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.DeathsDelegateNpcTool [--apply]` - both caches, one transaction; a
 * re-run replaces only its own definition.
 */
object DeathsDelegateNpcTool {
    /** The first free npc id (06-12: highest 15379 in both caches). */
    const val NPC_ID = 15380
    const val NAME = "Death's Delegate"
    const val MODEL = 64577
    const val HEAD = 64584
    const val BAS = 2260
    /** 128 = Death's own size. */
    const val SCALE = 80
    val OPTIONS = arrayOf("Talk-to", null, null, null, null)

    fun encode(): ByteArray {
        val out = ByteArrayOutputStream()
        fun p1(v: Int) = out.write(v and 0xFF)
        fun p2(v: Int) {
            p1(v shr 8)
            p1(v)
        }
        fun str(s: String) {
            out.write(s.toByteArray(Charsets.ISO_8859_1))
            p1(0)
        }
        p1(1)
        p1(1)
        p2(MODEL)
        p1(2)
        str(NAME)
        p1(12)
        p1(1)
        OPTIONS.forEachIndexed { i, option ->
            if (option != null) {
                p1(30 + i)
                str(option)
            }
        }
        p1(60)
        p1(1)
        p2(HEAD)
        p1(95)
        p2(0) // no combat level shown
        p1(97)
        p2(SCALE)
        p1(98)
        p2(SCALE)
        p1(127)
        p2(BAS)
        p1(0)
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val bytes = encode()
        val check = NpcDef(NPC_ID).also { it.decode(Unpooled.wrappedBuffer(bytes)) }
        check(check.name == NAME && check.basId == BAS && check.options[0] == "Talk-to") { "re-decode mismatch" }
        val group = NPC_ID ushr 7
        val file = NPC_ID and 0x7F
        val library = CacheLibrary(NpcOptionsTool.TARGETS[0])
        val current: ByteArray?
        try {
            current = library.data(NpcOptionsTool.INDEX_NPC, group, file)
        } finally {
            library.close()
        }
        if (current != null) {
            val existing = NpcDef(NPC_ID).also { it.decode(Unpooled.wrappedBuffer(current)) }
            check(existing.name == NAME) { "npc $NPC_ID already holds '${existing.name}' - refusing to overwrite another npc" }
        }
        val mutation = CacheMutation(NpcOptionsTool.INDEX_NPC, group, file, bytes, "npc $NPC_ID '$NAME' (mini Death)", expectedCurrentSha1 = current?.let(CacheItemProbeTool::sha1))
        val transaction = CacheTransaction(targets = NpcOptionsTool.TARGETS, mutations = listOf(mutation))
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write npc $NPC_ID")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
