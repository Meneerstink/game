package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.ExamineEntityType
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.tools.importer.Dmm2WindowPort as W
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.tab.N108Ui
import java.util.Locale

/** Cache2686 OMNISHOP 7142/7144/7147/7245/7248/7254/7255, DBrow929/table39.
 * Currency row1206 is Deadman Points (not item13307 Blood money), as approved by V3.
 * Every purchase/refund goes through the NPC/session gate and the existing atomic store service.
 */
object Dmm2RewardUi : Dmm2Interactions.RewardUi {
    const val MAIN_SOURCE = 819
    const val SIDE_SOURCE = 806
    private const val EVENTS = 0x43e
    private const val HELP = "This panel will show further information about an item when selected from the left-hand menu.<br><br>" +
        "Once selected, you may then choose to purchase the item using the buttons below.<br><br>" +
        "You may also use the options menu to purchase multiples of an item."
    // The source row929 product order; enum ordinals are never supplied by a packet.
    val PRODUCTS = listOf(NigelRewardStore.Reward.ARMAGEDDON_WEAPONS, NigelRewardStore.Reward.CAPE_FABRIC,
        NigelRewardStore.Reward.ARMAGEDDON_TELEPORT, NigelRewardStore.Reward.RUG,
        NigelRewardStore.Reward.ANNIHILATION_WEAPONS, NigelRewardStore.Reward.BLUEPRINTS,
        NigelRewardStore.Reward.ANNIHILATION_TELEPORT)
    private class View(val main: Int, val side: Int) {
        var selected: NigelRewardStore.Reward? = null
        var selling: Int? = null
        var expanded = false
        var details = false
        var carried: List<Item?> = emptyList()
        var shownPoints = -1
    }
    private val VIEW = AttributeKey<View>(resetOnDeath = true)

    /**
     * Claude 18-11 (testclient: 8 Deadman Tasks paid 110 DP while the store was open, the footer kept 67,000): OSRS shows the balance
     * live, so while the store is open the footer is compared with the balance every 2 ticks and redrawn when another source changed it.
     */
    val POINTS_TIMER = TimerKey()
    fun tickPoints(player: Player) {
        val view = player.attr[VIEW] ?: return
        if (!visible(player)) return
        val balance = NigelRewardStore.balance(player)
        if (balance != view.shownPoints) drawPoints(player, view, balance)
        player.timers[POINTS_TIMER] = 2
    }
    private fun drawPoints(player: Player, view: View, balance: Int) {
        view.shownPoints = balance
        val points = number(balance)
        player.setComponentText(view.main, 33, points)
        player.setComponentText(view.main, 46, points)
    }
    private fun number(value: Int) = String.format(Locale.ENGLISH, "%,d", value)
    fun ready() = Dmm2Ids.interfaceId(MAIN_SOURCE) != null && Dmm2Ids.interfaceId(SIDE_SOURCE) != null

    override fun open(player: Player, store: NigelRewardStore) {
        val main = Dmm2Ids.interfaceId(MAIN_SOURCE) ?: return
        val side = Dmm2Ids.interfaceId(SIDE_SOURCE) ?: return
        player.openInterface(main, InterfaceDestination.MAIN_SCREEN)
        player.openInterface(side, InterfaceDestination.TAB_AREA)
        player.attr[VIEW] = View(main, side)
        player.setInterfaceEvents(main, W.REWARD_CLOSE, -1..-1, 2)
        listOf(11,12,W.INFO_FRAME_CLOSE).forEach { player.setInterfaceEvents(main,it,-1..-1,2) }
        PRODUCTS.indices.forEach { player.setInterfaceEvents(main, W.REWARD_FIRST + it*W.REWARD_STRIDE, -1..-1, EVENTS) }
        repeat(28) { player.setInterfaceEvents(side, W.SIDE_FIRST + it, -1..-1, EVENTS) }
        (26..29).forEach { player.setInterfaceEvents(main, it, -1..-1, 2) }
        (8..11).forEach { player.setInterfaceEvents(side, it, -1..-1, 2) }
        player.setInterfaceEvents(side, 3, -1..-1, 2)
        player.setComponentText(main, 45, "Deadman Points")
        player.setComponentText(main, 32, "Deadman Points")
        // OSRS desktop shows the balance in the footer; the expanded-view header overlaps normal-view help.
        player.setComponentHidden(main, 14, true)
        // Enum4988 is empty: source5771 draws a disabled dropdown, no Expand operation.
        player.setComponentHidden(main, 11, false)
        player.setComponentHidden(main, 12, true)
        player.setComponentHidden(main, 40, true)
        applyLayout(player)
        scroll(player, main, 38, 39, 311)
        scroll(player, main, 35, 36, 300)
        scroll(player, side, 6, 7, 160)
        refresh(player, store)
        player.timers[POINTS_TIMER] = 2
    }

