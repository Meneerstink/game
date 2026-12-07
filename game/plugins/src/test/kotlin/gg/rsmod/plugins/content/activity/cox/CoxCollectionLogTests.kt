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

    /** COX-TESTGATEN/18 (live 02-12 showed 0/17): the 6 missing items are imported (batch 'cox-log') - every slot has a local id. */
    @Test fun `every one of the 23 CoX log slots has a local item`() {
        val missing = CoxLootItems.LOG_ITEMS.filter { CoxLootItems.local(it) == null }
        assertTrue(missing.isEmpty(), "CoX log slots without a local id: $missing")
        assertEquals(listOf(25749, 25750, 25751, 25752, 25753, 25754),
            listOf(22386, 22388, 22390, 22392, 22394, 22396).map { CoxLootItems.local(it) })
    }

    /** OSRS Wiki Xeric's guard..champion: Captain Rimor's cape tiers per Challenge Mode completion count; dust only in Challenge Mode. */
    @Test fun `Xeric capes follow the OSRS Challenge Mode completion tiers`() {
        assertEquals(emptyList(), CoxRewards.claimableCapes(99))
        assertEquals(listOf(22388), CoxRewards.claimableCapes(100))
        assertEquals(listOf(22388, 22390, 22392), CoxRewards.claimableCapes(1499))
        assertEquals(listOf(22388, 22390, 22392, 22394, 22396), CoxRewards.claimableCapes(2000))
        assertFalse(CoxRewards.rollsMetamorphicDust(challengeMode = false, underTimeLimit = true, roll = 0), "never in a normal raid")
        assertFalse(CoxRewards.rollsMetamorphicDust(challengeMode = true, underTimeLimit = false, roll = 0), "only under the time limit")
        assertTrue(CoxRewards.rollsMetamorphicDust(challengeMode = true, underTimeLimit = true, roll = 0))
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

    /** CoxRewards.take (the window's Take / Take-all route; internal since HERCONTROLE-COX/21): call it the way click() does. */
    private fun take(player: Player, rewards: List<CoxRewards.Reward>) {
        // The fixture's player is a relaxed mock: its inventory accepts every reward (the chest-window route itself is not under test).
        io.mockk.every { player.inventory.add(any<Int>(), any(), any(), any(), any(), any()) } answers {
            gg.rsmod.game.model.container.ItemTransaction(secondArg<Int>(), secondArg<Int>(), emptyList())
        }
        val list = rewards.toMutableList()
        rewards.forEach { CoxRewards.take(player, list, it) }
        assertTrue(list.isEmpty(), "every reward fitted in the inventory")
    }
}
