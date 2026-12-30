package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.mechanics.exchange.GeSelection
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeInterface
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import gg.rsmod.plugins.content.mechanics.exchange.OfferStatus
import gg.rsmod.plugins.content.mechanics.exchange.OfferType

/**
 * LANCERING soort 11 (MEERSPELER, 28-11): `multiprobe <teamtestbotA> <teamtestbotB>` runs two bots through what players do to each
 * other: a Grand Exchange sale from A to B through the screen's own functions (beginSell/select/confirm, collect, collectAll, abort -
 * the same calls the 105/107 buttons make), with a full inventory, a partial fill + abort, a double confirm, an overflowing price, an
 * item that vanishes before confirm; then ground items: B taking A's loot before it turns public, both bots taking one public item in
 * the same tick. The value counter = every item of both bots (inventory + equipment + bank) PLUS what their GE offers still hold or owe;
 * it may only drop by the GE convenience fee. '[multiprobe] OK|CHANGE'. Test server + team bots only; the bots are reset each case.
 */
gg.rsmod.game.CommandServerCommands.handlers["multiprobe"] = { w, a ->
    val pa = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    val pb = w.getPlayerForName(a.getOrNull(1) ?: "") as? Client
    val service = w.getService(GrandExchangeService::class.java)
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "multiprobe: test server only"
    } else if (service == null) {
        "multiprobe: no Grand Exchange service"
    } else if (pa == null || pb == null || listOf(pa, pb).any { !it.username.lowercase().startsWith("teamtestbot") }) {
        "usage: multiprobe <teamtestbotA> <teamtestbotB> [item id] (both online)"
    } else {
        // The house sells the whip under A's price, so the house wins that sale (owner 25-12: the best price wins). An item the house does
        // not deal in, such as an ornament kit, is traded between A and B.
        val whip = a.getOrNull(2)?.toIntOrNull() ?: 4151
        val coins = 995
        val bots = listOf(pa, pb)
        fun log(s: String) = gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[multiprobe] $s" }
        fun name(p: Client) = GrandExchangeInterface.username(p)
        fun wealth(): Map<Int, Long> {
            val m = HashMap<Int, Long>()
            for (p in bots) {
                for (c in listOf(p.inventory, p.equipment, p.bank)) c.rawItems.forEach { if (it != null) m.merge(it.id, it.amount.toLong(), Long::plus) }
                for (o in service.offersFor(name(p))) {
                    if (o.collectableCoins > 0) m.merge(coins, o.collectableCoins, Long::plus)
                    if (o.collectableItems > 0) m.merge(o.itemId, o.collectableItems.toLong(), Long::plus)
                    if (o.status == OfferStatus.ACTIVE && o.remaining > 0) {
                        if (o.type == OfferType.BUY) m.merge(coins, o.remaining.toLong() * o.pricePerItem, Long::plus) else m.merge(o.itemId, o.remaining.toLong(), Long::plus)
                    }
                }
            }
            return m
        }
        fun diff(b: Map<Int, Long>, n: Map<Int, Long>): String =
            (b.keys + n.keys).filter { (b[it] ?: 0L) != (n[it] ?: 0L) }.joinToString(",") { "$it:${b[it] ?: 0}->${n[it] ?: 0}" }
        fun clearGe(p: Client) {
            for (o in service.offersFor(name(p))) {
                if (o.status == OfferStatus.ACTIVE) service.cancel(name(p), o.id)
                service.takePart(name(p), o.id, true)
                service.takePart(name(p), o.id, false)
                service.releaseIfDrained(name(p), o.id)
            }
        }
        fun reset(coinsB: Int) {
            for (p in bots) {
                clearGe(p)
                p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll()
                p.attr.remove(GrandExchangeInterface.SELECTION_ATTR)
            }
            pa.moveTo(Tile(3164, 3487, 0))
            pb.moveTo(Tile(3165, 3487, 0))
            pa.inventory.add(Item(whip, 1))
            pa.inventory.add(Item(coins, 1000))
            pb.inventory.add(Item(coins, coinsB))
        }
        val quote = service.houseQuote(whip)
        // Above the house's bid, so A's sale rests in the book for B (the house only buys at or below its bid).
        val price = (maxOf(quote?.ask ?: 0, quote?.bid ?: 0, 100_000)) * 3
        val fee = service.taxPerItem(whip, price).toLong()
        fun sell(p: Client, qty: Int, at: Int, hook: () -> Unit = {}): Boolean {
            GrandExchangeInterface.beginSell(p, 0)
            if (!GrandExchangeInterface.select(p, whip, qty)) return false
            p.attr[GrandExchangeInterface.SELECTION_ATTR]?.let { it.price = at; it.quantity = qty }
            hook()
            return GrandExchangeInterface.confirm(p)
        }
        fun buy(p: Client, qty: Int, at: Int, slot: Int = 0): Boolean {
            GrandExchangeInterface.beginBuy(p, slot)
            if (!GrandExchangeInterface.select(p, whip)) return false
            p.attr[GrandExchangeInterface.SELECTION_ATTR]?.let { it.price = at; it.quantity = qty }
            return GrandExchangeInterface.confirm(p)
        }
        fun collectSlot(p: Client, slot: Int = 0) {
            GrandExchangeInterface.collect(p, slot, 0, op1 = true)
            GrandExchangeInterface.collect(p, slot, 1, op1 = true)
        }
        // (name, coins B starts with, the actions, the fee the case should cost)
        // house = whips the house sells B on top (a buy above the house's ask fills from the house once the book is empty).
        data class Case(val name: String, val coinsB: Int, val fee: Long, val house: Int = 0, val prep: () -> Unit = {}, val run: () -> String)
        val cases = ArrayList<Case>()
        cases += Case("GE A sells whip, B buys, both collect", price + 5000, fee) {
            val s = sell(pa, 1, price); val b = buy(pb, 1, price)
            collectSlot(pa); collectSlot(pb)
            "sell=$s buy=$b B whips=${pb.inventory.getItemCount(whip)}"
        }
        cases += Case("GE collect spam: collect x5 + collectAll inv + bank x3", price + 5000, fee) {
            sell(pa, 1, price); buy(pb, 1, price)
            repeat(5) { collectSlot(pa); collectSlot(pb) }
            repeat(3) { for (p in bots) { GrandExchangeInterface.collectAll(p, false); GrandExchangeInterface.collectAll(p, true) } }
            "B whips=${pb.inventory.getItemCount(whip)} A coins=${pa.inventory.getItemCount(coins)}"
        }
        cases += Case("GE B buys with a FULL inventory, collect, then free space (to the bank) + collect", price + 5000, fee,
            prep = { repeat(pb.inventory.freeSlotCount) { pb.inventory.add(Item(1965, 1)) } }) {
            sell(pa, 1, price); buy(pb, 1, price)
            collectSlot(pb); GrandExchangeInterface.collectAll(pb, false)
            val whileFull = pb.inventory.getItemCount(whip)
            pb.inventory.remove(1965, 5); pb.bank.add(Item(1965, 5))
            collectSlot(pb); collectSlot(pa)
            "whileFull=$whileFull after=${pb.inventory.getItemCount(whip)}"
        }
        cases += Case("GE B buys 2, only 1 for sale (house sells the 2nd), B aborts, collect", price * 2 + 5000, fee, house = 1) {
            sell(pa, 1, price); buy(pb, 2, price)
            GrandExchangeInterface.abort(pb, 0); GrandExchangeInterface.abort(pb, 0)
            collectSlot(pb); collectSlot(pa); collectSlot(pb)
            "B whips=${pb.inventory.getItemCount(whip)} B coins=${pb.inventory.getItemCount(coins)}"
        }
        cases += Case("GE A sells, aborts before a buyer, collect x3", 5000, 0) {
            sell(pa, 1, price)
            GrandExchangeInterface.abort(pa, 0)
            repeat(3) { collectSlot(pa) }
            "A whips=${pa.inventory.getItemCount(whip)} offers=${service.offersFor(name(pa)).size}"
        }
        cases += Case("GE double confirm (same selection twice; the house fills the one offer)", price + 5000, 0, house = 1) {
            GrandExchangeInterface.beginBuy(pb, 0)
            GrandExchangeInterface.select(pb, whip)
            pb.attr[GrandExchangeInterface.SELECTION_ATTR]?.let { it.price = price; it.quantity = 1 }
            val sel = pb.attr[GrandExchangeInterface.SELECTION_ATTR]
            val c1 = GrandExchangeInterface.confirm(pb)
            if (sel != null) pb.attr[GrandExchangeInterface.SELECTION_ATTR] = sel
            val c2 = GrandExchangeInterface.confirm(pb)
            pb.attr[GrandExchangeInterface.SELECTION_ATTR] = GeSelection(1, OfferType.BUY, whip, 1, price)
            val c3 = GrandExchangeInterface.confirm(pb)
            "confirm=$c1/$c2/$c3 offers=${service.offersFor(name(pb)).size}"
        }
        cases += Case("GE buy price MAX x 2 (overflow) and price -5", price + 5000, 0) {
            pb.attr[GrandExchangeInterface.SELECTION_ATTR] = GeSelection(0, OfferType.BUY, whip, 2, Int.MAX_VALUE)
            val c1 = GrandExchangeInterface.confirm(pb)
            pb.attr[GrandExchangeInterface.SELECTION_ATTR] = GeSelection(0, OfferType.BUY, whip, 1, -5)
            val c2 = GrandExchangeInterface.confirm(pb)
            pb.attr[GrandExchangeInterface.SELECTION_ATTR] = GeSelection(0, OfferType.BUY, whip, -5, price)
            val c3 = GrandExchangeInterface.confirm(pb)
            "confirm=$c1/$c2/$c3 offers=${service.offersFor(name(pb)).size}"
        }
        cases += Case("GE sell 5 whips while owning 1, slot 9 / -2", 5000, 0) {
            pa.attr[GrandExchangeInterface.SELECTION_ATTR] = GeSelection(0, OfferType.SELL, whip, 5, price)
            val c1 = GrandExchangeInterface.confirm(pa)
            pa.attr[GrandExchangeInterface.SELECTION_ATTR] = GeSelection(9, OfferType.SELL, whip, 1, price)
            val c2 = GrandExchangeInterface.confirm(pa)
            pa.attr[GrandExchangeInterface.SELECTION_ATTR] = GeSelection(-2, OfferType.SELL, whip, 1, price)
            val c3 = GrandExchangeInterface.confirm(pa)
            "confirm=$c1/$c2/$c3 offers=${service.offersFor(name(pa)).size} A whips=${pa.inventory.getItemCount(whip)}"
        }
        cases += Case("GE whip moved to the bank between select and confirm", 5000, 0) {
            val s = sell(pa, 1, price) { pa.inventory.remove(whip, 1); pa.bank.add(Item(whip, 1)) }
            "confirm=$s offers=${service.offersFor(name(pa)).size}"
        }
        cases += Case("GE B buys from the bank's coins (inventory empty)", 0, fee, prep = { pb.bank.add(Item(coins, price + 5000)) }) {
            sell(pa, 1, price); val b = buy(pb, 1, price)
            collectSlot(pb); collectSlot(pa)
            "buy=$b B whips=${pb.inventory.getItemCount(whip)} B bank coins=${pb.bank.getItemCount(coins)}"
        }
        // Ground items: A's whip goes on the floor as A's loot (owner A), B stands on the next tile.
        val floor = Tile(3164, 3486, 0)
        fun take(p: Client) = p.gameSystem.inject(gg.rsmod.game.message.impl.OpObj1Message(whip, floor.x, floor.z, 0))
        cases += Case("LOOT B takes A's private loot (x3), then A takes it", 5000, 0) {
            pa.inventory.remove(whip, 1)
            w.spawn(GroundItem(whip, 1, floor, pa))
            "spawned"
        }
        cases += Case("LOOT public whip, A and B take in the same tick", 5000, 0) {
            pa.inventory.remove(whip, 1)
            w.spawn(GroundItem(whip, 1, floor, null))
            "spawned"
        }
        w.queue {
            var bad = 0
            for (c in cases) {
                reset(c.coinsB)
                c.prep()
                wait(2)
                val before = wealth()
                // NACHT-MULTIPROBE/02: the server swaps in the fresh OSRS hourly prices ~30 s after boot ([ge-prices] applied); the house
                // ask of THIS case is read right before it runs, and a swap during the case is reported as SKIP, not as a coin change.
                val askBefore = service.houseQuote(whip)?.ask
                val info = c.run()
                if (c.name.startsWith("LOOT B")) {
                    repeat(3) { take(pb); wait(3) }
                    val bGot = pb.inventory.getItemCount(whip)
                    take(pa); wait(4)
                    log("${if (bGot == 0 && pa.inventory.getItemCount(whip) == 1) "OK" else "CHANGE"} loot: B got $bGot, A got ${pa.inventory.getItemCount(whip)} | ${c.name}")
                    if (bGot != 0 || pa.inventory.getItemCount(whip) != 1) bad++
                    continue
                }
                if (c.name.startsWith("LOOT public")) {
                    take(pa); take(pb)
                    wait(5)
                    val total = pa.inventory.getItemCount(whip) + pb.inventory.getItemCount(whip)
                    val left = if (w.getGroundItem { it.tile == floor && it.item == whip } != null) 1 else 0
                    log("${if (total == 1 && left == 0) "OK" else "CHANGE"} race: A ${pa.inventory.getItemCount(whip)} B ${pb.inventory.getItemCount(whip)} floor $left | ${c.name}")
                    if (total != 1 || left != 0) bad++
                    continue
                }
                wait(3)
                val after = HashMap(wealth())
                // The only allowed change: coins down by exactly the fee of the sale.
                // House sales: B pays the house's ask, a whip comes in (collected noted when more than one, so both forms count).
                val askAfter = service.houseQuote(whip)?.ask
                if (c.house > 0 && askAfter != askBefore) {
                    log("SKIP house price changed during the case ($askBefore -> $askAfter, OSRS price refresh) | ${c.name}")
                    continue
                }
                val houseAsk = (askBefore ?: 0).toLong()
                val houseWins = quote != null && c.fee > 0
                val house = if (quote == null) 0 else c.house + (if (houseWins) 1 else 0)
                val paidFee = if (houseWins) 0L else c.fee
                val expected = HashMap(before).also { it[coins] = (it[coins] ?: 0L) - paidFee - houseAsk * house }
                val whipsAfter = (after[whip] ?: 0L) + (after[whip + 1] ?: 0L)
                after.remove(whip + 1); after[whip] = whipsAfter
                expected[whip] = (expected[whip] ?: 0L) + (expected[whip + 1] ?: 0L) + house; expected.remove(whip + 1)
                expected.entries.removeIf { it.value == 0L }; after.entries.removeIf { it.value == 0L }
                val d = diff(expected, after)
                if (d.isNotEmpty()) bad++
                log("${if (d.isEmpty()) "OK" else "CHANGE $d"} | ${c.name} | fee $paidFee house $house | $info")
            }
            for (p in bots) clearGe(p)
            log("EINDE ${cases.size} gevallen, $bad fout (whip price $price, house ${quote?.bid}/${quote?.ask})")
        }
        "multiprobe: ${cases.size} cases started for ${pa.username} + ${pb.username} (log '[multiprobe]')"
    }
}
