package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * WAPENS-ZONDER-STIJL punt 01 (nachtrun 05-12): 19 imported OSRS weapons (clue/casket rewards) had no weapon class - no item param 686
 * in the cache (the combat tab showed nothing) and weapon_type -1 in items.yml (they attacked as a bare fist). The class per item is the
 * OSRS Wiki infobox 'combatstyle' (raw wikitext read 05-12), mapped onto the 667 style set with the same styles:
 * Pickaxe -> 4 pickaxe; Spiked (Pound / Pummel / Spike / Block) -> 8 mace; Blunt and Polestaff (crush only) -> 10 hammer (the
 * casket-weapons-tools rule of OsrsItemImportTool, ADAPTED_TO_667: 667 has no polestaff set); Stab Sword -> 5 dagger; Bow -> 16;
 * Staff -> 1. The Monkey talisman is 'Unarmed' in OSRS = no class, unchanged.
 * The server half (items.yml weapon_type) is set to the same numbers.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.WeaponStyleParamTool plan|apply|--apply` (servers stopped for apply).
 */
object WeaponStyleParamTool {
    private val GAME_CACHE = RspsPaths.data("cache")
    private val FILE_SERVER_CACHE = RspsPaths.root("file-server/cache")
    private const val INDEX_ITEMS = 19
    const val STYLE_PARAM = 686

    /** Local item id -> (expected name, 667 style set). */
    val CLASSES: Map<Int, Pair<String, Int>> =
        linkedMapOf(
            25150 to ("Black pickaxe" to 4),
            25212 to ("Black cane" to 8),
            25214 to ("Adamant cane" to 8),
            25216 to ("Rune cane" to 8),
            25280 to ("Zombie head" to 10),
            25284 to ("Nunchaku" to 10),
            25299 to ("Heavy casket" to 10),
            25300 to ("Large spade" to 10),
            25340 to ("Crier bell" to 10),
            25344 to ("Clueless scroll" to 10),
            25345 to ("Arceuus banner" to 10),
            25347 to ("Hosidius banner" to 10),
            25349 to ("Lovakengj banner" to 10),
            25351 to ("Piscarilius banner" to 10),
            25353 to ("Shayzien banner" to 10),
            25394 to ("Dual sai" to 5),
            25412 to ("Rain bow" to 16),
            25414 to ("Ham joint" to 10),
            25416 to ("Staff of Bob the Cat" to 1),
            // Punt 02 (census 05-12, tools/cache667/items.py with opcode 240): weapons whose items.yml weapon_type was already set and
            // reviewed, but whose item def carries no param 686 (DMM2 starter + corrupted weapons, wilderness diary swords, Twinflame
            // staff) - the client param follows the server type.
            24954 to ("Starter sword" to 6),
            24955 to ("Starter bow" to 16),
            24956 to ("Starter staff" to 1),
            24964 to ("Corrupted twisted bow" to 16),
            24966 to ("Corrupted scythe of vitur" to 22),
            24967 to ("Corrupted scythe of vitur" to 22),
            24969 to ("Corrupted tumeken's shadow" to 1),
            24970 to ("Corrupted tumeken's shadow" to 1),
            25001 to ("Bow of Faerdhinen (c)" to 16),
            25008 to ("Toxic staff (uncharged)" to 26),
            25009 to ("Toxic staff (Deadman)" to 26),
            25480 to ("Wilderness sword 1" to 5),
            25481 to ("Wilderness sword 2" to 5),
            25482 to ("Wilderness sword 3" to 5),
            // Night run 26-12: OSRS Wiki infobox combatstyle = Bladed Staff (Jab stab / Swipe slash / Fend crush).
            23137 to ("Blue moon spear" to 26),
            25483 to ("Wilderness sword 4" to 5),
            25494 to ("Twinflame staff" to 1),
            // CW-BANNER-KLASSE (08-12): Castle Wars Saradomin/Zamorak banner (import N276/03). OSRS Wiki infobox combatstyle = Banner,
            // speed 4 - the same Wiki page as the 667 Saradomin/Zamorak flag 4037/4039, which carry the 667 banner class 14 and render
            // set 131 (RENDERS) in this cache.
            25755 to ("Saradomin banner" to 14),
            25756 to ("Zamorak banner" to 14),
            // GEAR-TRACE 03 (23-12): imported without any client param - the combat tab showed Punch / Kick / Block and no special bar.
            25840 to ("Light ballista" to 17),
            26021 to ("Eye of Ayak" to 1),
            26022 to ("Eye of Ayak (uncharged)" to 1),
            26023 to ("Holy sanguinesti staff" to 1),
            26024 to ("Holy sanguinesti staff (uncharged)" to 1),
            26025 to ("Dinh's blazing bulwark" to 29),
            // RUN-2512-REST 28-12: imported without any client param. OSRS Wiki infobox combatstyle = Stab Sword.
            26206 to ("Dragon harpoon" to 5),
        )

    const val RENDER_PARAM = 644

    /** Local item id -> 667 render set (param 644: stand/walk/run while wielded), only where the import left none. */
    val RENDERS: Map<Int, Int> = mapOf(25755 to 131, 25756 to 131)

    /** Param 687 = 1: the client shows the special attack bar. */
    const val SPECIAL_PARAM = 687

    /**
     * The other client params of the GEAR-TRACE 03 weapons, copied from the twin that was imported with them: Heavy ballista 22536,
     * Sanguinesti staff 22713 / Accursed sceptre 23929 (Eye of Ayak), Dinh's bulwark 24938 and Infernal harpoon 26343. 749/750 and 751/752 = the required skill
     * and level pairs, with the levels of items.yml.
     */
    val LOOKS: Map<Int, Map<Int, Int>> =
        mapOf(
            25840 to mapOf(RENDER_PARAM to 1603, SPECIAL_PARAM to 1, 23 to 65, 749 to 4, 750 to 65),
            26021 to mapOf(RENDER_PARAM to 28, SPECIAL_PARAM to 1, 749 to 6, 750 to 83),
            26022 to mapOf(RENDER_PARAM to 28, 749 to 6, 750 to 83),
            26023 to mapOf(RENDER_PARAM to 28, 749 to 6, 750 to 82),
            26024 to mapOf(RENDER_PARAM to 28, 749 to 6, 750 to 82),
            26025 to mapOf(SPECIAL_PARAM to 1, 749 to 0, 750 to 75, 751 to 1, 752 to 75),
            // As the Infernal harpoon 26343; 770/771 = the Fishing level it catches with (Wiki: 61).
            26206 to mapOf(RENDER_PARAM to 1381, SPECIAL_PARAM to 1, 749 to 0, 750 to 60, 770 to 10, 771 to 61),
        )

    /** The int params [main] writes for [id]. */
    fun params(id: Int): Map<Int, Int> =
        mapOf(STYLE_PARAM to CLASSES.getValue(id).second) + (RENDERS[id]?.let { mapOf(RENDER_PARAM to it) } ?: emptyMap()) +
            LOOKS[id].orEmpty()

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = if ("--apply" in args) "apply" else args.firstOrNull() ?: "plan" // --apply = how zetlive.sh calls every cache tool
        require(mode == "plan" || mode == "apply") { "Usage: plan|apply" }
        val library = CacheLibrary(GAME_CACHE)
        val mutations = ArrayList<CacheMutation>()
        try {
            CLASSES.forEach { (id, wanted) ->
                val (name, style) = wanted
                val bytes = library.data(INDEX_ITEMS, id ushr 8, id and 0xFF) ?: error("item $id missing")
                val text = String(bytes, Charsets.ISO_8859_1)
                check(name in text) { "item $id does not carry the name '$name'" }
                val edited = ItemDefCodec.cloneWithOverrides(bytes, emptyMap(), intParams = params(id))
                if (edited.contentEquals(bytes)) {
                    println("SAME $id $name already $STYLE_PARAM=$style")
                    return@forEach
                }
                println("ITEM $id $name: params ${params(id)}")
                mutations += CacheMutation(INDEX_ITEMS, id ushr 8, id and 0xFF, edited, "item $id: weapon style set $style (WAPENS-ZONDER-STIJL)", CacheItemProbeTool.sha1(bytes))
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO")
            return
        }
        val tx = CacheTransaction(listOf(GAME_CACHE, FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        preflight.forEach { println("PREFLIGHT $it") }
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (mode == "plan") {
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
