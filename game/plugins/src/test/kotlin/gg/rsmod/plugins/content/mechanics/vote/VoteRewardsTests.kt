package gg.rsmod.plugins.content.mechanics.vote

import gg.rsmod.game.model.PawnList
import gg.rsmod.game.model.World
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.service.vote.VoteLedger
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** TESTPLAN-3012 part 134: a counted vote becomes exactly one casket, also for a player who was offline or has no room. */
class VoteRewardsTests {
    private val before = VoteLedger.instance
    private val ledger = VoteLedger(null)
    private val world = mockk<World>(relaxed = true)

    @BeforeTest
    fun ownLedger() {
        VoteLedger.instance = ledger
    }

    @AfterTest
    fun restore() {
        VoteLedger.instance = before
    }

    @Test
    fun `each site gives one casket in the bank and a second claim gives nothing`() {
        val player = player("Vote_Tester")
        assertEquals(VoteLedger.Result.ACCEPTED, ledger.record("site_a", "vote tester", now = 0))
        assertEquals(VoteLedger.Result.COOLDOWN, ledger.record("site_a", "Vote_Tester", now = HOUR * 12 - 1), "12 hours per site")
        assertEquals(VoteLedger.Result.ACCEPTED, ledger.record("site_b", "vote tester", now = 1))
        VoteRewards.deliver(world, player)
        assertEquals(2, player.bank.getItemCount(VoteCasket.ITEM))
        repeat(3) { VoteRewards.deliver(world, player) }
        assertEquals(2, player.bank.getItemCount(VoteCasket.ITEM), "every login asks again: nothing left to give")
        assertEquals(VoteLedger.Result.ACCEPTED, ledger.record("site_a", "vote tester", now = HOUR * 12))
        VoteRewards.deliver(world, player)
        assertEquals(3, player.bank.getItemCount(VoteCasket.ITEM))
        assertEquals(0, player.inventory.getItemCount(VoteCasket.ITEM))
    }

    @Test
    fun `another account's vote never reaches this player`() {
        ledger.record("site_a", "someone else", now = 0)
        val player = player("vote tester")
        VoteRewards.deliver(world, player)
        assertEquals(0, player.bank.getItemCount(VoteCasket.ITEM))
        assertEquals(1, ledger.pending("someone else"))
    }

    @Test
    fun `with a full bank and inventory the casket waits until there is room`() {
        val player = player("vote tester")
        for (slot in 0 until player.inventory.capacity) player.inventory[slot] = Item(Items.ABYSSAL_WHIP, 1)
        for (slot in 0 until player.bank.capacity) player.bank[slot] = Item(Items.ABYSSAL_WHIP, 1)
        ledger.record("site_a", "vote tester", now = 0)
        VoteRewards.deliver(world, player)
        assertEquals(1, ledger.pending("vote tester"), "kept")
        player.inventory[3] = null
        VoteRewards.deliver(world, player)
        assertEquals(1, player.inventory.getItemCount(VoteCasket.ITEM))
        assertEquals(0, ledger.pending("vote tester"))
    }

    private fun player(name: String): Player {
        every { world.definitions } returns SummoningTestCache.definitions
        every { world.players } returns PawnList(arrayOfNulls<Player>(4))
        val p = mockk<Player>(relaxed = true)
        every { p.username } returns name
        every { p.world } returns world
        every { p.inventory } returns ItemContainer(SummoningTestCache.definitions, INVENTORY_KEY)
        every { p.bank } returns ItemContainer(SummoningTestCache.definitions, BANK_KEY)
        return p
    }

    private companion object {
        const val HOUR = 60 * 60 * 1000L
    }
}
