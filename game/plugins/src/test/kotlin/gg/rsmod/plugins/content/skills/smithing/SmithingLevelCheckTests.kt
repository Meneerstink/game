package gg.rsmod.plugins.content.skills.smithing

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * SMITH-LEVEL-MINING (09-12): a bar used on an anvil checked the player's MINING level against the bar's Smithing requirement
 * ("You need a Smithing level of at least ..."), so a high-Mining / low-Smithing player got the smithing window and the reverse
 * was refused. Both anvil routes (bar on anvil, "Smith" option) must check Smithing.
 */
class SmithingLevelCheckTests {
    private val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/skills/smithing/smithing.plugin.kts").readText()

    @Test
    fun `the smithing plugin never checks the Mining level`() {
        assertFalse("Skills.MINING" in plugin, "smithing.plugin.kts must not look at Mining")
    }

    @Test
    fun `both anvil routes check the Smithing level against the bar`() {
        assertTrue("player.skills.getCurrentLevel(Skills.SMITHING) < bar.levelRequired" in plugin, "bar on anvil")
        assertTrue("player.skills.getCurrentLevel(Skills.SMITHING) >= bar.levelRequired" in plugin, "Smith option")
    }
}
