package gg.rsmod.plugins.content.skills.crafting.other

import kotlin.test.Test
import kotlin.test.assertEquals

/** DONORS-HERCONTROLE-ALLES-1712 (crafting): snelms naast 2009scape SnelmCraftPlugin.java DATA. */
class SnelmCraftingTests {
    @Test
    fun `nine blamish shells chisel into snelms at 15 for 32_5 xp (2009scape SnelmCraftPlugin)`() {
        val donor =
            mapOf(
                3345 to 3327, 3355 to 3337,
                3349 to 3331, 3359 to 3341,
                3347 to 3329, 3357 to 3339,
                3351 to 3333, 3361 to 3343,
                3353 to 3335,
            )
        assertEquals(donor, SnelmData.SHELL_TO_SNELM.toMap())
        assertEquals(15, SnelmData.LEVEL)
        assertEquals(32.5, SnelmData.EXPERIENCE)
        assertEquals("You craft the shell into a helmet.", SnelmData.DONE)
    }
}
