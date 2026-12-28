package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.def.AnimDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.items.osrs.Burns
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Effect
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Special
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** PKERPETS-2812 (owner 2026-12-28): Cold Blooded, Holy Smoke and Jack the Rusher - what he chose for them, and nothing more. */
class PkerPetsTests {
    @Test
    fun `Cold Blooded has the effect and the skeletons of Queen of Bones, with his own crossbow`() {
        val cold = UniquePet.COLD_BLOODED
        val queen = UniquePet.SPOOKY_QUEEN
        assertEquals(listOf(queen.effect, queen.special, queen.drains, queen.companion), listOf(cold.effect, cold.special, cold.drains, cold.companion))
        val raise = assertNotNull(BarrowsPets.move(cold))
        assertEquals(cold.attackAnimation to -1, raise.animation to raise.graphic, "he has no staff")
        assertTrue(assertNotNull(BarrowsPets.move(queen)).graphic > 0, "hers stays")
        assertEquals(BarrowsPets.Brother.KARIL.projectile to BarrowsPets.Brother.KARIL.attackAnimation, cold.projectile to cold.attackAnimation)
    }

    @Test
    fun `now and then an ice spell, one in twelve`() {
        val world = mockk<World>(relaxed = true)
        every { world.random(BarrowsPets.DURIAL_ICE_CHANCE - 1) } returns 0
        assertEquals(CombatSpell.ICE_BARRAGE, BarrowsPets.iceSpell(world, UniquePet.COLD_BLOODED))
        assertEquals(CombatSpell.ICE_BLITZ, BarrowsPets.iceSpell(world, UniquePet.HOLY_SMOKE))
        assertNull(BarrowsPets.iceSpell(world, UniquePet.JACK))
        every { world.random(BarrowsPets.DURIAL_ICE_CHANCE - 1) } returns 1
        assertNull(BarrowsPets.iceSpell(world, UniquePet.COLD_BLOODED))
    }

    @Test
    fun `Holy Smoke calls the lightning of his sword as magic damage`() {
        assertEquals(Effect.BURN to Special.LIGHTNING, UniquePet.HOLY_SMOKE.effect to UniquePet.HOLY_SMOKE.special)
        val move = assertNotNull(BarrowsPets.move(UniquePet.HOLY_SMOKE))
        assertEquals(HitType.MAGIC, move.hitType)
        assertTrue(move.impactGraphic > 0 && move.sound > 0)
        assertNotNull(SummoningTestCache.definitions.getNullable(AnimDef::class.java, assertNotNull(move.animation)))
    }

    @Test
    fun `his burn is three damage and the same enemy burns once in ninety seconds`() {
        val timers = TimerMap()
        val target = mockk<Player>(relaxed = true).also {
            every { it.timers } returns timers
            every { it.attr } returns AttributeMap()
        }
        val owner = mockk<Player>(relaxed = true).also { every { it.attr } returns AttributeMap() }
        val world = mockk<World>(relaxed = true)
        every { world.random(any<Int>()) } returns 0
        val pet = mockk<Npc>(relaxed = true).also {
            every { it.world } returns world
            every { it.attr } returns AttributeMap()
            every { it.owner } returns owner
        }
        repeat(3) { BarrowsPets.applyEffect(owner, pet, target, UniquePet.HOLY_SMOKE, dealt = 3) }
        assertEquals(3, Burns.totalDamage(target))
        assertEquals(150, timers[BarrowsPets.BURN_REST_TIMER])
    }

    @Test
    fun `Jack hits a large monster three times and a player once`() {
        fun monster(size: Int) = mockk<Npc>(relaxed = true).also { every { it.getSize() } returns size }
        assertEquals(emptyList(), BarrowsPets.sweep(monster(1)))
        assertEquals(listOf(2), BarrowsPets.sweep(monster(2)))
        assertEquals(listOf(2, 4), BarrowsPets.sweep(monster(3)))
        assertEquals(listOf(2, 4), BarrowsPets.sweep(monster(5)))
        assertEquals(emptyList(), BarrowsPets.sweep(mockk<Player>(relaxed = true)))
        assertEquals(listOf(UniquePet.JACK), FightingPet.ALL.filter { it.sweeps })
        val world = mockk<World>(relaxed = true)
        every { world.random(any<IntRange>()) } answers { firstArg<IntRange>().last }
        val pet = mockk<Npc>(relaxed = true).also { every { it.world } returns world }
        assertEquals(listOf(6, 3, 1), listOf(1, 2, 4).map { BarrowsPets.roll(pet, UniquePet.JACK, monster(3), share = it) })
        assertEquals(4, BarrowsPets.roll(pet, UniquePet.JACK, mockk<Player>(relaxed = true)))
    }
}
