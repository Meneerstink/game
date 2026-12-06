package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.game.model.interf.DisplayMode
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.tools.importer.N108InterfaceImportTool as N
import gg.rsmod.game.tools.importer.QuestListSettingsInterfaceImportTool as QS
import gg.rsmod.plugins.api.ext.PaneMountHooks
import gg.rsmod.plugins.content.quests.tab.QuestTabInfo.Subject

/*
 * The quest tab with four tabs, the Drop Viewer, the Collection Log and the Deadman Tasks window (night job 2026-10-24, N108 / N104 /
 * N103 / N109). Every handler checks that its interface is the one showing; the button handler itself already drops clicks on
 * interfaces that are not open.
 */

PaneMountHooks.register(QuestTab.CONTAINER) { player -> QuestTab.mount(player) }
// DIARIES-OSRS D2: Deadman Tasks in the gameframe Tasks tab; its own redraw every 3 ticks (N108Ui sends only what changed).
PaneMountHooks.register(QuestTab.TASKS_TAB) { player -> QuestTab.mountTasksTab(player) }
val TASKS_TAB_TIMER = TimerKey()
on_timer(TASKS_TAB_TIMER) {
    player.timers[TASKS_TAB_TIMER] = 3
    runCatching { QuestTab.refreshTasksTab(player) }.onFailure { gg.rsmod.game.model.Trace.crash("deadman tasks tab", it) }
}
// The Achievement Diaries panel: a click on a diary opens its journal.
for (r in 0 until gg.rsmod.plugins.content.diaries.DiaryUi.DY.ROWS) {
    on_button(interfaceId = gg.rsmod.plugins.content.diaries.DiaryUi.INTERFACE, component = gg.rsmod.plugins.content.diaries.DiaryUi.DY.row(r) + gg.rsmod.plugins.content.diaries.DiaryUi.DY.HIT) { gg.rsmod.plugins.content.diaries.DiaryUi.openJournal(player, r) }
}
// The OSRS diary journal (741 journalscroll as 1243): its close button.
on_button(interfaceId = gg.rsmod.plugins.content.diaries.DiaryUi.J.INTERFACE, component = gg.rsmod.plugins.content.diaries.DiaryUi.J.CLOSE) {
    gg.rsmod.plugins.content.diaries.DiaryUi.close(player)
}

QuestTab.Tab.values().forEach { tab ->
    on_button(interfaceId = QuestTab.CONTAINER, component = N.Q.tab(tab.index)) {
        if (!QuestTab.isMounted(player)) return@on_button
        QuestTab.select(player, tab)
    }
}

// ---- 1 Quests
for (r in 0 until N.QP.ROWS) {
    on_button(interfaceId = N.QUESTS, component = N.QP.row(r) + 1) { QuestTab.questClick(player, r) }
}
on_button(interfaceId = N.QUESTS, component = N.QP.FILTER) { QuestTab.questFilter(player) }
// QUEST-FILTER-KNOP: the OSRS Settings window on Quest List (QuestListSettingsInterfaceImportTool, 1259).
QS.SETTINGS.indices.forEach { row -> on_button(interfaceId = QS.INTERFACE_ID, component = QS.row(row)) { QuestListSettings.click(player, row) } }
for (k in 0 until QS.LIST_OPTIONS) {
    on_button(interfaceId = QS.INTERFACE_ID, component = QS.option(k)) { QuestListSettings.choose(player, k) }
}
on_button(interfaceId = QS.INTERFACE_ID, component = QS.CLOSE) { QuestListSettings.close(player) }
QS.CATEGORIES.forEachIndexed { i, name ->
    if (name !in QS.CLICKABLE_CATEGORIES) return@forEachIndexed
    on_button(interfaceId = QS.INTERFACE_ID, component = QS.category(i)) {
        QuestListSettings.close(player)
        when (name) {
            "Audio" -> player.openInterface(743, gg.rsmod.plugins.api.InterfaceDestination.MAIN_SCREEN)
            "Display" -> player.openInterface(742, gg.rsmod.plugins.api.InterfaceDestination.MAIN_SCREEN)
            "Controls" -> gg.rsmod.plugins.content.inter.gameframe.ControlsSettings.open(player)
        }
    }
}

