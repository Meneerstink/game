package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.GameContext
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.SkullIcon
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Deadman PvP guards plan (2026-09-16) coverage for [PvpSkull]'s reworked duration/reset/pause
 * model: 5-minute base duration, reset-to-5-minutes on every fresh non-retaliation attack, and
 * the pause rule (instanced area or ~1 minute standing on the same tile) implemented via
 * [gg.rsmod.game.model.timer.TimerMap.pause]/[gg.rsmod.game.model.timer.TimerMap.resume] so the
 * countdown genuinely freezes rather than merely being compensated after the fact.
 */
class PvpSkullTests {
    @Test
    fun `duration constant is 5 minutes in 0-6s cycles`() {
        assertEquals(500, PvpSkull.SKULL_DURATION_CYCLES)
    }

    @Test
    fun `an unprovoked registered hit skulls the attacker for the full 5 minutes and arms pause tracking`() {
        val home = Tile(3140, 3640, 0)
        val attacker = newPlayer(tile = home, home = home)
        val victim = newPlayer(tile = home, home = home)

        PvpSkull.onHitRegistered(attacker, victim)

        assertTrue(PvpSkull.isSkulled(attacker))
        // Nothing at risk (empty containers): the skull is still shown, in the lowest tier colour.
        // Owner 2026-09-26: a real skull shows the yellow-eyed tier.
        verify { attacker.skullIcon = SkullIcon.DMM_VERY_LOW_RISK_SKULLED.id }
        verify(exactly = 0) { attacker.skullIcon = SkullIcon.RED.id }
        assertEquals(PvpSkull.SKULL_DURATION_CYCLES, attacker.timers[SKULL_ICON_DURATION_TIMER])
        assertTrue(attacker.timers.exists(PvpSkull.SKULL_PAUSE_CHECK_TIMER), "pause-tracking driver must be armed")
    }

    /** PET-TERUGSLAAN-SPELER-0101: a pet's hit counts as its owner's (dealHit), so hitting the owner back gives no skull. */
    @Test
    fun `hitting back after a pet's blow gives no skull`() {
        val home = Tile(3140, 3640, 0)
        val owner = newPlayer(tile = home, home = home)
        val victim = newPlayer(tile = home, home = home)

        PvpSkull.onHitRegistered(attacker = owner, victim = victim)
        PvpSkull.onHitRegistered(attacker = victim, victim = owner)

        assertTrue(PvpSkull.isSkulled(owner))
        assertFalse(PvpSkull.isSkulled(victim))
    }

    @Test
    fun `entering the Abyss skulls the player for 5 minutes and entering again starts the timer over`() {
        val home = Tile(3140, 3640, 0)
        val player = newPlayer(tile = home, home = home)

        PvpSkull.onAbyssEntered(player)

        assertTrue(PvpSkull.isSkulled(player))
        assertEquals(PvpSkull.SKULL_DURATION_CYCLES, player.timers[SKULL_ICON_DURATION_TIMER])
        player.timers[SKULL_ICON_DURATION_TIMER] = 40
        PvpSkull.onAbyssEntered(player)
        assertEquals(PvpSkull.SKULL_DURATION_CYCLES, player.timers[SKULL_ICON_DURATION_TIMER])
    }

    @Test
    fun `attacking again while already skulled resets the timer back to 5 minutes`() {
        val home = Tile(3140, 3640, 0)
        val attacker = newPlayer(tile = home, home = home)
        val victimA = newPlayer(tile = home, home = home)
        val victimB = newPlayer(tile = home, home = home)

        PvpSkull.onHitRegistered(attacker, victimA)
        // Simulate time passing (a partially-drained timer) before the second attack.
        attacker.timers[SKULL_ICON_DURATION_TIMER] = 42

        PvpSkull.onHitRegistered(attacker, victimB)

        assertEquals(PvpSkull.SKULL_DURATION_CYCLES, attacker.timers[SKULL_ICON_DURATION_TIMER])
    }

    /**
     * Owner 2026-09-18: the skull is granted only when a hitsplat registers on the target. The
     * combat-start hook no longer skulls, so an attack that never produces a hit (no ammo, no runes,
     * out of reach) cannot skull. The only entry point is [PvpSkull.onHitRegistered], invoked as a
     * hit action from `Pawn.dealHit` - this test pins that no other public "attack started" API exists.
     */
    @Test
    fun `no attack-start skull entry point exists any more`() {
        val methods = PvpSkull::class.java.methods.map { it.name }
        assertFalse("onPlayerInitiatedAttack" in methods, "skull must not be granted at attack start")
        assertTrue("onHitRegistered" in methods)
    }

