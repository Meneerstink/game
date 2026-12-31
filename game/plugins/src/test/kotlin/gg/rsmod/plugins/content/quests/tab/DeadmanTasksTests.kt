package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.quests.tab.DeadmanTasks.Tier
import gg.rsmod.plugins.content.quests.tab.DeadmanTasks.Track
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** TESTPLAN-3012 part 134: the Deadman Tasks list, its counters, its one-time pay and what stays after a relog. */
class DeadmanTasksTests {
    @Test
    fun `every task says the number it asks for and pays its tier`() {
        assertEquals(DeadmanTasks.TASKS.size, DeadmanTasks.TASKS.map { it.id }.toSet().size, "one id each")
        val pay = mapOf(Tier.EASY to 5, Tier.MEDIUM to 10, Tier.HARD to 15, Tier.ELITE to 25)
        for (task in DeadmanTasks.TASKS) {
            assertEquals(pay.getValue(task.tier), task.dp, task.id)
            val numbers = Regex("\\d[\\d,]*").findAll(task.name + " " + task.description).map { it.value.replace(",", "").toInt() }.toList()
            if (task.target > 1) assertTrue(task.target in numbers, "${task.id}: '${task.name} / ${task.description}' asks ${task.target}")
        }
    }

    @Test
    fun `every monster a task names exists in the cache`() {
        val defs = SummoningTestCache.definitions
        val names = (0 until defs.getCount(NpcDef::class.java)).mapNotNull { defs.getNullable(NpcDef::class.java, it)?.name?.lowercase() }.toSet()
        val missing = DeadmanTasks.TASKS.flatMap { it.npcs }.toSet() - names
        assertTrue(missing.isEmpty(), "never countable: $missing")
        assertTrue(DeadmanTasks.TASKS.filter { it.track == Track.KILLS }.all { it.npcs.isNotEmpty() })
    }

    @Test
    fun `a kill counts only for its own tasks and each task pays once`() {
        val player = player()
        DeadmanTasks.onNpcKilled(player, "Goblin")
        assertEquals(0, points(player), "no task asks for a goblin")
        DeadmanTasks.onNpcKilled(player, "King Black Dragon")
        assertEquals(setOf("e_kbd1"), DeadmanTasks.done(player))
        assertEquals(5, points(player))
        repeat(23) { DeadmanTasks.onNpcKilled(player, "King Black Dragon") }
        assertEquals(24, DeadmanTasks.progress(player, task("m_kbd25")))
        assertEquals(5, points(player), "24 of 25: not yet")
        DeadmanTasks.onNpcKilled(player, "King Black Dragon")
        assertEquals(15, points(player), "25 of 25 pays the medium task")
        repeat(30) { DeadmanTasks.onNpcKilled(player, "King Black Dragon") }
        assertEquals(15, points(player), "a finished task never pays again")
        assertEquals(55, DeadmanTasks.progress(player, task("el_kbd250")), "the elite one keeps counting")
    }

    @Test
    fun `a player kill counts for skulled and multi only when it was`() {
        val player = player()
        DeadmanTasks.onPvpKill(player, victimSkulled = false, multi = false)
        assertEquals(setOf("e_pk1"), DeadmanTasks.done(player))
        assertEquals(0, DeadmanTasks.progress(player, task("m_pkskull3")))
        assertEquals(0, DeadmanTasks.progress(player, task("m_pkmulti3")))
        DeadmanTasks.onPvpKill(player, victimSkulled = true, multi = true)
        assertEquals(1, DeadmanTasks.progress(player, task("m_pkskull3")))
        assertEquals(1, DeadmanTasks.progress(player, task("m_pkmulti3")))
        assertEquals(2, DeadmanTasks.progress(player, task("m_pk5")))
    }

    @Test
    fun `progress and finished tasks are still there after a relog`() {
        val before = player()
        repeat(3) { DeadmanTasks.onNpcKilled(before, "King Black Dragon") }
        val after = player()
        // Only what the save keeps: the attributes with a persistence key.
        listOf(DeadmanTasks.PROGRESS, DeadmanTasks.DONE).forEach { key ->
            assertTrue(key.persistenceKey != null)
            after.attr[key] = before.attr[key]!!
        }
        assertEquals(3, DeadmanTasks.progress(after, task("m_kbd25")))
        DeadmanTasks.onNpcKilled(after, "King Black Dragon")
        assertEquals(4, DeadmanTasks.progress(after, task("m_kbd25")))
        assertEquals(0, points(after), "the easy task was already paid before the relog")
    }

    @Test
    fun `the last task of a tier pays that tier's bonus once`() {
        for ((tier, bonus) in mapOf(Tier.EASY to 25, Tier.MEDIUM to 50, Tier.HARD to 75, Tier.ELITE to 100)) {
            val player = player()
            val tasks = DeadmanTasks.tierTasks(tier)
            player.attr[DeadmanTasks.DONE] = tasks.drop(1).joinToString(";") { it.id }
            DeadmanTasks.check(player)
            assertEquals(0, points(player), "$tier: one still open")
            assertFalse(player.attr[DeadmanTasks.BONUSES].orEmpty().contains(tier.name))
            player.attr[DeadmanTasks.DONE] = tasks.joinToString(";") { it.id }
            repeat(2) { DeadmanTasks.check(player) }
            assertEquals(bonus, points(player), "$tier")
        }
    }

    private fun task(id: String) = DeadmanTasks.TASKS.single { it.id == id }

    private fun points(player: Player) = player.attr[StoreCatalogue.Currency.DEADMAN.attr] ?: 0

    private fun player(): Player {
        val p = mockk<Player>(relaxed = true)
        every { p.username } returns "task_tester"
        every { p.attr } returns AttributeMap()
        every { p.combatLevel } returns 3
        return p
    }
}