    /** [main] = the window of this store or its copy for the sigils ([SigilStoreUi]). */
    private const val SELECTED_FRAME = gg.rsmod.game.tools.importer.NigelLookTool.SELECTED_FRAME

    internal fun layout(player: Player, main: Int, component: Int, x: Int, y: Int, w: Int, h: Int,
                       wm: Int = 0, hm: Int = 0, xm: Int = 0, ym: Int = 0) {
        val script = Dmm2Ids.script(W.LAYOUT_SOURCE) ?: return
        player.runClientScript(script,(main shl 16) or component,x,y,w,h,wm,hm,xm,ym)
    }

    /**
     * REWARD-STORE-QUANTITY (owner 05-12 'quantity loopt buiten het vak'): the 1/5/10/50 buy cluster (1205:26-29 in native layer 24,
     * fixed 225 px wide) is wider than the 200 px compact pane, so the first and last button stuck out. Compact: layer 24 = 200 px and
     * the buttons 44 px at a 48 px pitch (4..192); expanded keeps Desktop7245's 51 px at 55. Each button's 8-slice frame + label are its
     * 9 children 156 + 9*i (Dmm2WindowPort.button: corners, sides, then the label) and are resized with it.
     */
    private fun buyButtons(player: Player, main: Int, expanded: Boolean) {
        val width = if (expanded) 51 else 44
        val pitch = if (expanded) 55 else 48
        val height = 18
        layout(player, main, 24, 0, 0, if (expanded) 225 else 200, 44, 0, 0, 1, 0)
        (0 until 4).forEach { i ->
            layout(player, main, 26 + i, 4 + i * pitch, 26, width, height)
            val first = 156 + i * 9
            listOf(intArrayOf(0, 0, 9, 9), intArrayOf(width - 9, 0, 9, 9), intArrayOf(0, height - 9, 9, 9),
                intArrayOf(width - 9, height - 9, 9, 9), intArrayOf(0, 9, 9, height - 18), intArrayOf(9, 0, width - 18, 9),
                intArrayOf(width - 9, 9, 9, height - 18), intArrayOf(9, height - 9, width - 18, 9)).forEachIndexed { k, r ->
                layout(player, main, first + k, r[0], r[1], r[2].coerceAtLeast(0), r[3].coerceAtLeast(0))
            }
        }
    }

    private fun applyLayout(player: Player) {
        val view = player.attr[VIEW] ?: return
        frameLayout(player, view.main, view.expanded)
        PRODUCTS.indices.forEach { index ->
            W.cardLayout(view.expanded,index).forEachIndexed { child, r ->
                layout(player,view.main,W.REWARD_FIRST+index*W.REWARD_STRIDE+child,r.x,r.y,r.w,r.h)
            }
            player.setComponentHidden(view.main,W.REWARD_FIRST+index*W.REWARD_STRIDE+11,view.expanded)
        }
        scroll(player,view.main,38,39,if (view.expanded) 53 else 311)
    }

