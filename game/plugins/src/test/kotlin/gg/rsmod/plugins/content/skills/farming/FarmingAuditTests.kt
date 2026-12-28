package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.farmingManager
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.content.skills.farming.constants.CompostState
import gg.rsmod.plugins.content.skills.farming.data.CompostBin
import gg.rsmod.plugins.content.skills.farming.data.CompostBinState
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.Seed
import gg.rsmod.plugins.content.skills.farming.logic.PatchState
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Audit 25-12: farming next to the OSRS Wiki. */
class FarmingAuditTests {
    private fun player() =
        BacklogBundleWorld.player().also {
            Patch.initialize(it.world)
            CompostBin.initialize(it.world)
        }

    private fun planted(seed: Seed, patch: Patch) =
        PatchState(patch, player()).also { state ->
            repeat(3) { state.removeWeed() }
            state.plantSeed(seed)
        }

    /** 28-12: the oak had five stages, so the tree that was ready stayed "growing" for one more round and could still fall ill. */
    @Test
    fun `a crop that is ready does not grow on`() {
        for (seed in Seed.values()) {
            val ready = listOfNotNull(seed.harvest.healthCheckVarbit, seed.harvest.fullLivesHarvestableVarbit)
            assertTrue(seed.growableVarbits.none { it in ready }, "$seed ${seed.growableVarbits} $ready")
        }
        assertEquals(4, Seed.Oak.growth.growthStages)
    }

    @Test
    fun `gardeners ask the OSRS payment for sweetcorn, strawberries and watermelons`() {
        fun pay(seed: Seed): Pair<Int, Int> = seed.growth.protectionPayment!!.let { item: Item -> item.id to item.amount }
        assertEquals(Items.JUTE_FIBRE to 10, pay(Seed.Sweetcorn))
        assertEquals(Items.APPLES_5 to 1, pay(Seed.Strawberry))
        assertEquals(Items.CURRY_LEAF to 10, pay(Seed.Watermelon))
    }

    @Test
    fun `a watered crop is another object of the same crop`() {
        val world = player().world
        for (seed in Seed.values().filter { it.growth.waterVarbit != null && it != Seed.Scarecrow }) {
            val patch = Patch.values().first { seed.seedType in it.seedTypes }
            val stages = world.definitions.get(ObjectDef::class.java, patch.id).transforms!!
            seed.growableVarbits.zip(seed.wateredVarbits!!).forEach { (dry, wet) ->
                assertNotEquals(stages[dry], stages[wet], "$seed $dry")
                fun name(id: Int) = world.definitions.get(ObjectDef::class.java, id).name
                assertEquals(name(stages[dry]), name(stages[wet]), "$seed $dry -> $wet")
            }
        }
    }

    @Test
    fun `watering shows, lasts one growth step and is not lost to a disease`() {
        val state = planted(Seed.Potato, Patch.FaladorAllotmentNorth)
        assertFalse(state.isWatered)
        state.water()
        assertTrue(state.isWatered)
        assertEquals(Seed.Potato, state.seed)
        state.growSeed()
        assertFalse(state.isWatered)
        assertEquals(1, state.growthStage)
        state.water()
        state.disease()
        assertTrue(state.isDiseased)
        assertEquals(1, state.growthStage)
    }

    @Test
    fun `compost after planting gives the same harvest lives as before planting`() {
        val before = PatchState(Patch.FaladorAllotmentNorth, player())
        repeat(3) { before.removeWeed() }
        before.compost(CompostState.Compost)
        before.plantSeed(Seed.Potato)
        val after = planted(Seed.Potato, Patch.FaladorAllotmentNorth)
        LunarFarming.fertilise(after, CompostState.Compost)
        assertEquals(before.livesLeft, after.livesLeft)
        assertEquals(CompostState.Compost, after.compostState)
    }

    @Test
    fun `a rotting compost bin and fruit that grows back still need the farming ticks`() {
        val player = player()
        val manager = player.farmingManager()
        // Every patch full of weeds: nothing left to do.
        assertTrue(manager.everythingAtRest())
        player.setVarbit(CompostBin.values().first { it.usable }.varbit, CompostBinState.ClosedFermentingCompost.varbits.first)
        assertFalse(manager.everythingAtRest(), "rotting bin")
        player.setVarbit(CompostBin.values().first { it.usable }.varbit, CompostBinState.ClosedReadyCompost.varbits.first)
        assertTrue(manager.everythingAtRest())
        val patch = Patch.CatherbyFruitTree
        player.setVarbit(patch.varbit, Seed.Apple.harvest.fullLivesHarvestableVarbit - 2)
        assertFalse(manager.everythingAtRest(), "two apples still to grow")
        player.setVarbit(patch.varbit, Seed.Apple.harvest.fullLivesHarvestableVarbit)
        assertTrue(manager.everythingAtRest())
    }
}
