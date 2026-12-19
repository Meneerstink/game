package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * ACCOUNT-MGMT-HOVER-1812 (owner 18-12 23:45 'de 3 knoppen in account management boven aan hebben ook geen highlight hover'):
 * the OSRS 109 sub-tab mouse-over (scripts 3205 / 3263 / 3265 / 3266, see [AccountLogoutInterfaces]) on Account Management 1286.
 *
 * Writes ONLY what the hover needs, so later tools on 1286 (CharacterCreatorInterfaceTool: 43/44/46/47/48) are not undone the way
 * a full [BottomTabRowTool] run would: the OSRS hover sprites 6331 / 6332 -> [BottomTabRowTool.HOVER_SPRITE_IDS], clientscript
 * [AccountLogoutInterfaces.TAB_HOVER_SCRIPT], and the three sub-tab layers 1286:2/10/18 (each pinned on the bytes BottomTabRowTool
 * wrote without the hover; already the hover bytes = nothing to do).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.AccountTabHoverTool [--apply]` (servers stopped; both caches, one transaction).
 */
object AccountTabHoverTool {
    fun mutations(library: CacheLibrary, source: ModernCacheReader): List<CacheMutation> {
        val out = ArrayList<CacheMutation>()
        val sha = { b: ByteArray? -> b?.let { CacheItemProbeTool.sha1(it) } }
        BottomTabRowTool.HOVER_SPRITE_IDS.forEach { (osrsId, id) ->
            val bytes = source.file(BottomTabRowTool.INDEX_SPRITES, osrsId, 0) ?: error("OSRS sprite $osrsId missing")
            val have = library.data(BottomTabRowTool.INDEX_SPRITES, id, 0)
            check(have == null || have.contentEquals(bytes)) { "sprite $id is already something else - pick other HOVER_SPRITE_IDS" }
            if (have == null) out += CacheMutation(BottomTabRowTool.INDEX_SPRITES, id, 0, bytes, "sprite osrs:$osrsId -> 667:$id", expectedCurrentSha1 = null)
        }
        val script = AccountLogoutInterfaces.tabHoverScript()
        val haveScript = library.data(BottomTabRowTool.INDEX_SCRIPTS, AccountLogoutInterfaces.TAB_HOVER_SCRIPT, 0)
        check(haveScript == null || haveScript.contentEquals(script)) { "clientscript ${AccountLogoutInterfaces.TAB_HOVER_SCRIPT} is already something else" }
        if (haveScript == null) {
            out += CacheMutation(BottomTabRowTool.INDEX_SCRIPTS, AccountLogoutInterfaces.TAB_HOVER_SCRIPT, 0, script,
                "clientscript ${AccountLogoutInterfaces.TAB_HOVER_SCRIPT}: account sub-tab hover", expectedCurrentSha1 = null)
        }
        val fonts = LootKeyInterfaceImportTool.fonts(library)
        val group = AccountLogoutInterfaces.group()
        val plain = AccountLogoutInterfaces.account(fonts, BottomTabRowTool::sprite, group, tabHover = false).associateBy { it.id }
        val hover = AccountLogoutInterfaces.account(fonts, BottomTabRowTool::sprite, group).associateBy { it.id }
        AccountLogoutInterfaces.SUBTABS.forEach { comp ->
            val iface = AccountLogoutInterfaces.ACCOUNT
            val now = library.data(BottomTabRowTool.INDEX_INTERFACES, iface, comp) ?: error("$iface:$comp missing")
            val before = OsrsInterfacePortTool.encode(plain.getValue(comp), iface)
            val next = OsrsInterfacePortTool.encode(hover.getValue(comp), iface)
            if (now.contentEquals(next)) return@forEach
            check(now.contentEquals(before)) { "$iface:$comp is not the BottomTabRowTool sub-tab layer any more - look before you write" }
            out += CacheMutation(BottomTabRowTool.INDEX_INTERFACES, iface, comp, next, "$iface:$comp sub-tab hover", expectedCurrentSha1 = sha(now))
        }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val mutations =
            try {
                ModernCacheReader(File(LootKeyInterfaceImportTool.SOURCE_CACHE)).use { mutations(library, it) }
            } finally {
                library.close()
            }
        mutations.forEach { println("PLAN ${it.label}") }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the account sub-tab hover is already in place")
            return
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write ${mutations.size} changes")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
