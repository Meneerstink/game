package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.shop.PurchasePolicy
import gg.rsmod.game.model.shop.ShopItem
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.magic.alchemy.Alchemy
import gg.rsmod.plugins.content.mechanics.exchange.GePrice
import gg.rsmod.plugins.content.mechanics.exchange.GeHousePricing
import gg.rsmod.plugins.content.mechanics.exchange.GeTax
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import gg.rsmod.plugins.content.mechanics.shops.ItemCurrency

/**
 * OPERATIE FINAL soort 4 (LANCERING-TESTPLAN): ECONOMIE-REKENSOM. Command port only: `econscan` -> C:/RSPS/bugs/econ-<stamp>.txt.
 *
 * For every item, with the real price functions the game charges and pays (no own formula):
 *  - where a player can GET one for coins: the cheapest coin shop that stocks it ([ItemCurrency.sellPriceOf]) and the
 *    Grand Exchange house ask ([GrandExchangeService.houseQuote]);
 *  - where a player can TURN one into coins: the best coin shop that buys it ([ItemCurrency.buyPriceOf] with the shop's
 *    [PurchasePolicy]: a general store buys any item), the house bid minus the GE fee, and high alchemy ([Alchemy.coins]).
 * A loop = get-price < turn-price (coins out of nothing, repeatable). Lines `LOOP <profit/unit> ...`, biggest first.
 * Also: `SHOPFREE` (a coin shop item for 0) and `UNTRADEABLE-SELL` (a shop pays coins for an untradeable item - only a loop when
 * the item can be had for free/repeatedly, so judged by hand).
 */
gg.rsmod.game.CommandServerCommands.handlers["econscan"] = { w, _ ->
    val defs = w.definitions
    val ge = w.getService<gg.rsmod.game.service.Service>(GrandExchangeService::class.java) as? GrandExchangeService
    val shops = GeHousePricing.allShops(w).filter { (it.currency as? ItemCurrency)?.currencyItem == Items.COINS_995 }
    // Get: cheapest coin shop per unnoted item (regular stock only) + which shop.
    val getShop = HashMap<Int, Pair<Int, String>>()
    for (shop in shops) {
        val cur = shop.currency as ItemCurrency
        for (si in shop.items) {
            if (si == null || si.temporary || si.amount <= 0) continue
            val def = defs.getNullable(ItemDef::class.java, si.item) ?: continue
            val id = if (def.noted) def.noteLinkId else def.id
            val price = cur.sellPriceOf(w, si)
            if (price <= 0) continue
            val old = getShop[id]
            if (old == null || price < old.first) getShop[id] = price to shop.name
        }
    }
    val generalShops = shops.filter { it.purchasePolicy == PurchasePolicy.BUY_ALL || it.purchasePolicy == PurchasePolicy.BUY_TRADEABLES }
    val stockBuyers = HashMap<Int, MutableList<Pair<gg.rsmod.game.model.shop.Shop, ShopItem>>>()
    for (shop in shops) {
        if (shop.purchasePolicy == PurchasePolicy.BUY_NONE) continue
        for (si in shop.items) if (si != null && !si.temporary) stockBuyers.getOrPut(si.item) { ArrayList() } += shop to si
    }
    val loops = ArrayList<Pair<Long, String>>()
    val untradeable = ArrayList<Pair<Int, String>>()
    var checked = 0
    for (id in defs.getAllKeys(ItemDef::class.java)) {
        val def = defs.getNullable(ItemDef::class.java, id) ?: continue
        if (def.noted || id == Items.COINS_995 || def.name.isNullOrBlank() || def.name == "null") continue
        checked++
        // Turn into coins: best shop.
        var bestSell = 0
        var bestSellWhere = "-"
        for (shop in generalShops) {
            if (shop.purchasePolicy == PurchasePolicy.BUY_TRADEABLES && !def.tradeable) continue
            if (shop.items.any { it?.item == id }) continue // handled as a stock buyer below
            val p = (shop.currency as ItemCurrency).buyPriceOf(w, null, id, 0)
            if (p > bestSell) { bestSell = p; bestSellWhere = "shop '${shop.name}' (${shop.purchasePolicy})" }
        }
        stockBuyers[id]?.forEach { (shop, si) ->
            val p = (shop.currency as ItemCurrency).buyPriceOf(w, si, id, si.amount)
            if (p > bestSell) { bestSell = p; bestSellWhere = "shop '${shop.name}' (stock)" }
        }
        if (!def.tradeable) {
            if (bestSell > 0) untradeable += bestSell to "UNTRADEABLE-SELL $bestSell\t$id '${def.name}'\t$bestSellWhere"
            continue
        }
        val quote = ge?.houseQuote(id)
        val geUnit = GePrice.unit(w, id)
        val houseNet = quote?.let { it.bid - (if (GeTax.exempt(def)) 0 else GeTax.perItem(it.bid)) } ?: 0
        val alch = Alchemy.coins(def, true, geUnit)
        val turn = listOf(bestSell to bestSellWhere, houseNet to "GE house bid-fee", alch to "high alchemy")
        // Get: cheapest source.
        val gets = ArrayList<Pair<Int, String>>()
        getShop[id]?.let { gets += it.first to "shop '${it.second}'" }
        quote?.let { if (it.ask > 0) gets += it.ask to "GE house ask" }
        val cheapest = gets.minByOrNull { it.first } ?: continue
        for ((t, where) in turn) {
            if (t > cheapest.first && !(where.startsWith("GE house") && cheapest.second.startsWith("GE house"))) {
                val profit = (t - cheapest.first).toLong()
                loops += profit to "LOOP $profit/stuk\t$id '${def.name}'\tkoop ${cheapest.first} (${cheapest.second}) -> ${t} ($where)\tcache=${def.cost} ge=$geUnit"
            }
        }
    }
    for (shop in shops) for (si in shop.items) {
        if (si == null || si.temporary || si.amount <= 0) continue
        if ((shop.currency as ItemCurrency).sellPriceOf(w, si) <= 0 && si.sellPrice != null) continue
        if ((shop.currency as ItemCurrency).sellPriceOf(w, si) == 0) loops += 0L to "SHOPFREE\t${si.item}\tshop '${shop.name}'"
    }
    loops.sortByDescending { it.first }
    untradeable.sortByDescending { it.first }
    val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
    val f = java.io.File(gg.rsmod.game.RspsPaths.root("bugs/econ-$stamp.txt"))
    val lines = ArrayList<String>()
    lines += "ECONSCAN $stamp - items $checked, coin shops ${shops.size} (general ${generalShops.size}), GE ${if (ge != null) "ja" else "NEE"}"
    lines += "LOOPS ${loops.count { it.second.startsWith("LOOP") }} | SHOPFREE ${loops.count { it.second.startsWith("SHOPFREE") }} | UNTRADEABLE-SELL ${untradeable.size}"
    lines += loops.map { it.second }
    lines += untradeable.map { it.second }
    f.parentFile.mkdirs()
    f.writeText(lines.joinToString("\n") + "\n")
    "${lines[0]} | ${lines[1]} -> $f"
}