// ---- 2 Deadman
// DMM-TAB (owner design 2026-11-20): every button links through.
on_button(interfaceId = N.DEADMAN, component = N.DP.POINTS_HIT) { QuestTab.pointsInfo(player, show = true) }
on_button(interfaceId = N.DEADMAN, component = N.DP.BACK_HIT) { QuestTab.pointsInfo(player, show = false) }
on_button(interfaceId = N.DEADMAN, component = N.DP.BRACKET_HIT) { QuestTab.bracketInfo(player) }
on_button(interfaceId = N.DEADMAN, component = N.DP.SIGILS_HIT) { QuestTab.sigilsInfo(player) }
// DMM-TAB D4: the Combat Brackets window.
on_button(interfaceId = N.BRACKETS, component = N.CB.CLOSE) { CombatBracketsUi.close(player) }
for (r in 0 until N.CB.ROWS) {
    on_button(interfaceId = N.BRACKETS, component = N.CB.row(r) + 6) { CombatBracketsUi.view(player, r) }
}
for (k in 0 until 2) {
    on_button(interfaceId = N.BRACKETS, component = N.CB.btn(k) + 3) { CombatBracketsUi.choose(player, k + 1) }
}
Subject.values().forEachIndexed { i, subject ->
    on_button(interfaceId = QuestTab.INFO, component = N.I.subject(i) + 3) { QuestTab.showSubject(player, subject) }
}
on_button(interfaceId = QuestTab.INFO, component = N.I.CLOSE) {
    if (player.interfaces.isVisible(QuestTab.INFO)) player.closeInterface(QuestTab.INFO)
}
on_button(interfaceId = QuestTab.INFO, component = N.I.MAP) { QuestTab.infoMap(player) }

// ---- 3 Deadman Tasks
for (t in 0 until 4) {
    on_button(interfaceId = N.TASKS, component = N.TP.tier(t) + 7) { DeadmanTasksUi.open(player, t + 1) }
}
on_button(interfaceId = DeadmanTasksUi.INTERFACE, component = N.W.CLOSE) {
    if (DeadmanTasksUi.isOpen(player)) player.closeInterface(DeadmanTasksUi.INTERFACE)
}
for (t in 0 until 5) {
    on_button(interfaceId = DeadmanTasksUi.INTERFACE, component = N.W.tier(t) + 8) { DeadmanTasksUi.tier(player, t) }
}
for (f in 0 until 3) {
    on_button(interfaceId = DeadmanTasksUi.INTERFACE, component = N.W.filter(f) + 2) { DeadmanTasksUi.filter(player, f) }
}
on_button(interfaceId = DeadmanTasksUi.INTERFACE, component = N.W.TYPE_HIT) { DeadmanTasksUi.nextType(player) }

// ---- 4 Drops & Collection Log
on_button(interfaceId = N.DROPS_LOG, component = N.LP.VIEWER_HIT) { DropViewer.open(player) }
on_button(interfaceId = N.DROPS_LOG, component = N.LP.LOG_HIT) { CollectionLogUi.open(player) }
for (s in 0 until 5) {
    on_button(interfaceId = N.DROPS_LOG, component = N.LP.slot(s) + 1) {
        val entry = CollectionLog.recent(player).getOrNull(s) ?: return@on_button
        val page = CollectionLogPages.all(player).firstOrNull { entry.source in it.sources && entry.item in it.items } ?: CollectionLogPages.all(player).firstOrNull { entry.item in it.items }
        CollectionLogUi.open(player, page?.key)
    }
}