    /** OSRS Wiki "Skull (status)": attacking a player who attacked you first never skulls. */
    @Test
    fun `hitting back the registered aggressor is a retaliation and does not skull`() {
        val home = Tile(3140, 3640, 0)
        val aggressor = newPlayer(tile = home, home = home)
        val victim = newPlayer(tile = home, home = home)

        PvpSkull.onHitRegistered(aggressor, victim) // the unprovoked hit: aggressor skulled, victim remembers them
        assertTrue(PvpSkull.isSkulled(aggressor))
        assertTrue(PvpSkull.isRetaliation(victim, aggressor))

        PvpSkull.onHitRegistered(victim, aggressor) // manual or auto retaliation
        assertFalse(PvpSkull.isSkulled(victim), "retaliating against the aggressor must not skull")

        // A third party the victim never fought is an unprovoked attack again.
        val bystander = newPlayer(tile = home, home = home)
        PvpSkull.onHitRegistered(victim, bystander)
        assertTrue(PvpSkull.isSkulled(victim))
    }

    /** PETS-NALOPEN-2812: anybody could skull a player by attacking his familiar or combat pet and letting it strike back. */
    @Test
    fun `who attacks a follower is skulled and its owner is not when it strikes back`() {
        val home = Tile(3140, 3640, 0)
        val aggressor = newPlayer(tile = home, home = home)
        val owner = newPlayer(tile = home, home = home)

        PvpSkull.onFollowerAttacked(aggressor, owner, aimed = false) // caught in a barrage
        assertFalse(PvpSkull.isSkulled(aggressor))
        assertFalse(PvpSkull.isRetaliation(owner, aggressor))

        PvpSkull.onFollowerAttacked(aggressor, owner, aimed = true)
        assertTrue(PvpSkull.isSkulled(aggressor))
        assertTrue(PvpSkull.isRetaliation(owner, aggressor))
        PvpSkull.onHitRegistered(owner, aggressor) // the follower's blow counts as its owner's
        assertFalse(PvpSkull.isSkulled(owner))
        // A blow at the follower is none at its owner: no PvP death by a monster, no held teleport.
        assertFalse(owner.timers.has(gg.rsmod.game.model.timer.PVP_AGGRESSOR_WINDOW_TIMER))
    }

    @Test
    fun `retaliation memory expires with the aggressor window`() {
        val home = Tile(3140, 3640, 0)
        val aggressor = newPlayer(tile = home, home = home)
        val victim = newPlayer(tile = home, home = home)
        PvpSkull.onHitRegistered(aggressor, victim)

        victim.timers.remove(gg.rsmod.game.model.timer.PVP_AGGRESSOR_WINDOW_TIMER)

        assertFalse(PvpSkull.isRetaliation(victim, aggressor))
        PvpSkull.onHitRegistered(victim, aggressor)
        assertTrue(PvpSkull.isSkulled(victim))
    }

    @Test
    fun `tickPauseTracking pauses the skull timer while the player is in an instanced area`() {
        val player = newSkulledPlayer(tile = Tile(6500, 100, 0))

        PvpSkull.tickPauseTracking(player)

        assertTrue(player.timers.isPaused(SKULL_ICON_DURATION_TIMER))
    }

    @Test
    fun `tickPauseTracking does not pause a moving player outside an instance`() {
        val player = newSkulledPlayer(tile = Tile(3100, 3100, 0))

        PvpSkull.tickPauseTracking(player)

        assertFalse(player.timers.isPaused(SKULL_ICON_DURATION_TIMER))
    }

    @Test
    fun `tickPauseTracking pauses after standing on the same tile for about a minute`() {
        val tile = Tile(3100, 3100, 0)
        val player = newSkulledPlayer(tile = tile)

        // The first call always establishes the baseline tile (stallCycles=0); the stall counter
        // only starts incrementing from the second call onward, so it takes
        // SAME_TILE_STALL_CYCLES + 1 total calls on the same tile to reach the threshold.
        repeat(PvpSkull.SAME_TILE_STALL_CYCLES) {
            PvpSkull.tickPauseTracking(player)
            assertFalse(player.timers.isPaused(SKULL_ICON_DURATION_TIMER), "must not pause before the stall threshold")
        }
        PvpSkull.tickPauseTracking(player)

        assertTrue(player.timers.isPaused(SKULL_ICON_DURATION_TIMER))
    }

