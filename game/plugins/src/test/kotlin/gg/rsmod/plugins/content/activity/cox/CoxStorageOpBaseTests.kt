package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.tools.importer.OpBaseScriptImportTool
import gg.rsmod.plugins.api.ext.OPBASE_SCRIPT
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * HERCONTROLE-COX 08 (nachtrun 01-12): CoX storage / CoX rewards / ToA bag item slots showed "Withdraw-1" with no item name: the 667
 * client only appends a component's opbase (MiniMenu), and nothing set it. Clientscript 5442 (int component, string opbase) sets it;
 * setComponentItemNamed calls it for every drawn clickable slot.
 */
class CoxStorageOpBaseTests {
    @Test
    fun `the plugin calls the clientscript the import tool writes`() {
        assertEquals(OpBaseScriptImportTool.SCRIPT, OPBASE_SCRIPT)
    }

    @Test
    fun `the clientscript is push string 0, push int 0, if_setopbase, return - 1 int and 1 string argument`() {
        val b = OpBaseScriptImportTool.script()
        val expected =
            byteArrayOf(
                0, // no name
                0, 35, 0, 0, 0, 0, // PUSH_STRING_LOCAL 0
                0, 33, 0, 0, 0, 0, // PUSH_INT_LOCAL 0
                0x09, 0x01, 0, // IF_SETOPBASE (2305)
                0, 21, 0, // RETURN
                0, 0, 0, 4, // 4 instructions
                0, 1, 0, 1, 0, 0, // locals int/string/long
                0, 1, 0, 1, 0, 0, // args int/string/long
                0, // switch tables
                0, 1, // switch section length
            )
        assertContentEquals(expected, b)
    }

    @Test
    fun `every clickable server-drawn item slot names its item`() {
        val root = File("src/main/kotlin/gg/rsmod/plugins/content/activity")
        for (f in listOf("cox/CoxStorage.kt", "cox/CoxRewards.kt", "toa/ui/ToaBagUi.kt", "toa/ui/ToaRewardsUi.kt")) {
            assertTrue(File(root, f).readText().contains("setComponentItemNamed("), "$f draws its slots with setComponentItemNamed")
        }
    }

    /** RAID-REWARDS-OPTIES (owner 02-12: "rechtermuisknop op de items er gebeurd niks"): no IF_SETEVENTS on the slots = no options at all. */
    @Test
    fun `both reward windows open the options of their item slots`() {
        val root = File("src/main/kotlin/gg/rsmod/plugins/content/activity")
        assertTrue(File(root, "cox/CoxRewards.kt").readText().contains("setInterfaceEvents(iface, it, -1..-1, OP_TAKE or OP_EXAMINE)"))
        assertTrue(File(root, "toa/ui/ToaRewardsUi.kt").readText().contains("setInterfaceEvents(iface, ITEMS + s, -1..-1, ITEM_OPS)"))
    }

    @Test
    fun `a unique is announced as Special loot with the finder and the item`() {
        assertEquals(
            listOf("<col=ef20ff>Special loot:</col>", "<col=ef20ff>Anna - </col><col=ff0000>Twisted buckler</col>"),
            CoxRewards.specialLoot(listOf("Anna" to "Twisted buckler")),
        )
        assertEquals(emptyList(), CoxRewards.specialLoot(emptyList()))
    }
}
