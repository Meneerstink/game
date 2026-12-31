package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.fs.def.ItemDef

/** The Taxidermist of Canifis and the stuffed trophies' "Unstuff" - see [PohTrophies]. */

on_npc_option(npc = Npcs.TAXIDERMIST, option = "talk-to") {
    player.queue { PohTrophies.talk(this) }
}

on_any_item_on_npc(Npcs.TAXIDERMIST) {
    val item = player.getInteractingItem().id
    player.queue { PohTrophies.offer(this, item) }
}

// "Unstuff" is added to the items by PohTrophyItemTool; until that cache step ran there is no option to bind.
PohTrophies.TROPHIES.filter { t -> world.definitions.get(ItemDef::class.java, t.stuffed).inventoryMenu.any { it.equals("Unstuff", true) } }.forEach { trophy ->
    on_item_option(item = trophy.stuffed, option = "unstuff") {
        player.queue { PohTrophies.unstuff(this, trophy) }
    }
}
