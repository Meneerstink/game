package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.TestClock
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import gg.rsmod.plugins.content.diaries.DiaryDailyRewards.Result
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import kotlin.test.assertEquals

class DiaryDailyRewardsTests {
    private class Account(saved: Map<String, Any> = emptyMap()) {
        private val definitions = mockk<DefinitionSet>()
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        val attributes = AttributeMap()
        val player = mockk<Player>(relaxed = true)

        init {
            every { player.inventory } returns inventory
            every { player.attr } returns attributes
            every { definitions.get(ItemDef::class.java, any()) } answers {
                ItemDef(secondArg<Int>()).apply { stacks = id == Items.OGRE_ARROW }
            }
            saved.forEach { (key, value) -> attributes[AttributeKey<Any>(persistenceKey = key)] = value }
        }

        fun tier(diary: Diary, tier: Int) = Diaries.setClaimed(player, diary, tier)
        fun count(item: Int) = inventory.getItemCount(item)
    }

    @Test
    fun westernTiersAwardTheirOwnAmount() {
        for ((tier, amount) in listOf(0, 25, 50, 100, 150).withIndex()) {
            val account = Account().apply { tier(Diary.WESTERN, tier) }
            assertEquals(if (tier == 0) Result.LOCKED else Result.SUCCESS, DiaryDailyRewards.claimArrows(account.player))
            assertEquals(amount, account.count(Items.OGRE_ARROW))
        }
    }

    @Test
    fun arrowsStayClaimedAfterReloadAndUpgrade() {
        val account = Account().apply { tier(Diary.WESTERN, 1) }
        assertEquals(Result.SUCCESS, DiaryDailyRewards.claimArrows(account.player))
        val reloaded = Account(account.attributes.toPersistentMap()).apply { tier(Diary.WESTERN, 4) }
        assertEquals(Result.USED, DiaryDailyRewards.claimArrows(reloaded.player))
        assertEquals(0, reloaded.count(Items.OGRE_ARROW))
        try {
            TestClock.advance(86_400_000)
            assertEquals(Result.SUCCESS, DiaryDailyRewards.claimArrows(reloaded.player))
            assertEquals(150, reloaded.count(Items.OGRE_ARROW))
        } finally {
            TestClock.reset()
        }
    }

    @Test
    fun fullPackLeavesArrowsAvailable() {
        val account = Account().apply { tier(Diary.WESTERN, 1) }
        account.inventory.add(Items.BRONZE_SWORD, account.inventory.capacity)
        assertEquals(Result.NO_SPACE, DiaryDailyRewards.claimArrows(account.player))
        assertEquals(28, account.count(Items.BRONZE_SWORD))
        account.inventory.remove(Items.BRONZE_SWORD)
        assertEquals(Result.SUCCESS, DiaryDailyRewards.claimArrows(account.player))
        assertEquals(25, account.count(Items.OGRE_ARROW))
    }

    @Test
    fun robinTiersRetainAllowanceAcrossExchangesAndReload() {
        for ((tier, limit) in listOf(0, 0, 13, 26, 39).withIndex()) {
            var account = Account().apply { tier(Diary.MORYTANIA, tier) }
            account.inventory.add(Items.BONES)
            if (limit == 0) {
                assertEquals(Result.LOCKED, DiaryDailyRewards.exchangeBones(account.player))
                assertEquals(1, account.count(Items.BONES))
                continue
            }
            repeat(limit) {
                assertEquals(Result.SUCCESS, DiaryDailyRewards.exchangeBones(account.player))
                assertEquals(0, account.count(Items.BONES))
                assertEquals(1, account.count(Items.BONEMEAL))
                assertEquals(1, account.count(Items.BUCKET_OF_SLIME))
                account = Account(account.attributes.toPersistentMap())
                account.inventory.add(Items.BONES)
            }
            assertEquals(Result.USED, DiaryDailyRewards.exchangeBones(account.player))
            assertEquals(1, account.count(Items.BONES))
        }
    }

    @Test
    fun robinRefusesNotesAndMakesMixedBonemealAtomically() {
        val account = Account().apply { tier(Diary.MORYTANIA, 2) }
        account.inventory.add(Items.BONES_NOTED)
        assertEquals(Result.NO_BONES, DiaryDailyRewards.exchangeBones(account.player))
        account.inventory.add(Items.BONES)
        account.inventory.add(Items.DRAGON_BONES)
        account.inventory.add(Items.BRONZE_SWORD, 25)
        assertEquals(Result.NO_SPACE, DiaryDailyRewards.exchangeBones(account.player))
        assertEquals(1, account.count(Items.BONES))
        assertEquals(1, account.count(Items.DRAGON_BONES))
        assertEquals(0, account.count(Items.BUCKET_OF_SLIME))
        account.inventory.remove(Items.BRONZE_SWORD, 2)
        assertEquals(Result.SUCCESS, DiaryDailyRewards.exchangeBones(account.player))
        assertEquals(1, account.count(Items.BONES_NOTED))
        assertEquals(1, account.count(Items.BONEMEAL))
        assertEquals(1, account.count(Items.BONEMEAL_4261))
        assertEquals(2, account.count(Items.BUCKET_OF_SLIME))
    }
}
