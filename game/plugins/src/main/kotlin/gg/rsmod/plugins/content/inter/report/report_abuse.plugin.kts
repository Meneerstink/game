package gg.rsmod.plugins.content.inter.report

/**
 * Report Abuse (owner 2026-09-19: "report abuse button does not work"). The chat-bar button 751:13 ("Report Abuse", CS2 131
 * only clears varcstr 24) sends IF_BUTTON1 and nothing on the server opened the window. The 667 cache's Report Abuse window
 * is interface 594 (player select, rule list, Send-report, Ignore-player); its own CS2 drives every step and Send-report
 * sends SEND_SNAPSHOT (ReportAbuseHandler). The server only opens it and closes it on its Close / Cancel-report buttons.
 */
val REPORT_ABUSE_INTERFACE = 594
val REPORT_BUTTON_PARENT = 751
val REPORT_BUTTON_COMPONENT = 13

/** 594 components whose only option is Close / Cancel-report (decoded with InterfaceHookProbeTool layout 594). */
val REPORT_CLOSE_COMPONENTS = intArrayOf(3, 17, 48, 126, 127, 128, 131, 132, 133, 137)

on_button(interfaceId = REPORT_BUTTON_PARENT, component = REPORT_BUTTON_COMPONENT) {
    // SPELER-20261229-9: not over an open window (Void ReportAbuse.kt: hasMenuOpen -> the same line).
    if (player.interfaces.getModal() != -1) {
        player.message(gg.rsmod.game.model.interf.OpenWindowRule.MESSAGE)
        return@on_button
    }
    // INTERFACES-OSRS-GROOTTE 03: the OSRS 'Report' window (875) in the chatbox when the osrsui port is in the cache.
    if (ReportAbuseOsrs.WINDOW != null) {
        ReportAbuseOsrs.open(player)
    } else {
        player.openInterface(REPORT_ABUSE_INTERFACE, InterfaceDestination.MAIN_SCREEN)
    }
}

on_login { ReportAbuseOsrs.applyReportOption(player) }

on_player_option(ReportAbuseOsrs.PLAYER_REPORT_OPTION) {
    val target = player.getInteractingPlayer()
    player.resetFacePawn()
    ReportAbuseOsrs.open(player, target.username)
}

ReportAbuseOsrs.WINDOW?.let { window ->
    (listOf(
        ReportAbuseOsrs.NEXT, ReportAbuseOsrs.ILLEGAL1, ReportAbuseOsrs.BACK, ReportAbuseOsrs.ILLEGAL2, ReportAbuseOsrs.CLOSE,
        ReportAbuseOsrs.IGNORE, ReportAbuseOsrs.MUTE,
    ) + ReportAbuseOsrs.RULE_IDS.indices.map { ReportAbuseOsrs.ruleComponent(it) }).forEach { component ->
        on_button(interfaceId = window, component = component) {
            ReportAbuseOsrs.click(player, component)
        }
    }
}

REPORT_CLOSE_COMPONENTS.forEach { component ->
    on_button(interfaceId = REPORT_ABUSE_INTERFACE, component = component) {
        player.closeInterface(REPORT_ABUSE_INTERFACE)
    }
}
