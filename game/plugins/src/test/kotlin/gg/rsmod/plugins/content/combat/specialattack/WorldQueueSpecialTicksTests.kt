package gg.rsmod.plugins.content.combat.specialattack

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.queue.impl.WorldQueueTaskSet
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * WORLDQUEUE-SPECIAL-TICK-REST: a world.queue started by a player's special is invoked and counted on the special's own world
 * cycle (WorldQueueTaskSet.cycle: resume + task.cycle in one pass), so only its FIRST wait(N) resolves N-1 ticks later. The same
 * fix as DOGSWORD-SACRIFICE-TICKS / GEAR-ANCIENT-SACRIFICE-TICKS for the rest of the specials.
 */
class WorldQueueSpecialTicksTests {
    private val dir = "src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons"

    private fun script(name: String) = File("$dir/$name").readText()

    /** Runs [block] as a special's world task (tick 0 = the special's cycle) and returns the ticks [mark] was called on. */
    private fun ticks(block: suspend QueueTask.(mark: () -> Unit) -> Unit): List<Int> {
        val set = WorldQueueTaskSet()
        val marks = mutableListOf<Int>()
        var tick = 0
        set.queue(Any(), kotlinx.coroutines.Dispatchers.Unconfined, TaskPriority.STANDARD, block = { block(this) { marks += tick } })
        while (tick <= 60) {
            set.cycle()
            tick++
        }
        return marks
    }

    @Test
    fun `the first wait of a special's world task loses one tick, later waits do not`() {
        assertEquals(listOf(0), ticks { mark -> wait(1); mark() })
        assertEquals(listOf(1), ticks { mark -> wait(2); mark() })
        assertEquals(listOf(1, 2, 3), ticks { mark -> wait(1); repeat(3) { wait(1); mark() } })
    }

    @Test
    fun `dogsword trail 5 comes one tick after trails 1-4`() {
        val s = script("dogsword.plugin.kts")
        val queued = s.substringAfter("Dogsword.TRAILS.take(4)").substringBefore("Dogsword.TRAILS[4]")
        assertTrue("wait(2)" in queued && "wait(1)" !in queued)
        assertEquals(listOf(1), ticks { mark -> wait(2); mark() })
    }

    @Test
    fun `vine whip hits once per tick after the initial hit, never twice on the special's tick`() {
        val vine = script("melee_specials.plugin.kts").substringAfter("Items.ABYSSAL_VINE_WHIP) {").substringBefore("\n}\n")
        val queued = vine.substringAfter("attacker.world.queue {")
        assertTrue(queued.indexOf("wait(1)") < queued.indexOf("repeat(VINE_HITS)"), "one wait uses up the special's own cycle")
        assertEquals((1..10).toList(), ticks { mark -> wait(1); repeat(10) { wait(1); mark() } })
    }

    @Test
    fun `tentacle poison and ursine bleed resolve with the hit one tick after the special`() {
        val tentacle = script("melee_specials.plugin.kts").substringAfter("Items.ABYSSAL_TENTACLE) {").substringBefore("\n}\n")
        assertTrue("wait(2)" in tentacle.substringAfter("world.queue {").substringBefore("RuinousPowers"))
        val ursine = script("revenant_specials.plugin.kts").substringAfter("val attacker = player\n    world.queue {")
        assertTrue(ursine.trimStart().let { "wait(2)" in it.substringBefore("AGILITY_DRAIN") })
    }

    @Test
    fun `scorching bow bind starts BIND_DELAY_TICKS after the shot`() {
        val bow = script("osrs_bow_specials.plugin.kts")
        assertTrue("wait(ScorchingBow.BIND_DELAY_TICKS + 1)" in bow)
        val delay = gg.rsmod.plugins.content.items.osrs.ScorchingBow.BIND_DELAY_TICKS
        assertEquals(listOf(delay), ticks { mark -> wait(delay + 1); mark() })
    }

    @Test
    fun `enhanced excalibur sanctuary pulses every 4 ticks from the special`() {
        val sanctuary = script("instant_specials.plugin.kts").substringAfter("Items.ENHANCED_EXCALIBUR").substringBefore("/* Dragon battleaxe")
        val queued = sanctuary.substringAfter("p.world.queue {")
        assertTrue(queued.indexOf("wait(1)") < queued.indexOf("repeat(10)"))
        assertEquals((1..10).map { it * 4 }, ticks { mark -> wait(1); repeat(10) { wait(4); mark() } })
    }
}
