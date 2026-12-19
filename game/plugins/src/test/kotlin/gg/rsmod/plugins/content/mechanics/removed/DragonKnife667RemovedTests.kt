package gg.rsmod.plugins.content.mechanics.removed

import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DRAGON-KNIFE-SCHILDVAK-1812: the 667 off-hand "Dragon knife" copies 23811/23812 (shield slot, ranged attack 28) are out of play;
 * the OSRS Dragon knife 22798 and its poisoned forms stay.
 */
class DragonKnife667RemovedTests {
    @Test
    fun `the 667 shield-slot dragon knives are unobtainable and the OSRS knife is not`() {
        assertTrue(23811 in RemovedItems.UNOBTAINABLE_IDS)
        assertTrue(23812 in RemovedItems.UNOBTAINABLE_IDS)
        listOf(Items.DRAGON_KNIFE, Items.DRAGON_KNIFE_P, Items.DRAGON_KNIFE_P_PLUS, Items.DRAGON_KNIFE_P_PLUS_PLUS).forEach {
            assertFalse(it in RemovedItems.UNOBTAINABLE_IDS, "OSRS dragon knife $it must stay")
        }
    }
}
