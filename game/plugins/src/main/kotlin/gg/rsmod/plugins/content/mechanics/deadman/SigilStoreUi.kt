package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.ExamineEntityType
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilTexts
import gg.rsmod.plugins.content.quests.foundation.StorylineLamps
import gg.rsmod.plugins.content.quests.tab.N108Ui
import java.lang.ref.WeakReference
import java.util.Locale
import gg.rsmod.plugins.content.mechanics.deadman.SigilStore.Product
import gg.rsmod.game.tools.importer.Dmm2WindowPort as W
import gg.rsmod.game.tools.importer.SigilStoreWindowTool as S

/**
 * SIGILS-WINKEL: the window of [SigilStore] (owner photo 06-12 = OSRS 'Deadman's Skull Store'), interface [S.INTERFACE_ID]. The client only
 * sends which card was clicked; the sigil, the price and the stock come from the server's own list.
 */
object SigilStoreUi {
    const val MAIN = S.INTERFACE_ID
    private const val TITLE = "Deadman's Skull Store"
    private const val CURRENCY = "Deadman Points"
    private const val HELP = "Feel free to peruse our stock.<br><br>This panel will show further information about an item when selected from the left-hand menu.<br><br>" +
        "Once selected, you may then choose to purchase the item using the buttons below."

    /** The labels of the buy buttons 1 / 5 / 10 / 50; the last three are drawn but off (owner 25-12: one of each sigil per player). */
    private val BUY_LABELS = listOf(164 to "1", 173 to "5", 182 to "10", 191 to "50")
    private const val OFF = "<col=9f9f9f>"

    /** Select (1), Buy-1 (2) and Examine (10): the stock is one, so the 5/10/50 options stay off. */
    private const val CARD_EVENTS = 0x406

    /** OSRS enum 2767 names; its Attune / Permanent / Toggle / Early Game groups do not exist on this server. */
    enum class Filter(val label: String, val kind: Sigil.Kind?) {
        ALL("Show all", null),
        COMBAT("Combat Sigil", Sigil.Kind.COMBAT),
        UTILITY("Utility Sigil", Sigil.Kind.UTILITY),
        SKILLING("Skilling Sigil", Sigil.Kind.SKILLING),
        LAMP("Quest Lamp", null),
        ;

        fun shows(product: Product): Boolean =
            when (this) {
                ALL -> true
                LAMP -> product is Product.OfLamp
                else -> product is Product.OfSigil && product.sigil.kind == kind
            }
    }

    private class View(val npc: WeakReference<Npc>) {
        var filter = Filter.ALL
        var shown: List<Product> = SigilStore.catalogue
        var selected: Product? = null
        var expanded = false
        var details = false
        var listOpen = false
        var points = -1
    }

    private val VIEW = AttributeKey<View>(resetOnDeath = true)
    val POINTS_TIMER = TimerKey()

    fun open(player: Player, npc: Npc): Boolean {
        if (!Dmm2Interactions.isNigel(npc) || !Dmm2Interactions.near(player, npc)) return false
        player.closeMainInterface()
        player.openInterface(MAIN, InterfaceDestination.MAIN_SCREEN)
        player.attr[VIEW] = View(WeakReference(npc))
        listOf(11, 12, W.INFO_FRAME_CLOSE, W.REWARD_CLOSE, W.FILTER_LABEL, 26).forEach { player.setInterfaceEvents(MAIN, it, -1..-1, 2) }
        repeat(S.FILTERS) { player.setInterfaceEvents(MAIN, S.FILTER_FIRST + it, -1..-1, 2) }
        repeat(S.TILES) {
            player.setInterfaceEvents(MAIN, card(false, it) + S.CLICK, -1..-1, CARD_EVENTS)
            player.setInterfaceEvents(MAIN, card(true, it) + S.CLICK, -1..-1, CARD_EVENTS)
        }
        player.setComponentText(MAIN, W.REWARD_TITLE, TITLE)
        player.setComponentText(MAIN, 45, CURRENCY)
        player.setComponentText(MAIN, 32, CURRENCY)
        player.setComponentHidden(MAIN, 11, false)
        player.setComponentHidden(MAIN, 40, true)
        Filter.values().forEach { player.setComponentText(MAIN, S.FILTER_FIRST + it.ordinal, it.label) }
        drawLayout(player)
        player.timers[POINTS_TIMER] = 2
        return true
    }

    fun visible(player: Player) = player.attr[VIEW] != null && player.interfaces.isVisible(MAIN)

    /** Every action needs the open window and Nigel within reach. */
    private fun session(player: Player): View? {
        val view = player.attr[VIEW] ?: return null
        val npc = view.npc.get()
        if (npc == null || !Dmm2Interactions.near(player, npc) || !player.interfaces.isVisible(MAIN)) {
            close(player)
            return null
        }
        return view
    }

