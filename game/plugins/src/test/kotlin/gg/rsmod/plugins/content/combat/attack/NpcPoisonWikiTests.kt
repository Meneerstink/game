package gg.rsmod.plugins.content.combat.attack

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * TESTPLAN-3012 part 20: the poison a monster starts with, next to "poisonous" of its OSRS Wiki infobox (31-12-2026). Only the attack rows
 * poison a player; tribesmen, kalphite soldiers and young sea snakes had 0 there and never poisoned anyone, and spinolyps started at 20.
 */
class NpcPoisonWikiTests {
    private val rows =
        NpcAttacks.run {
            load(File("../../data/cfg/npcs/npc-attacks.json")) // rows() is empty when no other test loaded the table first
            rows().associateBy { it.id }
        }

    /** The starting damage is a tenth of the row's value ([NpcAttacks]' impact section). */
    private fun start(id: Int): Int = rows.getValue(id).attacks.maxOf { it.poison } / 10

    @Test
    fun `monsters poison with the damage of the wiki`() {
        mapOf(
            191 to 11, // Tribesman
            1154 to 4, // Kalphite Soldier
            1155 to 6, // Kalphite Guardian
            3939 to 7, // Sea Snake Young
            3940 to 5, // Sea Snake Hatchling
            2892 to 6, 2894 to 6, // Spinolyp
            134 to 6, // Poison spider
            108 to 3, // Poison Scorpion
            1600 to 8, // Cave crawler
            1831 to 3, // Cave slime
            1477 to 1, 1478 to 1, // Scorpion and Jungle spider of Ape Atoll
            62 to 0, // Jungle spider: "Unlike other jungle monsters and their Ape Atoll counterpart, they are not poisonous."
            3666 to 0, // Confusion beast
        ).forEach { (id, damage) -> assertEquals(damage, start(id), "${rows.getValue(id).name} $id") }
    }

    @Test
    fun `the spinolyp script poisons for the same 6`() {
        val source = File("src/main/kotlin/gg/rsmod/plugins/content/combat/scripts/impl/SpinolypCombatScript.kt").readText()
        assertTrue("private const val POISON_DAMAGE = 6 " in source)
    }
}