    /** Everything around the cards: filter row, info pane, points box, buttons and the view icon. */
    internal fun frameLayout(player: Player, main: Int, expanded: Boolean) {
        // Desktop7142: normal uses V23=200; expanded V23=-6,V26=12,V27=29.
        layout(player,main,10,6,6,if (expanded) 12 else 218,20,1,0)
        layout(player,main,13,0,0,if (expanded) 200 else 26,0,if (expanded) 0 else 1,1)
        layout(player,main,15,6,6,if (expanded) 12 else 218,38,1,1,0,2)
        if (expanded) layout(player,main,9,0,0,0,0,1,1)
        else layout(player,main,9,12,35,200,53,0,1,2,0)
        layout(player,main,21,0,if (expanded) 41 else 0,if (expanded) 24 else 0,if (expanded) 153 else 100,1,1,1,0)
        layout(player,main,22,0,if (expanded) 62 else 50,if (expanded) 24 else 0,44,1,0,1,2)
        layout(player,main,23,0,if (expanded) 12 else 0,if (expanded) 24 else 0,44,1,0,1,2)
        buyButtons(player, main, expanded)
        // SPELER-20261204-4: 'Welcome to the Deadman' is 163 px in b12; at width-20 (161) it wrapped to 3 lines and the first line rose
        // over the pane's top edge (owner photo 19:34). OSRS shows 2 lines (reward-store.png): 4 px margins give 173.
        layout(player,main,W.REWARD_INFO_TITLE,4,10,8,32,1,0)
        // SPELER-20261204-4 (testclient 21:03): stock/cost were width-50 at x 0 = 25 px left of the pane's centre, and
        // "12,000 Deadman Points" (135 px) wrapped to a third line against the bottom; the same 10 px margins as the help text.
        layout(player,main,W.REWARD_INFO_STOCK,10,85,20,18,1,0)
        layout(player,main,W.REWARD_INFO_COST,10,107,20,36,1,0)
        layout(player,main,W.REWARD_INFO_TEXT,10,52,20,300,1,0)
        layout(player,main,W.REWARD_INFO_ITEM,if (expanded) 200 else 72,48,36,32)
        // OSRS 819:14 (cache 2686): 206 px from the left, width minus 258 = up to the help icon. The old 218 ran on under Help and the view icon.
        if (expanded) layout(player,main,14,206,0,258,20,1,0)
        player.setComponentHidden(main,14,!expanded)
        player.setComponentHidden(main,12,!expanded) // source7142: Help exists only in the small-card layout
        val control = Dmm2Ids.script(W.CONTROL_SOURCE)
        Dmm2Ids.sprite(if (expanded) 4737 else 4735)?.let { sprite ->
            if (control != null) player.runClientScript(control,(main shl 16) or 11,(main shl 16) or W.VIEW_ICON,
                sprite,if (expanded) "Expand" else "Compact")
        }
    }

    fun toggleView(player: Player) {
        val view = player.attr[VIEW] ?: return
        if (!visible(player) || Dmm2Ids.script(W.LAYOUT_SOURCE) == null || Dmm2Ids.script(W.CONTROL_SOURCE) == null || Dmm2Ids.sprite(4735) == null || Dmm2Ids.sprite(4737) == null) return
        view.expanded = !view.expanded
        view.selected = null; view.selling = null; view.details = false
        applyLayout(player)
        NigelRewardStore.active?.let { refresh(player,it) }
    }

    fun help(player: Player) {
        val view = player.attr[VIEW] ?: return
        if (!visible(player)) return
        view.selected = null; view.details = true
        player.playSound(gg.rsmod.plugins.api.cfg.Sfx.INTERFACE_SELECT1) // source7154
        NigelRewardStore.active?.let { refresh(player,it) }
    }

    fun closeDetails(player: Player) {
        val view = player.attr[VIEW] ?: return
        view.selected = null; view.details = false
        NigelRewardStore.active?.let { refresh(player,it) }
    }

    override fun visible(player: Player) = player.attr[VIEW]?.let {
        player.interfaces.isVisible(it.main) && player.interfaces.isVisible(it.side)
    } == true

    private fun scroll(player: Player, root: Int, layer: Int, bar: Int, height: Int) {
        player.runClientScript(DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT, (root shl 16) or layer, (root shl 16) or bar, height)
    }