/**
 * DATA-OSRS-GEREEDSCHAP/02 (10-12): `shopdump` (command port only) -> C:/RSPS/bugs/shops-<stamp>.tsv, one row per stocked item of every
 * shop: shop, currency item (-1 = not an item currency), item id, item name, stock, sell price (what the player pays), buy price (what the
 * shop pays for one at full stock), purchase policy, and what the sell price is made of (TESTPLAN-3012 253): the authored price, the cache
 * cost with its high alchemy value, and the GE price. probes/winkel_diff.py lays it next to the OSRS Wiki storeline export.
 */
gg.rsmod.game.CommandServerCommands.handlers["shopdump"] = { w, _ ->
    val defs = w.definitions
    val rows = ArrayList<String>()
    rows += listOf("shop", "currency", "item", "name", "stock", "sell", "buy", "policy", "base", "cost", "alch", "ge").joinToString("\t")
    val shops = GeHousePricing.allShops(w)
    for (shop in shops) {
        val cur = shop.currency as? ItemCurrency
        for (si in shop.items) {
            if (si == null || si.temporary) continue
            val name = defs.getNullable(ItemDef::class.java, si.item)?.name ?: "?"
            val sell = cur?.let { runCatching { it.sellPriceOf(w, si) }.getOrDefault(-1) } ?: -1
            val buy = cur?.let { runCatching { it.buyPriceOf(w, si, si.item, si.amount) }.getOrDefault(-1) } ?: -1
            val cost = defs.getNullable(ItemDef::class.java, gg.rsmod.game.model.item.Item(si.item).toUnnoted(defs).id)?.cost ?: 0
            val parts = listOf(si.sellPrice ?: -1, cost, ItemCurrency.highAlchValue(cost), gg.rsmod.plugins.content.mechanics.exchange.GePrice.unit(w, si.item))
            rows += (listOf(shop.name, (cur?.currencyItem ?: -1).toString(), si.item.toString(), name, si.amount.toString(),
                sell.toString(), buy.toString(), shop.purchasePolicy.toString()) + parts).joinToString("\t")
        }
    }
    val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
    val f = java.io.File(gg.rsmod.game.RspsPaths.root("bugs/shops-$stamp.tsv"))
    f.parentFile.mkdirs()
    f.writeText(rows.joinToString("\n") + "\n")
    "SHOPDUMP ${shops.size} shops, ${rows.size - 1} rows -> $f"
}

