package gg.rsmod.plugins.content.skills

import gg.rsmod.game.tools.importer.ToolSwingTool
import gg.rsmod.plugins.content.skills.fishing.Harpoons
import gg.rsmod.plugins.content.skills.mining.PickaxeType
import gg.rsmod.plugins.content.skills.woodcutting.AxeType
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** SPELER-20270102-33: a tool never turns into another tool while it works. */
class ToolSwingsTests {
    private val shown = ToolSwingTool.COPIES.associate { (id, _, item) -> id to item }

    @Test
    fun `every imported tool swings itself`() {
        for (axe in listOf(AxeType.GILDED, AxeType.THIRD_AGE)) {
            assertEquals(axe.item, shown[axe.animation])
            assertEquals(axe.item, shown[axe.ivyAnimation])
        }
        for (pickaxe in listOf(PickaxeType.OSRS_GILDED, PickaxeType.THIRD_AGE, PickaxeType.DRAGON_OR, PickaxeType.DRAGON_OR_UPGRADED)) {
            assertEquals(pickaxe.item, shown[pickaxe.animation])
        }
        for (harpoon in Harpoons.Kind.values()) assertEquals(harpoon.item, shown[assertNotNull(ToolSwings.harpoon(harpoon.item))])
    }

    @Test
    fun `no two tools share a swing`() {
        assertEquals(AxeType.values().size, AxeType.values().map { it.animation }.toSet().size)
        assertEquals(PickaxeType.values().size, PickaxeType.values().map { it.animation }.toSet().size)
    }

    @Test
    fun `only the item in the hand changes`() {
        fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }
        val source = bytes(5, 0, 6, 0x1A, 0x53, 7, 0xFF, 0xFF, 8, 4, 18, 0)
        assertContentEquals(bytes(5, 0, 6, 0x5C, 0x42, 7, 0xFF, 0xFF, 8, 4, 18, 0), ToolSwingTool.showing(source, 23618))
    }
}