    @Test
    fun `tickPauseTracking resumes once the player moves off the stalled tile`() {
        val player = newSkulledPlayer(tile = Tile(3100, 3100, 0))
        repeat(PvpSkull.SAME_TILE_STALL_CYCLES + 1) { PvpSkull.tickPauseTracking(player) }
        assertTrue(player.timers.isPaused(SKULL_ICON_DURATION_TIMER))

        every { player.tile } returns Tile(3100, 3101, 0)
        PvpSkull.tickPauseTracking(player)

        assertFalse(player.timers.isPaused(SKULL_ICON_DURATION_TIMER))
    }

    @Test
    fun `tickPauseTracking stops rescheduling once the skull is gone`() {
        val player = newSkulledPlayer(tile = Tile(3100, 3100, 0))
        // Sentinel: the early-return path must leave this untouched (not re-arm it to 1),
        // proving it stops rescheduling once the skull clears.
        player.timers[PvpSkull.SKULL_PAUSE_CHECK_TIMER] = 99
        player.timers.remove(SKULL_ICON_DURATION_TIMER)

        PvpSkull.tickPauseTracking(player)

        assertEquals(99, player.timers[PvpSkull.SKULL_PAUSE_CHECK_TIMER])
    }

    @Test
    fun `Audit D-05 - hitting the same victim again after their respawn ends the kill grace`() {
        val home = Tile(3140, 3640, 0)
        val killer = newPlayer(tile = home, home = home)
        val victim = newPlayer(tile = home, home = home)
        every { killer.world.currentCycle } returns 100
        KillGrace.grant(killer, victim)

        PvpSkull.onHitRegistered(killer, victim) // a trailing hit of the lethal attack, same cycle
        assertTrue(KillGrace.isProtected(killer))

        every { killer.world.currentCycle } returns 200 // the victim has respawned
        PvpSkull.onHitRegistered(killer, victim)
        assertFalse(KillGrace.isProtected(killer), "a new attack on the respawned victim ends the grace")
    }

    @Test
    fun `Audit D-05 - a retaliation by the grace holder ends the grace too, without skulling`() {
        val home = Tile(3140, 3640, 0)
        val holder = newPlayer(tile = home, home = home)
        val aggressor = newPlayer(tile = home, home = home)
        val killed = newPlayer(tile = home, home = home)
        PvpSkull.onHitRegistered(aggressor, holder) // aggressor hit the holder first
        every { holder.world.currentCycle } returns 100
        KillGrace.grant(holder, killed)
        every { holder.world.currentCycle } returns 200

        PvpSkull.onHitRegistered(holder, aggressor) // retaliation
        assertFalse(KillGrace.isProtected(holder), "retaliating is attacking: the grace ends")
        assertFalse(PvpSkull.isSkulled(holder), "a retaliation still never skulls")
    }

    @Test
    fun `Audit D-10 - carrying a loot key counts as skulled even without the skull timer`() {
        val player = newPlayer(tile = Tile(3100, 3100, 0), home = Tile(3140, 3640, 0))
        assertFalse(PvpSkull.isSkulled(player))
        player.inventory[0] = gg.rsmod.game.model.item.Item(gg.rsmod.plugins.api.cfg.Items.LOOT_KEY, 1)
        assertTrue(PvpSkull.isSkulled(player))
        assertFalse(PvpSkull.hasSkullTimer(player), "a key-only skull has no countdown")

        // The pause driver has no countdown to track for a key-only skull and stops rescheduling.
        player.timers[PvpSkull.SKULL_PAUSE_CHECK_TIMER] = 99
        PvpSkull.tickPauseTracking(player)
        assertEquals(99, player.timers[PvpSkull.SKULL_PAUSE_CHECK_TIMER])
    }

    @Test
    fun `Audit D-04 - the skull timer does not tick offline and login re-arms the pause driver at once`() {
        assertFalse(SKULL_ICON_DURATION_TIMER.tickOffline, "the skull only counts down while online")
        assertEquals("skull_icon_duration", SKULL_ICON_DURATION_TIMER.persistenceKey)

        val instanced = newSkulledPlayer(tile = Tile(6500, 100, 0))
        PvpSkull.resumeAfterLogin(instanced)
        assertTrue(instanced.timers.exists(PvpSkull.SKULL_PAUSE_CHECK_TIMER))
        assertTrue(instanced.timers.isPaused(SKULL_ICON_DURATION_TIMER), "the instance pause applies from the first cycle back")
    }

