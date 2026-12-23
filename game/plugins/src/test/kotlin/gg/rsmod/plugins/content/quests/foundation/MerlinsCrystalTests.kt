package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.content.quests.foundation.bracket.MerlinsCrystal
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MerlinsCrystalTests {
    private val quest = MerlinsCrystal

    private class Account(step: Int, progress: String?, tile: Tile = MerlinsCrystal.star) {
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(NpcDef::class.java, any()) } answers { NpcDef(secondArg()) }
        }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        private val equipment = ItemContainer(definitions, EQUIPMENT_KEY)
        val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            set(MerlinsCrystal.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "merlins_crystal_progress"), progress)
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.attr } returns attributes
            every { it.varps } returns varps
            every { it.inventory } returns inventory
            every { it.equipment } returns equipment
            every { it.containers } returns hashMapOf(INVENTORY_KEY to inventory, EQUIPMENT_KEY to equipment)
            every { it.tile } returns tile
            every { it.world } returns world
        }
    }

    @Test
    fun `only fights after reaching the keep can trigger Morgan`() {
        val crate = Account(2, "CRATE")
        val keep = Account(2, "KEEP")
        val here = Tile(2769, 3402, 2)
        quest.mordredDefeated(crate.player, here)
        quest.mordredDefeated(keep.player, here.transform(25, 0))
        verify(exactly = 0) { crate.world.spawn(any<Npc>()) }
        verify(exactly = 0) { keep.world.spawn(any<Npc>()) }
        quest.mordredDefeated(keep.player, here)
        verify(exactly = 1) { keep.world.spawn(any<Npc>()) }
        assertEquals(2, quest.stage(keep.player))
    }

    @Test
    fun `the crate brings a player back to the keep until Mordred is beaten`() {
        assertFalse(quest.canRideCrate(Account(2, "LANCELOT").player))
        assertTrue(quest.canRideCrate(Account(2, "CRATE").player))
        assertTrue(quest.canRideCrate(Account(2, "KEEP").player))
        assertFalse(quest.canRideCrate(Account(3, "CANDLE").player))
    }

    @Test
    fun `ritual consumes exactly one set of bat bones on the star`() {
        val account = Account(4, "RITUAL")
        account.inventory.add(Items.BAT_BONES, 2)
        assertTrue(quest.dropBonesNormally(account.player))
        account.inventory.add(Items.LIT_BLACK_CANDLE)
        repeat(2) { assertFalse(quest.dropBonesNormally(account.player)) }
        assertEquals(1, account.inventory.getItemCount(Items.BAT_BONES))
        assertEquals(4, quest.stage(account.player))
        assertEquals(quest.star, quest.helperStep(account.player, 4)?.location)
    }

    @Test
    fun `crystal only breaks after the ritual with Excalibur`() {
        val account = Account(4, "CRYSTAL", quest.crystal)
        assertFalse(quest.smashCrystal(account.player, quest.crystal))
        account.inventory.add(Items.EXCALIBUR)
        assertFalse(quest.smashCrystal(account.player, quest.crystal.transform(5, 0)))
        assertTrue(quest.smashCrystal(account.player, quest.crystal))
        assertFalse(quest.smashCrystal(account.player, quest.crystal))
        assertEquals(Npcs.KING_ARTHUR, quest.helperStep(account.player, 4)?.npc)
        // A starter bracket quest always counts as unlocked, so the step shows that Arthur still has to be told.
        assertEquals(4, quest.stage(account.player))
    }

    @Test
    fun `old fights and hand-ins keep their progress and reward`() {
        val battle = Account(2, null)
        assertEquals(Npcs.SIR_MORDRED, quest.helperStep(battle.player, 2)?.npc)
        assertNotNull(quest.extraDialogue(battle.player, 2, Npcs.SIR_GAWAIN))
        assertEquals(Npcs.CANDLEMAKER, quest.helperStep(Account(3, null).player, 3)?.npc)
        val handIn = Account(4, null)
        assertEquals(Npcs.KING_ARTHUR, quest.helperStep(handIn.player, 4)?.npc)
        handIn.varps.setState(Varps.MERLINS_CRYSTAL_PROGRESS, 7)
        assertEquals(5, quest.stage(handIn.player))
        assertTrue(quest.isFinished(handIn.player))
        assertEquals(6, quest.pointReward)
        assertEquals(listOf(Skills.FIREMAKING to 1000.0), quest.reward.xp)
    }
}