    private fun card(expanded: Boolean, index: Int) =
        if (expanded) S.EXPANDED_FIRST + index * S.EXPANDED_STRIDE else S.COMPACT_FIRST + index * S.COMPACT_STRIDE

    private fun number(value: Int) = String.format(Locale.ENGLISH, "%,d", value)

    private fun scroll(player: Player, layer: Int, bar: Int, height: Int) =
        player.runClientScript(DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT, (MAIN shl 16) or layer, (MAIN shl 16) or bar, height)

    private fun drawLayout(player: Player) {
        val view = player.attr[VIEW] ?: return
        Dmm2RewardUi.frameLayout(player, MAIN, view.expanded)
        player.setComponentHidden(MAIN, S.COMPACT_LAYER, view.expanded)
        player.setComponentHidden(MAIN, S.EXPANDED_LAYER, !view.expanded)
        fillCards(player, view.expanded)
        drawCards(player, view)
        drawInfo(player, view)
    }

    /**
     * Card n always belongs to product n. The filter only hides and moves cards ([drawCards]), so a click that was sent before a filter
     * change and arrives after it still means the sigil the player saw.
     */
    private fun fillCards(player: Player, expanded: Boolean) = SigilStore.catalogue.forEachIndexed { index, product ->
        val first = card(expanded, index)
        player.setComponentItem(MAIN, first + S.ITEM, product.itemId, 1)
        if (!expanded) player.setComponentText(MAIN, first + S.NAME, shortName(product))
        player.runClientScript(OPBASE_SCRIPT, (MAIN shl 16) or (first + S.CLICK), "<col=ff9040>${shortName(product)}")
    }

    private fun drawCards(player: Player, view: View) {
        view.shown = SigilStore.catalogue.filter { view.filter.shows(it) }
        player.setComponentText(MAIN, W.FILTER_LABEL, view.filter.label)
        showList(player, view, false)
        repeat(S.TILES) { index ->
            val first = card(view.expanded, index)
            val place = view.shown.indexOf(SigilStore.catalogue.getOrNull(index))
            player.setComponentHidden(MAIN, first, place < 0)
            if (place >= 0) S.card(view.expanded, place).let { player.setComponentPosition(MAIN, first, it.x, it.y) }
        }
        scroll(player, 38, 39, S.gridHeight(view.expanded, view.shown.size))
    }

    private fun drawInfo(player: Player, view: View) {
        val product = view.selected
        val index = product?.let { view.shown.indexOf(it) } ?: -1
        val frame = if (view.expanded) S.EXPANDED_FRAME else S.COMPACT_FRAME
        if (index >= 0) S.card(view.expanded, index).let { player.setComponentPosition(MAIN, frame, it.x, it.y) }
        player.setComponentHidden(MAIN, frame, index < 0)
        player.setComponentHidden(MAIN, 9, view.expanded && !view.details)
        player.setComponentHidden(MAIN, 20, !view.expanded)
        player.setComponentText(MAIN, W.INFO_FRAME_TITLE, if (product == null) "Help" else "Item Info")
        player.setComponentText(MAIN, W.REWARD_INFO_TITLE, if (product == null) "Welcome to the<br>$TITLE." else label(product))
        player.setComponentHidden(MAIN, W.REWARD_INFO_ITEM, product == null)
        if (product != null) player.setComponentItem(MAIN, W.REWARD_INFO_ITEM, product.itemId, 1)
        player.setComponentText(MAIN, W.REWARD_INFO_STOCK, if (product == null) "" else "${SigilStore.stock(player, product)} in stock")
        player.setComponentText(MAIN, W.REWARD_INFO_COST,
            if (product == null) "" else "<col=ffffff>Cost<br><col=ffffff>${number(product.price)} $CURRENCY")
        val text = if (product == null) HELP else describe(product)
        val top = if (product == null) 52 else 149
        player.setComponentText(MAIN, W.REWARD_INFO_TEXT, text)
        player.setComponentPosition(MAIN, W.REWARD_INFO_TEXT, 10, top)
        val lines = text.split("<br>").sumOf { N108Ui.lines(player.world, "p12_full", it, if (view.expanded) 417 else 161) }
        scroll(player, 35, 36, top + lines * 16 + 10)
        // The four buttons always stand there, as on the OSRS photo (owner 25-12); grey = nothing to buy with it.
        BUY_LABELS.forEachIndexed { button, (component, amount) ->
            val on = button == 0 && product != null && SigilStore.stock(player, product) > 0
            player.setComponentText(MAIN, component, if (on) amount else "$OFF$amount")
        }
        drawPoints(player, view)
    }

