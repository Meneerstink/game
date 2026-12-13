package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * HERCONTROLE-COX/23 (13-12): the BLUE bar above the frozen Ice demon (how much of the storm is left). OSRS video 29:09-29:28: blue that
 * gives way to green = cache2686 healthbar 7 (config 2/33: front sprite 1416 = 0,127,255, back sprite 1415 = 0,255,0, width 100).
 * Same way as [ToaChargeBarTool]: one 667 sprite group [back, front] + opcode 122 on the local frozen demon (OSRS npc 7584). The thawed
 * demon (7585) is a local npc of its own and keeps the normal green/red bar.
 *
 * Usage: `plan` | `apply`
 */
object CoxIceBarTool {
    private const val OSRS_BACK = 1415
    private const val OSRS_FRONT = 1416
    private const val FROZEN_DEMON = 7584

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = args.firstOrNull() == "apply"
        val targets = OsrsItemImportTool.TARGETS
        val assetMap = File(OsrsItemImportTool.ASSET_MAP)
        val known = OsrsFxImportTool.existingFx(assetMap)["sprite:$OSRS_FRONT"]
        val local = File(gg.rsmod.game.RspsPaths.data("cfg/cox/ids.tsv")).readLines().map { it.split('\t') }
            .first { it.size >= 3 && it[0] == "npc" && it[1] == "$FROZEN_DEMON" }[2].toInt()
        val frames = ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { r ->
            listOf(OSRS_BACK, OSRS_FRONT).map { FeroxMapSpriteProbeTool.decodeSprites(r.file(8, it, 0) ?: error("OSRS sprite $it missing")).single() }
        }
        val bytes = ToaChargeBarTool.encodeFrames(frames)
        check(FeroxMapSpriteProbeTool.decodeSprites(bytes).map { it.argb.toList() } == frames.map { it.argb.toList() }) { "sprite round trip differs" }
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(targets[0])
        val sprite: Int
        try {
            sprite = known ?: ((library.index(8).archiveIds().maxOrNull() ?: 0) + 1)
            val def = library.data(OsrsNpcImportTool.INDEX_NPC, local ushr 7, local and 0x7F) ?: error("local npc $local missing")
            val tail = byteArrayOf(122, (sprite ushr 8).toByte(), sprite.toByte(), 0)
            val done = def.size > 4 && def.copyOfRange(def.size - 4, def.size).contentEquals(tail)
            mutations += CacheMutation(8, sprite, 0, bytes, "CoX Ice demon storm bar (OSRS healthbar 7: sprites $OSRS_BACK back + $OSRS_FRONT front)")
            if (!done) {
                mutations += CacheMutation(OsrsNpcImportTool.INDEX_NPC, local ushr 7, local and 0x7F, ToaChargeBarTool.withHealthBar(def, sprite),
                    "frozen Ice demon $local + healthbar sprite $sprite", expectedCurrentSha1 = CacheItemProbeTool.sha1(def))
            }
            println("PLAN sprite $sprite ${frames[0].w}x${frames[0].h}, npc $local ${def.size} bytes, bar already there: $done")
        } finally {
            library.close()
        }
        val tx = CacheTransaction(targets = targets, mutations = mutations)
        val plan = tx.preflight()
        val errors = tx.blockingErrors(plan)
        println("PREFLIGHT transaction=${tx.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()} targets=$targets")
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) return
        val result = tx.apply(plan)
        val problems = tx.verify()
        check(problems.isEmpty()) { "verify failed - journal ${result.journalDir}: $problems" }
        println("APPLIED transaction=${result.transactionId} writes=${result.applied} skipped=${result.skipped}")
        if (known == null) {
            val text = assetMap.readText()
            assetMap.writeText((if (text.endsWith("\n")) text else "$text\n") +
                "  - fx_kind: sprite\n    upstream_fx_id: $OSRS_FRONT\n    local_fx_id: $sprite\n    status: IMPORTED_BY_COX_ICE_BAR_TOOL\n    transaction: ${tx.id}\n")
        }
    }
}