// ---- Drop Viewer
on_button(interfaceId = DropViewer.INTERFACE, component = N.V.CLOSE) {
    if (DropViewer.isOpen(player)) player.closeInterface(DropViewer.INTERFACE)
}
on_button(interfaceId = DropViewer.INTERFACE, component = N.V.SEARCH_HIT) {
    // The client focuses the field itself (RspsUi); nothing to do here.
}
on_button(interfaceId = DropViewer.INTERFACE, component = N.V.STAR_ON) { DropViewer.toggleFavourite(player) }
on_button(interfaceId = DropViewer.INTERFACE, component = N.V.STAR_OFF) { DropViewer.toggleFavourite(player) }
on_button(interfaceId = DropViewer.INTERFACE, component = N.V.MAP) { DropViewer.showOnMap(player) }
for (s in 0 until N.V.LIST_SLOTS) {
    on_button(interfaceId = DropViewer.INTERFACE, component = N.V.slot(s) + N.V.L_VIEW) { DropViewer.listClick(player, s, toggle = false) }
    on_button(interfaceId = DropViewer.INTERFACE, component = N.V.slot(s) + N.V.L_TOGGLE) { DropViewer.listClick(player, s, toggle = true) }
}

/** The in-window text field (client RspsUi) sends what is typed; never shown in the chat. */
on_command("uisearch") {
    val args = player.attr[gg.rsmod.game.model.attr.COMMAND_ARGS_ATTR] ?: emptyArray()
    DropViewer.search(player, args.joinToString(" "))
}

on_command("drops") { DropViewer.open(player) }

/** `::dvzoom <thumb base> <thumb per tile> <head base> <head per tile>`: tunes the npc model zoom of the Drop Viewer live. */
on_command("dvzoom", Privilege.ADMIN_POWER) {
    val a = player.attr[gg.rsmod.game.model.attr.COMMAND_ARGS_ATTR]?.mapNotNull { it.toIntOrNull() } ?: emptyList()
    if (a.size == 4 || a.size == 7) {
        DropViewer.THUMB_BASE = a[0]
        DropViewer.THUMB_PER = a[1]
        DropViewer.HEAD_BASE = a[2]
        DropViewer.HEAD_PER = a[3]
    }
    // 16-11: 7 numbers = also the CoX Olm-head picture (zoom, xan, yan).
    if (a.size == 7) {
        DropViewer.COX_ZOOM = a[4]
        DropViewer.COX_XAN = a[5]
        DropViewer.COX_YAN = a[6]
    }
    player.message("Drop Viewer zoom: thumb ${DropViewer.THUMB_BASE}+${DropViewer.THUMB_PER}/tile, head ${DropViewer.HEAD_BASE}+${DropViewer.HEAD_PER}/tile, cox ${DropViewer.COX_ZOOM}/${DropViewer.COX_XAN}/${DropViewer.COX_YAN}")
    if (DropViewer.isOpen(player)) DropViewer.open(player)
}
/** N279: `::dvaudit` checks every Drop Viewer entry (groups, order, open tables, fits, overlaps) - logs/dropviewer-audit.txt. */
on_command("dvaudit", Privilege.ADMIN_POWER) {
    DropViewerAudit.write(player).take(12).forEach { player.message(it) }
}
/** `::dvangle <x angle> <y angle> [chest y angle]`: tunes the still models' view live (N283). */
on_command("dvangle", Privilege.ADMIN_POWER) {
    val a = player.attr[gg.rsmod.game.model.attr.COMMAND_ARGS_ATTR]?.mapNotNull { it.toIntOrNull() } ?: emptyList()
    if (a.size >= 2) {
        DropViewer.MODEL_XAN = a[0]
        DropViewer.MODEL_YAN = a[1]
        if (a.size >= 3) DropViewer.CHEST_YAN = a[2]
    }
    player.message("Drop Viewer angle: x ${DropViewer.MODEL_XAN}, y ${DropViewer.MODEL_YAN}, chest y ${DropViewer.CHEST_YAN}")
    if (DropViewer.isOpen(player)) DropViewer.open(player)
}
on_command("collectionlog") { CollectionLogUi.open(player) }
on_command("deadmantasks") { DeadmanTasksUi.open(player) }

