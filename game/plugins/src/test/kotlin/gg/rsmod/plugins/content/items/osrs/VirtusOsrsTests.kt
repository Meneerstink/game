package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.deadman.DeadmanPlayerFixture
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * OSRS-ONTBREKEND-2012/14a (owner 20-12 'optie 1'): the 667 Virtus is replaced by the imported OSRS Virtus (26018-26020), which
 * Nex drops, the Drop Viewer and the collection log show, and a held 667 piece becomes at login.
 */
class VirtusOsrsTests {
    private val yml = Files.readAllLines(Paths.get("..", "..", "data", "cfg", "items.yml"))

    private fun row(id: Int): List<String> {
        val start = yml.indexOf("- id: $id")
        assertTrue(start >= 0, "items.yml has no row $id")
        val end = (start + 1 until yml.size).firstOrNull { yml[it].startsWith("- id: ") } ?: yml.size
        return yml.subList(start, end).map { it.trim() }
    }

    @Test
    fun `the three OSRS pieces carry the OSRS Wiki stats and requirements`() {
        // OSRS Wiki Virtus mask / robe top / robe bottom: magic attack 8 / 35 / 26, prayer 1 / 2 / 1, 2 % magic damage each,
        // 78 Magic + 75 Defence; head / body / legs slot.
        listOf(
            Triple(VirtusRobes.MASK, "Virtus mask", listOf("equip_slot: 0", "attack_magic: 8", "prayer: 1", "defence_crush: 16")),
            Triple(VirtusRobes.ROBE_TOP, "Virtus robe top", listOf("equip_slot: 4", "attack_magic: 35", "prayer: 2", "defence_crush: 56")),
            Triple(VirtusRobes.ROBE_BOTTOM, "Virtus robe bottom", listOf("equip_slot: 7", "attack_magic: 26", "prayer: 1", "defence_crush: 34")),
        ).forEach { (id, name, fields) ->
            val r = row(id)
            assertEquals("name: \"$name\"", r[1], "$id")
            (fields + listOf("magic_damage: 2.0", "tradeable: true", "skill_reqs: [{'skill': 6, 'level': 78}, {'skill': 1, 'level': 75}]"))
                .forEach { assertTrue(it in r, "$name misses '$it'") }
        }
    }

    @Test
    fun `only the OSRS pieces count for the Ancient Magicks bonus`() {
        assertEquals(setOf(26018, 26019, 26020), VirtusRobes.PIECES)
        assertTrue(VirtusRobes.PIECES.none { gg.rsmod.plugins.content.mechanics.removed.RemovedItems.UNOBTAINABLE_IDS.contains(it) })
    }

    @Test
    fun `Nex drops each piece at the Torva rate and the declared rows stay 3680 of 3840`() {
        val nex = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/godwars/nex.plugin.kts").readText()
        listOf("MASK", "ROBE_TOP", "ROBE_BOTTOM").forEach {
            assertTrue("obj(gg.rsmod.plugins.content.items.osrs.VirtusRobes.$it, slots = 10)" in nex, "$it at 1/384")
        }
        val main = nex.substringAfter("total(3840)").substringBefore("nothing(")
        val slots = Regex("slots = (\\d+)").findAll(main).sumOf { it.groupValues[1].toInt() }
        val nothing = Regex("nothing\\((\\d+)\\)").find(nex)!!.groupValues[1].toInt()
        // total(3840) is the roll denominator and the table is deliberately not filled to it (the removed Pernix/Virtus rows and the
        // Zaryte bow stayed an unfilled tail): the Virtus rows came out of nothing(), so the declared rows + nothing stay 3,680.
        assertEquals(3680, slots + nothing, "rows $slots + nothing $nothing")
        assertTrue(slots + nothing <= 3840)
    }

    @Test
    fun `the Nex collection log page names the OSRS robe bottom`() {
        val pages = File("src/main/kotlin/gg/rsmod/plugins/content/quests/tab/CollectionLogPages.kt").readText()
        val nex = pages.lines().first { it.trim().startsWith("\"nex\" to listOf(") }
        listOf("Virtus mask", "Virtus robe top", "Virtus robe bottom").forEach { assertTrue("\"$it\"" in nex, it) }
    }

    @Test
    fun `a held 667 Virtus piece becomes the OSRS piece at login, before the purge`() {
        val f = DeadmanPlayerFixture()
        (VirtusRobes.FROM_667.keys + VirtusRobes.PIECES).forEach { f.define(it, false) }
        f.inventory[2] = Item(Items.VIRTUS_MASK)
        f.bank[0] = Item(Items.VIRTUS_ROBE_TOP_BROKEN)
        f.equipment[7] = Item(Items.VIRTUS_ROBE_LEGS_20169)
        assertEquals(3, VirtusRobes.migrate(f.player))
        assertEquals(VirtusRobes.MASK, f.inventory[2]?.id)
        assertEquals(VirtusRobes.ROBE_TOP, f.bank[0]?.id)
        assertEquals(VirtusRobes.ROBE_BOTTOM, f.equipment[7]?.id)
        assertEquals(0, VirtusRobes.migrate(f.player))
        val login = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/removed/removed_items.plugin.kts").readText()
        assertTrue(login.indexOf("VirtusRobes.migrate(player)") in 0 until login.indexOf("RemovedItems.purge(player)"))
    }
}
