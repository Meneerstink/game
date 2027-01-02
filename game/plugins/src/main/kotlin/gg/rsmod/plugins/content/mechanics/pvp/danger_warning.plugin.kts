package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.message.impl.ResumePauseButtonMessage
import gg.rsmod.game.model.MoveGate

/*
 * Wiring for [DangerWarning]: the two movement gates and interface 382's buttons.
 */

on_world_init {
    MoveGate.step = { player, from, to ->
        gg.rsmod.plugins.content.areas.home.BountyHunterHome.blocksTeleblockedEntry(player, from, to) ||
            DangerWarning.intercept(player, from, to, destination = player.movementQueue.peekLast() ?: to, walk = true)
    }
    MoveGate.teleport = { player, to -> DangerWarning.intercept(player, player.tile, to, destination = to, walk = false) }
    DangerWarning.open = { player, destination, walk ->
        player.queue(TaskPriority.STRONG) { showDangerWarning(this, destination, walk) }
    }
    DangerWarning.confirm = { task, text, destination -> confirmDanger(task, text, destination) }
}

on_login {
    DangerWarning.syncVarp(player)
}

// The 667 warning-settings screen (Doomsayer "Toggle-warnings", interface 583): its Wilderness tile switches the
// Dangerous-area warning.
on_button(DangerWarning.SETTINGS_INTERFACE, DangerWarning.SETTINGS_TOGGLE) {
    val active = !DangerWarning.isActive(player)
    DangerWarning.setActive(player, active)
    player.message(if (active) "Dangerous-area warnings are turned on." else "Dangerous-area warnings are turned off.")
}

// The close cross (382:14, IF_BUTTON1 'Close' in the cache) cancels: the waiting warning ends and nothing moves.
on_button(DangerWarning.INTERFACE_ID, DangerWarning.CLOSE) {
    player.closeInterface(DangerWarning.INTERFACE_ID)
    player.interruptQueues()
}

/** INTERFACES-OSRS-GROOTTE/08: the OSRS warning screen (475 port) - its buttons answer the waiting queue as the 382 pause buttons did. */
val OSRS_WARNING = DangerWarning.osrs
if (OSRS_WARNING != null) {
    listOf(DangerWarning.OSRS_YES, DangerWarning.OSRS_NO, DangerWarning.OSRS_TOGGLE).forEach { c ->
        on_button(OSRS_WARNING, c) {
            // Through the normal pause-button handler (Player.queues is internal to the game module).
            (player as? gg.rsmod.game.model.entity.Client)?.gameSystem?.inject(ResumePauseButtonMessage(OSRS_WARNING, c, -1))
        }
    }
    on_button(OSRS_WARNING, DangerWarning.OSRS_CLOSE) {
        player.closeInterface(OSRS_WARNING)
        player.interruptQueues()
    }
}

/** Opens the warning ([DangerWarning.ui]) with [text] and the Enter label; the 475 port gets its button events too. */
fun openWarning(player: Player, text: String, destination: Tile) {
    val ui = DangerWarning.ui
    player.openInterface(ui, InterfaceDestination.MAIN_SCREEN)
    player.setComponentText(ui, DangerWarning.body(), text)
    player.setComponentText(ui, DangerWarning.enterText(), DangerWarning.enterLabel(destination))
    if (DangerWarning.osrs != null) {
        listOf(DangerWarning.OSRS_YES, DangerWarning.OSRS_NO, DangerWarning.OSRS_TOGGLE, DangerWarning.OSRS_CLOSE).forEach {
            player.setInterfaceEvents(ui, it, -1..-1, 0x2)
        }
        val setOps = gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces.script(gg.rsmod.game.tools.importer.OsrsUiWindowsPort.SETOPS_SOURCE)
        if (setOps != null) player.runClientScript(setOps, (ui shl 16) or DangerWarning.OSRS_YES, DangerWarning.enterLabel(destination), "", "", "")
    }
}

