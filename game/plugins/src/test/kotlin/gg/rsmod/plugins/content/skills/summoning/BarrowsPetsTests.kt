package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.mechanics.pvp.AreaState
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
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

/** BARROWS-PETS-2512 (owner 2026-12-25): the six Lil' brothers fight with their own set effect and step sound; BARROWS-PETS-2 (owner 2026-12-26):
 * players too, their own hitpoints and low hits, a special every three minutes, carrying and fighting at once. */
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
    fun `a battle pet needs its Summoning level, an ordinary pet none`() {
        val player = mockk<Player>(relaxed = true)
        val dharok = assertNotNull(BarrowsPets.Brother.DHAROK.variant)
        val beef = Pets.variantsOf("Beef").first()
        every { player.skills.getMaxLevel(Skills.SUMMONING) } returns 49
        assertEquals(50, Pets.levelMissing(player, dharok))
        assertEquals(null, Pets.levelMissing(player, beef))
        every { player.skills.getMaxLevel(Skills.SUMMONING) } returns 50
        assertEquals(null, Pets.levelMissing(player, dharok))
    }

    @Test
    fun `all six fight, carrying or not, every other pet does not`() {
        for (brother in BarrowsPets.Brother.values()) {
            val variant = assertNotNull(brother.variant, "${brother.petName} is not in pets_667.tsv")
            assertEquals(brother, BarrowsPets.fighter(variant.npc))
            assertEquals(brother, BarrowsPets.fighter(assertNotNull(Pets.upgradedNpc(variant.npc))), "${brother.petName} carries and fights")
            assertEquals(brother.combatLevel, BarrowsPets.combatLevel(variant.npc), brother.petName)
            for (anim in listOf(brother.attackAnimation, brother.blockAnimation, BarrowsPets.RISE_ANIMATION, BarrowsPets.FALL_ANIMATION)) {
                assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, anim), "${brother.petName}: animation $anim")
            }
        }
        val fighters = (BarrowsPets.Brother.values().toList<FightingPet>() + UniquePet.values()).map { it.variant!!.npc }.toSet()
        Pets.variants.filter { it.npc !in fighters }.forEach { assertFalse(BarrowsPets.canFight(it.npc), it.name) }
    }

    @Test
    fun `every brother has a step sound, the goblin and the sheep stay silent`() {
        BarrowsPets.Brother.values().forEach { assertEquals(it.stepSound, PetVoices.stepSound(it.variant!!)) }
        for (name in listOf("Pet goblin", "Pet sheep")) assertNull(PetVoices.stepSound(Pets.variants.first { it.name == name }), name)
    }

    @Test
    fun `all six in tier 4, 6 and 4 at most and an attack every 6 ticks`() {
        BarrowsPets.Brother.values().forEach { assertEquals(listOf(4, 6, 4), listOf(it.tier, it.maxHit, it.maxHitPlayers), it.petName) }
        assertEquals(List(6) { 6 }, BarrowsPets.Brother.values().map { it.speed })
    }

    @Test
    fun `Dharok hits higher as he weakens, only his special goes past his maximum`() {
        assertEquals(0, BarrowsPets.dharokMinHit(300, 300))
        assertEquals(1, BarrowsPets.dharokMinHit(150, 300))
        assertEquals(2, BarrowsPets.dharokMinHit(1, 300))
        val world = mockk<World>(relaxed = true)
        val asked = mutableListOf<IntRange>()
        every { world.random(capture(asked)) } answers { asked.last().last }
        val pet = npc(world)
        every { pet.getMaximumLifepoints() } returns 300
        every { pet.getCurrentLifepoints() } returns 1
        val monster = mockk<Npc>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        BarrowsPets.Brother.values().forEach { assertEquals(it.maxHit, BarrowsPets.roll(pet, it, monster), it.petName) }
        BarrowsPets.Brother.values().forEach { assertEquals(it.maxHitPlayers, BarrowsPets.roll(pet, it, player), it.petName) }
        assertEquals(listOf(2, 2), asked.map { it.first }.filter { it > 0 }, "only Dharok's lowest hit rises")
        assertEquals(8, BarrowsPets.roll(pet, BarrowsPets.Brother.DHAROK, monster, special = true))
        assertEquals(6, BarrowsPets.roll(pet, BarrowsPets.Brother.DHAROK, player, special = true))
        assertEquals(6, BarrowsPets.roll(pet, BarrowsPets.Brother.VERAC, monster, special = true))
        every { pet.getCurrentLifepoints() } returns 300
        assertEquals(6, BarrowsPets.roll(pet, BarrowsPets.Brother.DHAROK, monster, special = true))
        BarrowsPets.roll(pet, BarrowsPets.Brother.DHAROK, monster)
        assertEquals(1..6, asked.last(), "unhurt his heavy axe still does 1")
    }

    @Test
    fun `the special fills in three minutes, waits for Guthan until there is somebody to heal`() {
        val world = mockk<World>(relaxed = true)
        var cycle = 1000
        every { world.currentCycle } answers { cycle }
        val owner = mockk<Player>(relaxed = true)
        every { owner.world } returns world
        every { owner.attr } returns AttributeMap()
        every { owner.getCurrentLifepoints() } returns 99
        every { owner.getMaximumLifepoints() } returns 99
        val pet = npc(world)
        every { pet.id } returns BarrowsPets.Brother.GUTHAN.variant!!.npc
        every { pet.attr } returns AttributeMap()
        every { pet.getMaximumLifepoints() } returns 600
        every { pet.getCurrentLifepoints() } returns 600
        BarrowsPets.onSpawn(owner, pet)
        verify { pet.setCombatLevel(162) }
        assertEquals(0, BarrowsPets.specialPoints(owner))
        assertFalse(BarrowsPets.specialDue(owner, pet, BarrowsPets.Brother.AHRIM))
        cycle += BarrowsPets.SPECIAL_CYCLES / 2
        assertEquals(30, BarrowsPets.specialPoints(owner))
        io.mockk.mockkObject(Pets)
        try {
            every { Pets.current(owner) } returns pet
            assertEquals(30, Familiar.specialBar(owner), "the blue bar over the Summoning tab follows the pet's special")
            every { Pets.current(owner) } returns null
            assertEquals(Familiar.MAX_SPECIAL_POINTS, Familiar.specialBar(owner), "without a pet the familiar's points")
        } finally {
            io.mockk.unmockkObject(Pets)
        }
        BarrowsPets.onSpawn(owner, pet)
        assertEquals(30, BarrowsPets.specialPoints(owner), "out again is no refill")
        cycle += BarrowsPets.SPECIAL_CYCLES / 2
        assertEquals(60, BarrowsPets.specialPoints(owner))
        assertFalse(BarrowsPets.specialDue(owner, pet, BarrowsPets.Brother.AHRIM), "PETSPEC-2912: it waits for his owner's click")
        owner.attr[BarrowsPets.AUTO_SPECIAL] = true
        assertTrue(BarrowsPets.specialDue(owner, pet, BarrowsPets.Brother.AHRIM))
        assertFalse(BarrowsPets.specialDue(owner, pet, BarrowsPets.Brother.GUTHAN))
        every { owner.getCurrentLifepoints() } returns 80
        assertFalse(BarrowsPets.specialDue(owner, pet, BarrowsPets.Brother.GUTHAN), "2026-12-30: a pet never heals his owner")
        every { pet.getCurrentLifepoints() } returns 590
        assertTrue(BarrowsPets.specialDue(owner, pet, BarrowsPets.Brother.GUTHAN))
    }

    @Test
    fun `a special drains two levels, however often it comes`() {
        val world = mockk<World>(relaxed = true)
        val owner = mockk<Player>(relaxed = true)
        every { owner.world } returns world
        every { owner.attr } returns AttributeMap()
        val pet = npc(world)
        every { pet.owner } returns owner
        every { pet.attr } returns AttributeMap()
        val target = npc(world)
        every { target.timers } returns gg.rsmod.game.model.timer.TimerMap()
        val stats = Npc.Stats(8)
        every { target.stats } returns stats
        stats.setMaxLevel(NpcSkills.DEFENCE, 50)
        stats.setCurrentLevel(NpcSkills.DEFENCE, 45)
        repeat(3) { BarrowsPets.applySpecial(owner, pet, target, BarrowsPets.Brother.TORAG) }
        assertEquals(43, stats.getCurrentLevel(NpcSkills.DEFENCE))
    }

    @Test
    fun `players and monsters, never himself, his own follower or another player's private npc`() {
        val owner = mockk<Player>(relaxed = true)
        val other = mockk<Player>(relaxed = true)
        fun target(of: Player?, public: Boolean = false) =
            mockk<Npc>(relaxed = true).also { every { it.owner } returns of; every { it.publicOwner } returns public }
        assertTrue(BarrowsPets.validTarget(owner, target(null)))
        assertTrue(BarrowsPets.validTarget(owner, target(owner)))
        assertTrue(BarrowsPets.validTarget(owner, other))
        assertFalse(BarrowsPets.validTarget(owner, owner))
        assertFalse(BarrowsPets.validTarget(owner, target(owner, public = true)), "his own follower")
        assertFalse(BarrowsPets.validTarget(owner, target(other)))
    }

    @Test
    fun `a brother and another player's familiar can only be fought where the two owners can`() {
        val owner = mockk<Player>(relaxed = true)
        val other = mockk<Player>(relaxed = true)
        val pet = mockk<Npc>(relaxed = true)
        every { pet.owner } returns owner
        every { pet.publicOwner } returns true
        mockkObject(AreaState)
        try {
            every { AreaState.canPlayersFight(any(), any()) } returns true
            assertTrue(BarrowsPets.mayBeAttackedBy(pet, other))
            assertFalse(BarrowsPets.mayBeAttackedBy(pet, owner), "his own pet")
            assertTrue(BarrowsPets.validTarget(other, pet))
            every { AreaState.canPlayersFight(any(), any()) } returns false
            assertFalse(BarrowsPets.mayBeAttackedBy(pet, other))
            assertFalse(BarrowsPets.validTarget(other, pet))
        } finally {
            unmockkObject(AreaState)
        }
    }

    @Test
    fun `Guthan heals up to his maximum, a drain never stacks`() {
        val world = mockk<World>(relaxed = true)
        every { world.random(any<Int>()) } returns 0 // every set effect triggers
        val pet = npc(world)
        every { pet.getMaximumLifepoints() } returns 60
        every { pet.getCurrentLifepoints() } returns 59
        val target = npc(world)
        every { target.timers } returns gg.rsmod.game.model.timer.TimerMap()
        val stats = Npc.Stats(8)
        every { target.stats } returns stats
        stats.setMaxLevel(NpcSkills.STRENGTH, 50)
        stats.setCurrentLevel(NpcSkills.STRENGTH, 50)

        every { pet.attr } returns AttributeMap()
        val owner = mockk<Player>(relaxed = true)
        every { owner.world } returns world
        every { owner.attr } returns AttributeMap()
        every { pet.owner } returns owner

        BarrowsPets.applyEffect(owner, pet, target, BarrowsPets.Brother.GUTHAN, 12)
        verify { pet.setCurrentLifepoints(60) }
        verify { pet.graphic(PetArrows.onPet(BarrowsPets.GUTHAN_GRAPHIC)) }
        repeat(3) { BarrowsPets.applyEffect(owner, pet, target, BarrowsPets.Brother.AHRIM, 5) }
        assertEquals(49, stats.getCurrentLevel(NpcSkills.STRENGTH))
        verify(exactly = 1) { target.graphic(BarrowsPets.AHRIM_GRAPHIC, any()) }
        BarrowsPets.applyEffect(owner, pet, target, BarrowsPets.Brother.VERAC, 5)
        assertEquals(49, stats.getCurrentLevel(NpcSkills.STRENGTH))
    }

    @Test
    fun `Ahrim now and then casts Ice Blitz or Ice Barrage, nobody else does`() {
        val world = mockk<World>(relaxed = true)
        every { world.random(BarrowsPets.ICE_CHANCE - 1) } returns 0
        every { world.random(1) } returnsMany listOf(0, 1)
        assertEquals(listOf(CombatSpell.ICE_BLITZ, CombatSpell.ICE_BARRAGE), List(2) { BarrowsPets.iceSpell(world, BarrowsPets.Brother.AHRIM) })
        BarrowsPets.Brother.values().filter { it != BarrowsPets.Brother.AHRIM }.forEach { assertEquals(null, BarrowsPets.iceSpell(world, it), it.petName) }
        every { world.random(BarrowsPets.ICE_CHANCE - 1) } returns 1
        assertEquals(null, BarrowsPets.iceSpell(world, BarrowsPets.Brother.AHRIM), "most casts are Fire Surge")
    }

    @Test
    fun `his ice freezes for three seconds, a monster and a player`() {
        val world = mockk<World>(relaxed = true)
        for (spell in BarrowsPets.ICE_SPELLS) {
            for (target in listOf(npc(world), mockk<Player>(relaxed = true))) {
                val timers = gg.rsmod.game.model.timer.TimerMap()
                every { target.timers } returns timers
                every { target.attr } returns AttributeMap()
                every { target.isDead() } returns false
                BarrowsPets.iceLands(mockk(relaxed = true), target, spell)
                assertEquals(5, timers[gg.rsmod.game.model.timer.FROZEN_TIMER], "$spell")
                verify(exactly = 1) { target.graphic(spell.impactGfx!!) }
            }
        }
    }

    @Test
    fun `six brothers, six characters - nobody shares a line or a voice`() {
        assertEquals(BarrowsPets.Brother.values().toSet<FightingPet>(), BarrowsPetTalk.SCRIPTS.keys.filter { it is BarrowsPets.Brother }.toSet())
        assertEquals(6, BarrowsPets.Brother.values().map { PetVoices.speciesVoice(it.variant!!) }.filterNotNull().toSet().size, "a voice each")
        val spoken = BarrowsPetTalk.SCRIPTS.values.flatMap { s -> (s.chats.flatten() + s.hurt + s.barrows + s.wearing + s.stranger + s.weapon).filter { it.pet }.map { it.text } }
        assertEquals(spoken.size, spoken.toSet().size, "a pet line is used twice")
        for ((brother, script) in BarrowsPetTalk.SCRIPTS) {
            assertTrue(script.chats.size >= 6 && script.chats.all { chat -> chat.any { it.pet } }, "$brother")
            for (moment in BarrowsPetTalk.Moment.values().toList() - BarrowsPetTalk.Moment.FIGHT_JOKE) {
                val lines = BarrowsPetTalk.linesOf(brother, moment)
                assertTrue(lines.isNotEmpty() && lines.all { it.length in 2..70 }, "$brother $moment: $lines")
            }
        }
        val shouted = BarrowsPetLines.LINES.values.flatMap { it.values.flatten() }
        assertEquals(emptyList(), shouted.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.toList(), "said twice")
        for (a in BarrowsPets.Brother.values()) for (b in BarrowsPets.Brother.values()) if (a != b) assertNotNull(BarrowsPetLines.quarrel(a, b), "$a and $b")
    }

    @Test
    fun `lines about trees and burning only for a woodcutter and a cook`() {
        assertFalse(BarrowsPetMoments.fitsSkill("WHY ARE WE BEING NICE TO A TREE?", chops = false, cooks = true))
        assertTrue(BarrowsPetMoments.fitsSkill("WHY ARE WE BEING NICE TO A TREE?", chops = true, cooks = false))
        assertFalse(BarrowsPetMoments.fitsSkill("You're burning it.", chops = true, cooks = false))
        for (brother in BarrowsPets.Brother.values()) {
            assertTrue(BarrowsPetTalk.linesOf(brother, BarrowsPetTalk.Moment.SKILL).any { BarrowsPetMoments.fitsSkill(it, chops = false, cooks = false) }, "$brother")
        }
    }

    @Test
    fun `picking a wounded pet up and dropping it does not heal it, a minute's rest does`() {
        assertEquals(10, BarrowsPets.rested(10, 0, 60))
        assertEquals(40, BarrowsPets.rested(10, BarrowsPets.REST_CYCLES / 2, 60))
        assertEquals(60, BarrowsPets.rested(10, BarrowsPets.REST_CYCLES, 60))
        assertEquals(60, BarrowsPets.rested(60, 5000, 60))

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
    fun `he does not shout all day, but a dying master cannot wait, and quiet is quiet`() {
        val world = mockk<World>(relaxed = true)
        var cycle = 1000
        every { world.currentCycle } answers { cycle }
        every { world.random(any<IntRange>()) } returns 0
        every { world.random(BarrowsPetTalk.IDLE_TALK) } returns 900
        every { world.random(any<Int>()) } returns 0
        val said = mutableListOf<String>()
        val owner = mockk<Player>(relaxed = true)
        every { owner.attr } returns AttributeMap()
        val timers = gg.rsmod.game.model.timer.TimerMap()
        every { owner.timers } returns timers
        timers[gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER] = 17
        val pet = npc(world)
        every { pet.owner } returns owner
        every { pet.attr } returns AttributeMap()
        every { pet.forceChat(capture(said)) } returns Unit
        fun shout(moment: BarrowsPetTalk.Moment, food: Int = 0) = BarrowsPetTalk.shout(pet, BarrowsPets.Brother.GUTHAN, moment, food)
        assertTrue(shout(BarrowsPetTalk.Moment.FIGHTS))
        assertFalse(shout(BarrowsPetTalk.Moment.WINS))
        assertFalse(shout(BarrowsPetTalk.Moment.OWNER_LOW), "the first line is still being read")
        cycle += BarrowsPetTalk.SHOUT_READ
        assertTrue(shout(BarrowsPetTalk.Moment.OWNER_LOW))
        cycle += BarrowsPetTalk.FIGHT_TALK - BarrowsPetTalk.SHOUT_READ - 1
        assertFalse(shout(BarrowsPetTalk.Moment.OWNER_EATS, food = 9), "once in two and a half minutes")
        cycle++
        assertTrue(shout(BarrowsPetTalk.Moment.OWNER_EATS, food = 9))
        assertTrue(said.last().startsWith("9 left."), said.last())
        cycle += BarrowsPetTalk.FIGHT_TALK
        assertTrue(shout(BarrowsPetTalk.Moment.OWNER_EATS, food = 8))
        assertTrue(said.last().contains("8 left"), "the story goes on: ${said.last()}")
        BarrowsPetTalk.newFight(pet)
        cycle += BarrowsPetTalk.FIGHT_TALK
        assertTrue(shout(BarrowsPetTalk.Moment.OWNER_EATS, food = 20))
        assertTrue(said.last().startsWith("20 left."), "a new fight, a new story")
        // Out of a fight some eleven minutes; the dying master still cannot wait.
        timers.remove(gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER)
        every { world.random(BarrowsPetTalk.IDLE_TALK) } returns 1100
        cycle += BarrowsPetTalk.FIGHT_TALK
        assertTrue(shout(BarrowsPetTalk.Moment.OWNER_LOW))
        assertFalse(shout(BarrowsPetTalk.Moment.RANDOM))
        cycle += 900 - BarrowsPetTalk.FIGHT_TALK
        assertTrue(shout(BarrowsPetTalk.Moment.RANDOM))
        cycle += 1099
        assertFalse(shout(BarrowsPetTalk.Moment.BANK))
        cycle++
        assertTrue(shout(BarrowsPetTalk.Moment.BANK))
        assertEquals(1100.0, BarrowsPetTalk.IDLE_TALK.average())
        cycle += 1000
        owner.attr[BarrowsPetTalk.QUIET] = true
        assertFalse(shout(BarrowsPetTalk.Moment.OWNER_LOW))
    }
}
