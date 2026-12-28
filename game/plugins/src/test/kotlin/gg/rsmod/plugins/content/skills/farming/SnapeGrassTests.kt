package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.Seed
import gg.rsmod.plugins.content.skills.farming.data.SeedType
import gg.rsmod.plugins.content.skills.farming.logic.PatchState
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AUDIT-KEUZES-2612/5 (owner 28-12): snape grass in every allotment (cache steps OsrsLocImportTool snape-grass, SnapeGrassPatchTool). */
class SnapeGrassTests {
    private val seed = Seed.SnapeGrass
    private val allotments = Patch.values().filter { SeedType.Allotment in it.seedTypes }

    @Test
    fun `every allotment shows the snape grass of its state`() {
        val player = BacklogBundleWorld.player()
        val defs = player.world.definitions
        Patch.initialize(player.world)
        assertEquals(10, allotments.size)
        for (patch in allotments) {
            val forms = defs.get(ObjectDef::class.java, patch.id).transforms!!
            fun form(value: Int) = defs.get(ObjectDef::class.java, forms[value])
            fun shows(value: Int, name: String, option: String?) {
                assertEquals(name, form(value).name, "${patch.name} $value")
                if (option != null) assertTrue(form(value).options.any { it == option }, "${patch.name} $value ${form(value).options.toList()}")
            }
            seed.growableVarbits.forEachIndexed { i, it -> shows(it, if (i == 0) "Snape grass seedling" else "Snape grass plant", null) }
            seed.wateredVarbits!!.forEachIndexed { i, it -> shows(it, if (i == 0) "Snape grass seedling" else "Snape grass plant", null) }
            seed.diseasedVarbits.drop(1).forEach { shows(it, "Diseased Snape grass", "Cure") }
            seed.diedVarbits.drop(1).forEach { shows(it, "Dead Snape grass", "Clear") }
            (138..140).forEach { shows(it, "Snape grass plant", "Harvest") }
        }
    }

    @Test
    fun `it grows, falls ill, is cured, dies and is harvested`() {
        val player = BacklogBundleWorld.player()
        Patch.initialize(player.world)
        val state = PatchState(Patch.CatherbyAllotmentNorth, player)
        state.clear()
        state.plantSeed(seed)
        repeat(7) { stage ->
            assertEquals(seed, state.seed, "stage $stage")
            assertEquals(stage, state.growthStage)
            assertFalse(state.isDiseased || state.isDead || state.isPlantFullyGrown, "stage $stage")
            state.water()
            assertEquals(seed, state.seed, "watered $stage")
            assertEquals(stage, state.growthStage)
            if (stage > 0) {
                state.disease()
                assertTrue(state.seed == seed && state.isDiseased && !state.isDead && state.growthStage == stage, "diseased $stage: $state")
                assertTrue(seed.isDead(seed.diedVarbits[stage]) && !seed.isDiseased(seed.diedVarbits[stage]) && seed.growthStage(seed.diedVarbits[stage]) == stage, "dead $stage")
                state.cure()
            }
            state.growSeed()
        }
        assertTrue(state.isPlantFullyGrown && state.seed == seed && !state.isDiseased && !state.isDead)
        assertEquals(3, state.livesLeft)
        state.clear()
        state.plantSeed(seed)
        state.growSeed()
        state.disease()
        state.die()
        assertTrue(state.isDead && state.seed == seed && !state.isDiseased)
    }

    @Test
    fun `no value belongs to two allotment crops`() {
        val crops = Seed.values().filter { it.seedType == SeedType.Allotment }
        for (value in 6..255) {
            val owners = crops.filter { it.isPlanted(Patch.CatherbyAllotmentNorth, value) }
            assertTrue(owners.size <= 1, "$value: $owners")
        }
    }

    @Test
    fun `the numbers of the OSRS Wiki`() {
        assertEquals(listOf(61, 82.0, 82.0), listOf(seed.plant.level, seed.plant.plantXp, seed.harvest.harvestXp))
        assertEquals(Items.SNAPE_GRASS, seed.produce.id)
        assertEquals(Items.JANGERBERRIES to 5, seed.growth.protectionPayment!!.let { it.id to it.amount })
        assertEquals(seed, Seed.fromId(25380))
    }

    @Test
    fun `the store sells all eight halos for the same price`() {
        val halos = listOf(Items.GUTHIX_HALO, Items.SARADOMIN_HALO, Items.ZAMORAK_HALO, 23858, 23859, 23860, 23861, 23862)
        for (halo in halos) {
            val entry = StoreCatalogue.ENTRIES.single { it.purchaseItem == halo }
            assertEquals(2_500, entry.price, "$halo")
            assertEquals(StoreCatalogue.Shop.LOYALTY, entry.shop, "$halo")
        }
    }
}
