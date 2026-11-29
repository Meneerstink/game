package gg.rsmod.plugins.content.activity.toa.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** N462: ToA invocation selection rules (OSRS cache 2686 enum 4664; groups/requirements from 10-invocations.txt). */
class ToaInvocationTableTests {
    private val t = ToaInvocationTable

    @Test
    fun `44 standard invocations in enum order, no Leagues entries`() {
        assertEquals(44, t.ENTRIES.size)
        assertEquals((0 until 44).toList(), t.ENTRIES.map { it.order })
        assertFalse(t.ENTRIES.any { it.name.startsWith("Blazing Tombs") })
    }

    @Test
    fun `exclusive groups keep one choice`() {
        var s = t.toggle(emptySet(), "Try Again")
        s = t.toggle(s, "Hardcore Run")
        assertEquals(setOf("Hardcore Run"), s)
        s = t.toggle(s, "Pathseeker")
        s = t.toggle(s, "Pathmaster")
        assertEquals(setOf("Hardcore Run", "Pathmaster"), s)
        s = t.toggle(s, "Walk the Path") // category 9, not exclusive with Path Level
        assertTrue("Walk the Path" in s && "Pathmaster" in s)
    }

    @Test
    fun `requirements need their parent and fall with it`() {
        assertEquals(emptySet(), t.toggle(emptySet(), "Insanity"))
        var s = t.toggle(emptySet(), "Overclocked")
        s = t.toggle(s, "Overclocked 2")
        s = t.toggle(s, "Insanity")
        assertEquals(setOf("Overclocked", "Overclocked 2", "Insanity"), s)
        s = t.toggle(s, "Overclocked") // dropping the root drops the chain
        assertEquals(emptySet(), s)
        s = t.toggle(t.toggle(t.toggle(emptySet(), "Not Just a Head"), "Arterial Spray"), "Blood Thinners")
        assertEquals(setOf("Not Just a Head", "Arterial Spray", "Blood Thinners"), s)
        assertEquals(emptySet(), t.toggle(s, "Not Just a Head"))
    }

    @Test
    fun `summary follows toa_summary_string`() {
        val (left0, right0) = t.summary(emptySet())
        assertTrue("Attempts Allowed: Unlimited" in left0 && "Time Limit: None" in left0 && "Mid-Raid Supplies: Fully Available" in left0)
        assertTrue("Initial Path Level Ups: No Paths" in left0 && "Akkha: 0 Modifiers" in left0)
        assertTrue("Enemy Hitpoints: Default" in right0 && "Prayer Effectiveness: 100%" in right0 && "Food: Enabled" in right0)
        val s = setOf("Hardcore Run", "Walk for It", "No Help Needed", "Pathfinder", "Walk the Path", "Quiet Prayers", "On a Diet",
            "Overly Draining", "Double Trouble", "Insanity", "Overclocked", "Overclocked 2")
        val (left, right) = t.summary(s)
        assertTrue("Attempts Allowed: 1<br>" in left && "Time Limit: 40:00" in left && "Mid-Raid Supplies: 10% Available" in left)
        assertTrue("Initial Path Level Ups: 2 Paths" in left && "Mid-Raid Path Level Ups: Enabled" in left)
        assertTrue("Akkha: 1 Modifier<br>" in left && "The Wardens: 3 Modifiers" in left)
        val level = t.raidLevel(s)
        assertTrue("Enemy Hitpoints: +${level * 4 / 10}%" in right && "Enemy Damage: +${minOf(level * 4 / 10, 150)}%" in right)
        assertTrue("Prayer Effectiveness: 90%" in right && "Food: Disabled" in right && "Healing Potions: Enabled" in right)
        assertTrue("Special Attacks: Use 100% of your energy." in right)
    }

    @Test
    fun `path level comes from Pathseeker Pathfinder Pathmaster`() {
        fun level(vararg inv: String) = gg.rsmod.plugins.content.activity.toa.ToaRaidProgress(
            gg.rsmod.plugins.content.activity.toa.ToaRaidSettings(t.raidLevel(inv.toSet()), inv.toSet()))
            .pathLevel(gg.rsmod.plugins.content.activity.toa.ToaPath.HET)
        assertEquals(0, level()); assertEquals(1, level("Pathseeker")); assertEquals(2, level("Pathfinder"))
        assertEquals(3, level("Pathmaster", "Walk the Path")) // Walk the Path adds only after a completed path
    }

    @Test
    fun `time limit lowers the reward raid level only when the target time is missed`() {
        val inv = setOf("Walk for It", "Hardcore Run")
        val progress = gg.rsmod.plugins.content.activity.toa.ToaRaidProgress(
            gg.rsmod.plugins.content.activity.toa.ToaRaidSettings(t.raidLevel(inv), inv))
        assertEquals(40, progress.timeLimit!!.minutes); assertEquals(20, progress.timeLimit!!.penalty)
        assertEquals(50, t.timeLimit(setOf("Sprint for It"))!!.penalty); assertEquals(null, t.timeLimit(setOf("Try Again")))
        progress.challenge(gg.rsmod.plugins.content.activity.toa.ToaPath.HET, 100) // timer starts on the first path
        assertEquals(false, progress.timeLimitFailed(100 + 4000)); assertEquals(35, progress.rewardRaidLevel(100 + 4000))
        assertEquals(true, progress.timeLimitFailed(100 + 4001)); assertEquals(15, progress.rewardRaidLevel(100 + 4001))
        val low = gg.rsmod.plugins.content.activity.toa.ToaRaidProgress(
            gg.rsmod.plugins.content.activity.toa.ToaRaidSettings(10, setOf("Walk for It")))
        low.challenge(gg.rsmod.plugins.content.activity.toa.ToaPath.HET, 0)
        assertEquals(0, low.rewardRaidLevel(5000)) // never below 0
    }

    @Test
    fun `icons per category and the three restrictions`() {
        assertEquals(4592, t.icon(t.byName("Try Again")!!, true)); assertEquals(4616, t.icon(t.byName("Try Again")!!, false))
        assertEquals(4603, t.icon(t.byName("On a Diet")!!, true)); assertEquals(4621, t.icon(t.byName("Dehydration")!!, false))
        assertEquals(4591, t.icon(t.byName("Insanity")!!, true)); assertEquals(4613, t.icon(t.byName("Boulderdash")!!, false))
    }

    @Test
    fun `raid level and mode borders`() {
        assertEquals(0, t.raidLevel(emptySet()))
        assertEquals(25 + 25 + 40 + 50 + 50, t.raidLevel(setOf("Hardcore Run", "Sprint for It", "No Help Needed", "Walk the Path", "Pathmaster")))
        assertEquals("Entry", t.mode(149)); assertEquals("Normal", t.mode(150)); assertEquals("Normal", t.mode(299)); assertEquals("Expert", t.mode(300))
        assertEquals(600, t.ENTRIES.groupBy { it.category }.entries.sumOf { (cat, list) ->
            if (cat in setOf(3, 4, 5, 6)) list.maxOf { it.raidLevel } else list.sumOf { it.raidLevel }
        })
    }
}
