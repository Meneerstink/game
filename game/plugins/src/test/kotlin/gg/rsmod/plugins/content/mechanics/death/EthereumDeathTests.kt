package gg.rsmod.plugins.content.mechanics.death

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * HERC-DOODREGELS-ZENYTE: OSRS Wiki "Bracelet of ethereum": "It is always lost on death, and any ether stored within it will be dropped
 * as well. ... player killers will always receive the remaining ether within it as loot upon death." Donor: Zenyte
 * BraceletOfEthereumItemAction.kt (setAlwaysLostOnDeath; lost = uncharged bracelet + Item(REVENANT_ETHER, charges)).
 */
class EthereumDeathTests {
    @Test
    fun `the bracelet of ethereum is never one of the kept items`() {
        assertTrue(DeathRules.alwaysLost(Items.BRACELET_OF_ETHEREUM), "charged bracelet always lost")
        assertTrue(DeathRules.alwaysLost(Items.BRACELET_OF_ETHEREUM_UNCHARGED), "uncharged bracelet always lost")
    }

    @Test
    fun `a PvP killer gets the uncharged bracelet and every stored ether`() {
        assertTrue(PvpDeathBreakables.converts(Items.BRACELET_OF_ETHEREUM))
        val charged = Item(Items.BRACELET_OF_ETHEREUM, 1).apply { attr[ItemAttribute.CHARGES] = 1_234 }
        assertEquals(
            listOf(Items.BRACELET_OF_ETHEREUM_UNCHARGED to 1, Items.REVENANT_ETHER to 1_234),
            PvpDeathBreakables.killerItems(charged)?.map { it.id to it.amount },
        )
        val empty = Item(Items.BRACELET_OF_ETHEREUM, 1)
        assertEquals(listOf(Items.BRACELET_OF_ETHEREUM_UNCHARGED to 1), PvpDeathBreakables.killerItems(empty)?.map { it.id to it.amount })
    }
}
