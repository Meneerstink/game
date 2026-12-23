package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.BANK_KEY
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.quests.foundation.bracket.RovingElves
import gg.rsmod.plugins.content.quests.foundation.bracket.RovingElves.Progress
import gg.rsmod.plugins.content.quests.foundation.bracket.WaterfallDungeon
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RovingElvesTests {
    private val quest = RovingElves

    private class Account(step: Int, progress: String? = null, tile: Tile = WaterfallDungeon.CHALICE_ROOM) {
        private val definitions = mockk<DefinitionSet>().also {
            every { it.get(ItemDef::class.java, any()) } answers {
                ItemDef(secondArg()).apply { if (secondArg<Int>() == Items.FIRE_RUNE) name = "Fire rune" }
            }
            every { it.get(VarbitDef::class.java, any()) } answers { VarbitDef(secondArg()) }
        }
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        private val equipment = ItemContainer(definitions, EQUIPMENT_KEY)
        private val bank = ItemContainer(definitions, BANK_KEY)
        private val world = mockk<World>(relaxed = true).also { every { it.definitions } returns definitions }
        private val varps = VarpSet((0..4000).toSet())
        private val attributes = AttributeMap().apply {
            // An account of today: older accounts have every quest on the bracket list completed.
            set(QuestChoices.COHORT, QuestChoices.ARMAGEDDON)
            set(RovingElves.stepKey, step)
            if (progress != null) set(AttributeKey<String>(persistenceKey = "roving_elves_progress"), progress)
        }
        val player = mockk<Player>(relaxed = true).also {
            every { it.attr } returns attributes
            every { it.varps } returns varps
            every { it.inventory } returns inventory
            every { it.equipment } returns equipment
            every { it.bank } returns bank
            every { it.containers } returns hashMapOf(INVENTORY_KEY to inventory, EQUIPMENT_KEY to equipment, BANK_KEY to bank)
            every { it.tile } returns tile
            every { it.world } returns world
        }
    }

    private fun Account.add(vararg items: Int) = apply { items.forEach { inventory.add(it) } }

    private fun Account.has(item: Int): Int = inventory.getItemCount(item)

    @Test
    fun `accounts from the short version continue at the matching point`() {
        val points = listOf(Progress.MEET_ELUNED, Progress.GET_SEED, Progress.RETURN_SEED, Progress.REPORT)
        points.forEachIndexed { index, point -> assertEquals(point, quest.progress(Account(index + 1).player)) }
        assertNull(quest.progress(Account(0).player))
        // The fight itself only moves the step: the old name no longer fits and the seed comes first.
        assertEquals(Progress.RETURN_SEED, quest.progress(Account(3, "GET_SEED").player))
        assertEquals(Progress.PLANT_SEED, quest.progress(Account(3, "PLANT_SEED").player))
    }

    @Test
    fun `Eluned charges the seed once`() {
        val without = Account(3)
        assertFalse(quest.chargeSeed(without.player))
        assertEquals(Progress.RETURN_SEED, quest.progress(without.player))
        val account = Account(3).add(Items.CONSECRATION_SEED)
        assertTrue(quest.chargeSeed(account.player))
        assertEquals(0, account.has(Items.CONSECRATION_SEED))
        assertEquals(1, account.has(Items.CONSECRATION_SEED_4206))
        assertEquals(Progress.PLANT_SEED, quest.progress(account.player))
        assertFalse(quest.chargeSeed(account.player))
        assertEquals(1, account.has(Items.CONSECRATION_SEED_4206))
    }

    @Test
    fun `the seed is only planted near the chalice and with a spade`() {
        val farAway = Account(3, "PLANT_SEED", Tile(2575, 9861)).add(Items.CONSECRATION_SEED_4206, Items.SPADE)
        assertNotNull(quest.plantingProblem(farAway.player))
        assertFalse(quest.finishPlanting(farAway.player))
        val noSpade = Account(3, "PLANT_SEED", Tile(2603, 9911)).add(Items.CONSECRATION_SEED_4206)
        assertFalse(quest.finishPlanting(noSpade.player))
        assertEquals(1, noSpade.has(Items.CONSECRATION_SEED_4206))
        val account = Account(3, "PLANT_SEED", Tile(2603, 9911)).add(Items.CONSECRATION_SEED_4206, Items.SPADE)
        assertNull(quest.plantingProblem(account.player))
        assertTrue(quest.finishPlanting(account.player))
        assertEquals(0, account.has(Items.CONSECRATION_SEED_4206))
        assertEquals(1, account.has(Items.SPADE))
        assertEquals(4, quest.stage(account.player))
        assertEquals(Progress.REPORT, quest.progress(account.player))
    }

    @Test
    fun `Eluned and Islwyn have words at every point`() {
        for (progress in Progress.values()) {
            val account = Account(progress.step, progress.name)
            assertEquals(progress != Progress.MEET_ELUNED, quest.extraDialogue(account.player, progress.step, Npcs.ELUNED_2376) != null, "Eluned, $progress")
            assertEquals(progress != Progress.REPORT, quest.extraDialogue(account.player, progress.step, Npcs.ISLWYN) != null, "Islwyn, $progress")
            assertNotNull(quest.helperStep(account.player, progress.step), "helper, $progress")
            quest.getObjective(account.player, progress.step)
        }
    }

    @Test
    fun `runes stay outside the tomb and food may come in`() {
        assertTrue(WaterfallDungeon.carriesWar(Account(2).add(Items.FIRE_RUNE).player))
        assertFalse(WaterfallDungeon.carriesWar(Account(2).add(Items.SHARK, Items.GLARIALS_PEBBLE).player))
    }

    @Test
    fun `a crate gives its key once`() {
        val account = Account(2)
        repeat(2) { WaterfallDungeon.searchCrate(account.player, Items.A_KEY, "found") }
        assertEquals(1, account.has(Items.A_KEY))
    }
}
