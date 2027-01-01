package gg.rsmod.plugins.content.inter.slayer

import gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool as T
import gg.rsmod.plugins.content.skills.slayer.SlayerRewards
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** N522 2e: the OSRS Slayer Rewards screen - its data against the server catalogue and its layout against slayer_rewards_unlock_draw. */
class SlayerRewardsTests {
    @Test
    fun `the Unlock and Extend tabs are exactly the server catalogue at its prices (INTERFACES-OSRS-GROOTTE 42)`() {
        assertEquals(SlayerRewards.unlocks.map { it.name.lowercase() }.toSet(), T.UNLOCKS.map { it.name.lowercase() }.toSet())
        assertEquals(SlayerRewards.extensions.map { it.assignment.name }.toSet(), T.EXTENDS.map { it.assignment }.toSet())
        T.UNLOCKS.forEach { assertEquals(SlayerRewardsUi.unlockOf(it).cost, it.points, it.name) }
        T.EXTENDS.forEach { assertEquals(SlayerRewardsUi.extensionOf(it).cost, it.reward.points, it.reward.name) }
        T.UNLOCKS.forEach { assertEquals(SlayerRewardsUi.unlockOf(it).canDisable, it.canDisable, it.name) }
    }

    @Test
    fun `every box is in the OSRS order of dbtable slayer_unlock list_position`() {
        assertEquals(listOf(0, 1, 2, 3, 7, 5, 6, 34, 17, 18, 30, 19, 35, 47, 50, 51, 52, 54), T.UNLOCKS.map { it.id })
        assertEquals(listOf(4, 8, 9, 10, 11, 12, 22, 15, 14, 20, 21, 24, 25, 26, 27, 28, 13, 29, 46, 49, 53), T.EXTENDS.map { it.reward.id })
    }

    @Test
    fun `boxes follow slayer_rewards_unlock_draw - two columns of 224, pairs share the taller height plus 42, 3 px between pairs`() {
        // Fake metrics: every description is 2 lines except the second (1 line) -> pair heights 22+42 = 64.
        val (boxes, height) = T.place(T.UNLOCKS, T.BOX_FIRST) { text, _ -> if (text.startsWith("Automatically salt")) 1 else 2 }
        assertEquals(listOf(0, 227, 0, 227, 0), boxes.take(5).map { it.x })
        assertEquals(18, boxes.size)
        assertEquals(224, boxes[0].w)
        assertEquals(22 + 42, boxes[0].h)
        assertEquals(boxes[0].h, boxes[1].h)
        assertEquals(12, boxes[1].descHeight)
        assertEquals(boxes[0].h + 3, boxes[2].y)
        assertEquals(boxes.last().y + boxes.last().h, height)
        assertTrue(boxes.map { it.first } == T.UNLOCKS.indices.map { T.BOX_FIRST + it * T.BOX_STRIDE })
    }

    @Test
    fun `the component ids are contiguous and every box part fits its stride`() {
        assertEquals(T.BOX_FIRST + (T.UNLOCKS.size + T.EXTENDS.size) * T.BOX_STRIDE, T.BOXES_END)
        assertEquals(T.BOXES_END + T.TASKS_COUNT + 2 * T.BUY_MORE, T.COMPONENT_COUNT)
        // HANDIG-0101: the two new Buy places are the last parts of the window.
        assertEquals((44..54 step 2) + listOf(T.COMPONENT_COUNT - 4, T.COMPONENT_COUNT - 2), (0 until T.BUY_SLOTS).map { T.buyComponent(it) })
        (0 until T.BUY_SLOTS).forEach { assertEquals(listOf(it, it), listOf(T.buySlot(T.buyComponent(it)), T.buySlot(T.buyComponent(it) + 1))) }
        assertEquals(T.T_ROW_FIRST + T.BLOCK_ROWS * 5, T.TASKS_COUNT)
        assertTrue(T.PART_DISABLE_OP < T.BOX_STRIDE)
        assertTrue(T.CONFIRM_OPS_FIRST + T.CONFIRM_OPS.size <= T.BOX_FIRST)
    }

    @Test
    fun `the Tasks tab has no View List button, as OSRS slayer_rewards_tasks_currenttask (INTERFACES-OSRS-GROOTTE 44)`() {
        val first = T.TASKS_FIRST
        val overlays = SlayerRewardsUi.taskOverlays()
        (0 until 3).forEach { assertTrue(first + T.T_VIEW + it !in overlays, "View List part $it still clickable") }
        assertEquals(2 + T.STORE_OPS.size + T.BLOCK_ROWS, overlays.size)
    }
}
