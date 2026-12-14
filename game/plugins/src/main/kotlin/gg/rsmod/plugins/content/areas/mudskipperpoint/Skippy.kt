package gg.rsmod.plugins.content.areas.mudskipperpoint

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.api.ext.setVarbit

object Skippy {
    val forms = listOf(Npcs.SKIPPY, Npcs.SKIPPY_2797, Npcs.SKIPPY_2798, Npcs.SKIPPY_2799)

    // The persistent 667 varbit also selects the correct model of the spawned Skippy (2795).
    enum class Stage(val supply: Int? = null, val emptyContainer: Int? = null) {
        DRUNK(Items.BUCKET_OF_WATER, Items.BUCKET),
        COLD(Items.NETTLE_TEA, Items.BOWL),
        HUNGOVER(Items.HANGOVER_CURE, Items.BUCKET),
        SOBER,
    }

    fun stage(player: Player): Stage =
        Stage.values()[player.getVarbit(Varbits.VARBIT_1344).coerceIn(0, Stage.SOBER.ordinal)]

    fun give(player: Player, item: Int): Boolean {
        val stage = stage(player)
        if (stage.supply != item) return false
        val emptyContainer = requireNotNull(stage.emptyContainer)
        val inventory = player.inventory
        val slot = inventory.getItemIndex(item, skipAttrItems = true)
        if (slot < 0) return false
        inventory[slot] = Item(emptyContainer)
        player.setVarbit(Varbits.VARBIT_1344, stage.ordinal + 1)
        return true
    }
}
