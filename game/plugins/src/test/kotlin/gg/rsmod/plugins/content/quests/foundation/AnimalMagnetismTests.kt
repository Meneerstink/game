package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.content.quests.foundation.bracket.AnimalMagnetism
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnimalMagnetismTests {
    private val quest = AnimalMagnetism

    private class Account(step: Int, progress: String? = null) {
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()).apply { varp = 3999; startBit = 0; endBit = 0 } }
            every { it.get(VarbitDef::class.java, Varbits.ANIMAL_MAGNETISM_PROGRESS) } returns
                VarbitDef(Varbits.ANIMAL_MAGNETISM_PROGRESS).apply { varp = 10; endBit = 7 }
        }
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        val attributes = AttributeMap().apply {
            set(AnimalMagnetism.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "animal_magnetism_progress"), progress)
        }
        val varps = VarpSet((0..4000).toSet())
        val player = mockk<Player>(relaxed = true).also {
            every { it.attr } returns attributes
            every { it.varps } returns varps
            every { it.inventory } returns inventory
            every { it.world } returns world
            every { it.tile } returns Tile(2978, 3240)
            every { it.faceDirection } returns Direction.NORTH
            // Possessions.count walks the account's containers; the quest is open for this account (not the always-complete default).
            every { it.containers } returns hashMapOf(INVENTORY_KEY to inventory)
        }

        init {
            gg.rsmod.plugins.content.quests.foundation.bracket.BracketQuests.setTestOpen(player, AnimalMagnetism.slot, true)
        }
    }

    @Test
    fun `only the mine and a north facing player with a hammer can make the magnet`() {
        val account = Account(4, "SELECTED_IRON")
        account.inventory.add(Items.SELECTED_IRON)
        account.inventory.add(Items.HAMMER)
        every { account.player.tile } returns Tile(3200, 3200)
        quest.hammerIron(account.player)
        assertTrue(account.inventory.contains(Items.SELECTED_IRON))
        every { account.player.tile } returns Tile(2978, 3240)
        every { account.player.faceDirection } returns Direction.EAST
        quest.hammerIron(account.player)
        assertTrue(account.inventory.contains(Items.SELECTED_IRON))
        every { account.player.faceDirection } returns Direction.NORTH
        quest.hammerIron(account.player)
        quest.hammerIron(account.player)
        assertFalse(account.inventory.contains(Items.SELECTED_IRON))
        assertEquals(1, account.inventory.getItemCount(Items.BAR_MAGNET))
        assertEquals(Npcs.AVA, quest.helperStep(account.player, 4)?.npc)
    }

    @Test
    fun `a failed cut leads to Turael before he can bless an axe`() {
        val account = Account(5, "TEST_TREE")
        assertFalse(quest.canBlessAxe(account.player))
        assertTrue(quest.tryUndeadTree(account.player))
        assertFalse(quest.tryUndeadTree(account.player))
        assertEquals(Npcs.TURAEL, quest.helperStep(account.player, 5)?.npc)
        assertFalse(quest.canBlessAxe(account.player))
        assertTrue(quest.canBlessAxe(Account(5).player))
    }

    @Test
    fun `the old notes interface translates the right three lines once`() {
        val account = Account(6, "NOTES")
        account.inventory.add(Items.RESEARCH_NOTES_10492)
        val switches = listOf(0, 2, 3, 5, 6, 7)
        switches.dropLast(1).forEach { quest.toggleNote(account.player, it) }
        assertTrue(account.inventory.contains(Items.RESEARCH_NOTES_10492))
        assertFalse(account.inventory.contains(Items.TRANSLATED_NOTES))
        quest.toggleNote(account.player, switches.last())
        quest.toggleNote(account.player, switches.last())
        assertFalse(account.inventory.contains(Items.RESEARCH_NOTES_10492))
        assertEquals(1, account.inventory.getItemCount(Items.TRANSLATED_NOTES))
    }

    @Test
    fun `the pattern needs both materials and yields one container for Ava`() {
        val account = Account(6, "PATTERN")
        account.inventory.add(Items.A_PATTERN)
        account.inventory.add(Items.HARD_LEATHER)
        quest.sewContainer(account.player)
        assertTrue(account.inventory.contains(Items.A_PATTERN))
        assertTrue(account.inventory.contains(Items.HARD_LEATHER))
        account.inventory.add(Items.POLISHED_BUTTONS)
        quest.sewContainer(account.player)
        quest.sewContainer(account.player)
        assertEquals(1, account.inventory.getItemCount(Items.A_CONTAINER))
        assertFalse(account.inventory.contains(Items.POLISHED_BUTTONS))
        assertEquals(Npcs.AVA, quest.helperStep(account.player, 6)?.npc)
    }

    @Test
    fun `old magnet and twig saves resume and the 240 completion flag still wins`() {
        val magnet = Account(4)
        magnet.inventory.add(Items.BAR_MAGNET)
        assertEquals(Npcs.AVA, quest.helperStep(magnet.player, 4)?.npc)
        val twigs = Account(6)
        twigs.inventory.add(Items.UNDEAD_TWIGS)
        assertEquals(Npcs.AVA, quest.helperStep(twigs.player, 6)?.npc)
        twigs.varps.setState(10, 240)
        assertEquals(7, quest.stage(twigs.player))
        assertTrue(quest.isFinished(twigs.player))
        assertEquals(Items.AVAS_ATTRACTOR, quest.device(49))
        assertEquals(Items.AVAS_ACCUMULATOR, quest.device(50))
        assertEquals(1, quest.pointReward)
        assertEquals(2_500.0, quest.reward.xp.toMap()[Skills.WOODCUTTING])
    }
}
