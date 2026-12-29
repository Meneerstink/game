package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.MIASMIC_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.content.items.osrs.CrystalColours
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Effect
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Special
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** GEARPETS-2712 (owner 2026-12-27): the ten pets dressed in gear - his numbers, and only what their gear really does. */
class GearPetsTests {
    private val ten = UniquePet.values().toList().let { it.subList(it.indexOf(UniquePet.AMLODD), it.indexOf(UniquePet.DEADMAN) + 1) }
    private val stronger = setOf(UniquePet.MORRIGAN, UniquePet.DEADMAN)

    @Test
    fun `five and four, Morrigan and Deadman six and four`() {
        assertEquals(10, ten.size)
        ten.forEach { assertEquals((if (it in stronger) 6 else 5) to 4, it.maxHit to it.maxHitPlayers, it.petName) }
    }

    @Test
    fun `an effect only where the gear has one, a special for each`() {
        assertEquals(
            mapOf(UniquePet.IORWERTH to Effect.LEECH_BLOOD, UniquePet.ZURIEL to Effect.MIASMA, UniquePet.DEADMAN to Effect.LEECH_BLOOD),
            ten.filter { it.effect != Effect.NONE }.associateWith { it.effect },
        )
        assertEquals(
            listOf(
                Special.SNIPE, Special.DOUBLE_SHOT, Special.RAPID_FIRE, Special.BLOOD_ARROW, Special.FIRST_AID, Special.CRYSTAL_SKIN, Special.DARK_BOW, Special.AIMED_SHOT,
                Special.MIASMIC_BARRAGE, Special.DISRUPT,
            ),
            ten.map { it.special },
        )
        val world = mockk<World>(relaxed = true)
        val pet = mockk<Npc>(relaxed = true).also { every { it.world } returns world }
        for (each in stronger) {
            assertEquals(9, BarrowsPets.maxHit(pet, each, mockk<Npc>(relaxed = true), special = true), each.petName)
            assertEquals(7, BarrowsPets.maxHit(pet, each, mockk<Player>(relaxed = true), special = true), each.petName)
        }
    }

    @Test
    fun `their specials move as the weapons do`() {
        val shot = assertNotNull(BarrowsPets.move(UniquePet.MORRIGAN))
        assertEquals(12174 to 2141, shot.animation to shot.graphic)
        val disrupt = assertNotNull(BarrowsPets.move(UniquePet.DEADMAN))
        assertEquals(HitType.MAGIC, disrupt.hitType)
        assertTrue(disrupt.impactGraphic > 0 && disrupt.sound > 0 && disrupt.second > 0)
        for (move in listOf(shot, disrupt)) assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, move.animation!!))
        assertNull(BarrowsPets.move(UniquePet.CRWYS), "three of his ordinary arrows")
    }

    @Test
    fun `every clan shoots the arrow of its own bow`() {
        for (clan in CrystalColours.Clan.values()) {
            val pet = ten.firstOrNull { it.name == clan.name } ?: continue
            // The arrow on the string is the clan's own, drawn as small as the pet (PetArrows).
            val small = mapOf("AMLODD" to PetArrows.AMLODD, "CADARN" to PetArrows.CADARN, "CRWYS" to PetArrows.CRWYS, "IORWERTH" to PetArrows.IORWERTH, "TRAHAEARN" to PetArrows.TRAHAEARN)
            assertEquals(clan.arrowTravel to (small[clan.name] ?: PetArrows.PLAIN), pet.projectile to pet.graphic, pet.petName)
        }
    }

    @Test
    fun `the four funny ones dance`() {
        assertEquals(listOf(UniquePet.CADARN, UniquePet.CRWYS, UniquePet.IORWERTH, UniquePet.TRAHAEARN), ten.filter { it.dance >= 0 })
        ten.filter { it.dance >= 0 }.forEach { assertTrue(assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, it.dance)).cycleLength in 2..40, it.petName) }
    }

    @Test
    fun `he dances in peace and stops when his owner walks on`() {
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns SummoningTestCache.definitions
        every { world.currentCycle } returns 100
        every { world.random(BarrowsPets.DANCE_CHANCE - 1) } returns 1
        val owner = mockk<Player>(relaxed = true)
        val pet = mockk<Npc>(relaxed = true)
        val walking = booleanArrayOf(false)
        for (pawn in listOf(owner, pet)) {
            every { pawn.world } returns world
            every { pawn.attr } returns AttributeMap()
            every { pawn.timers } returns TimerMap()
            every { pawn.tile } returns Tile(3200, 3200)
            every { pawn.isDead() } returns false
        }
        every { owner.hasMoveDestination() } answers { walking[0] }
        every { pet.hasMoveDestination() } returns false
        BarrowsPets.dance(owner, pet, UniquePet.CADARN)
        verify(exactly = 0) { pet.animate(any(), any(), any(), any()) }
        every { world.random(BarrowsPets.DANCE_CHANCE - 1) } returns 0
        BarrowsPets.dance(owner, pet, UniquePet.CADARN)
        verify(exactly = 1) { pet.animate(UniquePet.CADARN.dance, any(), any(), any()) }
        BarrowsPets.dance(owner, pet, UniquePet.CADARN)
        verify(exactly = 1) { pet.animate(any(), any(), any(), any()) }
        walking[0] = true
        BarrowsPets.dance(owner, pet, UniquePet.CADARN)
        verify(exactly = 1) { pet.animate(-1, any(), any(), any()) }
        BarrowsPets.dance(owner, pet, UniquePet.CADARN)
        verify(exactly = 1) { pet.animate(UniquePet.CADARN.dance, any(), any(), any()) }
    }

    @Test
    fun `miasma slows a player for a moment and never adds up`() {
        val timers = TimerMap()
        val target = mockk<Player>(relaxed = true).also {
            every { it.timers } returns timers
            every { it.attr } returns AttributeMap()
        }
        val owner = mockk<Player>(relaxed = true).also { every { it.attr } returns AttributeMap() }
        val attributes = AttributeMap()
        val world = mockk<World>(relaxed = true)
        val pet = mockk<Npc>(relaxed = true).also {
            every { it.world } returns world
            every { it.attr } returns attributes
            every { it.owner } returns mockk<Player>(relaxed = true).also { owner -> every { owner.attr } returns AttributeMap() }
        }
        // The roll of one in five: 0 of 0..99 always passes.
        every { world.random(any<Int>()) } returns 0
        every { world.randomDouble() } returns 0.0
        BarrowsPets.applyEffect(owner, pet, target, UniquePet.ZURIEL, dealt = 3)
        assertEquals(BarrowsPets.MIASMA_TICKS, timers[MIASMIC_TIMER])
        timers.remove(MIASMIC_TIMER)
        BarrowsPets.applyEffect(owner, pet, target, UniquePet.ZURIEL, dealt = 3)
        assertTrue(!timers.has(MIASMIC_TIMER), "not again straight away")
        timers.remove(gg.rsmod.game.model.timer.MIASMIC_IMMUNITY_TIMER)
        BarrowsPets.applyEffect(owner, pet, target, UniquePet.ZURIEL, dealt = 3)
        assertTrue(!timers.has(MIASMIC_TIMER), "the real spell may, a pet only once in ninety seconds")
        timers.remove(BarrowsPets.MIASMA_PET_TIMER)
        BarrowsPets.applyEffect(owner, pet, target, UniquePet.ZURIEL, dealt = 3)
        assertEquals(5, timers[MIASMIC_TIMER], "three seconds")
    }
}
