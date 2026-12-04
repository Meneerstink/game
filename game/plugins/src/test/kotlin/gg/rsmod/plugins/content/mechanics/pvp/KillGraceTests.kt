package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.content.magic.prepareForTeleport
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Deadman PvP guards plan (2026-09-16) coverage for [KillGrace]: "killing someone in a
 * single-combat zone grants the killer a 1-minute period where they cannot be attacked;
 * attacking, dying or logging out ends it early."
 */
class KillGraceTests {
    @Test
    fun `grant makes the killer protected for exactly the 1-minute duration`() {
        val killer = newPlayer()
        assertFalse(KillGrace.isProtected(killer))

        KillGrace.grant(killer)

        assertTrue(KillGrace.isProtected(killer))
        kotlin.test.assertEquals(100, killer.timers[KillGrace.GRACE_TIMER])
    }

    @Test
    fun `endEarly clears an active grace period`() {
        val killer = newPlayer()
        KillGrace.grant(killer)
        assertTrue(KillGrace.isProtected(killer))

        KillGrace.endEarly(killer)

        assertFalse(KillGrace.isProtected(killer))
    }

    @Test
    fun `endEarly is a safe no-op when no grace period is active`() {
        val player = newPlayer()
        KillGrace.endEarly(player)
        assertFalse(KillGrace.isProtected(player))
    }

    @Test
    fun `the grace timer is configured to clear on death, per the owner spec`() {
        assertTrue(KillGrace.GRACE_TIMER.resetOnDeath, "dying must end the grace period early")
    }

    @Test
    fun `the grace remembers whose death earned it, so trailing hits on that victim cannot end it`() {
        // Owner 2026-09-18 ("sometimes no timer after a kill"): the lethal hit's own action and the trailing hits of
        // claws / double hits registered after the grant and ended it as "attacking someone new".
        val killer = newPlayer()
        val victim = newPlayer()
        val someoneElse = newPlayer()
        KillGrace.grant(killer, victim)
        assertTrue(KillGrace.earnedFrom(killer, victim))
        assertFalse(KillGrace.earnedFrom(killer, someoneElse))
        kotlin.test.assertEquals(100, KillGrace.cyclesLeft(killer))
    }

    @Test
    fun `N511 D6 - every single-combat kill of another player earns the grace, an abuse verdict never`() {
        val killer = newPlayer()
        val victim = newPlayer()
        for (verdict in ValidPkKill.Verdict.values().filter { it.abuse }) {
            assertFalse(KillGrace.grantForKill(killer, victim, verdict, multiCombat = false), "$verdict must not grant")
            assertFalse(KillGrace.isProtected(killer), "$verdict must not grant")
        }
        for (verdict in ValidPkKill.Verdict.values().filter { !it.valid && !it.abuse }) {
            assertTrue(KillGrace.grantForKill(killer, victim, verdict, multiCombat = false), "$verdict (counts for nothing) still grants")
            KillGrace.endEarly(killer)
        }
        assertFalse(KillGrace.grantForKill(killer, victim, ValidPkKill.Verdict.VALID, multiCombat = true), "multi-combat")
        assertFalse(KillGrace.grantForKill(killer, killer, ValidPkKill.Verdict.VALID, multiCombat = false), "self")
        assertFalse(KillGrace.isProtected(killer))

        assertTrue(KillGrace.grantForKill(killer, victim, ValidPkKill.Verdict.VALID, multiCombat = false))
        assertTrue(KillGrace.isProtected(killer))
        assertTrue(KillGrace.earnedFrom(killer, victim))
    }