    override fun refresh(player: Player, store: NigelRewardStore) {
        val view = player.attr[VIEW] ?: return
        view.carried = player.inventory.map { it?.let(::Item) }
        player.setComponentHidden(view.main,9,view.expanded && !view.details)
        player.setComponentHidden(view.main,20,!view.expanded)
        player.setComponentText(view.main,W.INFO_FRAME_TITLE,if (view.selected == null) "Help" else "Item Info")
        drawPoints(player, view, NigelRewardStore.balance(player))
        PRODUCTS.forEachIndexed { index, reward ->
            val id = store.contract.rewards[reward] ?: return@forEachIndexed
            val first = W.REWARD_FIRST + index*W.REWARD_STRIDE
            player.setComponentItem(view.main, first+10, id, 1)
            player.setComponentText(view.main, first+11, Item(id).getName(player.world.definitions))
        }
        val selected = view.selected
        val id = selected?.let { store.contract.rewards[it] }
        player.setComponentText(view.main, W.REWARD_INFO_TITLE, if (id == null) "Welcome to the Deadman<br>Reward Store." else Item(id).getName(player.world.definitions))
        player.setComponentHidden(view.main, W.REWARD_INFO_ITEM, id == null)
        // OSRS 7144: the selected card is outlined in orange, in the normal view only (the small-card view covers the cards with the pane).
        val framed = selected != null && !view.expanded
        if (framed) W.cardLayout(false, PRODUCTS.indexOf(selected))[0].let { player.setComponentPosition(view.main, SELECTED_FRAME, it.x, it.y) }
        player.setComponentHidden(view.main, SELECTED_FRAME, !framed)
        if (id != null) player.setComponentItem(view.main, W.REWARD_INFO_ITEM, id, 1)
        player.setComponentText(view.main, W.REWARD_INFO_STOCK, if (id == null) "" else "Unlimited stock")
        player.setComponentText(view.main, W.REWARD_INFO_COST, if (selected == null) "" else "Cost<br>${number(selected.price)} Deadman Points")
        player.setComponentText(view.main, W.REWARD_INFO_TEXT, if (id == null) HELP else "")
        // 7147 skips the icon/stock/cost blocks for Help; its paragraph begins immediately below the title.
        player.setComponentPosition(view.main, W.REWARD_INFO_TEXT,10,if (id == null) 52 else 137)
        val helpHeight = HELP.split("<br>").sumOf { N108Ui.lines(player.world,"p12_full",it,if (view.expanded) 417 else 161) }*16
        scroll(player,view.main,35,36,if (id == null) 52+helpHeight+10 else 149)
        player.setComponentHidden(view.main, 23, selected == null)
        (26..29).forEach { player.setComponentHidden(view.main, it, selected == null) }
        val sold = view.selling?.let { slot -> view.carried.getOrNull(slot) }
        player.setComponentHidden(view.side, 1, sold == null)
        view.carried.forEachIndexed { slot, item ->
            player.setComponentHidden(view.side, W.SIDE_FIRST+slot, item == null || sold != null)
            if (item != null) player.setComponentItem(view.side, W.SIDE_FIRST+slot, item.id, item.amount)
        }
        if (sold != null) {
            val base = sold.toUnnoted(player.world.definitions).id
            val reward = PRODUCTS.firstOrNull { store.contract.rewards[it] == base }
            val count = available(player, sold.id)
            player.setComponentText(view.side, W.SIDE_TITLE, sold.getName(player.world.definitions))
            player.setComponentItem(view.side, W.SIDE_ITEM, sold.id, 1)
            player.setComponentText(view.side, W.SIDE_OWNED, "$count Owned")
            player.setComponentText(view.side, W.SIDE_VALUE, if (reward == null || sold.hasAnyAttr()) "No shop offer" else "Value<br>${number(reward.price)} Deadman Points")
            (8..11).forEach { player.setComponentHidden(view.side, it, reward == null || sold.hasAnyAttr()) }
        }
        player.inventory.dirty = true
    }

