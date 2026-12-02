package gg.rsmod.plugins.content.items.armor

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * BOSSES-BARROWS-GWD 11 (nachtrun 02-12): 8 Barrows pieces kept their 667 examine ("Dharok The Wretched's Helmet") on every stage
 * (new, 100, 75, 50, 25, 0). Expected text = OSRS Wiki examine dump reference/osrs-wiki-examines-20261105.json, which uses one
 * examine for all stages of a piece.
 */
class BarrowsExamineTests {
    private val osrs = mapOf(
        "Ahrim's hood" to "Ahrim the Blighted's leather hood.",
        "Dharok's helm" to "Dharok the Wretched's helm.",
        "Dharok's greataxe" to "Dharok the Wretched's greataxe.",
        "Dharok's platebody" to "Dharok the Wretched's platebody armour.",
        "Dharok's platelegs" to "Dharok the Wretched's plate leg armour.",
        "Guthan's warspear" to "Guthan the Infested's warspear.",
        "Torag's platebody" to "Torag the Corrupted's platebody armour.",
        "Verac's flail" to "Verac the Defiled's flail.",
    )

    @Test fun `every stage of the eight pieces carries the OSRS examine`() {
        val yml = File("../../data/cfg/items.yml").readText().replace("\r\n", "\n")
        val row = Regex("- id: (\\d+)\\n  name: \"([^\"]*)\"\\n(?:  [a-z_]+: [^\\n]*\\n)*?  examine: \"([^\"]*)\"")
        val stage = Regex(" (100|75|50|25|0)$")
        var checked = 0
        row.findAll(yml).forEach { m ->
            val id = m.groupValues[1].toInt()
            if (id !in 4708..4759 && id !in 4856..5000) return@forEach
            val want = osrs[stage.replace(m.groupValues[2], "")] ?: return@forEach
            if (m.groupValues[3].startsWith("Swap this note")) return@forEach
            assertEquals(want, m.groupValues[3], "item $id ${m.groupValues[2]}")
            checked++
        }
        // 8 pieces x (new + 100/75/50/25/0) = 48 rows
        assertTrue(checked >= 48, "only $checked rows checked")
    }
}
