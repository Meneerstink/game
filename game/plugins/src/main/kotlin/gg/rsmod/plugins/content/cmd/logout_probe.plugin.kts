package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.IfButtonMessage
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.inter.bank.Bank
import gg.rsmod.plugins.content.mechanics.exchange.GeHousePricing
import gg.rsmod.plugins.content.mechanics.shops.ItemCurrency
import gg.rsmod.plugins.content.mechanics.trading.getTradeSession

/**
 * DUPE-ECONOMIE-GEREEDSCHAP 02 (nachtrun 03-12): `logoutprobe <teamtestbotA> <teamtestbotB>` = logging out in the middle of a trade or a
 * bank action. It runs the real logout hooks (plugins.executeLogout, what Client.handleLogout does right before the save) and then counts
 * what WOULD be saved: every container of both players (JsonPlayerSerializer.getPersistentContainers = Player.containers).
 * Each case must leave the sum of both exactly equal, except a trade that really completed (sum still equal, items swapped).
 * SHOP cases (nachtrun 06-12, punt 02 'winkelhandeling'): buying/selling in a general store and logging out at once - the value
 * (coins + items at the shop's own price) may only go down, and nothing may change any more after the logout (3 ticks later).
 * '[logoutprobe] OK|CHANGE ...' per case, 'EINDE n gevallen, m fout'. Test server + team bots only.
 */
