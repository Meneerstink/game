package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * PET-SPEC-ICOON (owner 2026-12-31: "voor elke battlepet de icoon verlicht hebben en in de tooltip zijn daadwerkelijke special"): the special
 * move button of the Summoning tab (662:74) and the orb (747:17) for a battle pet.
 *
 * Clientscript 606 draws both buttons and lights the icon (sprite 1194, dark 1195) only with the familiar's scroll in the backpack (664:
 * INV_TOTAL(93, enum 1283[pouch])); a pet has no scroll, so its icon was always dark. The server now says in varc [SPECIAL_ITEM_VARC] which item
 * pictures the pet's special (0 = no pet): 606 then lights both icons and gives the tab's button the tooltip [TOOLTIP_SCRIPT] - a copy of
 * clientscript 10, the familiars' own tooltip, without "Level n:" and without the "0/1" scroll count:
 * the same see-through box, fonts and scroll picture as a familiar's (his photo of the Steel titan).
 *
 * Usage: `[--apply]`.
 */
object PetSpecialTooltipTool {
    const val INDEX = 12
    const val BUTTONS = 606
    const val FAMILIAR_TOOLTIP = 10
    const val TOOLTIP_SCRIPT = 9833
    const val SPECIAL_ITEM_VARC = 1650
    const val LIT = 1194
    private const val PANEL_BUTTON = (662 shl 16) or 74
    private const val PANEL_TOOLTIP = (662 shl 16) or 73
    private const val ORB_BUTTON = (747 shl 16) or 17
    private const val EVENT_COM = -2147483645
    private const val HIDE_TOOLTIP = 778
    private const val DRESS = 608
    const val BOX_HEIGHT = 119
    const val SCROLL_TOP = 78

    private const val INT = 0
    private const val STR = 3
    private const val STRING_LOCAL = 35
    private const val JOIN = 37
    private const val GOSUB = 40
    private const val VARC = 42
    private const val VARCSTR = 47
    private const val GREATER = 10
    private const val IF_TRUE = 86
    private const val IF_FALSE = 87
    private const val BRANCH = 6
    private const val CC_FIND = 200
    private const val CC_SETGRAPHIC = 1105
    private const val CC_SETTEXT = 1112
    private const val CC_ONMOUSELEAVE = 1404
    private const val CC_ONMOUSEREPEAT = 1412
    private const val TOSTRING = 4106
    private const val ADD = 4000
    private const val RETURN = 21

    private fun ins(op: Int, value: Int = 0) = ClientScriptEditor.Ins(op, value)

    private fun text(value: String) = ClientScriptEditor.Ins(STR, string = value)

    /** Clientscript 10 with only the name as its title and nothing under the picture; every replacement keeps the number of instructions. */
    fun tooltip(familiar: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(familiar)
        val titles = script.find(STR to "Level ", 33 to 2, TOSTRING to null, STR to ": ", STRING_LOCAL to 0, JOIN to 4)
        check(titles.size == 2) { "clientscript $FAMILIAR_TOOLTIP: ${titles.size} titles - refusing to guess" }
        titles.forEach { at ->
            script.code[at] = ins(STRING_LOCAL, 0)
            for (i in 1..4) script.code[at + i] = text("")
            script.code[at + 5] = ins(JOIN, 5)
        }
        val count = script.find(33 to 3, 33 to 0, GOSUB to 19, GOSUB to 20, STR to "/", 33 to 4, TOSTRING to null, JOIN to 3, CC_SETTEXT to null)
        check(count.size == 1) { "clientscript $FAMILIAR_TOOLTIP: ${count.size} scroll counts - refusing to guess" }
        for (i in 0..6) script.code[count[0] + i] = text("")
        script.code[count[0] + 7] = ins(JOIN, 7)
        // The box is always as high as the Steel titan's (his photo), so it never cuts the pet's name in half; the scroll stands in the middle of what is left.
        val height =
            script.find(INT to 2, 33 to 11, ADD to null, 33 to 12, ADD to null, INT to 32, ADD to null, INT to 14, ADD to null, INT to 2, ADD to null, 34 to 13)
        check(height.size == 1) { "clientscript $FAMILIAR_TOOLTIP: ${height.size} box heights - refusing to guess" }
        script.code[height[0]] = ins(INT, BOX_HEIGHT)
        for (i in listOf(1, 3, 5, 7, 9)) script.code[height[0] + i] = ins(INT, 0)
        val place = script.find(33 to 16, 33 to 14, INT to 2, ADD to null, 33 to 11, ADD to null, 33 to 12, ADD to null, INT to 0, INT to 0)
        check(place.size == 1) { "clientscript $FAMILIAR_TOOLTIP: ${place.size} scroll places - refusing to guess" }
        script.code[place[0] + 2] = ins(INT, SCROLL_TOP)
        script.code[place[0] + 4] = ins(INT, 0)
        script.code[place[0] + 6] = ins(INT, 0)
        return script.encode()
    }

