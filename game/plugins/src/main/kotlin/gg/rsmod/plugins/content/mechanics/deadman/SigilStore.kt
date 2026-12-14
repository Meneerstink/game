package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.PointBalance
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue

/**
 * SIGILS-WINKEL: OSRS Deadman's Skull Store (cache 2686 dbrow 9575) at Nigel. Owner 13-12: every sigil costs 5,000 Deadman Points and
 * the stock is 1 - per player and per sigil, kept on the account. Same all-or-nothing order as [NigelRewardStore.buy].
 */
object SigilStore {
    const val PRICE = 5_000
    private val POINTS = StoreCatalogue.Currency.DEADMAN.attr

    enum class Result { OK, NOT_FOR_SALE, OUT_OF_STOCK, NOT_ENOUGH_POINTS, NO_SPACE }

    /** The product order of dbrow 9575; our sigils that OSRS does not sell there follow after it. */
    private val OSRS_ORDER = listOf(
        Sigil.DEFT_STRIKES, Sigil.REMOTE_STORAGE, Sigil.RESISTANCE, Sigil.SPECIALISED_STRIKES, Sigil.THE_ALCHEMANIAC,
        Sigil.ENHANCED_HARVEST, Sigil.CONSISTENCY, Sigil.THE_INFERNAL_CHEF, Sigil.ONSLAUGHT, Sigil.DECEPTION, Sigil.FAITH, Sigil.HOARDING,
        Sigil.THE_LIGHTBEARER, Sigil.LITHENESS, Sigil.THE_METICULOUS_MAGE, Sigil.THE_RIGOROUS_RANGER, Sigil.NATURE, Sigil.AGILE_FORTUNE,
        Sigil.BARROWS, Sigil.FINALITY, Sigil.THE_FORMIDABLE_FIGHTER, Sigil.FORTIFICATION, Sigil.THE_HUNTER, Sigil.THE_MENACING_MAGE,
        Sigil.THE_PORCUPINE, Sigil.RESTORATION, Sigil.THE_RUTHLESS_RANGER, Sigil.SLAUGHTER, Sigil.THE_TREASURE_HUNTER,
        Sigil.THE_FOOD_MASTER, Sigil.THE_POTION_MASTER, Sigil.THE_WELL_FED, Sigil.REVOKED_LIMITATION, Sigil.WOODCRAFT, Sigil.DEVOTION,
        Sigil.METICULOUSNESS, Sigil.PIOUS_PROTECTION, Sigil.TITANIUM, Sigil.THE_ADROIT, Sigil.ARCANE_SWIFTNESS,
        Sigil.THE_AUGMENTED_THRALL, Sigil.THE_GUNSLINGER, Sigil.THE_SWASHBUCKLER, Sigil.AGGRESSION, Sigil.RAMPAGE,
    )

    /** Only sigils that still work ([Sigil.enabled]); the retired ones are never sold. */
    val products: List<Sigil> = OSRS_ORDER.filter { it.enabled } + (Sigil.available - OSRS_ORDER.toSet())

    private val SOLD = Sigil.values().associateWith { AttributeKey<Int>("sigil_store_${it.number}") }

    fun stock(player: Player, sigil: Sigil): Int = if (player.attr[SOLD.getValue(sigil)] == 1) 0 else 1

    fun buy(player: Player, sigil: Sigil): Result {
        if (sigil !in products) return Result.NOT_FOR_SALE
        if (stock(player, sigil) < 1) return Result.OUT_OF_STOCK
        if (NigelRewardStore.balance(player) < PRICE) return Result.NOT_ENOUGH_POINTS
        val inventory = ItemContainer(player.inventory)
        if (!DeadmanInventory.add(inventory, Item(sigil.unattunedId))) return Result.NO_SPACE
        if (!PointBalance.take(player.attr, POINTS, PRICE)) return Result.NOT_ENOUGH_POINTS
        DeadmanInventory.publish(inventory, player.inventory)
        player.attr[SOLD.getValue(sigil)] = 1
        player.persistNow()
        return Result.OK
    }
}
