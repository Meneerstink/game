package gg.rsmod.plugins.content.mechanics.shops

import gg.rsmod.game.model.shop.Shop
import java.io.File

/**
 * TESTPLAN-3012 part 126: how long an OSRS shop takes to put one item back. Every shop used the engine default (1 item per 25 ticks), while the
 * OSRS Wiki store tables give each row its own time: a rune 10 ticks, a hammer 100, a staff of air 1000. The table holds the 217 shops
 * of ours that exist on the Wiki (`work/run-3012n/restock22.py`); our own shops keep the default.
 */
object ShopRestock {
    val FILE = File("./data/cfg/shops/restock.tsv")

    /** Shop name -> item id -> ticks per restocked item. */
    fun load(file: File): Map<String, Map<Int, Int>> =
        file.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
            .groupBy({ it[0] }, { it[1].toInt() to it[2].toInt() }).mapValues { (_, rows) -> rows.toMap() }

    /** Returns how many shop rows got the time of the Wiki. */
    fun apply(
        table: Map<String, Map<Int, Int>>,
        shopOf: (String) -> Shop?,
    ): Int {
        var rows = 0
        for ((name, items) in table) {
            val shop = shopOf(name) ?: continue
            for (row in (shop.items + shop.sampleItems).filterNotNull()) {
                row.resupplyCycles = items[row.item] ?: continue
                rows++
            }
        }
        return rows
    }
}
