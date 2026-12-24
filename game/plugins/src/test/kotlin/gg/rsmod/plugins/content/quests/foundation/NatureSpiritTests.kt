package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.content.quests.foundation.bracket.NatureSpirit
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NatureSpiritTests {
    private val quest = NatureSpirit

    private class Account(step: Int, progress: String? = null) {
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            // setStage refreshes the quest list (toggleVarbit): any varbit is one spare bit of a spare varp here.
            every { it.get(gg.rsmod.game.fs.def.VarbitDef::class.java, any()) } answers {
                gg.rsmod.game.fs.def.VarbitDef(secondArg()).apply { varp = 3999; startBit = 0; endBit = 0 }
            }
        }
        private val world = mockk<gg.rsmod.game.model.World>(relaxed = true).also { every { it.definitions } returns definitions }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        val attributes = AttributeMap().apply {
            set(NatureSpirit.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "nature_spirit_progress"), progress)
        }
        val varps = VarpSet((0..4000).toSet())
        val player = mockk<Player>(relaxed = true).also {
            every { it.attr } returns attributes
            every { it.varps } returns varps
            every { it.inventory } returns inventory
            every { it.world } returns world
        }
    }

    private fun ghast() = mockk<Npc>().apply { every { attr } returns AttributeMap() }

    @Test
    fun `the swamp gate opens once Drezel starts the quest`() {
        val gate = Tile(3444, 3458)
        val outsider = Account(0)
        val started = Account(1, "FIND")
        assertFalse(quest.mayEnterSwamp(outsider.player, gate))
        assertTrue(quest.mayEnterSwamp(started.player, gate))
        assertEquals(gate, quest.helperStep(started.player, 1)?.location)
        every { started.player.tile } returns gate.transform(0, -1)
        quest.crossedGate(started.player, gate)
        assertEquals(quest.entrance, quest.helperStep(started.player, 1)?.location)
    }

    @Test
    fun `the stones accept one correct offering each`() {
        val account = Account(3, "STONES")
        val west = Tile(3439, 3336)
        val east = Tile(3441, 3336)
        account.inventory.add(Items.MORT_MYRE_FUNGUS, 2)
        account.inventory.add(Items.A_USED_SPELL)
        quest.placeOnStone(account.player, east, Items.MORT_MYRE_FUNGUS)
        quest.placeOnStone(account.player, west, Items.A_USED_SPELL)
        assertEquals(2, account.inventory.getItemCount(Items.MORT_MYRE_FUNGUS))
        assertEquals(1, account.inventory.getItemCount(Items.A_USED_SPELL))
        quest.placeOnStone(account.player, west, Items.MORT_MYRE_FUNGUS)
        quest.placeOnStone(account.player, west, Items.MORT_MYRE_FUNGUS)
        quest.placeOnStone(account.player, east, Items.A_USED_SPELL)
        assertEquals(1, account.inventory.getItemCount(Items.MORT_MYRE_FUNGUS))
        assertEquals(0, account.inventory.getItemCount(Items.A_USED_SPELL))
        assertEquals(3, account.attributes[AttributeKey<Int>(persistenceKey = "nature_spirit_stones")])
    }

    @Test
    fun `three different ghasts revealed by the player unlock the grotto return`() {
        val account = Account(3, "GHASTS")
        val other = Account(3, "GHASTS")
        val first = ghast()
        quest.markRevealed(first, account.player)
        quest.ghastKilled(other.player, first)
        quest.ghastKilled(account.player, first)
        quest.ghastKilled(account.player, first)
        quest.ghastKilled(account.player, ghast())
        repeat(2) { index ->
            val next = ghast()
            quest.markRevealed(next, account.player)
            quest.ghastKilled(account.player, next)
            assertEquals(3 + index, quest.stage(account.player))
        }
        assertEquals(3, quest.stage(other.player))
        assertEquals(Npcs.NATURE_SPIRIT, quest.helperStep(account.player, 4)?.npc)
    }

    @Test
    fun `existing grotto saves can finish and completed saves keep their reward`() {
        val old = Account(4)
        assertEquals(Npcs.FILLIMAN_TARLOCK, quest.helperStep(old.player, 4)?.npc)
        assertNotNull(quest.extraDialogue(old.player, 4, Npcs.FILLIMAN_TARLOCK))
        old.varps.setState(Varps.NATURE_SPIRIT_PROGRESS, 110)
        assertEquals(5, quest.stage(old.player))
        assertTrue(quest.isFinished(old.player))
        assertEquals(2, quest.pointReward)
        assertEquals(listOf(Skills.CRAFTING to 3_000.0, Skills.DEFENCE to 2_000.0, Skills.CONSTITUTION to 2_000.0), quest.reward.xp)
    }
}
