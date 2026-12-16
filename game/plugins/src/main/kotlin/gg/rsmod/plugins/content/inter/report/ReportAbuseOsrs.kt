package gg.rsmod.plugins.content.inter.report

import gg.rsmod.game.message.handler.IgnoreListAddHandler
import gg.rsmod.game.message.handler.ReportAbuseHandler
import gg.rsmod.game.message.impl.IgnoreListAddMessage
import gg.rsmod.game.message.impl.ReportAbuseMessage
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces

/**
 * INTERFACES-OSRS-GROOTTE 03 (08-12): OSRS 'Report' (reportabuse 875, 519x142 in the chatbox - OSRS opens it there instead of the
 * 667 window 594 in the game screen), ported by OsrsInterfacePortTool 'osrsui' (OsrsUiWindowsPort 875: beige buttons, toggles, the
 * 18 rules). Behaviour from Joshua-F/osrs-dumps [clientscript,reportabuse_init] 5084 and its procs:
 *  - page 1 (875:2): the hint, the name with the blue cursor, Next, Illegal / harmful content. OSRS types the name straight into the
 *    window (onKey); the 667 client cannot run that script, so Next asks the name with the chatbox name prompt (script 109) - ONZEKER/
 *    keuze agent: closest the 667 client allows.
 *  - page 2 (875:9): the name, "Add player to Ignore list" (on by default, %snapshot_ignore), "Mute player" for moderators only, the
 *    rules ("Report for" <rule>), Check Name (back to page 1).
 *  - a rule sends the report the same way as the 667 SEND_SNAPSHOT packet ([ReportAbuseHandler]: cooldown, name check, abuse_reports.log)
 *    with the OSRS rule number, then the ignore toggle adds the player (IgnoreListAddHandler) and the window closes.
 * Without the port (no table row) the old 667 window 594 stays (report_abuse.plugin.kts).
 */
object ReportAbuseOsrs {
    val WINDOW: Int? get() = OsrsUiInterfaces.of(875)
    private const val PARENT = 752
    private const val CHILD = 13

    const val PAGE1 = 2
    const val PAGE2 = 9
    const val HINT = 3
    const val NAME1 = 4
    const val NEXT = 5
    const val ILLEGAL1 = 6
    const val MUTE = 10
    const val IGNORE = 11
    const val NAME2 = 12
    const val BACK = 14
    const val ILLEGAL2 = 22
    const val CLOSE = 23
    private const val MUTE_ON = 65
    private const val MUTE_OFF = 66
    private const val IGNORE_ON = 69
    private const val IGNORE_OFF = 70
    const val RULES_FIRST = 72

    /** OSRS rule number per row ([proc,reportabuse_rule_init] second argument), in the order of OsrsUiWindowsPort.RULES. */
    val RULE_IDS = listOf(7, 16, 11, 15, 21, 20, 9, 19, 6, 13, 17, 9, 22, 4, 18, 5, 22, 8)

    fun ruleComponent(row: Int) = RULES_FIRST + 3 * row

    private val NAME = AttributeKey<String>()
    val PLAYER_REPORT_OPTIONS = AttributeKey<Boolean>(persistenceKey = "player_report_options")
    const val PLAYER_REPORT_OPTION = "Report"
    private const val PLAYER_REPORT_SLOT = 7

    fun applyReportOption(player: Player) {
        if (WINDOW != null && player.attr[PLAYER_REPORT_OPTIONS] != false) {
            player.sendOption(PLAYER_REPORT_OPTION, PLAYER_REPORT_SLOT)
        } else {
            player.removeOption(PLAYER_REPORT_SLOT)
        }
    }

    private val IGNORE_ATTR = AttributeKey<Boolean>()
    private val MUTE_ATTR = AttributeKey<Boolean>()

    private const val HINT_TEXT = "This form is for reporting players who are breaking the game's rules.<br>Using it sends us a snapshot of the " +
        "last minute of activity.<br>"

    private fun moderator(p: Player) = p.privilege.powers.contains(Privilege.MOD_POWER) || p.privilege.powers.contains(Privilege.ADMIN_POWER)

