package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.skills.farming.data.CompostBin
import gg.rsmod.plugins.content.skills.farming.data.FlowerProtection
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.Seed
import gg.rsmod.plugins.content.skills.farming.data.npcs.Farmer
import gg.rsmod.plugins.content.skills.farming.logic.PatchState
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** OSRS-GEBIED-WERKING-2412: the patches of Hosidius grow like the 667 ones (cache step HosidiusFarmingPatchTool). */
class HosidiusPatchTests {
    private val patches = Patch.values().filter { it.name.startsWith("Hosidius") }

    @Test
    fun `each patch has its own varbit and the growth stages of its kind`() {
        val world = BacklogBundleWorld.player().world
        Patch.initialize(world)
        CompostBin.initialize(world)
        assertEquals(4, patches.size)
        val varbits = patches.map { it.varbit } + CompostBin.Hosidius.varbit
        assertTrue(varbits.all { it > 0 }, "run HosidiusFarmingPatchTool first: $varbits")
        val all = Patch.values().map { it.varbit } + CompostBin.values().map { it.varbit }
        assertEquals(all.size, all.toSet().size)
        fun stages(id: Int) = world.definitions.get(ObjectDef::class.java, id).transforms!!.toList()
        assertEquals(stages(Objs.ALLOTMENT_8552), stages(Patch.HosidiusAllotmentNorth.id))
        assertEquals(stages(Objs.HERB_PATCH_8151), stages(Patch.HosidiusHerb.id))
        assertEquals(stages(Objs.FLOWER_PATCH_7848), stages(Patch.HosidiusFlower.id))
        for (patch in patches) for (base in listOf(200_000, 300_000, 400_000)) {
            assertEquals(100_000 + patch.id, world.definitions.get(VarbitDef::class.java, base + patch.id).varp)
        }
    }

    @Test
    fun `the patches lie in Hosidius and can be raked, planted and protected`() {
        val player = BacklogBundleWorld.player()
        Patch.initialize(player.world)
        val tiles = mapOf(Patch.HosidiusFlower to Tile(1734, 3554), Patch.HosidiusHerb to Tile(1738, 3550), Patch.HosidiusAllotmentNorth to Tile(1733, 3559), Patch.HosidiusAllotmentSouth to Tile(1730, 3551))
        for ((patch, tile) in tiles) assertEquals(patch.id, player.world.getObject(tile, ObjectType.INTERACTABLE)?.id, patch.name)

        val state = PatchState(Patch.HosidiusAllotmentNorth, player)
        assertTrue(state.isWeedy)
        repeat(3) { state.removeWeed() }
        assertTrue(state.isEmpty)
        state.plantSeed(Seed.Potato)
        assertEquals(Seed.Potato, state.seed)
        assertFalse(PatchState(Patch.HosidiusAllotmentSouth, player).isEmpty, "the other allotment keeps its weeds")
        state.protect()
        assertTrue(state.isProtectedThroughPayment)
        assertEquals(Patch.HosidiusFlower, FlowerProtection.allotmentLinks[Patch.HosidiusAllotmentNorth])
        assertEquals(listOf(Patch.HosidiusAllotmentNorth, Patch.HosidiusAllotmentSouth), Farmer.Marisi.protectionOptions.map { it.patch })
    }
}
