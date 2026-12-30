package gg.rsmod.plugins.content.cmd

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeOffer
import gg.rsmod.plugins.content.mechanics.exchange.OfferStatus
import gg.rsmod.plugins.content.mechanics.exchange.OfferType
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** TESTPLAN-3012: the counting tool every "count before and after" test leans on has to see every place that holds items. */
class HoldingsTallyTests {
    private fun container(key: gg.rsmod.game.model.container.key.ContainerKey, vararg items: Item) =
        ItemContainer(DefinitionSet(), key).also { c -> items.forEachIndexed { i, item -> c.items[i] = item } }

    @Test
    fun `containers and every saved attribute with items are counted`() {
        val pouch = Item(12791, 1).also {
            it.attr[ItemAttribute.RUNE_POUCH_ID_1] = 560
            it.attr[ItemAttribute.RUNE_POUCH_AMOUNT_1] = 1000
        }
        val charged = Item(Items.ABYSSAL_WHIP, 1).also { it.attr[ItemAttribute.CHARGES] = 40 }
        val containers = mapOf(
            "inventory" to container(INVENTORY_KEY, Item(Items.COINS_995, 100), pouch, charged),
            "bank" to container(BANK_KEY, Item(Items.COINS_995, 5000), Item(Items.LOBSTER, 0)),
        )
        val attributes = mapOf<String, Any>(
            "loot_keys_slots" to listOf("995:70,4151:1:CHARGES=2", "", "", "", ""),
            "boss_recovery_items" to """[{"id":4151,"amount":1,"attr":{"CHARGES":5}}]""",
            "mimic_recovery_items" to """[{"id":385,"amount":3,"attr":{}}]""",
            "clue_stash_28958" to """[{"id":1059,"amount":1,"attr":{}}]""",
            "cox_unclaimed_reward" to "560:12",
            "cox_private_storage" to "385:2",
            "toa_personal_reward" to "raid|385:1",
            "osrs_gem_bag" to "1623:4",
            "p48_fish_barrel" to "383:6",
            "p48_herb_sack" to "199:7",
            "p48_seed_box" to "5291:8",
            "p48_tackle_box" to "313:9",
            "perdu_reclaims" to "4151:1:1000",
            "poh_storage" to "CAPE_RACK:9747,9748;ARMOUR:",
            "poh_servant_trip_v1" to "SAWMILL,8778,20",
            "burden_trinkets" to "Pet snakeling=26001",
            "casino_bj_stake" to "10",
            "casino_mines_stake" to "20",
            "death_coffer" to 30.0, // a number comes back from the save as a double
            "osrs_coal_bag" to 27,
            "coal_truck_coal" to 100,
            "osrs_pet_item" to 12921,
            "pouch_rune_essence_small" to 3,
            "enchanted_headgear_scroll" to 12825,
            "enchanted_headgear_count" to 50,
            "loyalty_points" to 11,
            "foundation_pending_lamps" to "a;b",
        )
        val tally = HoldingsTally.saved(null, containers, attributes)
        val all = tally.totals()
        assertEquals(100L + 5000 + 70 + 10 + 20 + 30, all[Items.COINS_995])
        assertEquals(4L, all[Items.ABYSSAL_WHIP], "inventory, loot key, boss chest and Perdu")
        assertEquals(1012L, all[560], "runes in the pouch and the raid reward")
        assertEquals(6L, all[385])
        assertEquals(127L, all[Items.COAL])
        assertNull(all[Items.LOBSTER], "a bank placeholder is not an item")
        listOf(1059 to 1L, 1623 to 4L, 383 to 6L, 199 to 7L, 5291 to 8L, 313 to 9L, 9747 to 1L, 9748 to 1L, 8778 to 20L, 26001 to 1L, 12921 to 1L, Items.RUNE_ESSENCE to 3L, 12825 to 50L)
            .forEach { (id, n) -> assertEquals(n, all[id], "item $id") }
        assertEquals(47L, tally.numbers["charges:4151"])
        assertEquals(11L, tally.numbers["loyalty_points"])
        assertEquals(2L, tally.numbers["foundation_pending_lamps"])
        assertTrue(HoldingsTally.ITEM_KEYS.keys.all { it in attributes || it == "osrs_chugging_barrel" }, "every reader is tried here")
    }

    @Test
    fun `an offer holds its unspent coins or unsold items plus what waits to be collected`() {
        fun count(offer: GrandExchangeOffer) = HoldingsTally.Tally(null).also { HoldingsTally.offer(it, offer) }.totals()
        val buy = GrandExchangeOffer(1, "a", OfferType.BUY, 385, 100, 10, quantityFilled = 4, collectableItems = 4, collectableCoins = 7)
        assertEquals(mapOf(385 to 4L, 995 to 607L), count(buy).toMap())
        val sell = GrandExchangeOffer(2, "a", OfferType.SELL, 385, 100, 10, quantityFilled = 4, collectableCoins = 396)
        assertEquals(mapOf(385 to 6L, 995 to 396L), count(sell).toMap())
        val cancelled = GrandExchangeOffer(3, "a", OfferType.SELL, 385, 100, 10, status = OfferStatus.CANCELLED, collectableItems = 10)
        assertEquals(mapOf(385 to 10L), count(cancelled).toMap())
    }

    /** A new saved text that nobody looked at could hold items the count would miss: it has to be put in one of the two lists. */
    @Test
    fun `every saved text in the source is either counted or known to hold no items`() {
        val roots = listOf("src/main/kotlin", "../src/main/kotlin").map(::File).filter { it.isDirectory }
        assertEquals(2, roots.size, "run from game/plugins")
        val key = Regex("AttributeKey<(?:Mutable)?(?:String|List<[^>]*>|Set<[^>]*>|Map<[^>]*>)>\\(\\s*(?:persistenceKey = )?\"([^\"]+)\"")
        val found = roots.flatMap { it.walkTopDown().filter { f -> f.extension in setOf("kt", "kts") }.flatMap { f -> key.findAll(f.readText()).map { m -> m.groupValues[1] } } }.toSet()
        assertTrue(found.size > 100, "found only ${found.size}")
        assertEquals(emptyList(), found.filterNot { HoldingsTally.knows(it.substringBefore("\$").ifEmpty { it }) }.sorted(), "put these in HoldingsTally.ITEM_KEYS or NOT_ITEMS")
    }
}
