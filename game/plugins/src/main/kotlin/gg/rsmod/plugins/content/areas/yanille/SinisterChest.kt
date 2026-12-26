package gg.rsmod.plugins.content.areas.yanille

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items

/** OSRS Wiki "Sinister chest": always these nine herbs, noted. */
object SinisterChest {
    /** Void poisons for 62 of its ten-fold life points: 6 damage, severity 26-30 here. */
    const val POISON_SEVERITY = 30

    val LOOT =
        listOf(
            Item(Items.GRIMY_RANARR_NOTED, 3), Item(Items.GRIMY_HARRALANDER_NOTED, 2), Item(Items.GRIMY_IRIT_NOTED, 1),
            Item(Items.GRIMY_AVANTOE_NOTED, 1), Item(Items.GRIMY_KWUARM_NOTED, 1), Item(Items.GRIMY_TORSTOL_NOTED, 1),
        )
}
