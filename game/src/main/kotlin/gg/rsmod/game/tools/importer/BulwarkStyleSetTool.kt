package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef

/**
 * HERCONTROLE-COX/11 (Claude 04-12): Dinh's bulwark (local 24938) showed the 667 hammer tab (item param 686 = 10: Pound / Pummel /
 * Block). OSRS Wiki Weapons/Categories "Bulwark": two options, Pummel (Crush, Accurate, Attack XP, +3 Attack) and Block (attack type,
 * style and xp all "None"; Dinh's_bulwark: "While the 'Block' attack style is chosen, players lose the ability to attack").
 *
 * Same route as [PartisanStyleSetTool]: clientscript 1142 (switch on param 686) gets a new case [BULWARK] built from the hammer branch:
 * box 1 = Pummel (hammer sprite 255, accurate crush), box 2 = Block (hammer sprite 253), boxes 3 and 4 empty ("" / -1 / "", as the
 * 1142 branches with fewer styles already pass). The tooltip of Block ('No attack / None / No XP') is ours: the Wiki gives the columns
 * only (ONZEKER, kaart COX kopje F). Item 24938 gets param 686 = [BULWARK]. Server: WeaponType.BULWARK + WeaponCombatData.BULWARK +
 * items.yml weapon_type 29 (not this tool).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.BulwarkStyleSetTool plan|apply` (servers stopped for apply).
 */
object BulwarkStyleSetTool {
    private val GAME_CACHE = RspsPaths.data("cache")
    private val FILE_SERVER_CACHE = RspsPaths.root("file-server/cache")
    private const val INDEX_SCRIPTS = 12
    private const val INDEX_ITEMS = 19
    private const val STYLE_SCRIPT = PartisanStyleSetTool.STYLE_SCRIPT
    private const val STYLE_PARAM = PartisanStyleSetTool.STYLE_PARAM
    private const val DRAW_SCRIPT = 1143
    private const val GOSUB_WITH_PARAMS = 40
    private const val JOIN_STRING = 37
    private const val HAMMER = 10

    /** New category; must equal WeaponType.BULWARK.id on the server. */
    const val BULWARK = 29
    const val DINHS_BULWARK = 24938

    private fun str(s: String) = ClientScriptEditor.Ins(ClientScriptEditor.STRING_CONSTANT, string = s)

    private fun int(v: Int) = ClientScriptEditor.Ins(ClientScriptEditor.PUSH_CONSTANT_INT, v)

    private fun entry(name: String, sprite: Int, a: String, b: String, c: String) =
        listOf(str(name), int(sprite), str(a), str("<br>"), str(b), str("<br>"), str(c), ClientScriptEditor.Ins(JOIN_STRING, 5))

    private fun empty() = listOf(str(""), int(-1), str(""))

    fun patch(current: ByteArray): ByteArray {
        val editor = ClientScriptEditor.decode(current)
        check(editor.encode().contentEquals(current)) { "clientscript $STYLE_SCRIPT does not round-trip" }
        val table = editor.switchTables()[0]
        check(table.none { it.first == BULWARK }) { "category $BULWARK already has a case in script $STYLE_SCRIPT" }
        val code = editor.code
        val start = editor.indexOf(editor.switchTarget(0, HAMMER) ?: error("no case for category $HAMMER"))
        val gosub = (start until code.size).first { code[it].opcode == GOSUB_WITH_PARAMS && code[it].int == DRAW_SCRIPT }
        val exit = code[gosub + 1]
        check(exit.opcode == ClientScriptEditor.BRANCH) { "hammer branch does not end in a jump" }
        val branch = code.subList(start, gosub + 2)
        val names = branch.indices.filter { branch[it].opcode == ClientScriptEditor.STRING_CONSTANT &&
            branch.getOrNull(it + 1)?.opcode == ClientScriptEditor.PUSH_CONSTANT_INT }.map { branch[it].string to branch[it + 1].int }
        check(names == listOf("Pound" to 255, "Pummel" to 256, "Block" to 253, "" to -1)) { "hammer branch differs: $names" }
        check(branch.first().string == "Pound") { "hammer branch has code before its first entry" }
        val copy = entry("Pummel", 255, "Accurate", "Crush", "Attack XP") +
            entry("Block", 253, "No attack", "None", "No XP") + empty() + empty() +
            ClientScriptEditor.Ins(GOSUB_WITH_PARAMS, DRAW_SCRIPT) + ClientScriptEditor.Ins(ClientScriptEditor.BRANCH, target = exit.target)
        editor.insert(code.size, copy)
        table += BULWARK to copy.first()
        val out = editor.encode()
        ClientScriptEditor.decode(out).let { check(it.switchTarget(0, BULWARK) != null) }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = args.getOrNull(0) ?: "plan"
        require(mode == "plan" || mode == "apply") { "Usage: plan|apply" }
        val library = CacheLibrary(GAME_CACHE)
        val mutations = ArrayList<CacheMutation>()
        try {
            val definitions = DefinitionSet()
            definitions.load(library, ItemDef::class.java)
            val def = definitions.get(ItemDef::class.java, DINHS_BULWARK)
            check(def.name == "Dinh's bulwark") { "item $DINHS_BULWARK is '${def.name}', not Dinh's bulwark" }
            val from = def.params[STYLE_PARAM] as? Int ?: error("item $DINHS_BULWARK has no param $STYLE_PARAM")
            if (from == BULWARK) {
                println("NOTHING_TO_DO Dinh's bulwark already has category $BULWARK")
                return
            }
            check(from == HAMMER) { "Dinh's bulwark has category $from, expected $HAMMER" }
            val script = library.data(INDEX_SCRIPTS, STYLE_SCRIPT, 0) ?: error("clientscript $STYLE_SCRIPT missing")
            val patched = patch(script)
            mutations += CacheMutation(INDEX_SCRIPTS, STYLE_SCRIPT, 0, patched,
                "clientscript $STYLE_SCRIPT: Bulwark category $BULWARK (Pummel/Block, HERCONTROLE-COX/11)", CacheItemProbeTool.sha1(script))
            val bytes = library.data(INDEX_ITEMS, DINHS_BULWARK ushr 8, DINHS_BULWARK and 0xFF) ?: error("item $DINHS_BULWARK missing")
            val edited = ItemDefCodec.cloneWithOverrides(bytes, emptyMap(), intParams = mapOf(STYLE_PARAM to BULWARK))
            println("ITEM $DINHS_BULWARK: param $STYLE_PARAM $from -> $BULWARK")
            mutations += CacheMutation(INDEX_ITEMS, DINHS_BULWARK ushr 8, DINHS_BULWARK and 0xFF, edited,
                "item $DINHS_BULWARK: Bulwark combat tab (HERCONTROLE-COX/11)", CacheItemProbeTool.sha1(bytes))
            println("SCRIPT $STYLE_SCRIPT: ${script.size} -> ${patched.size} bytes, case $BULWARK = Pummel/Block")
        } finally {
            library.close()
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