gg.rsmod.game.CommandServerCommands.handlers["logoutprobe"] = { w, a ->
    val pa = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    val pb = w.getPlayerForName(a.getOrNull(1) ?: "") as? Client
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "logoutprobe: test server only"
    } else if (pa == null || pb == null || pa === pb || listOf(pa, pb).any { !it.username.lowercase().startsWith("teamtestbot") }) {
        "usage: logoutprobe <teamtestbotA> <teamtestbotB> (both online, next to each other)"
    } else {
        fun saved(): Map<Int, Long> {
            val m = HashMap<Int, Long>()
            for (p in listOf(pa, pb)) for (c in p.containers.values) c.rawItems.forEach { if (it != null && it.amount > 0) m.merge(it.id, it.amount.toLong(), Long::plus) }
            return m
        }
        fun diff(b: Map<Int, Long>, n: Map<Int, Long>): String =
            (b.keys + n.keys).filter { (b[it] ?: 0L) != (n[it] ?: 0L) }.joinToString(",") { "$it:${b[it] ?: 0}->${n[it] ?: 0}" }
        fun opTrade(p: Client, other: Client): Message? =
            when (p.options.indexOfFirst { it != null && it.equals("Trade with", ignoreCase = true) } + 1) {
                1 -> gg.rsmod.game.message.impl.OpPlayer1Message(other.index)
                2 -> gg.rsmod.game.message.impl.OpPlayer2Message(other.index)
                3 -> gg.rsmod.game.message.impl.OpPlayer3Message(other.index)
                4 -> gg.rsmod.game.message.impl.OpPlayer4Message(other.index)
                5 -> gg.rsmod.game.message.impl.OpPlayer5Message(other.index)
                6 -> gg.rsmod.game.message.impl.OpPlayer6Message(other.index)
                7 -> gg.rsmod.game.message.impl.OpPlayer7Message(other.index)
                8 -> gg.rsmod.game.message.impl.OpPlayer8Message(other.index)
                else -> null
            }
        val first = IfButtonMessage((335 shl 16) or 16, 0, -1, -1, 61)
        val second = IfButtonMessage((334 shl 16) or 21, 0, -1, -1, 61)
        fun logout(p: Client) = w.plugins.executeLogout(p)
        data class Case(val name: String, val trade: Boolean, val shop: Boolean = false, val run: suspend gg.rsmod.game.model.queue.QueueTask.() -> Unit)
        val offerAll: () -> Unit = {
            pa.getTradeSession()?.let { it.offer(0, 1000); it.offer(1, 1) }
            pb.getTradeSession()?.let { it.offer(0, 500); it.offer(1, 1) }
        }
        val cases = listOf(
            Case("trade scherm 1, beiden hebben aangeboden, A logt uit", true) { offerAll(); wait(1); logout(pa) },
            Case("trade scherm 2 (bevestigen), B logt uit", true) {
                offerAll(); wait(1); pa.gameSystem.inject(first); pb.gameSystem.inject(first); wait(2); logout(pb)
            },
            Case("trade scherm 2, A heeft bevestigd, A logt uit", true) {
                offerAll(); wait(1); pa.gameSystem.inject(first); pb.gameSystem.inject(first); wait(2)
                pa.gameSystem.inject(second); wait(1); logout(pa)
            },
            Case("trade voltooid en in dezelfde tick loggen beiden uit", true) {
                offerAll(); wait(1); pa.gameSystem.inject(first); pb.gameSystem.inject(first); wait(2)
                pa.getTradeSession()?.progress(); pb.getTradeSession()?.progress(); logout(pa); logout(pb)
            },
            Case("A logt uit, B bevestigt daarna nog 3x", true) {
                offerAll(); wait(1); pa.gameSystem.inject(first); pb.gameSystem.inject(first); wait(2)
                val late = pb.getTradeSession()
                pa.getTradeSession()?.progress(); logout(pa); repeat(3) { late?.progress() }
            },
            Case("bank: whip + 1000 coins storten en meteen uitloggen", false) {
                Bank.deposit(pa, pa.inventory, 0, 1000); Bank.deposit(pa, pa.inventory, 1, 1); logout(pa)
            },
            Case("bank: opnemen en meteen uitloggen", false) {
                Bank.deposit(pa, pa.inventory, 0, 1000); wait(1)
                Bank.withdraw(pa, 995, 400, pa.bank.getItemIndex(995, false)); logout(pa)
            },
        )
        val defs = w.definitions
        val shop = GeHousePricing.allShops(w).filter { (it.currency as? ItemCurrency)?.currencyItem == 995 }
            .filter { it.name.contains("general", true) }
            .firstOrNull { sh -> sh.items.any { si -> si != null && si.currentAmount > 0 && runCatching { !Item(si.item, 1).getDef(defs).stackable }.getOrDefault(false) } }
        val cur = shop?.currency as? ItemCurrency
        // The cheapest non-stackable item in stock that still costs something (the bots carry 1000 coins).
        val shopSlot = shop?.items?.withIndex()
            ?.filter { (_, si) -> si != null && si.currentAmount > 0 && runCatching { !Item(si.item, 1).getDef(defs).stackable }.getOrDefault(false) }
            ?.filter { (_, si) -> runCatching { cur!!.sellPriceOf(w, si!!) in 1..1000 }.getOrDefault(false) }
            ?.minByOrNull { (_, si) -> runCatching { cur!!.sellPriceOf(w, si!!) }.getOrDefault(Int.MAX_VALUE) }?.index ?: -1
        val shopItem = shop?.items?.getOrNull(shopSlot)?.item ?: -1
        val itemPrice: Long = shop?.items?.getOrNull(shopSlot)?.let { cur?.sellPriceOf(w, it)?.toLong() } ?: 0L
        val whipPrice: Long = cur?.let { runCatching { it.sellPriceOf(w, gg.rsmod.game.model.shop.ShopItem(4151, 1)).toLong() }.getOrNull() } ?: 0L
        fun value(m: Map<Int, Long>): Long = (m[995] ?: 0L) + (m[shopItem] ?: 0L) * itemPrice + (m[4151] ?: 0L) * whipPrice
        val allCases = if (shop == null || cur == null || shopSlot < 0) cases else cases + listOf(
            Case("winkel: 1 item kopen en meteen uitloggen", false, shop = true) { cur.sellToPlayer(pa, shop, shopSlot, 1); logout(pa) },
            Case("winkel: whip verkopen en meteen uitloggen", false, shop = true) { cur.buyFromPlayer(pa, shop, 1, 1); logout(pa) },
        )
        fun log(s: String) = gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[logoutprobe] $s" }
        w.queue {
            var bad = 0
            for (c in allCases) {
                for (p in listOf(pa, pb)) {
                    p.getTradeSession()?.decline()
                    p.containers.values.forEach { it.removeAll() }
                    p.inventory.add(Item(995, 1000)); p.inventory.add(Item(4151, 1))
                }
                wait(2)
                var open = true
                if (c.trade) {
                    opTrade(pa, pb)?.let { pa.gameSystem.inject(it) }
                    wait(3)
                    opTrade(pb, pa)?.let { pb.gameSystem.inject(it) }
                    wait(4)
                    open = pa.getTradeSession() != null && pb.getTradeSession() != null
                }
                val before = saved()
                val crash = try { c.run(this); "" } catch (e: Exception) { "crash ${e.javaClass.simpleName}: ${e.message}" }
                val direct = diff(before, saved())
                wait(3)
                val late = diff(before, saved())
                val ok = if (c.shop) {
                    // One real exchange that costs the player (value never up), and nothing more after the logout.
                    crash.isEmpty() && direct.isNotEmpty() && late == direct && value(saved()) <= value(before)
                } else open && crash.isEmpty() && direct.isEmpty() && late.isEmpty()
                if (!ok) bad++
                log("${if (ok) "OK" else if (!open) "NO-TRADE" else "CHANGE"} $crash bij-opslaan=[$direct] 3-ticks-later=[$late] | ${c.name} | A coins=${pa.inventory.getItemCount(995)} whip=${pa.inventory.getItemCount(4151)} B coins=${pb.inventory.getItemCount(995)} whip=${pb.inventory.getItemCount(4151)}")
            }
            log("EINDE ${allCases.size} gevallen, $bad fout (winkel: ${shop?.name ?: "GEEN general store"} item=$shopItem prijs=$itemPrice whip=$whipPrice)")
        }
        "logoutprobe: ${allCases.size} cases started for ${pa.username} + ${pb.username} (log '[logoutprobe]')"
    }
}
