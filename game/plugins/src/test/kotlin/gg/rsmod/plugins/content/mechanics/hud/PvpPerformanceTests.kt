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
        assertEquals(listOf("2", "1", "1"), bob[5].split(",").subList(9, 12), "bob took 2 range/melee hits in a robe bottom, 1 in a robe top, 1 in both: ${bob[5]}")
        assertEquals(listOf("2", "1", "1"), fights(a).single().split("|")[6].split(",").subList(9, 12), "alice's history shows the same for her opponent")
    }

    @Test fun `RUNELITE-PLUGINS-12-46 KO chances count attacks that could kill and combine them`() {
        // Donor KO chance: accuracy x P(roll 0..max >= hp). Max 40 into 30 hp at 50% = 0.5 x 11/41; max 20 into 30 hp = no chance.
        assertEquals(0.5 * 11 / 41, PvpPerformance.koChance(0.5, 40.0, 30), 1e-9)
        assertEquals(0.0, PvpPerformance.koChance(1.0, 20.0, 30))
        assertEquals(0.0, PvpPerformance.koChance(1.0, 40.0, 0), "a dead target is no KO chance")
        val a = player("alice")
        val b = player("bob")
        val hp = mutableMapOf("bob" to 30)
        PvpPerformance.hpCheck = { p -> hp[p.username] ?: 99 }
        try {
            PvpPerformance.noteAccuracy(a, 0.5)
            val s = PvpPerformance.attack(a, b, CombatClass.MELEE, 40.0, landed = true)!!
            PvpPerformance.noteAccuracy(a, 1.0)
            PvpPerformance.attack(a, b, CombatClass.MELEE, 20.0, landed = true)
            PvpPerformance.noteAccuracy(a, 1.0)
            PvpPerformance.attack(a, b, CombatClass.MELEE, 59.0, landed = true) // (59-30+1)/60 = 0.5
            assertEquals(2, s.first.koChances, "the 20-max hit could not kill 30 hp")
            val total = 1.0 - (1.0 - 0.5 * 11 / 41) * (1.0 - 0.5)
            assertEquals(total, 1.0 - s.first.noKo, 1e-9)
            PvpPerformance.died(b, a)
            val mine = fights(a).single().split("|")[5].split(",")
            assertEquals(listOf("2", Math.round(total * 10000).toString()), mine.subList(12, 14))
            assertEquals("2", fights(b).single().split("|")[6].split(",")[12], "bob's history shows alice's KO chances")
        } finally {
            PvpPerformance.hpCheck = { p -> p.getCurrentLifepoints() }
        }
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

    @Test fun `RUNELITE-PLUGINS-12-59 a barrage splash on a bystander neither starts a fight nor counts as an attack`() {
        val a = player("alice")
        val b = player("bob")
        val c = player("carol")
        val s1 = PvpPerformance.attack(a, b, CombatClass.MAGIC, 30.0, landed = true)!!
        // The same cast splashes carol (secondary target): no fight with carol, alice's fight with bob goes on.
        PvpPerformance.secondary(a)
        assertEquals(null, PvpPerformance.attack(a, c, CombatClass.MAGIC, 30.0, landed = true))
        assertTrue(fights(a).isEmpty() && fights(c).isEmpty(), "no fight ended or started: ${fights(a)} ${fights(c)}")
        // A cast on carol that splashes bob: bob's damage counts in the alice-bob fight, without an extra attack.
        PvpPerformance.secondary(a)
        val splash = PvpPerformance.attack(a, b, CombatClass.MAGIC, 30.0, landed = true)!!
        PvpPerformance.landed(a, b, splash, 12)
        assertEquals(1, s1.first.attacks, "the splash is not an attack")
        assertEquals(12, s1.first.dealt, "the splash damage on the opponent counts")
        assertEquals(12, s1.second.dealt)
        // The flag is used once: the next attack on carol is a real one (a new fight).
        PvpPerformance.attack(a, c, CombatClass.MAGIC, 30.0, landed = true)
        assertEquals("3", fights(a).single().split("|")[4], "a real attack on another player still switches fights")
    }

    @Test fun `RUNELITE-PLUGINS-12-59 fight log entries per attack, favourite and delete`() {
        val a = player("alice")
        val b = player("bob")
        PvpPerformance.noteAccuracy(a, 0.5)
        val s1 = PvpPerformance.attack(a, b, CombatClass.MAGIC, 30.0, landed = true)!!
        now += 2400
        PvpPerformance.landed(a, b, s1, 24)
        PvpPerformance.noteAccuracy(b, 0.25)
        val s2 = PvpPerformance.attack(b, a, CombatClass.RANGED, 20.0, landed = false)!!
        PvpPerformance.landed(b, a, s2, 0)
        PvpPerformance.died(b, a)
        val saved = fights(a).single()
        val id = saved.split("|")[0].toLong()
        // Alice's log: her magic attack (mine, X, max 30, 50 %, off-pray, 24 dealt) then bob's ranged miss (his, R, 25 %).
        val logs = PvpPerformance::class.java.getDeclaredField("SAVED_LOGS").let { it.isAccessible = true; it.get(PvpPerformance) }
        @Suppress("UNCHECKED_CAST")
        val line = a.attr[logs as gg.rsmod.game.model.attr.AttributeKey<String>]!!
        val entries = line.substringAfter("$id|bob|").split(";")
        assertEquals(2, entries.size, line)
        assertEquals(listOf("0", "1", "X", "30", "50", "1", "24"), entries[0].split(",").take(7), entries[0])
        assertEquals(listOf("2400", "0", "R", "20", "25", "1", "0"), entries[1].split(",").take(7), entries[1])
        // Favourite toggles, delete removes the saved fight, its log and the favourite.
        PvpPerformance.toggleFavourite(a, id, "bob")
        val favs = PvpPerformance::class.java.getDeclaredField("FAVOURITES").let { it.isAccessible = true; it.get(PvpPerformance) }
        @Suppress("UNCHECKED_CAST")
        val favKey = favs as gg.rsmod.game.model.attr.AttributeKey<String>
        assertEquals("$id|bob", a.attr[favKey])
        PvpPerformance.toggleFavourite(a, id, "bob")
        assertEquals("", a.attr[favKey])
        PvpPerformance.toggleFavourite(a, id, "bob")
        PvpPerformance.delete(a, id, "bob")
        assertTrue(fights(a).isEmpty())
        assertEquals("", a.attr[logs])
        assertEquals("", a.attr[favKey])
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