/**
 * LANCERING-TESTPLAN/45 (16-12, drops-kolom): `dropdump <player>` (command port only) -> C:/RSPS/bugs/drops-<stamp>.tsv, one row per item
 * line of every registered KILL table, built for that player at rate 1.0 (the Drop Viewer's tables + lineChances): npc id, npc name,
 * table name, item id, item name, quantity ("5" or "1-6"), chance of one kill (nested tables multiplied, their rolls counted; the
 * guaranteed table = 1). The main-replacement order of getDrop is not modelled: good enough to flag a wrong rarity next to the Wiki.
 * probes/drop_diff.py lays it next to reference/osrs-wiki-dropsline-*.json.
 */
gg.rsmod.game.CommandServerCommands.handlers["dropdump"] = { w, a ->
    val p = w.getPlayerForName(a.getOrNull(0)?.replace("_", " ") ?: "")
    if (p == null) {
        "usage: dropdump <online player>"
    } else {
        val defs = w.definitions
        val factory = gg.rsmod.plugins.content.drops.DropTableFactory
        val rows = ArrayList<String>()
        rows += listOf("npc", "npcname", "table", "item", "name", "qty", "chance").joinToString("\t")
        var npcs = 0
        var errors = 0
        fun row(npc: Int, npcName: String, table: String, item: gg.rsmod.game.model.item.Item, qty: String, chance: Double) {
            if (chance <= 0.0) return
            val name = defs.getNullable(ItemDef::class.java, item.id)?.name ?: "?"
            rows += listOf(npc.toString(), npcName, table, item.id.toString(), name, qty, "%.8f".format(java.util.Locale.ROOT, chance)).joinToString("\t")
        }
        fun walk(npc: Int, npcName: String, tableName: String, table: gg.rsmod.plugins.content.drops.DropTable, factor: Double, depth: Int) {
            if (depth > 6) return
            val guaranteed = table.name == gg.rsmod.plugins.content.drops.GUARANTEED_TABLE_NAME
            val chances = if (guaranteed) null else factory.lineChances(table, 1.0)
            table.entries.forEachIndexed { i, entry ->
                val c = factor * (chances?.getOrNull(i) ?: 1.0)
                when (val d = entry.drop) {
                    is gg.rsmod.plugins.content.drops.DropEntry.ItemDrop -> row(npc, npcName, tableName, d.item, d.item.amount.toString(), c)
                    is gg.rsmod.plugins.content.drops.DropEntry.ItemRangeDrop ->
                        row(npc, npcName, tableName, d.item, "${d.quantityRange.first}-${d.quantityRange.last}", c)
                    is gg.rsmod.plugins.content.drops.DropEntry.MultiDrop -> d.items.forEach { row(npc, npcName, tableName, it, it.amount.toString(), c) }
                    is gg.rsmod.plugins.content.drops.DropEntry.TableDrop ->
                        walk(npc, npcName, d.label ?: d.table.name ?: tableName, d.table, c * d.rolls, depth + 1)
                    else -> {}
                }
            }
        }
        for (id in factory.tableIds().sorted()) {
            val npcName = runCatching { defs.getNullable(gg.rsmod.game.fs.def.NpcDef::class.java, id)?.name }.getOrNull() ?: "?"
            val built = runCatching { factory.tables(p, id) }.getOrNull()
            if (built == null) { errors++; continue }
            npcs++
            built.forEach { t -> walk(id, npcName, t.name ?: "main", t, 1.0, 0) }
        }
        val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        val f = java.io.File(gg.rsmod.game.RspsPaths.root("bugs/drops-$stamp.tsv"))
        f.parentFile.mkdirs()
        f.writeText(rows.joinToString("\n") + "\n")
        "DROPDUMP $npcs tables, ${rows.size - 1} rows, $errors without a build -> $f"
    }
}
