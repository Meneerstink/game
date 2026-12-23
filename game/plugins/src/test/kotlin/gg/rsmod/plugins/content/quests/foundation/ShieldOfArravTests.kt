package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.content.quests.foundation.bracket.ShieldOfArrav
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShieldOfArravTests {
    private class Account(step: Int, progress: String? = null) {
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            // A new step refreshes the quest list, which flips its grouping varbit and back.
            every { it.get(VarbitDef::class.java, any()) } answers {
                VarbitDef(secondArg()).apply {
                    varp = 3999
                    startBit = 0
                    endBit = 1
                }
            }
        }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        val varps = VarpSet((0..4000).toSet())
        val attributes = AttributeMap().apply {
            set(ShieldOfArrav.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "arrav_progress"), progress)
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.attr } returns attributes
            every { it.varps } returns varps
            every { it.inventory } returns inventory
            every { it.containers } returns hashMapOf(INVENTORY_KEY to inventory)
            every { it.world } returns world
        }
    }

    @Test
    fun `reading the library book unlocks the follow up with Reldo`() {
        val account = Account(1, "FIND_BOOK")
        val quest = ShieldOfArrav
        quest.searchShelf(account.player)
        quest.searchShelf(account.player)
        assertEquals(1, account.inventory.getItemCount(Items.BOOK))
        quest.readBook(account.player)
        assertEquals(1, quest.stage(account.player))
        assertEquals(Npcs.RELDO, quest.helperStep(account.player, 1)?.npc)
    }

    @Test
    fun `Jonny drops a single report even after a second kill`() {
        val account = Account(2)
        repeat(2) { ShieldOfArrav.jonnyDefeated(account.player, Tile(3223, 3401)) }
        assertEquals(3, ShieldOfArrav.stage(account.player))
        verify(exactly = 1) { account.world.spawn(any<GroundItem>()) }
    }

    @Test
    fun `each gang can only recover its own shield half`() {
        val phoenix = Account(4, "PHOENIX_MEMBER")
        val blackArm = Account(4, "BLACK_ARM_MEMBER")
        repeat(2) {
            ShieldOfArrav.searchShieldContainer(phoenix.player, phoenix = true)
            ShieldOfArrav.searchShieldContainer(phoenix.player, phoenix = false)
            ShieldOfArrav.searchShieldContainer(blackArm.player, phoenix = false)
            ShieldOfArrav.searchShieldContainer(blackArm.player, phoenix = true)
        }
        assertEquals(1, phoenix.inventory.getItemCount(Items.BROKEN_SHIELD))
        assertFalse(phoenix.inventory.contains(Items.BROKEN_SHIELD_765))
        assertEquals(1, blackArm.inventory.getItemCount(Items.BROKEN_SHIELD_765))
        assertFalse(blackArm.inventory.contains(Items.BROKEN_SHIELD))
    }

    @Test
    fun `opposite gang certificates can be exchanged and combined once`() {
        val phoenix = Account(4, "PHOENIX_CERTIFICATE")
        val blackArm = Account(4, "BLACK_ARM_CERTIFICATE")
        phoenix.inventory.add(Items.HALF_CERTIFICATE, 2)
        blackArm.inventory.add(Items.HALF_CERTIFICATE_11174, 2)
        assertFalse(ShieldOfArrav.combineCertificate(phoenix.player))
        repeat(2) {
            ShieldOfArrav.shareItem(phoenix.player, blackArm.player, Items.HALF_CERTIFICATE)
            ShieldOfArrav.shareItem(blackArm.player, phoenix.player, Items.HALF_CERTIFICATE_11174)
        }
        for (account in listOf(phoenix, blackArm)) {
            assertTrue(ShieldOfArrav.combineCertificate(account.player))
            assertFalse(ShieldOfArrav.combineCertificate(account.player))
            assertEquals(1, account.inventory.getItemCount(Items.CERTIFICATE))
        }
    }

    @Test
    fun `old hand in and completed saves keep their original stage and rewards`() {
        val quest = ShieldOfArrav
        val account = Account(4)
        assertEquals(4, quest.stage(account.player))
        assertEquals(listOf("Bring both shield halves to King Roald."), quest.helperStep(account.player, 4)?.journal)
        account.varps.setState(Varps.SHIELD_OF_ARRAV_PROGRESS_1, 7)
        assertEquals(5, quest.stage(account.player))
        assertTrue(quest.isFinished(account.player))
        assertEquals(1, quest.pointReward)
        assertEquals(listOf(Items.COINS_995 to 600), quest.reward.items)
        assertEquals(500, quest.reward.lamps.single().xp)
    }
}
