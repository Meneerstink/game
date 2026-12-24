package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.tools.importer.AllSettingsInterfaceImportTool as Layout
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentText

object CollectionLogNotification {
    val TIMER = TimerKey()
    private val pending = AttributeKey<ArrayDeque<String>>()
    private val destination = InterfaceDestination.COLLECTION_NOTIFICATION
    private const val DISPLAY_TICKS = 7

    fun enqueue(player: Player, itemName: String) {
        val queue = player.attr[pending] ?: ArrayDeque<String>().also { player.attr[pending] = it }
        queue.addLast(itemName)
        if (queue.size == 1) show(player)
    }

    fun advance(player: Player) {
        val queue = player.attr[pending] ?: return
        queue.removeFirstOrNull()
        if (queue.isEmpty()) clear(player) else show(player)
    }

    fun clear(player: Player) {
        if (!player.attr.has(pending)) return
        player.attr.remove(pending)
        player.timers.remove(TIMER)
        player.closeInterface(destination)
    }

    fun render(player: Player) {
        val itemName = player.attr[pending]?.firstOrNull() ?: return
        player.setComponentText(Layout.COLLECTION_NOTIFICATION, Layout.COLLECTION_TITLE, "<u=ff981f>Collection Log</u>")
        player.setComponentText(Layout.COLLECTION_NOTIFICATION, Layout.COLLECTION_BODY, "New item added to your collection log: $itemName")
    }

    private fun show(player: Player) {
        player.openInterface(Layout.COLLECTION_NOTIFICATION, destination)
        player.timers[TIMER] = DISPLAY_TICKS
    }
}
