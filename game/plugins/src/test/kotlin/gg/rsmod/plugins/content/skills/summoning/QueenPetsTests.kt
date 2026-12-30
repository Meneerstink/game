package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** QUEENS-2712 (owner 2026-12-27): the Hopeless creature, the Fear reaper and the two Queens - their shapes, lives and little ones. */
class QueenPetsTests {
    companion object {
        private val DIR = Paths.get("..", "..", "data", "cfg", "pets").toFile()
        private val FOUR = listOf(UniquePet.HOPELESS_CREATURE, UniquePet.FEAR_REAPER, UniquePet.SPOOKY_QUEEN, UniquePet.GHOST_QUEEN)

        @BeforeClass
        @JvmStatic
        fun load() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv"))
        }

        @AfterClass
        @JvmStatic
        fun reset() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File("does-not-exist"))
        }
    }

    private fun def(npc: Int) = SummoningTestCache.definitions.get(NpcDef::class.java, npc)

    @Test
    fun `every shape is in the cache, those of a pet keep his name and options`() {
        for ((shape, pet) in listOf("hopeless_second" to FOUR[0], "hopeless_third" to FOUR[0], "ghost_faded" to FOUR[3])) {
            val npc = pet.variant!!.npc
            for ((id, own) in listOf(PetShapes.form(shape) to npc, PetShapes.form("${shape}_upgraded") to Pets.upgradedNpc(npc)!!)) {
                val other = def(assertNotNull(id, shape))
                assertEquals(def(own).name, other.name, shape)
                assertEquals(def(own).options.toList(), other.options.toList(), "$shape keeps Talk-to, Attack and Pick-up")
                assertEquals(1, other.size, shape)
            }
        }
        val widths = listOf(FOUR[0].variant!!.npc, PetShapes.form("hopeless_second")!!, PetShapes.form("hopeless_third")!!).map { def(it).width }
        assertEquals(widths.sortedDescending().distinct(), widths, "smaller after every death")
    }

    @Test
    fun `the little ones and the skeletons can't be clicked`() {
        for (key in PetCompanions.Kind.values().map { it.form } + "skeleton") {
            val npc = def(assertNotNull(PetShapes.form(key), key))
            assertTrue(npc.options.all { it.isNullOrBlank() || it == "Examine" }, "$key: ${npc.options.toList()}")
            assertEquals(1, npc.size, key)
        }
    }

    @Test
    fun `their own movements are in the cache`() {
        for (key in listOf("hopeless_rise", "skeleton_rise", "spooky_queen_rise", "ghost_queen_rise", "queen_fall")) {
            assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, assertNotNull(PetShapes.motion(key), key)), key)
        }
        assertEquals(PetShapes.motion("queen_fall"), UniquePet.SPOOKY_QUEEN.deathAnimation, "she falls to the ground, not in the air")
        assertEquals(PetShapes.motion("ghost_queen_rise"), UniquePet.GHOST_QUEEN.riseAnimation)
    }

    @Test
    fun `three lives, one for every hundred hitpoints`() {
        assertEquals(listOf(1, 1, 2, 2, 3, 3), listOf(300, 201, 200, 101, 100, 1).map { PetShapes.lifeOf(it, 300) })
    }

    private var cycle = 100

    private fun pet(hitpoints: () -> Int): Npc {
        val world = mockk<World>(relaxed = true)
        every { world.currentCycle } answers { cycle }
        return mockk<Npc>(relaxed = true).also {
            every { it.world } returns world
            every { it.id } returns UniquePet.HOPELESS_CREATURE.variant!!.npc
            every { it.attr } returns AttributeMap()
            every { it.getMaximumLifepoints() } returns 300
            every { it.getCurrentLifepoints() } answers { hitpoints() }
        }
    }

    @Test
    fun `he dies twice, lies still for a moment, and a meal lets him grow back`() {
        var hitpoints = 300
        val pet = pet { hitpoints }
        assertFalse(PetShapes.life(pet), "he comes out alive")
        hitpoints = 190
        assertTrue(PetShapes.life(pet), "his first death")
        assertTrue(PetShapes.isDown(pet), "he does not hit while he lies there")
        assertFalse(PetShapes.life(pet), "said once")
        cycle += PetShapes.DOWN_TICKS
        assertFalse(PetShapes.isDown(pet))
        hitpoints = 205
        assertFalse(PetShapes.life(pet), "he ate")
        verify(atLeast = 1) { pet.setTransmogId(UniquePet.HOPELESS_CREATURE.variant!!.npc) }
        hitpoints = 90
        assertTrue(PetShapes.life(pet), "his second death")
    }

    @Test
    fun `the Ghost Queen can't be hurt while she is gone, and comes back`() {
        val pet = pet { 300 }
        assertFalse(PetShapes.isFaded(pet))
        PetShapes.fade(pet)
        assertTrue(PetShapes.isFaded(pet))
        cycle += PetShapes.FADE_TICKS
        assertFalse(PetShapes.isFaded(pet))
    }

    @Test
    fun `their specials add three at most, against a player too`() {
        val pet = pet { 300 }
        for (four in FOUR) for (target in listOf(mockk<Npc>(relaxed = true), mockk<Player>(relaxed = true))) {
            val skeletons = if (four.special == FightingPet.Special.RAISE) PetCompanions.SKELETONS else 0
            val extra = BarrowsPets.maxHit(pet, four, target, special = true) + skeletons - BarrowsPets.maxHit(pet, four, target, special = false)
            assertTrue(extra in 0..3, "${four.petName}: +$extra")
        }
    }

    /** PETWENS-2912 (owner: "despawnen veel te snel", "niet goed mee te lopen"): they walk along with their enemy and fight on for a while. */
    @Test
    fun `the skeletons stay beside their enemy and do not fall apart after one swing`() {
        val place = gg.rsmod.game.model.Tile(3200, 3200)
        assertEquals(null, PetCompanions.pace(place, place))
        assertEquals(gg.rsmod.game.model.MovementQueue.StepType.FORCED_WALK, PetCompanions.pace(place.transform(1, 1), place))
        assertEquals(gg.rsmod.game.model.MovementQueue.StepType.FORCED_RUN, PetCompanions.pace(place.transform(-3, 0), place), "he runs: so do they")
        assertTrue(PetCompanions.SKELETON_SWINGS * PetCompanions.SKELETON_SPEED >= 15, "nine seconds at least")
        assertTrue(PetCompanions.SKELETON_SWINGS >= PetCompanions.SKELETONS, "each has a round in which it can hurt")
    }

    /** SPELER-20261230-7 ("zo chases ze hun enemy niet zo goed"): each had a side of its own and ran round him, or stood still beside him. */
    @Test
    fun `each skeleton goes to the side of its enemy it is nearest to`() {
        val enemy = gg.rsmod.game.model.Tile(3200, 3200)
        val free = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, -1 to -1, 1 to 1, -1 to 1, 1 to -1).map { (x, z) -> enemy.transform(x, z) }
        // He walked east: all three are behind him, none has to go to the far side.
        val behind = listOf(enemy.transform(-2, 0), enemy.transform(-2, 1), enemy.transform(-2, -1))
        val sides = PetCompanions.sides(behind, free)
        assertEquals(listOf(enemy.transform(-1, 0), enemy.transform(-1, 1), enemy.transform(-1, -1)), sides)
        assertEquals(free.take(3), PetCompanions.sides(free.take(3), free), "who is beside him stays there")
        assertEquals(listOf(free[0], free[0], free[0]), PetCompanions.sides(behind, free.take(1)), "one way to reach him")
        assertEquals(behind, PetCompanions.sides(behind, emptyList()), "no way to reach him")
        assertTrue(PetCompanions.SKELETON_STAYS >= PetCompanions.SKELETON_SWINGS * PetCompanions.SKELETON_SPEED + PetCompanions.SKELETONS)
    }

    @Test
    fun `the skeletons leave when their pet teleported away with its owner`() {
        val enemy = gg.rsmod.game.model.Tile(3303, 3140, 1)
        assertTrue(PetCompanions.stillThere(enemy.transform(UniquePet.values().maxOf { it.range }, 0), enemy))
        assertTrue(!PetCompanions.stillThere(gg.rsmod.game.model.Tile(3222, 3222, 1), enemy), "another place")
        assertTrue(!PetCompanions.stillThere(gg.rsmod.game.model.Tile(3303, 3140, 0), enemy), "another floor")
    }
}