    fun open(p: Player, name: String? = null) {
        val w = WINDOW ?: return
        p.openInterface(interfaceId = w, parent = PARENT, child = CHILD)
        listOf(NEXT, ILLEGAL1, BACK, ILLEGAL2, CLOSE, IGNORE, MUTE).forEach { p.setInterfaceEvents(w, it, -1..-1, 0x2) }
        RULE_IDS.indices.forEach { p.setInterfaceEvents(w, ruleComponent(it), -1..-1, 0x2) }
        if (p.attr[IGNORE_ATTR] == null) p.attr[IGNORE_ATTR] = true
        p.attr[MUTE_ATTR] = false
        // Non-moderators: no Mute toggle, Ignore moves up to (5, 13) - the cache position already.
        p.setComponentHidden(w, MUTE, !moderator(p))
        if (moderator(p)) p.setComponentPosition(w, IGNORE, 5, 24)
        toggles(p)
        if (name.isNullOrBlank()) page1(p, false) else page2(p, name)
    }

    private fun page1(p: Player, warn: Boolean) {
        val w = WINDOW ?: return
        p.attr.remove(NAME)
        p.setComponentHidden(w, PAGE1, false)
        p.setComponentHidden(w, PAGE2, true)
        p.setComponentText(w, NAME1, "<col=0000ff>|</col>")
        p.setComponentText(w, HINT, HINT_TEXT + if (warn) "<col=ff0000>Enter the name of the offending player</col>, then click <col=7f0000>Next</col>."
            else "Enter the name of the offending player, then click <col=7f0000>Next</col>.")
    }

    private fun page2(p: Player, name: String) {
        val w = WINDOW ?: return
        p.attr[NAME] = name
        p.setComponentText(w, NAME1, "$name<col=0000ff>|</col>")
        p.setComponentText(w, NAME2, name)
        p.setComponentHidden(w, PAGE1, true)
        p.setComponentHidden(w, PAGE2, false)
    }

    private fun toggles(p: Player) {
        val w = WINDOW ?: return
        val ignore = p.attr[IGNORE_ATTR] != false
        val mute = p.attr[MUTE_ATTR] == true
        p.setComponentHidden(w, IGNORE_ON, !ignore); p.setComponentHidden(w, IGNORE_OFF, ignore)
        p.setComponentHidden(w, MUTE_ON, !mute); p.setComponentHidden(w, MUTE_OFF, mute)
    }

    fun click(p: Player, component: Int) {
        val w = WINDOW ?: return
        when (component) {
            CLOSE -> p.closeInterface(w)
            NEXT, BACK -> askName(p)
            ILLEGAL1, ILLEGAL2 -> p.message("Illegal or harmful content can be reported to a member of staff.")
            IGNORE -> { p.attr[IGNORE_ATTR] = p.attr[IGNORE_ATTR] == false; toggles(p) }
            MUTE -> if (moderator(p)) { p.attr[MUTE_ATTR] = p.attr[MUTE_ATTR] != true; toggles(p) }
            else -> {
                val row = (component - RULES_FIRST) / 3
                if ((component - RULES_FIRST) % 3 == 0 && row in RULE_IDS.indices) send(p, RULE_IDS[row])
            }
        }
    }

    /** Next / Check Name: the 667 name prompt (script 109); the window comes back on page 2 with the name (page 1 + red hint if empty). */
    private fun askName(p: Player) {
        p.queue(TaskPriority.WEAK) {
            val typed = inputString("Enter the name of the offending player:").trim()
            if (typed.isEmpty()) {
                open(p)
                page1(p, true)
            } else {
                open(p, typed.take(12))
            }
        }
    }

    private fun send(p: Player, rule: Int) {
        val w = WINDOW ?: return
        val name = p.attr[NAME] ?: run { page1(p, true); return }
        val client = p as? Client ?: return
        ReportAbuseHandler().handle(client, p.world, ReportAbuseMessage(name, rule, p.attr[MUTE_ATTR] == true && moderator(p), ""))
        if (p.attr[IGNORE_ATTR] != false && !name.equals(p.username, ignoreCase = true) && p.world.characterExists(name)) {
            IgnoreListAddHandler().handle(client, p.world, IgnoreListAddMessage(name, false))
        }
        p.closeInterface(w)
    }
}
