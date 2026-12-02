package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** RAID-REWARDS-OPTIES 08-11: the unclaimed chest survives a restart exactly once, and every ported CoX window opens its click events. */
class CoxUnclaimedRewardTests {
    private fun player(name: String): Player {
        val world = mockk<World>(relaxed = true)
        every { world.definitions.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
        val p = mockk<Player>(relaxed = true)
        every { p.username } returns name
        every { p.world } returns world
        val attributes = AttributeMap()
        every { p.attr } returns attributes
        return p
    }

    @Test
    fun `the saved chest reads back as written`() {
        val list = listOf(CoxRewards.Reward(24125, 1), CoxRewards.Reward(565, 4000))
        assertEquals(list.map { it.item to it.amount }, CoxRewards.decode(CoxRewards.encode(list)).map { it.item to it.amount })
        assertTrue(CoxRewards.decode("").isEmpty())
    }

    @Test
    fun `after a restart the chest goes to the private storage once`() {
        val p = player("coxrecover")
        p.attr[CoxRewards.UNCLAIMED] = "24125:1;565:1"
        CoxRewards.recover(p, rejoins = false)
        assertEquals(listOf(24125 to 1, 565 to 1), CoxStorage.privateItems(p).map { it[0] to it[1] })
        assertNull(p.attr[CoxRewards.UNCLAIMED])
        CoxRewards.recover(p, rejoins = false)
        assertEquals(2, CoxStorage.privateItems(p).size)
    }

    @Test
    fun `whoever returns to the raid keeps the chest there`() {
        val p = player("coxrejoin")
        p.attr[CoxRewards.UNCLAIMED] = "24125:1"
        CoxRewards.recover(p, rejoins = true)
        assertEquals("24125:1", p.attr[CoxRewards.UNCLAIMED])
        assertEquals(0, CoxStorage.privateItems(p).size)
    }

    @Test
    fun `the party board, party window, party tab and reward buttons open their click events`() {
        val root = File("src/main/kotlin/gg/rsmod/plugins/content/activity/cox")
        val board = File(root, "CoxPartyBoard.kt").readText()
        assertTrue(board.contains("listOf(CLOSE, REFRESH, MAKE_PARTY, MY_PARTY) + (0 until MAX_ROWS)"))
        assertTrue(board.contains("listOf(D_CLOSE, D_JOIN, D_ADVERTISE, D_DISBAND, D_BACK, D_REFRESH).forEach { player.setInterfaceEvents"))
        assertTrue(File(root, "CoxPartyTab.kt").readText().contains("player.setInterfaceEvents(iface, START"))
        val rewards = File(root, "CoxRewards.kt").readText()
        assertTrue(rewards.contains("listOf(CLOSE, TAKE_ALL).forEach { player.setInterfaceEvents"))
        assertTrue(rewards.contains("listOf(BANK_ALL, DISCARD_ALL).forEach { player.setInterfaceEvents"))
    }
}
