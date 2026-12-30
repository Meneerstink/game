package gg.rsmod.plugins.content.areas

import gg.rsmod.game.model.attr.RING_OF_FORGING_CHARGES
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.draynor.AggieDyes
import gg.rsmod.plugins.content.skills.firemaking.FiremakingAction
import gg.rsmod.plugins.content.skills.smithing.SmeltingAction
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Audit 30-12: paying takes the whole price or nothing, and what was paid for is handed over. */
class PaymentAllOrNothingTests {
    @Test fun `Aggie hands over the dye she is paid for`() {
        val player = BacklogBundleWorld.player()
        player.inventory.add(Items.REDBERRIES, 3)
        player.inventory.add(Items.COINS_995, 7)
        assertTrue(AggieDyes.trade(player, Items.REDBERRIES, 3, Items.RED_DYE))
        assertEquals(listOf(0, 2, 1), listOf(Items.REDBERRIES, Items.COINS_995, Items.RED_DYE).map { player.inventory.getItemCount(it) })
        player.inventory.add(Items.REDBERRIES, 3)
        assertFalse(AggieDyes.trade(player, Items.REDBERRIES, 3, Items.RED_DYE), "two coins are not enough")
        assertEquals(listOf(3, 2, 1), listOf(Items.REDBERRIES, Items.COINS_995, Items.RED_DYE).map { player.inventory.getItemCount(it) })
    }

    /** remove(id, n) without assureFullRemoval takes what there is: whoever was short lost his coins and got nothing (Daga, Benny, Zaff). */
    @Test fun `a payment that is checked afterwards never takes a part`() {
        val part = Regex("""inventory\.remove\((?:item = )?[\w.\[\]]+, ?(?:amount = )?([\w.]+)\)\.(?:hasSucceeded|hasFailed)\(\)""")
        val wrong = File("src/main/kotlin/gg/rsmod/plugins").walk().filter { it.isFile }.flatMap { file ->
            part.findAll(file.readText()).filter { it.groupValues[1] != "1" }.map { "${file.name}: ${it.value}" }
        }.toList()
        assertEquals(emptyList(), wrong)
    }

    @Test fun `the ring of forging stops when it crumbles`() {
        val player = BacklogBundleWorld.player()
        val smelting = SmeltingAction(BacklogBundleWorld.world.definitions)
        assertFalse(smelting.spendForgingCharge(player), "no ring")
        player.equipment[EquipmentType.RING.id] = Item(Items.RING_OF_FORGING)
        player.attr[RING_OF_FORGING_CHARGES] = 2
        assertEquals(listOf(true, true, false), List(3) { smelting.spendForgingCharge(player) })
        assertEquals(SmeltingAction.RING_CHARGES, player.attr[RING_OF_FORGING_CHARGES], "the next ring is a full one")
    }

    @Test fun `no bank area where fires are refused is wider than a bank`() {
        FiremakingAction.bankAreas.forEach { (x, z) ->
            assertTrue(x.second - x.first in 0..15 && z.second - z.first in 0..15, "$x $z")
        }
    }
}
