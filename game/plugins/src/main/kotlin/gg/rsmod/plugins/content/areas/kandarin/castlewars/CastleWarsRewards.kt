package gg.rsmod.plugins.content.areas.kandarin.castlewars

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.shops.ItemCurrency
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.quests.tab.CollectionLogPages

object CastleWarsRewards {
    /**
     * N276/03: Lanthus' stock in the OSRS Wiki "Lanthus" store order with its ticket prices. The 17 items this 667 cache lacked come
     * from batch 'castlewars-log' (tx-20261207-173102, OSRS_IMPORT_MASTER.yml upstream -> 25755..25771).
     */
    const val SARADOMIN_BANNER = 25755 // OSRS 11891
    const val ZAMORAK_BANNER = 25756 // OSRS 11892
    const val SKIRT_RED = 25757 // OSRS 11893
    const val SKIRT_WHITE = 25758 // OSRS 11894
    const val SKIRT_GOLD = 25759 // OSRS 11895
    const val MAGE_TOP = 25760 // OSRS 11896
    const val MAGE_LEGS = 25761 // OSRS 11897
    const val MAGE_HAT = 25762 // OSRS 11898
    const val RANGE_TOP = 25763 // OSRS 11899
    const val RANGE_LEGS = 25764 // OSRS 11900
    const val QUIVER = 25765 // OSRS 11901
    const val BOOTS_RED = 25766 // OSRS 25163
    const val FULL_HELM_RED = 25767 // OSRS 25165
    const val BOOTS_WHITE = 25768 // OSRS 25167
    const val FULL_HELM_WHITE = 25769 // OSRS 25169
    const val BOOTS_GOLD = 25770 // OSRS 25171
    const val FULL_HELM_GOLD = 25771 // OSRS 25174

    val stock =
        listOf(
            // Red: helm, full helm, platebody, platelegs, plateskirt, boots, shield, sword
            4071 to 4, FULL_HELM_RED to 5, 4069 to 8, 4070 to 6, SKIRT_RED to 6, BOOTS_RED to 4, 4072 to 6, 4068 to 5,
            // White
            4506 to 40, FULL_HELM_WHITE to 40, 4504 to 80, 4505 to 60, SKIRT_WHITE to 60, BOOTS_WHITE to 40, 4507 to 60, 4503 to 50,
            // Gold
            4511 to 400, FULL_HELM_GOLD to 500, 4509 to 800, 4510 to 600, SKIRT_GOLD to 600, BOOTS_GOLD to 400, 4512 to 600, 4508 to 500,
            // Team hoods and cloaks: Zamorak, then Saradomin (Wiki order)
            4515 to 10, 4516 to 10, 4513 to 10, 4514 to 10,
            // Team banners
            SARADOMIN_BANNER to 100, ZAMORAK_BANNER to 100,
            // Magic and ranged decorative armour
            MAGE_HAT to 20, MAGE_TOP to 40, MAGE_LEGS to 30, RANGE_TOP to 40, RANGE_LEGS to 30, QUIVER to 40,
            // Halos: Saradomin, Zamorak, Guthix
            18745 to 75, 18746 to 75, 18744 to 75,
        )

    /** OSRS Collection log "Castle Wars" (cache2686 enum 2147), all 39 slots in cache order. */
    val COLLECTION_LOG_ITEMS =
        listOf(
            4071, FULL_HELM_RED, 4069, 4068, 4072, 4070, SKIRT_RED, BOOTS_RED,
            4506, FULL_HELM_WHITE, 4504, 4503, 4507, 4505, SKIRT_WHITE, BOOTS_WHITE,
            4511, FULL_HELM_GOLD, 4509, 4508, 4512, 4510, SKIRT_GOLD, BOOTS_GOLD,
            4513, 4514, 4515, 4516, SARADOMIN_BANNER, ZAMORAK_BANNER,
            MAGE_HAT, MAGE_TOP, MAGE_LEGS, RANGE_TOP, RANGE_LEGS, QUIVER,
            18745, 18746, 18744,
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
