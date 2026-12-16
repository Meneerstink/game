package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.game.model.Hit
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter
import gg.rsmod.plugins.content.areas.godwars.nex.NexCombatScript
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.Phase
import kotlin.test.Test
import kotlin.test.assertEquals

class NexEncounterTests {
    @Test
    fun `phase thresholds use the engine lifepoint unit`() {
        assertEquals(3400, NexEncounter.MAX_LIFEPOINTS)
        assertEquals(2720, NexEncounter.phaseFloor(Phase.SMOKE))
        assertEquals(2040, NexEncounter.phaseFloor(Phase.SHADOW))
        assertEquals(1360, NexEncounter.phaseFloor(Phase.BLOOD))
        assertEquals(680, NexEncounter.phaseFloor(Phase.ICE))
        assertEquals(0, NexEncounter.phaseFloor(Phase.ZAROS))
        assertEquals(500, NexEncounter.ZAROS_HEAL)
    }

    @Test
    fun `a multi-hit attack cannot exceed the remaining phase transition damage`() {
        val hitmarks = listOf(Hit.Hitmark(0, 40), Hit.Hitmark(0, 40), Hit.Hitmark(0, 40))
        NexEncounter.limitDamage(Phase.SMOKE, 2610, hitmarks)
        assertEquals(listOf(40, 20, 0), hitmarks.map { it.damage })
        val nextHit = Hit.Hitmark(0, 40)
        NexEncounter.limitDamage(Phase.SMOKE, 2550, listOf(nextHit))
        assertEquals(0, nextHit.damage)

        val finalHit = Hit.Hitmark(0, 40)
        NexEncounter.limitDamage(Phase.ZAROS, 35, listOf(finalHit))
        assertEquals(35, finalHit.damage)
    }

    @Test
    fun `phase sounds are the sourced 667 Nex events`() {
        assertEquals(3325, Phase.SMOKE.startSound)
        assertEquals(3310, Phase.SMOKE.transitionSound)
        assertEquals(3313, Phase.SHADOW.startSound)
        assertEquals(3307, Phase.SHADOW.transitionSound)
        assertEquals(3299, Phase.BLOOD.startSound)
        assertEquals(3298, Phase.BLOOD.transitionSound)
        assertEquals(3304, Phase.ICE.startSound)
        assertEquals(3327, Phase.ICE.transitionSound)
        assertEquals(3312, Phase.ZAROS.transitionSound)
    }

    @Test
    fun `C4 the schedule and numbers are Darkan's, divided by ten`() {
        // Darkan NexCombat.java:42-76 (was: Novite's random ice/Zaros rolls, replaced in C4).
        val r = gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules.Special.ICE_PRISON, r.special(Phase.ICE, 4, false))
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules.Special.CONTAIN_THIS, r.special(Phase.ICE, 8, false))
        assertEquals(null, r.special(Phase.ICE, 5, false))
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules.Special.SIPHON, r.special(Phase.BLOOD, 0, false))
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules.Special.BLOOD_SACRIFICE, r.special(Phase.BLOOD, 12, false))
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules.Special.EMBRACE_DARKNESS, r.special(Phase.SHADOW, 0, false))
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules.Special.SHADOW_TRAPS, r.special(Phase.SHADOW, 10, false))
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules.Special.DRAG, r.special(Phase.SMOKE, 12, true))
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules.Special.NO_ESCAPE, r.special(Phase.SMOKE, 24, false))
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexDarkanRules.Special.VIRUS, r.special(Phase.SMOKE, 6, false))
        assertEquals(null, r.special(Phase.ZAROS, 0, false))
        assertEquals(80.0, r.shadowMax(0))
        assertEquals(146L, Math.round(r.shadowMax(9)!! * 10)) // integer maths: 800 - 9*800/11 = 800 - 654 = 146 (x10)
        assertEquals(null, r.shadowMax(11))
        assertEquals(25.0, r.magicMax(Phase.ICE))
        assertEquals(35.0, r.magicMax(Phase.ZAROS))
        assertEquals(50, r.HIT_CAP)
        assertEquals(3, r.bloodHeal(Phase.BLOOD, 25))
        assertEquals(0, r.bloodHeal(Phase.ICE, 25))
        assertEquals(0, r.bloodHeal(Phase.BLOOD, 1))
        assertEquals(30, r.iceFreezeTicks(false))
        assertEquals(5, r.iceFreezeTicks(true))
        assertEquals(9, r.sacrificeDamage(99))
    }

    @Test
    fun `Nex source hit audio and Soul Split use the runtime scale`() {
        assertEquals(12, NexEncounter.HIT_SOUNDS.size)
        assertEquals(false, NexEncounter.shouldPlayHitSound(14))
        assertEquals(true, NexEncounter.shouldPlayHitSound(15))
        assertEquals(0, NexCombatScript.soulSplitAmount(4))
        assertEquals(3, NexCombatScript.soulSplitAmount(19))
    }
}
