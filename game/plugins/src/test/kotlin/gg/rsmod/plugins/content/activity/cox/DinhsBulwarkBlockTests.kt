package gg.rsmod.plugins.content.activity.cox

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * HERCONTROLE-COX 12 (nachtrun 01-12): OSRS Wiki Dinh's bulwark - the Block style reduces damage from NPCs by 20%, only after it has
 * been held for 8 ticks, not in PvP (PawnExt only calls it for an Npc attacker).
 */
class DinhsBulwarkBlockTests {
    @Test
    fun `no reduction in the first 8 ticks of Block`() {
        for (t in 0 until DinhsBulwark.SWITCH_TICKS) assertEquals(50, DinhsBulwark.blockReduce(50, t))
    }

    @Test
    fun `20 percent less from tick 8 on`() {
        assertEquals(40, DinhsBulwark.blockReduce(50, 8))
        assertEquals(80, DinhsBulwark.blockReduce(100, 500))
        assertEquals(1, DinhsBulwark.blockReduce(1, 8))
        assertEquals(0, DinhsBulwark.blockReduce(0, 8))
    }

    @Test
    fun `only npc hits go through the bulwark reduction (not PvP)`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/combat/PawnExt.kt").readText()
        assertTrue(src.contains("if (this is Npc) damage = gg.rsmod.plugins.content.activity.cox.DinhsBulwark.modifyIncoming("))
    }
}
