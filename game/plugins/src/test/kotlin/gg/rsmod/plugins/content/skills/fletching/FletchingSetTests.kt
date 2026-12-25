package gg.rsmod.plugins.content.skills.fletching

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.content.skills.fletching.javelins.JavelinAction
import gg.rsmod.plugins.content.skills.fletching.javelins.JavelinData
import gg.rsmod.plugins.content.skills.fletching.tippedbolts.TippedBoltAction
import gg.rsmod.plugins.content.skills.fletching.tippedbolts.TippedBoltData
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 25-12: gem bolts go ten and javelins fifteen at a time, as in OSRS (they went one by one, 28 at most). */
class FletchingSetTests {
    @Test
    fun `bolts and javelins are counted in sets, the last one may be smaller`() {
        val player = BacklogBundleWorld.player()
        val bolt = TippedBoltData.values.first { it.plainBolt >= 0 && it.product >= 0 }
        player.inventory[0] = Item(bolt.plainBolt, 95)
        player.inventory[1] = Item(bolt.tip, 1000)
        assertEquals(10, TippedBoltAction.SET)
        assertEquals(10, TippedBoltAction.sets(player, bolt))
        player.inventory[2] = Item(JavelinData.RUNE.shaft, 46)
        player.inventory[3] = Item(JavelinData.RUNE.tip, 31)
        assertEquals(15, JavelinAction.SET)
        assertEquals(3, JavelinAction.sets(player, JavelinData.RUNE))
        assertEquals(0, JavelinAction.sets(player, JavelinData.DRAGON))
    }
}
