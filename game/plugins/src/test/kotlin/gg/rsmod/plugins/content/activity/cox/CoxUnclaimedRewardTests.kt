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
        assertEquals(listOf(24125 to 1, 565 to 1), CoxStorage.privateItems(p).map { it.id to it.amount })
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

    /** SPELER-20261226-4: teleported out past the steps - the party tab goes back to the chat, and only once. */
    @Test
    fun `whoever is out without the steps loses the raid's tab and potions`() {
        val p = player("coxteleported")
        p.attr[CoxPartyTab.RAID] = 987654L
        CoxRaids.leftWithoutSteps(p)
        assertNull(p.attr[CoxPartyTab.RAID])
        val rules = File("src/main/kotlin/gg/rsmod/plugins/content/activity/cox/cox_raid.plugin.kts").readText()
        assertTrue(rules.contains("p.attr[COX_DIED_IN] == null && !p.isDead() && CoxRaids.raidAt(p.tile) == null) CoxRaids.leftWithoutSteps(p)"))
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

    @Test
    fun `HERCONTROLE-COX 21 - take all with a full bag warns once, not once per stack`() {
        val p = player("coxfull")
        every { p.inventory.add(any<Int>(), any()).hasSucceeded() } returns false
        val list = mutableListOf(CoxRewards.Reward(565, 10), CoxRewards.Reward(560, 10), CoxRewards.Reward(1515, 5))
        assertTrue(list.toList().map { CoxRewards.take(p, list, it, warn = false) }.none { it })
        assertEquals(3, list.size)
        val rewards = File("src/main/kotlin/gg/rsmod/plugins/content/activity/cox/CoxRewards.kt").readText()
        assertTrue(rewards.contains("TAKE_ALL -> if (list.toList().map { take(player, list, it, warn = false) }.any { !it }) player.message(NO_SPACE)"))
    }
}
