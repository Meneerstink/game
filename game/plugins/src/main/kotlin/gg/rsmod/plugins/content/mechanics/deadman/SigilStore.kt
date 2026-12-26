package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.PointBalance
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.quests.foundation.StorylineLamps

/**
 * SIGILS-WINKEL: OSRS Deadman's Skull Store (cache 2686 dbrow 9575) at Nigel. Owner 13-12: every sigil costs 5,000 Deadman Points and
 * the stock is 1 - per player and per sigil, kept on the account. Same all-or-nothing order as [NigelRewardStore.buy].
 */
object SigilStore {
    const val PRICE = 5_000
    private val POINTS = StoreCatalogue.Currency.DEADMAN.attr

    enum class Result { OK, NOT_FOR_SALE, OUT_OF_STOCK, NOT_ENOUGH_POINTS, NO_SPACE, NOT_REACHED }

    /**
     * The first cards in the order of the owner's OSRS photo (25-12, StoreAll.png; its Automation does not exist here), then the
     * product order of dbrow 9575; our sigils that OSRS does not sell there follow after it.
     */
    private val OSRS_ORDER = listOf(
        Sigil.RESISTANCE, Sigil.DEFT_STRIKES, Sigil.CONSISTENCY, Sigil.ONSLAUGHT,
        Sigil.THE_FOOD_MASTER, Sigil.THE_WELL_FED, Sigil.THE_POTION_MASTER, Sigil.THE_INFERNAL_CHEF,
        Sigil.NATURE, Sigil.FAITH, Sigil.ENHANCED_HARVEST, Sigil.THE_RIGOROUS_RANGER,
        Sigil.THE_METICULOUS_MAGE, Sigil.THE_LIGHTBEARER, Sigil.SPECIALISED_STRIKES, Sigil.AGILE_FORTUNE,
        Sigil.HOARDING, Sigil.DECEPTION, Sigil.THE_HUNTER,
        Sigil.REMOTE_STORAGE, Sigil.THE_ALCHEMANIAC, Sigil.LITHENESS, Sigil.BARROWS,
        Sigil.FINALITY, Sigil.THE_FORMIDABLE_FIGHTER, Sigil.FORTIFICATION, Sigil.THE_MENACING_MAGE,
        Sigil.THE_PORCUPINE, Sigil.RESTORATION, Sigil.THE_RUTHLESS_RANGER, Sigil.SLAUGHTER,
        Sigil.THE_TREASURE_HUNTER, Sigil.REVOKED_LIMITATION, Sigil.WOODCRAFT, Sigil.DEVOTION,
        Sigil.METICULOUSNESS, Sigil.PIOUS_PROTECTION, Sigil.TITANIUM, Sigil.THE_ADROIT,
        Sigil.ARCANE_SWIFTNESS, Sigil.THE_AUGMENTED_THRALL, Sigil.THE_GUNSLINGER, Sigil.THE_SWASHBUCKLER,
        Sigil.AGGRESSION, Sigil.RAMPAGE,
    )

    /** Only sigils that still work ([Sigil.enabled]); the retired ones are never sold. */
    val products: List<Sigil> = OSRS_ORDER.filter { it.enabled } + (Sigil.available - OSRS_ORDER.toSet())

    /** A card of the store: a sigil, or (QUEST-LAMP 22-12) one of the storyline lamps of the OSRS group "Quest Lamp". */
    sealed class Product {
        abstract val itemId: Int
        abstract val price: Int

        data class OfSigil(val sigil: Sigil) : Product() {
            override val itemId get() = sigil.unattunedId
            override val price get() = PRICE
        }

        data class OfLamp(val lamp: StorylineLamps.Lamp) : Product() {
            override val itemId get() = lamp.itemId
            override val price get() = lamp.price
        }
    }

    /** Every card in order: the sigils keep their places, the lamps follow. */
    val catalogue: List<Product> = products.map { Product.OfSigil(it) } + StorylineLamps.Lamp.values().map { Product.OfLamp(it) }

    fun stock(player: Player, product: Product): Int =
        when (product) {
            is Product.OfSigil -> stock(player, product.sigil)
            is Product.OfLamp -> if (StorylineLamps.forSale(player, product.lamp)) 1 else 0
        }

    fun buy(player: Player, product: Product): Result =
        when (product) {
            is Product.OfSigil -> buy(player, product.sigil)
            is Product.OfLamp -> buy(player, product.lamp)
        }

    private val SOLD = Sigil.values().associateWith { AttributeKey<Int>("sigil_store_${it.number}") }

    fun stock(player: Player, sigil: Sigil): Int = if (!sigil.enabled || player.attr[SOLD.getValue(sigil)] == 1) 0 else 1

    fun buy(player: Player, sigil: Sigil): Result {
        if (sigil !in products) return Result.NOT_FOR_SALE
        if (stock(player, sigil) < 1) return Result.OUT_OF_STOCK
        return pay(player, sigil.unattunedId, PRICE) { player.attr[SOLD.getValue(sigil)] = 1 }
    }

    /** A storyline lamp: only of a bracket this account reached, and only while the storyline is not unlocked. */
    fun buy(player: Player, lamp: StorylineLamps.Lamp): Result {
        if (!StorylineLamps.forSale(player, lamp)) return Result.OUT_OF_STOCK
        if (!StorylineLamps.reached(player, lamp)) return Result.NOT_REACHED
        return pay(player, lamp.itemId, lamp.price) {}
    }

    private fun pay(player: Player, itemId: Int, price: Int, sold: () -> Unit): Result {
        if (NigelRewardStore.balance(player) < price) return Result.NOT_ENOUGH_POINTS
        val inventory = ItemContainer(player.inventory)
        if (!DeadmanInventory.add(inventory, Item(itemId))) return Result.NO_SPACE
        if (!PointBalance.take(player.attr, POINTS, price)) return Result.NOT_ENOUGH_POINTS
        DeadmanInventory.publish(inventory, player.inventory)
        sold()
        player.persistNow()
        return Result.OK
    }
}