    /** Component determines the source row; the client never supplies a price, currency or purchased id. */
    fun product(player: Player, index: Int, option: Int) {
        val view = player.attr[VIEW] ?: return
        if (!visible(player)) return
        val reward = PRODUCTS.getOrNull(index) ?: return
        val store = NigelRewardStore.active ?: return
        if (option == 10) { store.contract.rewards[reward]?.let { player.world.sendExamine(player, it, ExamineEntityType.ITEM) }; return }
        if (option == 1) {
            player.playSound(gg.rsmod.plugins.api.cfg.Sfx.INTERFACE_SELECT1) // 9771
            view.selected = reward; view.details = true; refresh(player, store); return
        }
        val amount = when (option) { 2 -> 1; 3 -> 5; 4 -> 10; 5 -> 50; else -> return }
        buy(player, reward, amount)
    }

    /** SPELER-20261204-4 punt 06: a refused purchase says why (OSRS shop wording; no Wiki quote for Nigel, see kaart DMM-SIGILS F). */
    fun buyFailMessage(result: NigelRewardStore.Result): String? = when (result) {
        NigelRewardStore.Result.NOT_ENOUGH_POINTS -> "You don't have enough Deadman Points."
        NigelRewardStore.Result.NO_SPACE -> "You don't have enough inventory space."
        else -> null
    }

    private fun buy(player: Player, reward: NigelRewardStore.Reward, amount: Int) {
        buyFailMessage(Dmm2Interactions.buy(player, reward, amount))?.let { player.message(it) }
    }

    fun buySelected(player: Player, button: Int) {
        val selected = player.attr[VIEW]?.selected ?: return
        val amount = listOf(1,5,10,50).getOrNull(button) ?: return
        if (!visible(player)) return
        player.playSound(gg.rsmod.plugins.api.cfg.Sfx.INTERFACE_SELECT1) // 9776
        buy(player, selected, amount)
    }

    private fun available(player: Player, id: Int) = player.inventory.filterNotNull()
        .filter { it.id == id && !it.hasAnyAttr() && it.amount > 0 }.sumOf { it.amount.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    fun inventory(player: Player, slot: Int, option: Int, packetItem: Int) {
        val view = player.attr[VIEW] ?: return
        if (!visible(player) || view.selling != null) return
        val shown = view.carried.getOrNull(slot) ?: return
        val live = player.inventory.rawItems.getOrNull(slot) ?: return
        if (packetItem != shown.id || live.id != shown.id || live.amount != shown.amount || live.attr != shown.attr) return
        if (option == 10) { player.world.sendExamine(player, shown.id, ExamineEntityType.ITEM); return }
        if (option !in 1..5) return
        player.playSound(gg.rsmod.plugins.api.cfg.Sfx.INTERFACE_SELECT1) // 7251
        if (option == 1) { view.selling = slot; NigelRewardStore.active?.let { refresh(player, it) }; return }
        val amount = when (option) { 2 -> 1; 3 -> 5; 4 -> 10; 5 -> 50; else -> return }
        val count = minOf(amount, available(player, shown.id))
        if (count > 0) Dmm2Interactions.sell(player, slot, shown.id, count)
    }

    fun sellSelected(player: Player, button: Int) {
        val view = player.attr[VIEW] ?: return
        val slot = view.selling ?: return
        val shown = view.carried.getOrNull(slot) ?: return
        val live = player.inventory.rawItems.getOrNull(slot) ?: return
        if (shown.id != live.id || shown.amount != live.amount || shown.attr != live.attr) return
        val amount = listOf(1,5,10,50).getOrNull(button) ?: return
        val count = minOf(amount, available(player, shown.id))
        if (count > 0) Dmm2Interactions.sell(player, slot, shown.id, count)
    }

    fun closeInfo(player: Player) {
        val view = player.attr[VIEW] ?: return
        view.selling = null
        NigelRewardStore.active?.let { refresh(player, it) }
    }

    fun close(player: Player) {
        val view = player.attr[VIEW] ?: return
        player.attr.remove(VIEW)
        Dmm2Interactions.closeRewards(player)
        if (player.interfaces.isVisible(view.main)) player.closeInterface(view.main)
        if (player.interfaces.isVisible(view.side)) player.closeInterface(view.side)
        player.openInterface(dest = InterfaceDestination.INVENTORY_TAB)
    }
}
