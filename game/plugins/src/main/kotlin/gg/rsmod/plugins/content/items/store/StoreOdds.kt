package gg.rsmod.plugins.content.items.store

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.diaries.DiaryUi.J
import gg.rsmod.plugins.content.quests.tab.N108Ui

/** The "Rewards" option of the boxes: the three chests have their own window, the two crates the OSRS journal scroll the Achievement Diaries use. */
object StoreOdds {
    fun open(
        player: Player,
        item: Int,
    ) {
        val config = StoreBoxConfig.current
        val box = config?.boxes?.get(item) ?: return player.message(StoreLamps.SHUT)
        if (StoreRewardsWindow.shows(item)) return StoreRewardsWindow.open(player, config, item)
        val lines = StoreBoxes.odds(config, box, StoreBoxes.dry(player, item))
        val p = J.INTERFACE
        player.openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = p)
        N108Ui.reset(player, p)
        player.setInterfaceEvents(p, J.CLOSE, -1..-1, 0x2)
        player.setComponentText(interfaceId = p, component = J.TITLE, box.name)
        for (i in 0 until J.LINES) N108Ui.text(player, p, J.LINE_FIRST + i, lines.getOrElse(i) { "" })
        N108Ui.scrollTop(player, p, J.TEXTLAYER, J.SCROLLBAR, VIEW_HEIGHT)
        N108Ui.scroll(player, p, J.TEXTLAYER, J.SCROLLBAR, maxOf(VIEW_HEIGHT, lines.size * J.LINE_H))
    }

    private const val VIEW_HEIGHT = 210
}
