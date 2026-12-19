package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * CLANCHAT-HOVER-1812 (owner 18-12 23:45 'clanchat knoppen hebben ook geen hover highlight') + ALLSETTINGS-HOVER-1912 (owner 19-12
 * 'de all settings knop moet ook hoveren'): the OSRS stone mouse-over ([StoneHover]) on a cache that already holds the Clan Chat tab
 * 1109 ([FriendsChatTabOsrsTool]) and the settings tab 1258 ([ControlsSettingsInterfaceImportTool]).
 *
 * Writes only clientscript [StoneHover.SCRIPT] and the stone layers 1109 Join / Setup / bag and 1258 All Settings, each pinned on the
 * bytes its tool wrote without the hover (already the hover bytes = nothing to do). Sprites 913-928 are already in the cache
 * (Deaths Office import).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.StoneHoverTool [--apply]` (servers stopped; both caches, one transaction).
 */
object StoneHoverTool {
    private const val INDEX_INTERFACES = 3

    fun mutations(library: CacheLibrary): List<CacheMutation> {
        val out = ArrayList<CacheMutation>()
        val script = StoneHover.script()
        val haveScript = library.data(BottomTabRowTool.INDEX_SCRIPTS, StoneHover.SCRIPT, 0)
        check(haveScript == null || haveScript.contentEquals(script)) { "clientscript ${StoneHover.SCRIPT} is already something else" }
        if (haveScript == null) {
            out += CacheMutation(BottomTabRowTool.INDEX_SCRIPTS, StoneHover.SCRIPT, 0, script, "clientscript ${StoneHover.SCRIPT}: stone hover", expectedCurrentSha1 = null)
        }
        ((StoneHover.STONE_OUT until StoneHover.STONE_IN + 8) + StoneHover.BACKING_OUT + StoneHover.BACKING_IN).forEach { osrs ->
            val id = DeathsOfficeInterfaceImportTool.sprite(osrs)
            checkNotNull(library.data(BottomTabRowTool.INDEX_SPRITES, id, 0)) { "stone sprite osrs:$osrs (667:$id) missing" }
        }
        val fonts = LootKeyInterfaceImportTool.fonts(library)
        val clan = FriendsChatTabOsrsTool.build(fonts).associateBy { it.id }
        val settings = ControlsSettingsInterfaceImportTool.build(fonts).associateBy { it.id }
        val layers =
            FriendsChatTabOsrsTool.HOVER_BUTTONS.map { Triple(FriendsChatTabOsrsTool.INTERFACE_ID, clan.getValue(it), FriendsChatTabOsrsTool.encoded(clan.getValue(it))) } +
                Triple(ControlsSettingsInterfaceImportTool.INTERFACE_ID, settings.getValue(ControlsSettingsInterfaceImportTool.ALL_SETTINGS),
                    ControlsSettingsInterfaceImportTool.encoded(settings.getValue(ControlsSettingsInterfaceImportTool.ALL_SETTINGS)))
        layers.forEach { (iface, c, next) ->
            val now = library.data(INDEX_INTERFACES, iface, c.id) ?: error("$iface:${c.id} missing")
            if (now.contentEquals(next)) return@forEach
            check(now.contentEquals(DeathsOfficeInterfaceImportTool.encode(c))) { "$iface:${c.id} is not its tool's stone layer any more - look before you write" }
            out += CacheMutation(INDEX_INTERFACES, iface, c.id, next, "$iface:${c.id} stone hover", expectedCurrentSha1 = CacheItemProbeTool.sha1(now))
        }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val mutations =
            try {
                mutations(library)
            } finally {
                library.close()
            }
        mutations.forEach { println("PLAN ${it.label}") }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the stone hover is already in place")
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
