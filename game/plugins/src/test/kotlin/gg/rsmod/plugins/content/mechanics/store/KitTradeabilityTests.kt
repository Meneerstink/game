package gg.rsmod.plugins.content.mechanics.store

import gg.rsmod.plugins.content.items.osrs.OrnamentKitRules
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeInterface
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeService
import gg.rsmod.plugins.content.mechanics.exchange.OfferType
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * K01 deel 5 (N327 N369 N371, owner 2026-10-25 V2/V11/V12): every ornament kit in the game is untradeable - no Grand Exchange, no
 * trade - and so is the item with the kit on it; every kit comes from one of the three stores and nowhere else.
 */
class KitTradeabilityTests {
    private val tradeable: Map<Int, Boolean> by lazy {
        val map = HashMap<Int, Boolean>()
        var id = -1
        File(Paths.get("..", "..", "data", "cfg", "items.yml").toFile().path).forEachLine { line ->
            when {
                line.startsWith("- id: ") -> id = line.removePrefix("- id: ").trim().toInt()
                line.startsWith("  tradeable: ") -> map[id] = line.removePrefix("  tradeable: ").trim() == "true"
            }
        }
        map
    }

    @Test
    fun `every kit and every item with a kit on it is untradeable`() {
        val wrong = (OrnamentKitRules.KITS + OrnamentKitRules.KITTED).filter { tradeable[it] != false }.sorted()
        assertTrue(wrong.isEmpty(), "tradeable in items.yml: $wrong")
    }

    @Test
    fun `the exchange rejects all kits and kitted items even with an erroneous tradeable flag`() {
        val service = GrandExchangeService()
        for (id in OrnamentKitRules.KITS + OrnamentKitRules.KITTED) {
            assertFalse(GrandExchangeInterface.exchangeable(ItemDef(id).apply { tradeable = true }), "$id can be selected")
            for (type in OfferType.values()) {
                assertNull(service.submit("test", type, id, 100, 1), "$id accepts $type")
            }
            assertNull(service.houseQuote(id), "$id has a house quote")
        }
    }

    @Test
    fun `no casket, chest or drop table gives a kit or a kitted item`() {
        // V12: every kit comes from the stores only. The legacy clue tree has been replaced by the sourced catalogue below.
        // Other reward tables name items by number (casket.plugin.kts,
        // the Deadman chest, the npc drop tables), so the ids themselves are searched.
        val ids = OrnamentKitRules.KITS + OrnamentKitRules.KITTED
        val sources =
            listOf(
                "src/main/kotlin/gg/rsmod/plugins/content/items/casket.plugin.kts",
                "src/main/kotlin/gg/rsmod/plugins/content/mechanics/pvp/chest/DeadmanChestWorld.kt",
                "../../data/cfg/npcs/drop-tables.json",
                "src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/godwars/GodWarsGeneralDrops.kt",
            )
        val found =
            sources.flatMap { path ->
                val text = File(path).readText()
                ids.filter { Regex("(?<![\\w\\d])$it(?![\\d])").containsMatchIn(text) }.map { "$path: $it" }
            }
        assertTrue(found.isEmpty(), "kits outside the stores: $found")
        val clues = gg.rsmod.plugins.content.scrolls.ClueRewardCatalogue.load(File("../../data/cfg/clue/rewards.json"))
        val rolled = clues.outcomes.values.flatten().flatMap { it.rows }
        assertTrue(rolled.none { it.shopOnly }, "owner 14 November: kit outcomes reroll the allowed table")
        val rolledLocal = rolled.mapNotNull { gg.rsmod.plugins.content.scrolls.ClueItems.local(it.osrsId) }.toSet()
        assertTrue((rolledLocal intersect ids).isEmpty(), "clue catalogue gives a store-only kit/kitted item")
    }

    @Test
    fun `every kit is sold in one of the three stores`() {
        val sold = StoreCatalogue.ENTRIES.filter { it.kind == StoreCatalogue.Kind.KIT }.map { it.purchaseItem }.toSet()
        // ToA raid-reward kits (breaching / corruption / the sun / amascut keris partisan kits, Osmumten's fang (or) kit): obtained only from the Tombs of Amascut chest, as in OSRS.
        val raidRewardKits = setOf(24654, 24655, 24656, 24657, 24662)
        val missing = (OrnamentKitRules.KITS - sold - raidRewardKits).sorted()
        assertTrue(missing.isEmpty(), "kits in no store: $missing")
    }
}
