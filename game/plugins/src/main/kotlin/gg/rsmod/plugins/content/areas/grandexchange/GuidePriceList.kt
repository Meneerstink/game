package gg.rsmod.plugins.content.areas.grandexchange

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.diaries.DiaryUi
import gg.rsmod.plugins.content.mechanics.exchange.GePrice
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import gg.rsmod.plugins.content.quests.tab.N108Ui
import java.util.Locale

/**
 * The market price guide of the Grand Exchange (OSRS Wiki "Farid Morrisane (ores and bars)": "gives players the current prices of
 * ores, bars and gems"). Night run 26-12: the option and the dialogue line did nothing. The list is the wiki's, minus what the 667
 * cache does not have (lead, nickel, cupronickel, zenyte); the prices are the Grand Exchange guide prices ([GePrice]).
 * ADAPTED: shown in the scroll window of the diaries, not in the OSRS price table.
 */
object GuidePriceList {
    val ORES_AND_BARS =
        listOf(
            436, 438, 440, 442, 444, 447, 449, 451, 453, 434, // copper .. runite ore, coal, clay
            2349, 2351, 2353, 2355, 2357, 2359, 2361, 2363, // bronze .. runite bar
            1623, 1607, 1621, 1605, 1619, 1603, 1617, 1601, 1631, 1615, 6571, 6573, // uncut and cut sapphire .. onyx
        )

    fun lines(player: Player, items: List<Int>): List<String> {
        val definitions = player.world.definitions
        val exchange = player.world.getService(GrandExchangeService::class.java)
        return items.map { id ->
            val price = GePrice.unit(definitions, exchange, id)
            "<col=${DiaryUi.TODO}>${definitions.get(ItemDef::class.java, id).name}: ${"%,d".format(Locale.US, price)} coins</col>"
        }
    }

    fun open(player: Player, title: String, items: List<Int>) {
        val journal = DiaryUi.J
        val lines = lines(player, items)
        player.openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = journal.INTERFACE)
        N108Ui.reset(player, journal.INTERFACE)
        player.setInterfaceEvents(journal.INTERFACE, journal.CLOSE, -1..-1, 0x2)
        player.setComponentText(interfaceId = journal.INTERFACE, component = journal.TITLE, title)
        for (i in 0 until journal.LINES) N108Ui.text(player, journal.INTERFACE, journal.LINE_FIRST + i, lines.getOrElse(i) { "" })
        N108Ui.scrollTop(player, journal.INTERFACE, journal.TEXTLAYER, journal.SCROLLBAR, 210)
        N108Ui.scroll(player, journal.INTERFACE, journal.TEXTLAYER, journal.SCROLLBAR, maxOf(210, lines.size * journal.LINE_H))
    }
}
