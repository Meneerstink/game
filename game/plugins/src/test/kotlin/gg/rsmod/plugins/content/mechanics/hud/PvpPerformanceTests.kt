package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.PrayerIcon
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * RUNELITE-PLUGINS-12 punt 10: PvP Performance Tracker, server half. Every player-on-player attack counts for both sides,
 * off-pray = the defender's overhead did not block the style, deserved damage = accuracy x max / 2, a fight ends at a death
 * (won/lost) or after 21 s without an attack, and finished fights are kept for the history panel.
 */
class PvpPerformanceTests {
    private var now = 1_000_000L
    private val world = mockk<World>(relaxed = true)

    private val praying = mutableSetOf<String>()

    init {
        PvpPerformance.clock = { now }
        PvpPerformance.offensiveCheck = { p, _ -> p.username in praying }
        PvpPerformance.robeCheck = { p -> robes[p.username] ?: (false to false) }
    }

    private val robes = mutableMapOf<String, Pair<Boolean, Boolean>>()

    @AfterTest fun clock() {
        PvpPerformance.clock = System::currentTimeMillis
        PvpPerformance.offensiveCheck = { p, s -> PvpPerformance.offensivePray(p, s) }
        PvpPerformance.robeCheck = { p -> PvpPerformance.robes(p) }
    }

    @Test fun `hits on robes count range and melee attacks the defender took in robes, never magic`() {
        val a = player("alice")
        val b = player("bob")
        robes["bob"] = true to false // robe bottom, armoured top
        val s = PvpPerformance.attack(a, b, CombatClass.RANGED, 30.0, landed = true)!!
        PvpPerformance.attack(a, b, CombatClass.MAGIC, 30.0, landed = true)
        robes["bob"] = true to true
        PvpPerformance.attack(a, b, CombatClass.MELEE, 30.0, landed = false)
        assertEquals(0, s.first.robeBottom + s.first.robeTop, "alice was never hit")
        PvpPerformance.died(b, a)
        val bob = fights(b).single().split("|")
        assertTrue(bob[5].endsWith(",2,1,1"), "bob took 2 range/melee hits in a robe bottom, 1 in a robe top, 1 in both: ${bob[5]}")
        assertTrue(fights(a).single().split("|")[6].endsWith(",2,1,1"), "alice's history shows the same for her opponent")
    }

    private fun player(name: String): Player {
        val p = mockk<Player>(relaxed = true)
        every { p.attr } returns AttributeMap()
        every { p.username } returns name
        every { p.world } returns world
        every { p.prayerIcon } returns -1
        every { world.getPlayerForName(name) } returns p
        return p
    }

    private fun fights(p: Player) = PvpPerformance.load(p)

    @Test fun `off-pray deserved damage and magic hits count for both fighters`() {
        val a = player("alice")
        val b = player("bob")
        every { b.prayerIcon } returns PrayerIcon.PROTECT_FROM_MELEE.id
        PvpPerformance.noteAccuracy(a, 0.5)
        val s1 = PvpPerformance.attack(a, b, CombatClass.MAGIC, 30.0, landed = true)!!
        PvpPerformance.landed(a, b, s1, 24)
        PvpPerformance.noteAccuracy(a, 0.8)
        praying += "alice"
        PvpPerformance.attack(a, b, CombatClass.MELEE, 40.0, landed = false)
        val (mine, theirs) = s1
        assertEquals(2, mine.attacks)
        assertEquals(1, mine.offPray, "magic was off-pray, melee was prayed")
        assertEquals(0.5 * 15 + 0.8 * 20, mine.deserved, 1e-9)
        assertEquals(24, mine.dealt)
        assertEquals(1, mine.magicAttacks); assertEquals(1, mine.magicHits); assertEquals(0.5, mine.magicExpected, 1e-9)
        assertEquals(1, mine.offensivePray, "only the melee attack had the offensive prayer on")
        assertEquals(mine.encode(), theirs.encode(), "bob sees the same numbers for his opponent")
    }

    @Test fun `a death ends the fight as won and lost and saves it`() {
        val a = player("alice")
        val b = player("bob")
        PvpPerformance.attack(a, b, CombatClass.RANGED, 20.0, landed = true)
        PvpPerformance.died(b, a)
        assertTrue(fights(a).single().split("|")[4] == "1", fights(a).toString())
        assertTrue(fights(b).single().split("|")[4] == "2", fights(b).toString())
        assertTrue(fights(a).single().startsWith("${now}|bob|"))
    }

    @Test fun `21 seconds without an attack starts a new fight`() {
        val a = player("alice")
        val b = player("bob")
        PvpPerformance.attack(a, b, CombatClass.MELEE, 20.0, landed = true)
        now += PvpPerformance.NEW_FIGHT_DELAY_MS + 1
        val second = PvpPerformance.attack(a, b, CombatClass.MELEE, 20.0, landed = true)!!
        assertEquals(1, second.first.attacks)
        assertEquals("3", fights(a).single().split("|")[4], "the old fight ended without a death")
    }

    @Test fun `heal counts only inside an active fight and plugin off records nothing`() {
        val a = player("alice")
        val b = player("bob")
        PvpPerformance.healed(a, 20)
        val s = PvpPerformance.attack(a, b, CombatClass.MELEE, 20.0, landed = true)!!
        PvpPerformance.healed(a, 18)
        assertEquals(18, s.first.hpHealed)
        val c = player("carol")
        ClientHudConfig.set(c, "pvpperformancetracker.enabled", "false")
        PvpPerformance.attack(c, b, CombatClass.MELEE, 20.0, landed = true)
        PvpPerformance.died(c, b)
        assertNull(fights(c).firstOrNull())
    }
}
