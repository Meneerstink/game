package gg.rsmod.plugins.content.items.osrs

import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** DONATOR-WAPENS-CHECK punt 09: The dogsword (Deadman Mode) next to the OSRS Wiki (rules in [Dogsword]). */
class DogswordTests {
    private fun row(id: Int): String {
        val lines = File("../../data/cfg/items.yml").readLines()
        val start = lines.indexOf("- id: $id")
        assertTrue(start >= 0, "items.yml has no row $id")
        val end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("- id:") } ?: lines.size
        return lines.subList(start, end).joinToString("\n")
    }

    @Test
    fun `items yml carries the Wiki infobox of The dogsword (Deadman Mode)`() {
        val r = row(Dogsword.ITEM)
        listOf(
            "name: \"The dogsword\"",
            "examine: \"A dog couldn't wield a sword this powerful.\"",
            "tradeable: true",
            "weight: 10.0",
            "equip_slot: 3",
            "equip_type: 5",
            "weapon_type: 7",
            "attack_speed: 6",
            "attack_slash: 132",
            "attack_crush: 80",
            "melee_strength: 132",
            "prayer: 8",
            "'level': 60",
        ).forEach { assertTrue(it in r, "row ${Dogsword.ITEM} misses '$it'") }
        assertTrue("name: \"The dogsword\"" in row(Dogsword.NOTE))
    }

    @Test
    fun `Power of the Gods costs 60 percent and carries the five godsword parts`() {
        assertEquals(60, Dogsword.SPECIAL_ENERGY)
        assertEquals(2.0, Dogsword.SPECIAL_ACCURACY)
        // Saradomin: 50 % / 25 % with the SGS minimums.
        assertEquals(30, Dogsword.saradominHeal(60))
        assertEquals(15, Dogsword.saradominPrayer(60))
        assertEquals(10, Dogsword.saradominHeal(4))
        assertEquals(5, Dogsword.saradominPrayer(4))
        // Bandos: 30 damage drains Defence 25 to 0 and spills 5 into Strength.
        assertContentEquals(intArrayOf(0, 94, 99), Dogsword.bandosDrain(intArrayOf(25, 99, 99), 30))
        // Ancient: PvP 15 damage and heal at most 10; PvM 25 / 25.
        assertEquals(15, Dogsword.sacrificeDamage(targetIsPlayer = true))
        assertEquals(25, Dogsword.sacrificeDamage(targetIsPlayer = false))
        assertEquals(10, Dogsword.sacrificeHeal(99, targetIsPlayer = true, dealt = 15))
        assertEquals(25, Dogsword.sacrificeHeal(500, targetIsPlayer = false, dealt = 25))
        assertEquals(3, Dogsword.sacrificeHeal(99, targetIsPlayer = true, dealt = 3))
    }

    @Test
    fun `against a player the parts count for half, against a monster they stay OSRS`() {
        assertEquals(1.5, Dogsword.accuracy(targetIsPlayer = true))
        assertEquals(2.0, Dogsword.accuracy(targetIsPlayer = false))
        assertEquals(16, Dogsword.freezeTicks(targetIsPlayer = true))
        assertEquals(32, Dogsword.freezeTicks(targetIsPlayer = false))
        assertEquals(27 to 25, Dogsword.armadylBonus(targetIsPlayer = true))
        assertEquals(5 to 4, Dogsword.armadylBonus(targetIsPlayer = false))
        assertEquals(30, Dogsword.effectDamage(targetIsPlayer = true, dealt = 60))
        assertEquals(60, Dogsword.effectDamage(targetIsPlayer = false, dealt = 60))
    }

    @Test
    fun `the special shows the five OSRS god trails, not the Armadyl godsword gold`() {
        // DONATOR-WAPENS-CHECK/10: OSRS Wiki video 'Echo slash' = cyan -> blue -> purple arc (LEAGUE_5_THE_GODSWORD_TRAIL_1..5).
        assertContentEquals(intArrayOf(3526, 3527, 3528, 3529, 3530), Dogsword.TRAILS)
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/dogsword.plugin.kts")
        if (plugin.isFile) {
            val text = plugin.readText()
            assertTrue("Dogsword.TRAILS" in text, "special plays the trails")
            assertTrue("graphic(2113)" !in text, "no Armadyl godsword special gfx")
        }
    }

    /** DOGSWORD-SACRIFICE-TICKS: the target gets 8 world ticks to escape (Zenyte SpecialAttack.java:1137-1164), not 7. */
    @Test
    fun `the blood sacrifice resolves eight world ticks after the special`() {
        assertEquals(9, Dogsword.SACRIFICE_QUEUE_WAIT)
        val script = File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/dogsword.plugin.kts").readText()
        assertTrue("wait(Dogsword.SACRIFICE_QUEUE_WAIT)" in script && "wait(Dogsword.MARK_TICKS)" !in script)
        val set = gg.rsmod.game.model.queue.impl.WorldQueueTaskSet()
        var resolvedOnTick = -1
        var tick = 0
        // tick 0 = the special: the world queue is created by the player's attack, then the world cycle of that same tick runs.
        set.queue(Any(), kotlinx.coroutines.Dispatchers.Unconfined, gg.rsmod.game.model.queue.TaskPriority.STANDARD, block = {
            wait(Dogsword.SACRIFICE_QUEUE_WAIT)
            resolvedOnTick = tick
        })
        while (tick <= 12 && resolvedOnTick < 0) {
            set.cycle()
            if (resolvedOnTick < 0) tick++
        }
        assertEquals(Dogsword.MARK_TICKS, resolvedOnTick, "OSRS/Zenyte: 8 ticks to escape, not 7")
    }
}
