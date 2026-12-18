package gg.rsmod.plugins.content.npcs

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Nachtrun 18-12 (lead, CONTENT-GETEST-1812 punt 6): the six slayer monsters that never had a test - Dust devil, Turoth,
 * Cave horror, Mutated bloodveld, Crawling hand, Killerwatt - equal the OSRS Wiki infoboxes
 * (donor: weirdgloop osrs-dps-calc cdn/json/monsters.json = Wiki data; osrsbox monsters-complete for the older rows).
 */
class SlayerMonstersOsrsTests {
    private val defs = ObjectMapper().readTree(File("../../data/cfg/npcs/combat-defs.json"))
    private val attacks = ObjectMapper().readTree(File("../../data/cfg/npcs/npc-attacks.json"))

    private fun def(id: Int): JsonNode = defs.first { it["id"].asInt() == id }

    private fun stats(id: Int, hp: Int, att: Int, str: Int, defence: Int, mage: Int, range: Int, max: Int, slayer: Int, xp: Int) {
        val d = def(id)
        assertEquals(hp * 10, d["lifepoints"].asInt(), "$id hitpoints")
        assertEquals(listOf(att, str, defence, mage, range), listOf("attack", "strength", "defence", "magic", "ranged").map { d[it].asInt() }, "$id levels")
        assertEquals(max, d["max_hit"].asInt(), "$id max hit")
        assertEquals(slayer, d["slayer_req"].asInt(), "$id slayer level")
        assertEquals(xp, d["slayer_xp"].asInt(), "$id slayer xp")
        assertEquals(0, d["bonuses"]["strength_bonus"].asInt(), "$id strength bonus")
        assertEquals(0, d["bonuses"]["ranged_strength_bonus"].asInt(), "$id ranged strength bonus")
    }

    private fun hits(id: Int): List<JsonNode> = attacks.first { it["id"].asInt() == id }["attacks"].flatMap { it["hits"] }

    @Test
    fun `dust devil has no ranged strength bonus and hits 8 with a face mask`() {
        stats(1624, 105, 105, 70, 40, 1, 1, 8, 65, 105)
        assertEquals(80, hits(1624).first()["max"].asInt())
    }

    @Test
    fun `turoths equal the wiki per size`() {
        stats(1623, 81, 58, 88, 88, 1, 1, 10, 55, 81)
        stats(1626, 79, 56, 86, 86, 1, 1, 10, 55, 79)
        stats(1627, 77, 54, 84, 84, 1, 1, 9, 55, 77)
        stats(1628, 76, 53, 83, 83, 1, 1, 9, 55, 76)
        stats(1629, 80, 57, 87, 87, 1, 1, 10, 55, 80)
        stats(1630, 80, 57, 87, 87, 1, 1, 10, 55, 80)
        listOf(1623, 1626, 1627, 1628, 1629, 1630).forEach { id ->
            val b = def(id)["bonuses"]
            assertEquals(20, b["defence_slash"].asInt(), "$id slash defence")
            assertEquals(20, b["defence_crush"].asInt(), "$id crush defence")
        }
    }

    @Test
    fun `cave horror is magical melee with max hit 9`() {
        (4353..4357).forEach { stats(it, 55, 80, 77, 62, 80, 1, 9, 58, 55) }
        hits(4355).forEach { assertEquals("magic", it["defence"].asText()) }
        assertEquals(90, hits(4355).first()["max"].asInt())
    }

    @Test
    fun `mutated bloodveld is a magical melee level 123 hitting 12`() {
        listOf(7642, 7643).forEach { id ->
            stats(id, 170, 110, 115, 30, 1, 1, 12, 50, 170)
            assertEquals(123, def(id)["combat_level"].asInt())
            val row = attacks.first { it["id"].asInt() == id }
            assertEquals(1, row["attack_range"].asInt(), "$id attacks from melee distance")
            hits(id).forEach { h ->
                assertEquals("melee", h["offense"].asText(), "$id Protect from Melee blocks it")
                assertEquals("magic", h["defence"].asText(), "$id rolls against magic defence")
                assertEquals(120, h["max"].asInt())
            }
        }
    }

    @Test
    fun `crawling hand has no strength bonus`() {
        stats(10694, 16, 8, 4, 4, 1, 1, 1, 5, 16)
    }

    @Test
    fun `killerwatt equals the wiki bonuses`() {
        listOf(3201, 3202).forEach { id ->
            stats(id, 51, 50, 50, 40, 67, 67, 6, 37, 51)
            val b = def(id)["bonuses"]
            listOf("attack_stab", "attack_slash", "attack_crush").forEach { assertEquals(30, b[it].asInt(), "$id $it") }
            listOf("defence_stab", "defence_slash", "defence_crush").forEach { assertEquals(10, b[it].asInt(), "$id $it") }
            assertEquals(20, b["defence_magic"].asInt())
            assertEquals(-10, b["defence_ranged"].asInt())
        }
    }

    // SLAYER6-OSRS-1812/02: drops = OSRS Wiki dropsline 20261216 (slots per 100000, 1/128 = 781).
    private val drops = ObjectMapper().readTree(File("../../data/cfg/npcs/drop-tables.json"))

    private fun drop(npc: Int, item: Int, qty: Int, slots: Int, section: String = "main", noted: Boolean = false) {
        val table = drops.firstOrNull { it["id"].asInt() == npc } ?: throw AssertionError("npc $npc has no drop table")
        val row = table[section].firstOrNull { it["item"].asInt() == item && it["min"].asInt() == qty }
            ?: throw AssertionError("npc $npc misses item $item x$qty in $section")
        assertEquals(slots, row["slots"].asInt(), "npc $npc item $item x$qty rate")
        assertEquals(noted, row["noted"].asBoolean(), "npc $npc item $item noted")
    }

    @Test
    fun `slayer monster drops equal the wiki`() {
        drop(1624, 562, 65, 5469)
        drop(1624, 566, 15, 3125)
        drop(1624, 1357, 1, 2344)
        drop(1624, 2361, 4, 781, noted = true)
        drop(1624, 23755, 1, 25)
        (4353..4357).forEach { npc ->
            drop(npc, 1355, 1, 2344)
            drop(npc, 8901, 1, 195)
            drop(npc, 25380, 3, 258)
        }
        listOf(1623, 1626, 1627, 1628, 1629, 1630).forEach { npc ->
            drop(npc, 1355, 1, 2326)
            drop(npc, 13290, 1, 200)
            drop(npc, 4113, 1, 195)
            drop(npc, 22958, 1, 775)
        }
        ((1648..1657) + 10694).forEach { npc ->
            drop(npc, 3008, 1, 10156)
            listOf(2912, 2922, 2932, 2942).forEach { drop(npc, it, 1, 1562) }
            drop(npc, 7975, 1, 200, section = "tertiary")
        }
        drop(7643, 2363, 1, 92)
        drop(7643, 565, 30, 10156)
        drops.forEach { t ->
            if (t["id"].asInt() in listOf(1624, 1623, 1648, 4353, 7642, 7643)) {
                assert(t["main"].sumOf { it["slots"].asInt() } <= 100000) { "npc ${t["id"]} main table over 100000 slots" }
            }
        }
    }
}
