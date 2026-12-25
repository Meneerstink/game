package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.NpcSkills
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** BARROWS-PETS-2512 (owner 2026-12-25): the six Lil' brothers fight monsters, max 12, with their own set effect and step sound. */
class BarrowsPetsTests {
    companion object {
        private val DIR = Paths.get("..", "..", "data", "cfg", "pets").toFile()

        @BeforeClass
        @JvmStatic
        fun load() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File(DIR, "pets_667.tsv"))
            Pets.installUpgrades(Pets.parseUpgrades(File(DIR, "pet_upgrades.tsv").readLines()))
        }

        @AfterClass
        @JvmStatic
        fun reset() {
            Pets.load(File(DIR, "pets.tsv"), File(DIR, "pet_tiers.tsv"), File("does-not-exist"))
        }
    }

    private fun npc(world: World): Npc = mockk<Npc>(relaxed = true).also { every { it.world } returns world }

    @Test
    fun `all six fight, their carrying copies and every other pet do not`() {
        for (brother in BarrowsPets.Brother.values()) {
            val variant = assertNotNull(brother.variant, "${brother.petName} is not in pets_667.tsv")
            assertEquals(brother, BarrowsPets.fighter(variant.npc))
            assertFalse(BarrowsPets.canFight(assertNotNull(Pets.upgradedNpc(variant.npc))), "${brother.petName} fights while it carries")
            assertTrue(assertNotNull(BarrowsPets.combatLevel(variant.npc)) > 1)
            for (anim in listOf(brother.attackAnimation, brother.blockAnimation)) {
                assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, anim), "${brother.petName}: animation $anim")
            }
        }
        val fighters = BarrowsPets.Brother.values().map { it.variant!!.npc }.toSet()
        Pets.variants.filter { it.npc !in fighters }.forEach { assertFalse(BarrowsPets.canFight(it.npc), it.name) }
    }

    @Test
    fun `every brother has a step sound, the goblin and the sheep stay silent`() {
        BarrowsPets.Brother.values().forEach { assertEquals(it.stepSound, PetVoices.stepSound(it.variant!!)) }
        for (name in listOf("Pet goblin", "Pet sheep")) assertNull(PetVoices.stepSound(Pets.variants.first { it.name == name }), name)
    }

    @Test
    fun `Dharok hits higher as he weakens, nobody hits above 12`() {
        assertEquals(0, BarrowsPets.dharokMinHit(60, 60))
        assertEquals(3, BarrowsPets.dharokMinHit(30, 60))
        assertEquals(6, BarrowsPets.dharokMinHit(1, 60))
        val world = mockk<World>(relaxed = true)
        val asked = mutableListOf<IntRange>()
        every { world.random(capture(asked)) } answers { asked.last().last }
        val pet = npc(world)
        every { pet.getMaximumLifepoints() } returns 60
        every { pet.getCurrentLifepoints() } returns 1
        BarrowsPets.Brother.values().forEach { assertEquals(BarrowsPets.MAX_HIT, BarrowsPets.roll(pet, it), it.petName) }
        assertEquals(listOf(6), asked.map { it.first }.filter { it > 0 }, "only Dharok's lowest hit rises")
    }

    @Test
    fun `only monsters - never a player, a player's follower or another player's private npc`() {
        val owner = mockk<Player>(relaxed = true)
        val other = mockk<Player>(relaxed = true)
        fun target(of: Player?, public: Boolean = false) =
            mockk<Npc>(relaxed = true).also { every { it.owner } returns of; every { it.publicOwner } returns public }
        assertTrue(BarrowsPets.isMonster(owner, target(null)))
        assertTrue(BarrowsPets.isMonster(owner, target(owner)))
        assertFalse(BarrowsPets.isMonster(owner, target(owner, public = true)), "his own follower")
        assertFalse(BarrowsPets.isMonster(owner, target(other, public = true)))
        assertFalse(BarrowsPets.isMonster(owner, target(other)))
        assertFalse(BarrowsPets.isMonster(owner, other))
    }

    @Test
    fun `Guthan heals up to his maximum, a drain never stacks`() {
        val world = mockk<World>(relaxed = true)
        every { world.random(any<Int>()) } returns 0 // every set effect triggers
        val pet = npc(world)
        every { pet.getMaximumLifepoints() } returns 60
        every { pet.getCurrentLifepoints() } returns 55
        val target = npc(world)
        val stats = Npc.Stats(8)
        every { target.stats } returns stats
        stats.setMaxLevel(NpcSkills.STRENGTH, 50)
        stats.setCurrentLevel(NpcSkills.STRENGTH, 50)

        every { pet.attr } returns AttributeMap()
        val owner = mockk<Player>(relaxed = true)
        every { owner.world } returns world

        BarrowsPets.applyEffect(owner, pet, target, BarrowsPets.Brother.GUTHAN, 12)
        verify { pet.setCurrentLifepoints(60) }
        verify { pet.graphic(BarrowsPets.GUTHAN_GRAPHIC) }
        repeat(3) { BarrowsPets.applyEffect(owner, pet, target, BarrowsPets.Brother.AHRIM, 5) }
        assertEquals(45, stats.getCurrentLevel(NpcSkills.STRENGTH))
        verify(exactly = 1) { target.graphic(BarrowsPets.AHRIM_GRAPHIC, any()) }
        BarrowsPets.applyEffect(owner, pet, target, BarrowsPets.Brother.VERAC, 5)
        assertEquals(45, stats.getCurrentLevel(NpcSkills.STRENGTH))
    }

    @Test
    fun `six brothers, six characters - nobody shares a line or a voice`() {
        assertEquals(BarrowsPets.Brother.values().toSet(), BarrowsPetTalk.SCRIPTS.keys)
        assertEquals(6, BarrowsPets.Brother.values().map { PetVoices.speciesVoice(it.variant!!) }.filterNotNull().toSet().size, "a voice each")
        val spoken = BarrowsPetTalk.SCRIPTS.values.flatMap { s -> (s.chats.flatten() + s.hurt + s.barrows + s.wearing + s.stranger + s.weapon).filter { it.pet }.map { it.text } }
        assertEquals(spoken.size, spoken.toSet().size, "a pet line is used twice")
        for ((brother, script) in BarrowsPetTalk.SCRIPTS) {
            assertTrue(script.chats.size >= 6 && script.chats.all { chat -> chat.any { it.pet } }, "$brother")
            for (moment in BarrowsPetTalk.Moment.values()) {
                val lines = BarrowsPetTalk.linesOf(brother, moment)
                assertTrue(lines.isNotEmpty() && lines.all { it.length in 2..40 }, "$brother $moment: $lines")
            }
        }
    }

    @Test
    fun `picking a wounded pet up and dropping it does not heal it, a minute's rest does`() {
        assertEquals(10, BarrowsPets.rested(10, 0))
        assertEquals(40, BarrowsPets.rested(10, BarrowsPets.REST_CYCLES / 2))
        assertEquals(60, BarrowsPets.rested(10, BarrowsPets.REST_CYCLES))
        assertEquals(60, BarrowsPets.rested(60, 5000))

        val world = mockk<World>(relaxed = true)
        var cycle = 1000
        every { world.currentCycle } answers { cycle }
        val owner = mockk<Player>(relaxed = true)
        every { owner.world } returns world
        every { owner.attr } returns AttributeMap()
        val pet = npc(world)
        every { pet.id } returns BarrowsPets.Brother.TORAG.variant!!.npc
        every { pet.isDead() } returns false
        every { pet.getCurrentLifepoints() } returns 10
        every { pet.getMaximumLifepoints() } returns 60
        BarrowsPets.onStow(owner, pet)
        cycle += 5
        BarrowsPets.onOut(owner, pet)
        verify(exactly = 1) { pet.setCurrentLifepoints(13) }
    }

    @Test
    fun `he does not shout all day`() {
        val world = mockk<World>(relaxed = true)
        var cycle = 1000
        every { world.currentCycle } answers { cycle }
        every { world.random(any<IntRange>()) } returns 0
        val pet = npc(world)
        every { pet.attr } returns AttributeMap()
        assertTrue(BarrowsPetTalk.shout(pet, BarrowsPets.Brother.TORAG, BarrowsPetTalk.Moment.FIGHTS))
        assertFalse(BarrowsPetTalk.shout(pet, BarrowsPets.Brother.TORAG, BarrowsPetTalk.Moment.WINS))
        cycle += BarrowsPetTalk.SHOUT_COOLDOWN
        assertTrue(BarrowsPetTalk.shout(pet, BarrowsPets.Brother.TORAG, BarrowsPetTalk.Moment.WINS))
    }
}