// ---- Collection Log
on_button(interfaceId = CollectionLogUi.INTERFACE, component = N.C.CLOSE) {
    if (CollectionLogUi.isOpen(player)) player.closeInterface(CollectionLogUi.INTERFACE)
}
for (c in 0 until N.C.CATS) {
    on_button(interfaceId = CollectionLogUi.INTERFACE, component = N.C.cat(c) + 4) { CollectionLogUi.category(player, c) }
}
for (e in 0 until N.C.ENTRIES) {
    on_button(interfaceId = CollectionLogUi.INTERFACE, component = N.C.entry(e) + 2) { CollectionLogUi.entry(player, e) }
}
for (s in 0 until N.C.SLOTS) {
    on_button(interfaceId = CollectionLogUi.INTERFACE, component = N.C.slot(s)) { CollectionLogUi.inspect(player, s) }
    on_button(interfaceId = CollectionLogUi.INTERFACE, component = N.C.slot(s) + 1) { CollectionLogUi.inspect(player, s) }
}

// ---- live refresh and the tasks' own counters
on_timer(QuestTab.REFRESH_TIMER) {
    if (QuestTab.refresh(player)) player.timers[QuestTab.REFRESH_TIMER] = 1
}

val TASK_MINUTE = TimerKey()

on_login {
    player.timers[TASK_MINUTE] = 100
    player.timers[TASKS_TAB_TIMER] = 3
    DropSources.warmUp(player)
    // Level and emblem tasks that are already reached complete at once.
    runCatching { DeadmanTasks.check(player) }.onFailure { gg.rsmod.game.model.Trace.crash("deadman tasks login", it) }
}

on_timer(TASK_MINUTE) {
    player.timers[TASK_MINUTE] = 100
    runCatching {
        if (DeadmanTasks.skulledMinuteCounts(player)) DeadmanTasks.onSkulledMinute(player) else DeadmanTasks.check(player)
    }.onFailure { gg.rsmod.game.model.Trace.crash("deadman tasks minute", it) }
}

on_npc_completed { killer, npc ->
    if (gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossLoot.manages(npc.id)) {
        gg.rsmod.plugins.content.areas.wilderness.bosses.WildernessBossLoot.onKilled(npc, killer)
    } else {
        KillCounts.onNpcKilled(killer, npc.id)
    }
    runCatching { DeadmanTasks.onNpcKilled(killer, npc.def.name) }.onFailure { gg.rsmod.game.model.Trace.crash("deadman tasks kill", it) }
}

/*
 * `questtabshots`: screenshots of the quest tab for layout reviews (owner mission 2026-09-26). Opens every tab in turn and, like
 * `screenshot`, asks the RSPS client to save the game canvas to C:/RSPS/screens after each step. Ends on the tab chosen before.
 */
val SHOT_PREFIX = "__RSPS_SHOT__:"

on_command("questtabshots", Privilege.ADMIN_POWER) {
    val before = QuestTab.selected(player)
    val mode = if (player.interfaces.displayMode == DisplayMode.FIXED) "fixed" else "resizable"
    player.message("Quest tab screenshots ($mode): keep the game window visible for a few seconds.")
    player.queue {
        player.focusTab(3)
        for (tab in QuestTab.Tab.values()) {
            QuestTab.select(player, tab)
            wait(2)
            player.message("${SHOT_PREFIX}questtab_${mode}_${tab.name.lowercase()}", type = ChatMessageType.CONSOLE)
            wait(1)
        }
        QuestTab.select(player, before)
        player.message("Quest tab screenshots saved to C:/RSPS/screens.")
    }
}