    @Test
    fun `Audit D-05 - only hits of the lethal attack are trailing hits, the respawned victim is a new attack`() {
        val killer = newPlayer()
        val victim = newPlayer()
        val someoneElse = newPlayer()
        every { killer.world.currentCycle } returns 1_000
        KillGrace.grant(killer, victim)

        assertTrue(KillGrace.isTrailingHit(killer, victim), "same cycle as the kill: a trailing hit of the lethal attack")
        assertFalse(KillGrace.isTrailingHit(killer, someoneElse), "another player is always a new attack")

        every { killer.world.currentCycle } returns 1_000 + KillGrace.TRAILING_HIT_CYCLES + 1
        every { victim.isDead() } returns true
        assertTrue(KillGrace.isTrailingHit(killer, victim), "still dead: nothing can be a new attack on them yet")
        every { victim.isDead() } returns false
        assertFalse(KillGrace.isTrailingHit(killer, victim), "respawned: hitting them again is a new attack")

        KillGrace.endEarly(killer)
        assertFalse(KillGrace.earnedFrom(killer, victim), "ending the grace forgets the victim too")
    }

    @Test
    fun `N171 + DMM-HUD-OSRS - a new player's beginner protection shows as OSRS 'Protection' minutes until used up or forfeited`() {
        val player = newPlayer()
        kotlin.test.assertNull(DeadmanHud.protectionText(player))
        player.timers[gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER] = BeginnerProtection.PROTECTION_CYCLES
        kotlin.test.assertEquals("60min", DeadmanHud.protectionText(player), "60 minutes at login")
        kotlin.test.assertNull(DeadmanHud.graceText(player), "OSRS: no separate 'Protected m:ss' row for the beginner protection")
        player.timers[gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER] = 5501 // 55:00.6 left
        kotlin.test.assertEquals("56min", DeadmanHud.protectionText(player), "whole minutes rounded up, like the OSRS photo")
        player.timers[gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER] = 1
        kotlin.test.assertEquals("1min", DeadmanHud.protectionText(player))
        KillGrace.grant(player)
        kotlin.test.assertEquals("1:00", DeadmanHud.graceText(player), "a kill grace keeps its own Protected row")
        kotlin.test.assertNull(DeadmanHud.protectionText(player), "and the box does not say Protection meanwhile")
        KillGrace.endEarly(player)
        BeginnerProtection.forfeit(player)
        kotlin.test.assertNull(DeadmanHud.protectionText(player), "forfeited: no Protection")
    }

    @Test
    fun `the HUD grace field shows 1-00 on a kill and clears after 100 ticks, on an attack and on death`() {
        val killer = newPlayer()
        KillGrace.grant(killer)
        kotlin.test.assertEquals("1:00", DeadmanHud.graceText(killer))

        // The timer runs out: 100 cycles later the value is 0 and the field is gone.
        killer.timers[KillGrace.GRACE_TIMER] = 0
        kotlin.test.assertNull(DeadmanHud.graceText(killer))

        KillGrace.grant(killer)
        KillGrace.endEarly(killer) // an attack (PvpSkull.onHitRegistered) or logging out
        kotlin.test.assertNull(DeadmanHud.graceText(killer))

        KillGrace.grant(killer)
        assertTrue(KillGrace.GRACE_TIMER.resetOnDeath, "the killer's own death ends it")
        assertFalse(KillGrace.GRACE_TIMER.persistenceKey != null, "never persisted: a relog cannot keep it")
    }

    @Test
    fun `N511 D6 - a teleport ends the grace (every teleport passes prepareForTeleport or the canTeleport gate)`() {
        val killer = newPlayer()
        KillGrace.grant(killer)
        assertTrue(KillGrace.isProtected(killer))
        killer.prepareForTeleport()
        assertFalse(KillGrace.isProtected(killer), "teleporting ends the grace")
        val source = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/magic/PawnExt.kt").readText()
        assertTrue(source.split("KillGrace.endEarly(this)").size - 1 == 2, "both canTeleport outcomes (instant, after the countdown) end it")
    }

    private fun newPlayer(): Player {
        val player = mockk<Player>(relaxed = true)
        val world = mockk<gg.rsmod.game.model.World>(relaxed = true)
        every { player.world } returns world
        every { player.timers } returns TimerMap()
        every { player.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        return player
    }
}
