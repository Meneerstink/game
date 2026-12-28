package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * UITERLIJK-667 (owner 28-12-2026: "de grand exchange moet dus complete audit krijgen"): every item the search of the Grand Exchange lists has a name of its
 * own, can be offered, and has a price. The whole list goes to build/ge-house/ge-full.tsv. (That every item really fills: [GeHandelAuditTests].)
 */
class GeFullAuditTests {
    private val data = File("../../data")

    @Test
    fun `every item in the Grand Exchange search has its own name, a price and can be traded`() {
        val library = CacheLibrary(File(data, "cache").path)
        try {
            val definitions = DefinitionSet().apply { load(library, ItemDef::class.java) }
            val names = HashMap<Int, String>()
            var id = -1
            File(data, "cfg/items.yml").forEachLine { line ->
                when {
                    line.startsWith("- id: ") -> id = line.removePrefix("- id: ").trim().toInt()
                    line.startsWith("  name: ") -> names[id] = line.removePrefix("  name: ").trim().removeSurrounding("\"").replace("\\\"", "\"")
                    line.startsWith("  tradeable: ") -> definitions.getNullable(ItemDef::class.java, id)?.tradeable = line.endsWith("true")
                    line.startsWith("    equip_slot: ") -> definitions.getNullable(ItemDef::class.java, id)?.equipSlot = line.removePrefix("    equip_slot: ").trim().toInt()
                }
            }
            val service = GrandExchangeService().apply { useDefinitions(definitions) }
            GeBuyLimits.load(File(data, "cfg/ge/buy-limits.json"), File(data, "cfg/ge/buy-limits-osrs.json"))
            val rows = mutableListOf("id\tname\tsearch\toffer\tprice\tosrs\tosrsName\tcost\task\tbid\tlimit\tymlName")
            val sellable = HashMap<String, MutableList<Int>>()
            val problems = mutableListOf<String>()
            for (item in definitions.getAllKeys(ItemDef::class.java).toList().sorted()) {
                val def = definitions.getNullable(ItemDef::class.java, item) ?: continue
                val offer = GrandExchangeInterface.exchangeable(def)
                if (def.noted || !def.grandExchange && !offer) continue
                val osrs = OsrsGuidePrices.book.osrsIdOf(def)
                val price = GePrice.seed(definitions, def)
                val quote = service.houseQuote(item)
                rows += listOf(
                    item, def.name, def.grandExchange, offer, price, osrs ?: "-", osrs?.let { OsrsGuidePrices.book.osrsNames[it] } ?: "-", def.cost,
                    quote?.ask ?: "-", quote?.bid ?: "-", GeBuyLimits.limitOf(item) ?: "-", names[item] ?: "-",
                ).joinToString("\t")
                if (def.grandExchange && !offer) problems += "$item ${def.name}: in the search but cannot be offered"
                if (def.grandExchange && offer) {
                    if (def.name.isBlank() || def.name == "null") problems += "$item has no name" else sellable.getOrPut(def.name.lowercase()) { mutableListOf() } += item
                    if (price <= 0) problems += "$item ${def.name}: no price"
                }
            }
            // The 667 game itself has items with one name in several colours or forms (shirts, Fremennik cloaks, broodoo shields). The owner keeps the OSRS
            // javelins next to the 667 ones ("javelins blijven osrs").
            sellable.filterValues { ids -> ids.count { it >= FIRST_IMPORTED_ITEM } > 0 && ids.size > 1 }.filterKeys { it !in KEPT_TWICE }.forEach { (name, ids) -> problems += "$name: ${ids.size} items with this name $ids" }
            File("build/ge-house").apply { mkdirs() }.resolve("ge-full.tsv").writeText(rows.joinToString("\n", postfix = "\n"))
            File("build/ge-house/ge-full-problems.txt").writeText(problems.joinToString("\n", postfix = "\n"))
            assertEquals(emptyList(), problems.take(40), "${problems.size} problems")
        } finally {
            library.close()
        }
    }

    private companion object {
        /** The items of the 667 cache end at 20766-20768 (Max cape); from 22000 on everything is an import. */
        const val FIRST_IMPORTED_ITEM = 22000
        val KEPT_TWICE = listOf("bronze", "iron", "steel", "mithril", "adamant", "rune").map { "$it javelin" } + "dragon bolts"
    }
}
