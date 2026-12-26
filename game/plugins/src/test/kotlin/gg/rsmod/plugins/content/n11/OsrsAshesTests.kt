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

    @Test fun `K'ril's bodyguards drop the OSRS ashes`() {
        listOf(6204, 6206, 6208).forEach { npc ->
            val row = File("../../data/cfg/npcs/drop-tables.json").useLines { lines -> lines.first { it.startsWith("{\"id\":$npc,") } }
            val guaranteed = row.substringAfter("\"guaranteed\":[").substringBefore("]")
            assertTrue(guaranteed.contains("{\"item\":${Items.MALICIOUS_ASHES},"), "npc $npc guaranteed=$guaranteed")
        }
    }
}
