package gg.rsmod.plugins.content.mechanics.removed

import gg.rsmod.plugins.api.cfg.Items
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** ITEM-CMD-REMOVED (owner 05-12 'huh corrupt moest toch uit de game ?'): ::item must not spawn removed items (13950 corrupt). */
class RemovedItemsSpawnTests {
    @Test
    fun `corrupt pvp gear and the removed runes are unobtainable`() {
        assertTrue(13950 in RemovedItems.UNOBTAINABLE_IDS || 13950 in RemovedItems.CORRUPT_IDS, "13950 is a corrupt item")
        assertTrue(Items.CORRUPT_VESTAS_LONGSWORD in RemovedItems.UNOBTAINABLE_IDS)
        assertTrue(Items.ARMADYL_RUNE in RemovedItems.IDS)
    }

    @Test
    fun `the item command asks RemovedItems before it adds the item`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/cmd/commands.plugin.kts").readText()
        val body = src.substringAfter("on_command(\"item\", Privilege.ADMIN_POWER)").substringBefore("on_command(\"spawn\"")
        assertTrue(body.indexOf("RemovedItems.blocksSpawn") in 0 until body.indexOf("player.inventory.add"), "::item checks before adding")
    }
}
