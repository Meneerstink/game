package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.Seed
import gg.rsmod.plugins.content.skills.farming.logic.PatchState
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Night run 26-12: the belladonna, cactus, mushroom and Troll Stronghold herb patch stood in the world without any code. */
class SpecialPatchTests {
    private val places =
        mapOf(
            Patch.DraynorBelladonna to Tile(3086, 3354),
            Patch.AlKharidCactus to Tile(3315, 3202),
            Patch.CanifisMushroom to Tile(3451, 3472),
            Patch.TrollStrongholdHerb to Tile(2812, 3680),
        )

    @Test
    fun `each patch lies in the world and grows through the stages of its own object`() {
        val player = BacklogBundleWorld.player()
        val defs = player.world.definitions
        Patch.initialize(player.world)
        mapOf(Patch.DraynorBelladonna to Seed.Belladonna, Patch.AlKharidCactus to Seed.Cactus, Patch.CanifisMushroom to Seed.Mushroom, Patch.TrollStrongholdHerb to Seed.Guam)
            .forEach { (patch, seed) ->
                assertEquals(patch.id, player.world.getObject(places.getValue(patch), ObjectType.INTERACTABLE)?.id, patch.name)
                val forms = defs.get(ObjectDef::class.java, patch.id).transforms!!
                val form = { varbit: Int -> defs.get(ObjectDef::class.java, forms[varbit]) }
                val state = PatchState(patch, player)
                state.clear()
                state.plantSeed(seed)
                repeat(seed.growth.growthStages) { stage ->
                    assertEquals(stage, state.growthStage, "$seed stage")
                    assertFalse(state.isDiseased || state.isDead || state.isPlantFullyGrown, "$seed stage $stage")
                    if (stage > 0) {
                        state.disease()
                        assertTrue(state.isDiseased && !state.isDead, "$seed diseased in stage $stage")
                        assertEquals(stage, state.growthStage, "$seed diseased stage")
                        assertTrue(form(seed.diseasedVarbits[stage]).name.startsWith("Diseased"), "$seed ${form(seed.diseasedVarbits[stage]).name}")
                        assertTrue(form(seed.diedVarbits[stage]).options.any { it.equals("Clear", ignoreCase = true) }, "$seed dead stage $stage")
                        assertTrue(seed.isDead(seed.diedVarbits[stage]) && !seed.isDiseased(seed.diedVarbits[stage]), "$seed dead in stage $stage")
                        state.cure()
                    }
                    state.growSeed()
                }
                assertTrue(state.isPlantFullyGrown && !state.isDiseased && !state.isDead, "$seed grown")
                seed.harvest.healthCheckVarbit?.let { check ->
                    assertTrue(form(check).options.any { it.equals("Check-health", ignoreCase = true) }, "$seed check-health")
                    state.checkHealth()
                }
                val full = form(seed.harvest.fullLivesHarvestableVarbit)
                assertTrue(full.options.any { it.equals(seed.harvest.harvestOption, ignoreCase = true) }, "$seed ${full.options.toList()}")
                assertEquals(seed.plant.baseLives, state.livesLeft, "$seed lives")
            }
    }

    @Test
    fun `a calquat full of fruit is not diseased and one that falls ill last is not dead`() {
        assertFalse(Seed.Calquat.isDiseased(18))
        assertTrue(Seed.Calquat.isDiseased(25))
        assertFalse(Seed.Calquat.isDead(25))
        assertTrue(Seed.Calquat.isDead(26))
    }
}