    @Test
    fun `Audit D-04 - a skull saved before the fix is migrated onto the live key at login`() {
        val player = newPlayer(tile = Tile(3100, 3100, 0), home = Tile(3140, 3640, 0))
        player.timers[gg.rsmod.game.model.timer.LEGACY_SKULL_ICON_DURATION_TIMER] = 321
        assertFalse(PvpSkull.isSkulled(player), "the legacy key is not the live skull")

        PvpSkull.resumeAfterLogin(player)

        assertFalse(player.timers.exists(gg.rsmod.game.model.timer.LEGACY_SKULL_ICON_DURATION_TIMER))
        assertEquals(321, player.timers[SKULL_ICON_DURATION_TIMER])
        assertTrue(player.timers.exists(PvpSkull.SKULL_PAUSE_CHECK_TIMER))
    }

    /** DUEL-SKULL-1712: OSRS a duel never skulls (Kronos PlayerCombat.java:1352-1354); the winner left the arena skulled. */
    @Test
    fun `DUEL-SKULL-1712 - hits between the two fighters of one duel never skull or mark aggression`() {
        val home = Tile(3140, 3640, 0)
        val a = newPlayer(tile = home, home = home)
        val b = newPlayer(tile = home, home = home)
        val match = gg.rsmod.plugins.content.activity.duel_arena.DuelArenaMatch(a, b)
        match.stage = gg.rsmod.plugins.content.activity.duel_arena.DuelStage.FIGHTING
        a.attr[gg.rsmod.plugins.content.activity.duel_arena.DUEL_MATCH_ATTR] = match
        b.attr[gg.rsmod.plugins.content.activity.duel_arena.DUEL_MATCH_ATTR] = match

        PvpSkull.markAggression(a, b) // Combat.kt marks at the swing
        PvpSkull.onHitRegistered(a, b)
        PvpSkull.onHitRegistered(b, a)

        assertFalse(PvpSkull.isSkulled(a), "duel opener must not be skulled")
        assertFalse(PvpSkull.isSkulled(b), "duel opponent must not be skulled")
        assertFalse(PvpSkull.isRetaliation(b, a), "no PvP aggressor recorded inside a duel")
        assertEquals(null, PvpSkull.cyclesSincePvpHit(b))

        // A third player outside this duel is still an ordinary unprovoked attack.
        val bystander = newPlayer(tile = home, home = home)
        PvpSkull.onHitRegistered(a, bystander)
        assertTrue(PvpSkull.isSkulled(a))
    }

    @Test
    fun `DUEL-SKULL-1712 - a duel still being configured does not exempt the pair`() {
        val home = Tile(3140, 3640, 0)
        val a = newPlayer(tile = home, home = home)
        val b = newPlayer(tile = home, home = home)
        val match = gg.rsmod.plugins.content.activity.duel_arena.DuelArenaMatch(a, b)
        a.attr[gg.rsmod.plugins.content.activity.duel_arena.DUEL_MATCH_ATTR] = match
        b.attr[gg.rsmod.plugins.content.activity.duel_arena.DUEL_MATCH_ATTR] = match

        PvpSkull.onHitRegistered(a, b)
        assertTrue(PvpSkull.isSkulled(a))
    }

    private fun newSkulledPlayer(tile: Tile): Player {
        val home = Tile(3140, 3640, 0)
        val player = newPlayer(tile = tile, home = home)
        player.timers[SKULL_ICON_DURATION_TIMER] = PvpSkull.SKULL_DURATION_CYCLES
        return player
    }

    private fun newPlayer(
        tile: Tile,
        home: Tile,
    ): Player {
        val gameContext = mockk<GameContext>(relaxed = true)
        every { gameContext.home } returns home

        val world = mockk<World>(relaxed = true)
        every { world.gameContext } returns gameContext

        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.tile } returns tile
        every { player.entityType } returns EntityType.PLAYER
        every { player.isOnline } returns true
        every { player.invisible } returns false
        every { player.lock } returns LockState.NONE
        every { player.combatLevel } returns 100
        every { player.inventory } returns ItemContainer(DEFINITIONS, gg.rsmod.game.model.container.key.INVENTORY_KEY)
        every { player.equipment } returns ItemContainer(DEFINITIONS, EQUIPMENT_KEY)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        return player
    }

    companion object {
        private val DEFINITIONS = gg.rsmod.game.fs.DefinitionSet()
    }
}
