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
    fun `OSRS schedule - phase opens with a special, then one after 5 autos, lanes take turns`() {
        val r = gg.rsmod.plugins.content.areas.godwars.nex.NexOsrsRules
        val sch = gg.rsmod.plugins.content.areas.godwars.nex.NexOsrsRules.Schedule()
        sch.phaseStarted(Phase.SMOKE)
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexOsrsRules.Special.VIRUS, sch.next(Phase.SMOKE))
        sch.specialDone(Phase.SMOKE)
        repeat(5) { assertEquals(null, sch.next(Phase.SMOKE)); sch.autoDone() }
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexOsrsRules.Special.DASH, sch.next(Phase.SMOKE))
        sch.specialDone(Phase.SMOKE)
        // the next phase starts in the lane of the last special (lane 1)
        sch.phaseStarted(Phase.SHADOW)
        assertEquals(gg.rsmod.plugins.content.areas.godwars.nex.NexOsrsRules.Special.SMASH, sch.next(Phase.SHADOW))
        sch.phaseStarted(Phase.ZAROS)
        assertEquals(null, sch.next(Phase.ZAROS))
        assertEquals(60.0, r.shadowMax(1))
        assertEquals(2.0, r.shadowMax(10))
        assertEquals(null, r.shadowMax(11))
        assertEquals(0.2, r.protectionMultiplier(true, Phase.SMOKE))
        assertEquals(0.5, r.protectionMultiplier(false, Phase.ICE))
        assertEquals(2, r.reavers(4))
        assertEquals(12, gg.rsmod.plugins.content.areas.godwars.nex.NexOsrsRules.Special.DASH.hold)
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