    private fun drawPoints(player: Player, view: View) {
        view.points = NigelRewardStore.balance(player)
        player.setComponentText(MAIN, 33, number(view.points))
        player.setComponentText(MAIN, 46, number(view.points))
    }

    /** Points can change while the store is open (a finished Deadman task): compare every 2 ticks, as [Dmm2RewardUi.tickPoints]. */
    fun tickPoints(player: Player) {
        val view = player.attr[VIEW] ?: return
        if (!visible(player)) return
        if (NigelRewardStore.balance(player) != view.points) drawPoints(player, view)
        player.timers[POINTS_TIMER] = 2
    }

    private fun showList(player: Player, view: View, open: Boolean) {
        view.listOpen = open
        player.setComponentHidden(MAIN, S.FILTER_LIST, !open)
    }

    fun toggleList(player: Player) {
        val view = session(player) ?: return
        player.playSound(Sfx.INTERFACE_SELECT1)
        showList(player, view, !view.listOpen)
    }

    fun filter(player: Player, row: Int) {
        val view = session(player) ?: return
        val picked = Filter.values().getOrNull(row) ?: return
        if (!view.listOpen) return
        player.playSound(Sfx.INTERFACE_SELECT1)
        view.filter = picked
        view.selected = null
        view.details = false
        drawCards(player, view)
        drawInfo(player, view)
    }

    fun toggleView(player: Player) {
        val view = session(player) ?: return
        view.expanded = !view.expanded
        view.selected = null
        view.details = false
        drawLayout(player)
    }

    fun help(player: Player) {
        val view = session(player) ?: return
        player.playSound(Sfx.INTERFACE_SELECT1)
        view.selected = null
        view.details = true
        drawInfo(player, view)
    }

    fun closeDetails(player: Player) {
        val view = session(player) ?: return
        view.selected = null
        view.details = false
        drawInfo(player, view)
    }

    /** [expanded] = the grid the click came from, [index] = the product of that card; a late click on a hidden grid or card does nothing. */
    fun product(player: Player, expanded: Boolean, index: Int, option: Int) {
        val view = session(player) ?: return
        if (view.expanded != expanded) return
        val product = SigilStore.catalogue.getOrNull(index)?.takeIf { it in view.shown } ?: return
        when (option) {
            1 -> {
                player.playSound(Sfx.INTERFACE_SELECT1)
                view.selected = product
                view.details = true
                showList(player, view, false)
                drawInfo(player, view)
            }
            2 -> buy(player, view, product)
            10 -> player.world.sendExamine(player, product.itemId, ExamineEntityType.ITEM)
        }
    }

    fun buySelected(player: Player) {
        val view = session(player) ?: return
        val product = view.selected ?: return
        player.playSound(Sfx.INTERFACE_SELECT1)
        buy(player, view, product)
    }

    private fun buy(player: Player, view: View, product: Product) {
        when (SigilStore.buy(player, product)) {
            SigilStore.Result.OK -> drawInfo(player, view)
            SigilStore.Result.OUT_OF_STOCK ->
                player.message(if (product is Product.OfLamp) "You already have this storyline." else "The shop has run out of stock.")
            SigilStore.Result.NOT_REACHED -> player.message(StorylineLamps.needBracket((product as Product.OfLamp).lamp))
            SigilStore.Result.NOT_ENOUGH_POINTS -> player.message("You don't have enough Deadman Points.")
            SigilStore.Result.NO_SPACE -> player.message("You don't have enough inventory space.")
            SigilStore.Result.NOT_FOR_SALE -> Unit
        }
    }

    private fun label(product: Product): String =
        when (product) {
            is Product.OfSigil -> product.sigil.label
            is Product.OfLamp -> product.lamp.label
        }

    private fun describe(product: Product): String =
        when (product) {
            is Product.OfSigil -> SigilTexts.of(product.sigil)
            is Product.OfLamp -> StorylineLamps.storeText(product.lamp)
        }

    /** A lamp's card shows the item name; the text below it is one line of the card. */
    fun shortName(product: Product): String =
        when (product) {
            is Product.OfSigil -> shortName(product.sigil)
            is Product.OfLamp -> product.lamp.label.removeSuffix(" quest lamp") + " lamp"
        }

    /** OSRS card names leave out 'Sigil of (the)'. */
    fun shortName(sigil: Sigil): String = sigil.label.removePrefix("Sigil of ").removePrefix("the ").removePrefix("The ")

    fun close(player: Player) {
        player.attr[VIEW] ?: return
        player.attr.remove(VIEW)
        if (player.interfaces.isVisible(MAIN)) player.closeInterface(MAIN)
    }
}