    /** 606 with the pet's branch in front of the familiars'. Idempotent. */
    fun buttons(current: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(current)
        if (script.find(VARC to SPECIAL_ITEM_VARC).isNotEmpty()) return current
        val starts = script.find(INT to LIT, 34 to 0, INT to 1195, 34 to 1)
        check(starts.size == 1) { "clientscript $BUTTONS: the icon pair found ${starts.size} times - refusing to guess" }
        val familiar = script.code[starts[0]]
        val orb = ins(INT, ORB_BUTTON)
        val dress = ins(GOSUB, DRESS)
        val panel = ins(INT, LIT)
        val light = ins(INT, LIT)
        val pet =
            listOf(ins(INT, PANEL_BUTTON), ins(INT, 0), ins(CC_FIND), ClientScriptEditor.Ins(IF_TRUE, target = panel), ClientScriptEditor.Ins(BRANCH, target = orb)) +
                listOf(panel, ins(CC_SETGRAPHIC), ins(INT, TOOLTIP_SCRIPT), ins(INT, EVENT_COM), ins(INT, PANEL_TOOLTIP), ins(INT, 0), ins(VARCSTR, 204), ins(VARCSTR, 205)) +
                listOf(ins(VARC, SPECIAL_ITEM_VARC), ins(INT, 1)) + List(3) { listOf(ins(INT, -1), ins(INT, 0)) }.flatten() +
                listOf(text("IIissoioioioi"), ins(CC_ONMOUSEREPEAT), ins(INT, HIDE_TOOLTIP), ins(INT, PANEL_TOOLTIP), text("I"), ins(CC_ONMOUSELEAVE)) +
                listOf(orb, ins(INT, 0), ins(CC_FIND), ClientScriptEditor.Ins(IF_TRUE, target = light), ClientScriptEditor.Ins(BRANCH, target = dress)) +
                listOf(light, ins(CC_SETGRAPHIC), dress, ins(RETURN))
        val petStart = pet.first()
        val check = listOf(ins(VARC, SPECIAL_ITEM_VARC), ins(INT, 0), ClientScriptEditor.Ins(GREATER, target = petStart))
        script.retarget(familiar, check.first())
        script.insert(starts[0], check)
        script.code.addAll(pet)
        return script.encode()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations = ArrayList<CacheMutation>()
        try {
            val made = tooltip(requireNotNull(library.data(INDEX, FAMILIAR_TOOLTIP, 0)))
            val existing = library.data(INDEX, TOOLTIP_SCRIPT, 0)
            if (existing == null) {
                mutations += CacheMutation(INDEX, TOOLTIP_SCRIPT, 0, made, "clientscript $TOOLTIP_SCRIPT: a battle pet's special move tooltip")
            } else {
                check(existing.contentEquals(made)) { "clientscript $TOOLTIP_SCRIPT exists with other bytes - refusing to overwrite" }
            }
            val current = requireNotNull(library.data(INDEX, BUTTONS, 0))
            val patched = buttons(current)
            if (!patched.contentEquals(current)) {
                mutations += CacheMutation(INDEX, BUTTONS, 0, patched, "clientscript $BUTTONS: a battle pet's special icon is lit", expectedCurrentSha1 = CacheItemProbeTool.sha1(current))
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        println(plan.joinToString("\n"))
        val errors = transaction.blockingErrors(plan)
        check(errors.isEmpty()) { "preflight blocked, nothing written: $errors" }
        if ("--apply" !in args) return println("DRY_RUN")
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) error("rolled back ${transaction.rollback()}: $problems")
        println("APPLIED transaction=${applied.transactionId} writes=${applied.applied} VERIFY_OK")
    }
}
