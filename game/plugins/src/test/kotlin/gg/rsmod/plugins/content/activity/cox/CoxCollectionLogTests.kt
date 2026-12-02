package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.areas.wilderness.WildernessBossTestSupport
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.quests.tab.CollectionLogPages
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * COX-TESTGATEN 11 + 17 (kaart COX rij E30, nachtrun 02-12). OSRS Collection log "Chambers of Xeric" (cache 2686 enum 2139): 23 slots,
 * filled as the items leave the Ancient chest. Before 17 the CoX chest never recorded anything (page always 0/23).
 */
class CoxCollectionLogTests {
    @Test fun `the CoX page lists the 23 OSRS slots without doubles`() {
        assertEquals(23, CoxLootItems.LOG_ITEMS.size)
        assertEquals(23, CoxLootItems.LOG_ITEMS.toSet().size)
        listOf(20851, 20997, 21003, 21043, 13652, 21018, 21021, 21024, 21015, 21034, 21079, 21012, 21000).forEach {
            assertTrue(it in CoxLootItems.LOG_ITEMS, "purple/pet $it is on the CoX page")
        }
    }

    @Test fun `taking from the Ancient chest records log items on the CoX page and counts repeats`() {
        val f = WildernessBossTestSupport.Fixture()
        val unique = 6573; val other = 4151; val coins = 995
        CollectionLogPages.install(listOf(CollectionLogPages.Page(CollectionLogPages.COX, CollectionLogPages.Category.BOSSES,
            "Chambers of Xeric", listOf(CollectionLogPages.COX), listOf(unique, other))))
        try {
            take(f.player, listOf(CoxRewards.Reward(unique, 1), CoxRewards.Reward(coins, 5000)))
            assertTrue(CollectionLog.has(f.player, unique), "a taken log item is on the CoX page")
            assertFalse(CollectionLog.has(f.player, coins), "coins are never a log item")
            assertFalse(CollectionLog.has(f.player, other))
            take(f.player, listOf(CoxRewards.Reward(unique, 1), CoxRewards.Reward(other, 1)))
            assertEquals(2, CollectionLog.entries(f.player)[unique]?.count)
            assertTrue(CollectionLog.has(f.player, other))
        } finally {
            CollectionLogPages.reset()
        }
    }

    /** CoxRewards.take is private (the window's Take / Take-all route): call it the way click() does. */
    private fun take(player: Player, rewards: List<CoxRewards.Reward>) {
        val m = CoxRewards::class.java.getDeclaredMethod("take", Player::class.java, MutableList::class.java, CoxRewards.Reward::class.java)
        m.isAccessible = true
        // The fixture's player is a relaxed mock: its inventory accepts every reward (the chest-window route itself is not under test).
        io.mockk.every { player.inventory.add(any<Int>(), any(), any(), any(), any(), any()) } answers {
            gg.rsmod.game.model.container.ItemTransaction(secondArg<Int>(), secondArg<Int>(), emptyList())
        }
        val list = rewards.toMutableList()
        rewards.forEach { m.invoke(CoxRewards, player, list, it) }
        assertTrue(list.isEmpty(), "every reward fitted in the inventory")
    }
}
