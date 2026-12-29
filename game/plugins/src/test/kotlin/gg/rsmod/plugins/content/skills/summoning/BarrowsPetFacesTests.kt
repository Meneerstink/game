package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.NpcChatheadFit
import gg.rsmod.plugins.api.ext.chatheadAnimation
import gg.rsmod.plugins.content.skills.summoning.BarrowsPets.Brother
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** BARROWS-HOOFD-2612: the Lil' brothers' heads talk on the 667 head rig, each in his own way, in the chat and in Follower Details. */
class BarrowsPetFacesTests {
    companion object {
        @BeforeClass
        @JvmStatic
        fun load() {
            assertTrue(Pets.load(PetsTests.TABLE, PetsTests.TIERS, PetsTests.TABLE.resolveSibling("pets_667.tsv")) > 0, "data/cfg/pets/pets.tsv is missing")
            Pets.installUpgrades(Pets.parseUpgrades(PetsTests.TABLE.resolveSibling("pet_upgrades.tsv").readLines()))
        }
    }

    private val world = mockk<gg.rsmod.game.model.World>(relaxed = true).also { every { it.definitions } returns SummoningTestCache.definitions }

    private fun npcs(brother: Brother): List<Int> {
        val npc = assertNotNull(brother.variant, brother.petName).npc
        return listOf(npc, assertNotNull(Pets.upgradedNpc(npc)))
    }

    @Test
    fun `every pose exists and is a pose of the 667 head rig`() {
        for (brother in Brother.values()) {
            for (pose in BarrowsPetFaces.all(brother)) {
                assertTrue(pose in 9740..9860, "${brother.petName}: $pose")
                assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, pose), "${brother.petName}: $pose")
            }
        }
    }

    @Test
    fun `every brother has his own way of talking, the same in the chat and in Follower Details`() {
        assertEquals(6, Brother.values().map { BarrowsPetFaces.calm(it) }.toSet().size)
        for (brother in Brother.values()) {
            for (npc in npcs(brother)) {
                assertEquals(BarrowsPetFaces.calm(brother), PetChatheads.panelAnimation(npc), brother.petName)
                assertEquals(BarrowsPetFaces.calm(brother), FacialExpression.CALM_TALK.chatheadAnimation(world, npc), brother.petName)
            }
        }
    }

    @Test
    fun `every other look in his conversations is not his plain one`() {
        for (brother in Brother.values()) {
            val script = BarrowsPetTalk.SCRIPTS.getValue(brother)
            val lines = script.chats.flatten() + script.hurt + script.barrows + script.wearing + script.weapon + script.stranger
            for (line in lines.filter { it.pet && it.face != FacialExpression.CALM_TALK }) {
                val pose = BarrowsPetFaces.animation(brother, line.face)
                if (brother == Brother.TORAG || line.face != FacialExpression.HAPPY) {
                    assertNotEquals(BarrowsPetFaces.calm(brother), pose, "${brother.petName}: '${line.text}'")
                }
            }
        }
    }

    @Test
    fun `every brother's head is measured, so that it fits the chat and Follower Details`() {
        for (brother in Brother.values()) {
            for (npc in npcs(brother)) {
                for (surface in listOf(NpcChatheadFit.DIALOGUE, NpcChatheadFit.PANEL)) {
                    val extents = assertNotNull(NpcChatheadFit.extents(surface, npc), "${brother.petName} ${surface.name}")
                    val fit = NpcChatheadFit.fit(surface, extents)
                    val scale = surface.zoom.toDouble() / fit.zoom
                    val x = fit.x + surface.boxWidth / 2
                    val y = fit.y + surface.boxHeight / 2
                    assertTrue(y - extents.up * scale >= surface.frameY1, "${brother.petName} ${surface.name}: over the top")
                    assertTrue(y + extents.down * scale <= surface.frameY2, "${brother.petName} ${surface.name}: under the bottom")
                    assertTrue(x - extents.left * scale >= surface.frameX1, "${brother.petName} ${surface.name}: over the left")
                    assertTrue(x + extents.right * scale <= surface.frameX2, "${brother.petName} ${surface.name}: over the right")
                }
            }
        }
    }

    /** PETHD-2912: a dog's and a bird's head deform on the poses of a man's: they talk with those of the creatures. */
    @Test
    fun `the pets with a creature's head talk as creatures`() {
        for (pet in listOf(UniquePet.SCRAP, UniquePet.HOLY_PECKER, UniquePet.HOT_WING, UniquePet.TWEET)) {
            assertTrue(BarrowsPetFaces.all(pet).all { it in 8373..8374 }, "${pet.petName}: ${BarrowsPetFaces.all(pet)}")
            assertEquals(8373, PetChatheads.panelAnimation(assertNotNull(pet.variant, pet.petName).npc), pet.petName)
        }
    }
}
