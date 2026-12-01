package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Client
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.inter.bank.Bank
import gg.rsmod.plugins.content.mechanics.exchange.GeHousePricing
import gg.rsmod.plugins.content.mechanics.shops.ItemCurrency

/**
 * DUPE-ECONOMIE-GEREEDSCHAP (P1, nachtrun 01-12): `breakprobe <teamtestbot>` = the break bot for the bank and the shops, the item
 * routes multiprobe (GE + ground) and tradeprobe (trade) do not cover. Each case resets the bot, sets up a border situation (bank full,
 * coins near Int.MAX, inventory full, the same click 5x in one tick) and calls the SAME functions the buttons call (Bank.deposit/
 * withdraw/depositInventory, ItemCurrency.sellToPlayer/buyFromPlayer). The value counter = every item of the bot (inventory +
 * equipment + bank, noted folded into unnoted):
 *  - BANK cases: must be exactly equal before/after (the bank only moves items);
 *  - SHOP cases: coins + items x the shop's sell price may only go DOWN (buying costs the price, selling pays less than it).
 * '[breakprobe] OK|CHANGE|DUPE ...' per case, 'EINDE n gevallen, m fout'. Test server + team bots only.
 */
gg.rsmod.game.CommandServerCommands.handlers["breakprobe"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0) ?: "") as? Client
    if (!gg.rsmod.util.io.SharedDataFiles.testServer()) {
        "breakprobe: test server only"
    } else if (p == null || !p.username.lowercase().startsWith("teamtest")) {
        "usage: breakprobe <teamtest bot> (online)"
    } else {
        val defs = w.definitions
        val coins = 995
        val whip = 4151
        val shark = 385
        val junk = 1965 // cabbage
        fun log(s: String) = gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.PLUGIN) { "[breakprobe] $s" }
        fun unnoted(id: Int): Int = runCatching { Item(id, 1).toUnnoted(defs).id }.getOrDefault(id)
        fun wealth(): Map<Int, Long> {
            val m = HashMap<Int, Long>()
            for (c in listOf(p.inventory, p.equipment, p.bank)) c.rawItems.forEach { if (it != null && it.amount > 0) m.merge(unnoted(it.id), it.amount.toLong(), Long::plus) }
            return m
        }
        fun diff(b: Map<Int, Long>, n: Map<Int, Long>): String =
            (b.keys + n.keys).filter { (b[it] ?: 0L) != (n[it] ?: 0L) }.joinToString(",") { "$it:${b[it] ?: 0}->${n[it] ?: 0}" }
        // Distinct real items to fill the bank with (unnoted, valid definition, not one of the case items).
        val fillers: List<Int> by lazy {
            val out = ArrayList<Int>()
            var id = 1
            while (out.size < p.bank.capacity && id < 40000) {
                val ok = id !in setOf(coins, whip, shark, junk) && runCatching {
                    val d = Item(id, 1).getDef(defs)
                    !d.noted && d.name.isNotBlank() && !d.name.equals("null", true) && d.noteTemplateId == 0
                }.getOrDefault(false)
                if (ok) out += id
                id++
            }
            out
        }
        fun reset() {
            p.inventory.removeAll(); p.equipment.removeAll(); p.bank.removeAll()
            p.moveTo(Tile(3185, 3436, 0))
        }
        fun fillBank(free: Int) {
            val n = p.bank.capacity - free
            for (id in fillers.take(n)) p.bank.add(Item(id, 1), assureFullInsertion = false)
        }
        fun fillInv(free: Int) {
            repeat(maxOf(0, p.inventory.freeSlotCount - free)) { p.inventory.add(Item(junk, 1)) }
        }
        val shop = GeHousePricing.allShops(w).filter { (it.currency as? ItemCurrency)?.currencyItem == coins }
            .filter { it.name.contains("general", true) }
            .firstOrNull { s -> s.items.any { si -> si != null && si.currentAmount > 0 && runCatching { !Item(si.item, 1).getDef(defs).stackable }.getOrDefault(false) } }
        val cur = shop?.currency as? ItemCurrency
        // The dearest non-stackable item in stock (a 1-coin pot proves little: its buy-back is 0).
        val shopSlot = shop?.items?.withIndex()
            ?.filter { (_, si) -> si != null && si.currentAmount > 0 && runCatching { !Item(si.item, 1).getDef(defs).stackable }.getOrDefault(false) }
            ?.maxByOrNull { (_, si) -> runCatching { cur?.sellPriceOf(w, si!!) ?: 0 }.getOrDefault(0) }?.index ?: -1
        val shopItem = shop?.items?.getOrNull(shopSlot)?.item ?: -1
        val price: Long = shop?.items?.getOrNull(shopSlot)?.let { cur?.sellPriceOf(w, it)?.toLong() } ?: 0L
        // Each item at what THIS shop would charge for it (selling may never pay more than buying back costs).
        val whipPrice: Long = cur?.let { runCatching { it.sellPriceOf(w, gg.rsmod.game.model.shop.ShopItem(whip, 1)).toLong() }.getOrNull() } ?: 0L
        fun value(m: Map<Int, Long>): Long = (m[coins] ?: 0L) + (m[shopItem] ?: 0L) * price + (m[whip] ?: 0L) * whipPrice

        data class Case(val name: String, val shopCase: Boolean = false, val prep: () -> Unit = {}, val run: () -> String)
        val cases = ArrayList<Case>()
        cases += Case("BANK vol (1 vrij): deposit inventory whip + 1000 coins + 3 sharks", prep = {
            fillBank(1); p.inventory.add(Item(whip, 1)); p.inventory.add(Item(coins, 1000)); repeat(3) { p.inventory.add(Item(shark, 1)) }
        }) { Bank.depositInventory(p); "inv=${p.inventory.occupiedSlotCount} bankvrij=${p.bank.freeSlotCount}" }
        cases += Case("BANK coins-overloop: bank MAX-10 coins, deposit 1000", prep = {
            p.bank.add(Item(coins, Int.MAX_VALUE - 10)); p.inventory.add(Item(coins, 1000))
        }) { Bank.deposit(p, p.inventory, p.inventory.getItemIndex(coins, false), 1000); "inv=${p.inventory.getItemCount(coins)} bank=${p.bank.getItemCount(coins)}" }
        cases += Case("BANK opname coins met MAX-10 coins in de inventory", prep = {
            p.bank.add(Item(coins, 1000)); p.inventory.add(Item(coins, Int.MAX_VALUE - 10))
        }) { val r = Bank.withdraw(p, coins, 1000, p.bank.getItemIndex(coins, false)); "r=$r inv=${p.inventory.getItemCount(coins)} bank=${p.bank.getItemCount(coins)}" }
        cases += Case("BANK opname 10 whips met 1 vrij vak", prep = {
            repeat(10) { p.bank.add(Item(whip, 1)) }; fillInv(1)
        }) { val r = Bank.withdraw(p, whip, 10, p.bank.getItemIndex(whip, false)); "r=$r inv=${p.inventory.getItemCount(whip)} bank=${p.bank.getItemCount(whip)}" }
        cases += Case("BANK deposit-spam: zelfde vak 5x in een tick (1 whip)", prep = { p.inventory.add(Item(whip, 1)) }) {
            repeat(5) { Bank.deposit(p, p.inventory, 0, 1) }; "bank=${p.bank.getItemCount(whip)}"
        }
        cases += Case("BANK opname-spam: zelfde vak 5x in een tick (1 whip)", prep = { p.bank.add(Item(whip, 1)) }) {
            repeat(5) { Bank.withdraw(p, whip, 1, 0) }; "inv=${p.inventory.getItemCount(whip)} bank=${p.bank.getItemCount(whip)}"
        }
        cases += Case("BANK opname alles bij een volle bank + volle inventory", prep = {
            fillBank(0); fillInv(0)
        }) { val r = Bank.withdraw(p, p.bank[0]?.id ?: 0, 1, 0); "r=$r" }
        cases += Case("BANK deposit-all equipment met volle bank", prep = {
            fillBank(0); p.equipment[3] = Item(whip, 1)
        }) { Bank.depositEquipment(p); "worn=${p.equipment.getItemCount(whip)} bank=${p.bank.getItemCount(whip)}" }
        if (shop != null && cur != null && shopSlot >= 0) {
            cases += Case("SHOP koop met volle inventory (alleen coins)", true, prep = {
                p.inventory.add(Item(coins, 100_000)); fillInv(0)
            }) { cur.sellToPlayer(p, shop, shopSlot, 1); "item=${p.inventory.getItemCount(shopItem)} coins=${p.inventory.getItemCount(coins)}" }
            cases += Case("SHOP koop-spam 5x in een tick", true, prep = { p.inventory.add(Item(coins, 100_000)) }) {
                repeat(5) { cur.sellToPlayer(p, shop, shopSlot, 1) }; "item=${p.inventory.getItemCount(shopItem)} coins=${p.inventory.getItemCount(coins)}"
            }
            cases += Case("SHOP verkoop-spam: 1 whip 5x verkopen in een tick", true, prep = { p.inventory.add(Item(whip, 1)) }) {
                repeat(5) { cur.buyFromPlayer(p, shop, 0, 1) }; "whip=${p.inventory.getItemCount(whip)} coins=${p.inventory.getItemCount(coins)}"
            }
            cases += Case("SHOP verkoop met MAX-10 coins in de inventory", true, prep = {
                p.inventory.add(Item(whip, 1)); p.inventory.add(Item(coins, Int.MAX_VALUE - 10))
            }) { cur.buyFromPlayer(p, shop, 0, 1); "whip=${p.inventory.getItemCount(whip)} coins=${p.inventory.getItemCount(coins)}" }
            cases += Case("SHOP koop 1 en meteen terugverkopen x3", true, prep = { p.inventory.add(Item(coins, 100_000)) }) {
                repeat(3) {
                    cur.sellToPlayer(p, shop, shopSlot, 1)
                    val s = p.inventory.getItemIndex(shopItem, false)
                    if (s >= 0) cur.buyFromPlayer(p, shop, s, 1)
                }
                "item=${p.inventory.getItemCount(shopItem)} coins=${p.inventory.getItemCount(coins)}"
            }
        }
        w.queue {
            var bad = 0
            log("START ${p.username}: ${cases.size} gevallen, winkel '${shop?.name}' vak $shopSlot item $shopItem prijs $price (whip $whipPrice), bank ${p.bank.capacity} vakken")
            for (c in cases) {
                try {
                    reset()
                    c.prep()
                    wait(1)
                    val before = wealth()
                    val info = c.run()
                    wait(2)
                    val after = wealth()
                    val verdict = if (!c.shopCase) {
                        diff(before, after).let { if (it.isEmpty()) "OK" else "CHANGE $it" }
                    } else {
                        val vb = value(before); val va = value(after)
                        val other = (before.keys + after.keys).filter { it != coins && it != shopItem && it != whip }.filter { (before[it] ?: 0L) != (after[it] ?: 0L) }
                        if (va > vb || other.isNotEmpty()) "DUPE waarde $vb -> $va ${diff(before, after)}" else "OK waarde $vb -> $va"
                    }
                    if (!verdict.startsWith("OK")) bad++
                    log("$verdict | ${c.name} | $info")
                } catch (e: Exception) {
                    bad++
                    log("CHANGE crash ${e.javaClass.simpleName}: ${e.message} | ${c.name}")
                }
            }
            reset()
            log("EINDE ${cases.size} gevallen, $bad fout")
        }
        "breakprobe: ${cases.size} cases started for ${p.username} (log '[breakprobe]')"
    }
}
