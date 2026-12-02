package gg.rsmod.plugins.content.activity.toa

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.areas.wilderness.WildernessBossTestSupport
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.quests.tab.CollectionLogPages
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * TOA-TESTGATEN 09 (kaart TOA rij E55, nachtrun 02-12). OSRS Collection log "Tombs of Amascut" (cache 2686 enum 4805): 27 slots
 * (purples, pets, thread, jewels, cosmetics), filled when the items are taken from the reward chest; the Drop Viewer source is the
 * chest under the same key. Here: the page list itself, and that a chest claim records the log items once and never a plain item.
 */
class ToaCollectionLogTests {
    @Test fun `the ToA page lists the 27 OSRS slots without doubles`() {
        assertEquals(27, CollectionLogPages.TOA_ITEMS.size)
        assertEquals(27, CollectionLogPages.TOA_ITEMS.toSet().size)
        listOf(27277, 25985, 26219, 27226, 27229, 27232, 25975, 27352).forEach {
            assertTrue(it in CollectionLogPages.TOA_ITEMS, "purple/pet $it is on the ToA page")
        }
    }

    @Test fun `claiming from the chest records log items on the ToA page and counts repeats`() {
        val f = WildernessBossTestSupport.Fixture()
        val shadow = 27277; val fang = 26219; val coins = 995
        CollectionLogPages.install(listOf(CollectionLogPages.Page(CollectionLogPages.TOA, CollectionLogPages.Category.BOSSES,
            "Tombs of Amascut", listOf(CollectionLogPages.TOA), listOf(shadow, fang))))
        val previous = ToaRewards.claimed
        try {
            ToaChest.install()
            ToaRewards.claimed(f.player, listOf(Item(shadow, 1), Item(coins, 5000)))
            assertTrue(CollectionLog.has(f.player, shadow))
            assertFalse(CollectionLog.has(f.player, coins))
            assertFalse(CollectionLog.has(f.player, fang))
            ToaRewards.claimed(f.player, listOf(Item(shadow, 1), Item(fang, 1)))
            assertEquals(2, CollectionLog.entries(f.player)[shadow]?.count)
            assertTrue(CollectionLog.has(f.player, fang))
        } finally {
            CollectionLogPages.reset(); ToaRewards.claimed = previous
        }
    }
}
