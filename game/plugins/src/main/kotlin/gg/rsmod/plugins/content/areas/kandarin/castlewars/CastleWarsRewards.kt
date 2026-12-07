package gg.rsmod.plugins.content.areas.kandarin.castlewars

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.shops.ItemCurrency
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.quests.tab.CollectionLogPages

object CastleWarsRewards {
    val stock =
        listOf(
            // Red / Basic
            4071 to 4, 4069 to 8, 4070 to 6, 4068 to 5, 4072 to 6,
            // White / Detailed
            4506 to 40, 4504 to 80, 4505 to 60, 4503 to 50, 4507 to 60,
            // Gold / Intricate
            4511 to 400, 4509 to 800, 4510 to 600, 4508 to 500, 4512 to 600,
            // Team hoods and cloaks
            4513 to 10, 4514 to 10, 4515 to 10, 4516 to 10,
            // Halos: Saradomin, Zamorak, Guthix
            18745 to 75, 18746 to 75, 18744 to 75,
        )
}

object CastleWarsTickets : ItemCurrency(Items.CASTLE_WARS_TICKET, "Castle wars ticket", "Castle wars tickets") {
    override fun sellToPlayer(p: Player, shop: Shop, slot: Int, amt: Int) {
        val item = shop.items[slot]?.item ?: return
        val before = p.inventory.getItemCount(item)
        super.sellToPlayer(p, shop, slot, amt)
        val bought = p.inventory.getItemCount(item) - before
        if (bought > 0) {
            CollectionLog.record(p, CollectionLogPages.CASTLE_WARS, listOf(item to bought))
        }
    }
}