on_command("warnings") {
    DangerWarning.setActive(player, true)
    // DMM-OSRS-GELIJK 02: also the Revenant Caves crevice warning (OSRS 720) after "Let me jump, and don't warn me again!".
    player.attr.remove(gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCreviceWarning.NO_WARNING)
    player.message("Dangerous-area warnings are turned on.")
}

fun sendDontAsk(player: Player, on: Boolean = DangerWarning.isActive(player)) {
    val osrs = DangerWarning.osrs
    if (osrs != null) {
        // [proc,cws_set_toggle] 1439: warning_icons,1 + "Disable warning" while the warning is on, ,2 + "Enable warning" when off.
        player.setComponentHidden(osrs, DangerWarning.OSRS_TOGGLE, false)
        player.setComponentHidden(osrs, DangerWarning.OSRS_TOGGLE_ON, !on)
        player.setComponentHidden(osrs, DangerWarning.OSRS_TOGGLE_OFF, on)
        val setOps = gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces.script(gg.rsmod.game.tools.importer.OsrsUiWindowsPort.SETOPS_SOURCE)
        if (setOps != null) {
            player.runClientScript(setOps, (osrs shl 16) or DangerWarning.OSRS_TOGGLE, if (on) "Disable warning" else "Enable warning", "", "", "")
        }
        return
    }
    player.setComponentHidden(DangerWarning.INTERFACE_ID, DangerWarning.DONT_ASK, false)
    player.setComponentText(
        DangerWarning.INTERFACE_ID,
        DangerWarning.DONT_ASK_TEXT,
        if (on) "Don't show interface warnings again" else "Warnings off - click to keep them on",
    )
}

suspend fun showDangerWarning(
    task: QueueTask,
    destination: Tile,
    walk: Boolean,
) {
    val player = task.player
    // The held-back teleport/shortcut may have locked the player (this STRONG task inherits that lock) and started its
    // animation (a tunnel's crawl-in pose). The move itself never happened, so both are undone now - otherwise the player
    // hangs in that pose and the warning's own buttons cannot be clicked.
    player.unlock()
    player.animate(-1)
    val ui = DangerWarning.ui
    openWarning(player, DangerWarning.BODY_TEXT, destination)
    sendDontAsk(player)
    task.terminateAction = { player.closeInterface(ui) }
    while (true) {
        task.waitReturnValue()
        val msg = task.requestReturnValue as? ResumePauseButtonMessage
        if (msg != null && msg.interfaceId == ui && DangerWarning.isToggle(msg.component)) {
            DangerWarning.setActive(player, !DangerWarning.isActive(player))
            sendDontAsk(player)
            continue
        }
        player.closeInterface(ui)
        task.terminateAction = null
        val confirmed = msg != null && msg.interfaceId == ui && DangerWarning.isEnter(msg.component)
        if (!confirmed) return
        DangerWarning.allowNextCrossing(player)
        if (walk) player.walkTo(destination) else player.moveTo(destination)
        return
    }
}

/** The warning ([DangerWarning.ui]) with [text]; true when the player clicked "Enter" (close, or anything else, cancels). */
suspend fun confirmDanger(task: QueueTask, text: String, destination: Tile): Boolean {
    val player = task.player
    val ui = DangerWarning.ui
    openWarning(player, text, destination)
    sendDontAsk(player, DangerWarning.isQuestActive(player))
    task.terminateAction = { player.closeInterface(ui) }
    while (true) {
        task.waitReturnValue()
        val msg = task.requestReturnValue as? ResumePauseButtonMessage
        if (msg != null && msg.interfaceId == ui && DangerWarning.isToggle(msg.component)) {
            DangerWarning.setQuestActive(player, !DangerWarning.isQuestActive(player))
            sendDontAsk(player, DangerWarning.isQuestActive(player))
            continue
        }
        player.closeInterface(ui)
        task.terminateAction = null
        return msg != null && msg.interfaceId == ui && DangerWarning.isEnter(msg.component)
    }
}
