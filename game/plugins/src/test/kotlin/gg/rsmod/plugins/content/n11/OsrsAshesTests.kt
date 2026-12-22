package gg.rsmod.plugins.content.n11

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.prayer.scattering.AshData
import io.mockk.verify
import java.io.File
import kotlin.test.*

/**
 * DROPS-ASHES-REST-1712: the imported OSRS demonic ashes give the donor XP (Tarnish AshData.java) and the bulk drop tables give
 * the OSRS 'Always' ashes (Wiki dropsline 16-12).
 */
class OsrsAshesTests {
    @Test fun `fiendish and malicious ashes give 10 and 65 XP`() {
        mapOf(Items.FIENDISH_ASHES to 10.0, Items.MALICIOUS_ASHES to 65.0).forEach { (id, xp) ->
            N11Fixture().use { f ->
                AshData.values.forEach { f.menu(it.ash, "Scatter") }
                f.load("skills.prayer.scattering.Ash_scattering_plugin")
                f.inventory[0] = Item(id)
                f.repo.executeItem(f.player, id, 1)
                repeat(6) { f.queues.cycle() }
                assertNull(f.inventory[0])
                verify(exactly = 1) { f.player.addXp(Skills.PRAYER, xp, any(), any()) }
            }
        }
    }

    @Test fun `bulk demons always drop the OSRS ashes`() {
        val want = mapOf(
            84 to Items.MALICIOUS_ASHES, 6204 to Items.MALICIOUS_ASHES, 6206 to Items.MALICIOUS_ASHES,
            6208 to Items.MALICIOUS_ASHES, 1472 to Items.MALICIOUS_ASHES,
            3586 to Items.VILE_ASHES, 6101 to Items.VILE_ASHES, 7642 to Items.VILE_ASHES, 10718 to Items.VILE_ASHES, 13229 to Items.VILE_ASHES,
            6211 to Items.FIENDISH_ASHES, 6216 to Items.FIENDISH_ASHES, 7378 to Items.FIENDISH_ASHES, 5361 to Items.FIENDISH_ASHES,
        )
        val rows = File("../../data/cfg/npcs/drop-tables.json").readLines()
        want.forEach { (npc, ash) ->
            val row = rows.first { it.startsWith("{\"id\":$npc,") }
            val guaranteed = row.substringAfter("\"guaranteed\":[").substringBefore("]")
            assertTrue(guaranteed.contains("{\"item\":$ash,"), "npc $npc guaranteed=$guaranteed")
        }
    }

    @Test fun `K'ril and his bodyguards drop the OSRS ashes from the God Wars tables`() {
        val json = File("../../data/cfg/npcs/godwars-drops.json").readText()
        fun table(name: String) = json.substring(Regex("\"$name\":\\s+\\{\\s+\"type\"").find(json)!!.range.first).take(1500)
        assertTrue(Regex("\"item\":\\s+${Items.INFERNAL_ASHES_22312},").containsMatchIn(table("kril_tsutsaroth_drop_table")))
        assertTrue(Regex("\"item\":\\s+${Items.MALICIOUS_ASHES},").containsMatchIn(table("zamorak_bodyguard_drop_table")))
    }
}
