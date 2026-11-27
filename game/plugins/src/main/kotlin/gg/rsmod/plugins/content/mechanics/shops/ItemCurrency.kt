package gg.rsmod.plugins.content.mechanics.shops

import gg.rsmod.game.action.EquipAction
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.LAST_VIEWED_SHOP_ITEM_FREE
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.shop.PurchasePolicy
import gg.rsmod.game.model.shop.Shop
import gg.rsmod.game.model.shop.ShopCurrency
import gg.rsmod.game.model.shop.ShopItem
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.util.Misc
import kotlin.math.min

/**
 * @author Tom <rspsmods@gmail.com>
 */
open class ItemCurrency(
    itemCurrency: Int,
    private val singularCurrency: String,
    private val pluralCurrency: String,
) : ShopCurrency {
    private data class AcceptItemState(
        val acceptable: Boolean,
        val errorMessage: String,
    )

    private fun canAcceptItem(
        shop: Shop,
        world: World,
        item: Int,
    ): AcceptItemState {
        if (item == currencyItem || gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem.isEmblem(item)) {
            return AcceptItemState(acceptable = false, errorMessage = "You can't sell this item to a shop.")
        }
        when (shop.purchasePolicy) {
            PurchasePolicy.BUY_TRADEABLES -> {
                if (!Item(item).getDef(world.definitions).tradeable) {
                    return AcceptItemState(acceptable = false, errorMessage = "You can't sell this item.")
                }
            }
            PurchasePolicy.BUY_STOCK -> {
                if (shop.items.none { it?.item == item }) {
                    return AcceptItemState(acceptable = false, errorMessage = "You can't sell this item to this shop.")
                }
            }
            PurchasePolicy.BUY_ALL -> return AcceptItemState(acceptable = true, errorMessage = "")
            PurchasePolicy.BUY_NONE -> return AcceptItemState(
                acceptable = false,
                errorMessage = "You can't sell any items to this shop.",
            )
            else -> throw RuntimeException(
                "Unhandled purchase policy. [shop=${shop.name}, policy=${shop.purchasePolicy}]",
            )
        }
        return AcceptItemState(acceptable = true, errorMessage = "")
    }

    override fun onSellValueMessage(
        p: Player,
        shopItem: ShopItem,
        freeItem: Boolean,
    ) {
        val unnoted = Item(shopItem.item).toUnnoted(p.world.definitions)
        val value = sellPriceOf(p.world, shopItem)
        val name = unnoted.getName(p.world.definitions)
        val currency = if (value != 1) pluralCurrency else singularCurrency
        val def = unnoted.getDef(p.world.definitions)
        p.attr[LAST_VIEWED_SHOP_ITEM_FREE] = freeItem
        if (freeItem) {
            p.message("$name: is free, go ahead and take one!")
        } else {
            p.message("$name: currently costs ${value.format()} $currency.")
        }
        p.openInterface(interfaceId = 449, dest = InterfaceDestination.TAB_AREA)

        // Sets some component text colors
        p.setVarc(1241, 0xeb981f)

        /**
         * 741 - the item
         * 742 - unknown
         * 743 - the type of currency
         * 744 - if the item should be free (-1), paid for (value), or if the stock is empty (1)
         * 745 - unknown
         * 746 - ranged information (fires arrows up to... etc)
         *
         */
        for (i in 740..746) {
            when (i) {
                741 -> p.setVarc(i, shopItem.item)
                743 -> p.setVarc(i, currencyItem)
                744 -> {
                    if (freeItem) {
                        p.setVarc(i, -1)
                    } else {
                        p.setVarc(i, value)
                    }
                }
                746 -> p.setVarc(i, -1)
                else -> p.setVarc(i, 1)
            }
        }

        p.setVarcString(25, "<col=eb981f>${def.examine!!}<br>")
        p.setVarcString(35, getAttackBonuses(p.world, Item(shopItem.item)).toString())
        p.setVarcString(52, getDefenceBonuses(p.world, Item(shopItem.item)).toString())

        val color = "<br><col=eb981f>"
        val builder = StringBuilder()
        builder.append("<br>")
        builder.append("${color}Stab")
        builder.append("${color}Slash")
        builder.append("${color}Crush")
        builder.append("${color}Magic")
        builder.append("${color}Ranged")
        builder.append("${color}Summoning")
        p.setVarcString(36, builder.toString())
        builder.clear()

        val levelRequirements = def.skillReqs
        if (levelRequirements != null) {
            p.setVarcString(
                34,
                "${color}Worn ${ItemDef.getSlotText(
                    Item(shopItem.item).getDef(p.world.definitions).equipSlot,
                )}, requiring:",
            )
            for (entry in levelRequirements.entries) {
                val skill = entry.key.toInt()
                val level = entry.value
                val skillName = EquipAction.SKILL_NAMES[skill]
                if (p.skills.getMaxLevel(skill) < level) {
                    p.setVarcString(26, "<col=D55B5B>Level $level ${Misc.formatForDisplay(skillName)}")
                } else {
                    p.setVarcString(26, "<col=5BD564>Level $level ${Misc.formatForDisplay(skillName)}")
                }
            }
        } else {
            p.setVarcString(26, "<br>")
            p.setVarcString(34, "<br>")
        }
    }

    private fun getAttackBonuses(
        world: World,
        item: Item,
    ): String? {
        val brown = "<br><col=eb981f>"
        val yellow = "<br><col=FFFF00>"
        val builder = StringBuilder()
        builder.append("${brown}Attack")
        for (i in 0..4) {
            val bonus = item.getDef(world.definitions).bonuses[i]
            if (bonus > 0) {
                builder.append("$yellow+$bonus")
            } else {
                builder.append("${yellow}$bonus")
            }
        }
        builder.append("$yellow---")
        builder.append("${brown}Strength")
        builder.append("${brown}Ranged Strength")
        builder.append("${brown}Prayer bonus")
        builder.append("${brown}Magic damage")
        return builder.toString()
    }

    private fun getDefenceBonuses(
        world: World,
        item: Item,
    ): String? {
        val brown = "<br><col=eb981f>"
        val yellow = "<br><col=FFFF00>"
        val builder = StringBuilder()
        builder.append("${brown}Defence")
        var currentIndex = 5
        for (i in 0..9) {
            val bonus = item.getDef(world.definitions).bonuses[currentIndex]
            currentIndex++
            if (bonus > 0) {
                builder.append("$yellow+$bonus")
            } else {
                builder.append("${yellow}$bonus")
            }
        }
        return builder.toString()
    }

    override fun onBuyValueMessage(
        p: Player,
        shop: Shop,
        item: Int,
    ) {
        val unnoted = Item(item).toUnnoted(p.world.definitions)
        val acceptance = canAcceptItem(shop, p.world, unnoted.id)
        if (acceptance.acceptable) {
            val shopItem = shop.items.filterNotNull().firstOrNull { it.item == unnoted.id }
            val stock = shopItem?.currentAmount ?: 0
            val value = buyPriceOf(p.world, shopItem, unnoted.id, stock)
            val name = unnoted.getName(p.world.definitions)
            val currency = if (value != 1) pluralCurrency else singularCurrency
            if (value <= 0) {
                p.message("$name: shop won't buy this item.")
                return
            }
            p.message("$name: shop will buy for ${value.format()} $currency")
        } else {
            p.message(acceptance.errorMessage)
        }
    }

    override fun getSellPrice(
        world: World,
        item: Int,
    ): Int {
        val cost = world.definitions.get(ItemDef::class.java, item).cost
        if (cost <= 0) {
            return 1
        }
        return world.definitions.get(ItemDef::class.java, item).cost
    }

    /**
     * What this shop charges for one [shopItem]: its authored price, otherwise the cache value.
     *
     * Audit E-03: a coin shop never sells below the high-alchemy value (`ceil(0.6 * cost)`, OSRS: a shop price is never
     * below an item's value), so buying from a shop and high-alching can never print coins. A zero/absent-price item
     * stays unavailable (see [sellToPlayer]); the floor only raises a positive price. Untradeable items cannot be
     * alched (alchemy.plugin.kts), so their authored price stands.
     */
    open fun sellPriceOf(
        world: World,
        shopItem: ShopItem,
    ): Int {
        val base = shopItem.sellPrice ?: getSellPrice(world, shopItem.item)
        if (base <= 0 || currencyItem != gg.rsmod.plugins.api.cfg.Items.COINS_995) return base
        val def = world.definitions.getNullable(ItemDef::class.java, Item(shopItem.item).toUnnoted(world.definitions).id) ?: return base
        if (!def.tradeable) return base
        // N191: high alchemy pays at most the GE price (Alchemy.coins), so the floor is that capped value.
        val ge = gg.rsmod.plugins.content.mechanics.exchange.GePrice.unit(world, def.id)
        val floor = if (ge > 0) minOf(highAlchValue(def.cost), ge.toLong()) else highAlchValue(def.cost)
        return maxOf(base.toLong(), floor).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /** N42/N114: the window's price label is exactly what [sellToPlayer] charges. */
    override fun priceOf(
        world: World,
        shopItem: ShopItem,
    ): Int = sellPriceOf(world, shopItem)

    /**
     * What this shop pays for one [unnoted] item while it holds [stock] of it.
     *
     * Audit E-05: never more than one unit of currency below what the same shop sells that item for, so selling to a
     * shop and buying it straight back can never gain anything (a wiki sell price could be lower than the cache-based
     * buy price, e.g. ticket shops). A result of 0 or less means the shop won't buy it.
     */
    open fun buyPriceOf(
        world: World,
        shopItem: ShopItem?,
        unnoted: Int,
        stock: Int,
    ): Int {
        val offered = shopItem?.buyPrice ?: genericBuyPrice(world, unnoted, stock)
        val sells =if (shopItem != null) sellPriceOf(world, shopItem) else sellPriceOf(world, ShopItem(unnoted, amount = 0))
        return minOf(offered, sells - 1)
    }

    /**
     * GE-GENERAL-STORE-LOOP (OPERATIE FINAL econscan 28-11, P0): the general-store formula below pays 40 % of the 667 cache value,
     * which is often far above the OSRS price the Grand Exchange house sells at (Red cape: house 98 coins, every general store
     * 24,000; 136 items). Same rule as N191 for high alchemy: a coin shop values a tradeable item at most at its GE price
     * ([GePrice.unit]), so buying from the house and selling to any shop never pays. Authored [ShopItem.buyPrice]s stay (the house
     * ask is already held above them, [gg.rsmod.plugins.content.mechanics.exchange.GeHousePricing]).
     */
    private fun genericBuyPrice(
        world: World,
        item: Int,
        stock: Int,
    ): Int {
        if (currencyItem != gg.rsmod.plugins.api.cfg.Items.COINS_995) return getBuyPrice(stock, world, item)
        val def = world.definitions.getNullable(ItemDef::class.java, item) ?: return getBuyPrice(stock, world, item)
        val ge = if (def.tradeable) gg.rsmod.plugins.content.mechanics.exchange.GePrice.unit(world, item) else 0
        return buyPriceForValue(if (ge > 0) minOf(def.cost, ge) else def.cost, stock)
    }

    override fun getBuyPrice(
        stock: Int,
        world: World,
        item: Int,
    ): Int = buyPriceForValue(world.definitions.get(ItemDef::class.java, item).cost, stock)

    private fun buyPriceForValue(
        value: Int,
        stock: Int,
    ): Int {
        val firstItemSellPriceFactor = 0.4
        val sellPriceDecreasePerItem = 0.03
        val maxNumItemsBeforePriceDecrease = 10
        return (
            value * firstItemSellPriceFactor -
                sellPriceDecreasePerItem * value * min(stock, maxNumItemsBeforePriceDecrease)
        ).toInt()
    }

    override fun giveToPlayer(
        p: Player,
        shop: Shop,
        slot: Int,
        amt: Int,
    ) {
        val shopItem = shop.sampleItems[slot] ?: return

        var amount = amt
        val moreThanStock = amount > shopItem.currentAmount

        amount = min(amount, shopItem.currentAmount)

        if (amount <= 0) {
            p.filterableMessage("The shop has run out of stock.")
            return
        }

        if (moreThanStock) {
            p.filterableMessage("The shop has run out of stock.")
        }

        val add = p.inventory.add(item = shopItem.item, amount = amount, assureFullInsertion = false)
        if (add.completed == 0) {
            p.message("You don't have enough inventory space.")
        }

        if (add.completed > 0 && shopItem.amount != Int.MAX_VALUE) {
            shop.sampleItems[slot]!!.currentAmount -= add.completed

            /*
             * Check if the item is temporary and should be removed from the shop.
             */
            if (shop.sampleItems[slot]?.amount == 0 && shop.sampleItems[slot]?.temporary == true) {
                shop.sampleItems[slot] = null
            }

            shop.refresh(p.world)
        }
    }

    override fun sellToPlayer(
        p: Player,
        shop: Shop,
        slot: Int,
        amt: Int,
    ) {
        val shopItem = shop.items[slot] ?: return
        // Debug toolkit: every purchase with its price; a 0-price shop item is a PROBLEM (free item / unset price).
        val tracedPrice = runCatching { sellPriceOf(p.world, shopItem) }.getOrDefault(-1)
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "shop buy ${p.username} '${shop.name}' item=${shopItem.item} amount=$amt price=$tracedPrice currency=$currencyItem" }
        if (tracedPrice == 0) {
            gg.rsmod.game.model.Trace.problem(gg.rsmod.game.model.Trace.Cat.ITEM) { "shop '${shop.name}' sells item ${shopItem.item} for 0" }
        }

        val currencyCost = sellPriceOf(p.world, shopItem)
        if (currencyCost <= 0 || amt <= 0) {
            // A zero/negative authoring value must never turn into a free-item or
            // negative-quantity transaction through division/rounding.
            p.message("This item is not currently available for purchase.")
            return
        }
        val currencyCount = p.inventory.getItemCount(currencyItem)

        var amount = Math.min(Math.floor(currencyCount.toDouble() / currencyCost.toDouble()).toInt(), amt)

        if (amount <= 0) {
            p.notEnough("You don't have enough $pluralCurrency.")
            return
        }

        val moreThanStock = amount > shopItem.currentAmount

        amount = Math.min(amount, shopItem.currentAmount)

        if (amount <= 0) {
            p.filterableMessage("The shop has run out of stock.")
            return
        }

        if (moreThanStock) {
            p.filterableMessage("The shop has run out of stock.")
        }

        // Audit E-09: buy only what fits. The coins used to be taken for the whole amount and the refund for what did
        // not fit was added without checking, so a full inventory destroyed coins.
        // N220: a row shown as the item itself can hand out its banknote (the Quartermaster's bulk supplies).
        val delivered = deliveredId(p.world.definitions, shopItem)
        amount = Math.min(amount, room(p, delivered))
        if (amount <= 0) {
            p.message("You don't have enough inventory space.")
            return
        }

        val totalCost = currencyCost.toLong() * amount.toLong()

        if (totalCost > Int.MAX_VALUE) {
            return
        }

        if (p.inventory.getItemCount(itemId = currencyItem) < totalCost) {
            p.notEnough("You don't have enough $pluralCurrency.")
            return
        }

        val remove = p.inventory.remove(item = currencyItem, amount = totalCost.toInt(), assureFullRemoval = true)
        if (remove.hasFailed()) {
            return
        }

        val add = p.inventory.add(item = delivered, amount = amount, assureFullInsertion = false)
        if (add.completed == 0) {
            p.message("You don't have enough inventory space.")
        }

        if (add.getLeftOver() > 0) {
            // Audit E-09: never destroy the refund - inventory first, otherwise the bank.
            val refund = Math.min(Int.MAX_VALUE.toLong(), add.getLeftOver().toLong() * currencyCost).toInt()
            val back = p.inventory.add(item = currencyItem, amount = refund, assureFullInsertion = false).completed
            if (back < refund) {
                val banked = p.bank.add(item = currencyItem, amount = refund - back, assureFullInsertion = false).completed
                if (back + banked < refund) {
                    logger.error { "Shop refund of $refund x $currencyItem for ${p.username} only partly delivered (${back + banked})." }
                }
            }
        }

        if (add.completed > 0 && shopItem.amount != Int.MAX_VALUE) {
            shop.items[slot]!!.currentAmount -= add.completed

            /*
             * Check if the item is temporary and should be removed from the shop.
             */
            if (shop.items[slot]?.currentAmount == 0 && shop.items[slot]?.temporary == true) {
                shop.items[slot] = null
            }

            shop.refresh(p.world)
        }
    }

    override fun buyFromPlayer(
        p: Player,
        shop: Shop,
        slot: Int,
        amt: Int,
    ) {
        val item = p.inventory[slot] ?: return
        gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "shop sell ${p.username} '${shop.name}' item=${item.id} amount=$amt currency=$currencyItem" }
        val unnoted = item.toUnnoted(p.world.definitions).id
        val acceptance = canAcceptItem(shop, p.world, unnoted)

        if (!acceptance.acceptable) {
            p.message(acceptance.errorMessage)
            return
        }

        val shopSlot = shop.items.indexOfFirst { it?.item == unnoted }
        val shopItem = if (shopSlot != -1) shop.items[shopSlot] else null
        val count = shopItem?.currentAmount ?: 0

        // Only exemplars without value state are sold: the shop stocks bare ids, so a used Chaotic or a degraded Moon piece
        // would come back out of the shop fully charged (bug search 2026-10-02, ROOT_CAUSES 133).
        if (p.inventory.statelessCount(item.id) <= 0) {
            p.message("Uncharge, repair or empty that item before you sell it.")
            return
        }
        val amount = Math.min(Math.min(p.inventory.statelessCount(item.id), amt), Int.MAX_VALUE - count)

        if (count == 0 && shop.items.none { it == null } || amount <= 0) {
            p.filterableMessage("The shop has run out of space.")
            return
        }

        // Audit E-05: clamped below this shop's own sell price, see [buyPriceOf].
        val price = buyPriceOf(p.world, shopItem, unnoted, count)
        if (price <= 0) {
            p.filterableMessage("The shop won't buy this item for that price.")
            return
        }

        // Stateless exemplars only (see above), so the "no inventory space" path below can put them back by id exactly.
        val sold = p.inventory.removeStateless(item.id, amount)
        if (sold == 0) {
            return
        }

        val compensation = Math.min(Int.MAX_VALUE.toLong(), price.toLong() * sold.toLong()).toInt()
        val add = p.inventory.add(item = currencyItem, amount = compensation, assureFullInsertion = true)
        if (add.requested > 0 && add.completed > 0 || compensation == 0) {
            if (shopSlot != -1) {
                shop.items[shopSlot]!!.currentAmount += sold
            } else {
                val freeSlot = shop.items.indexOfFirst { it == null }
                check(freeSlot != -1)
                shop.items[freeSlot] = ShopItem(unnoted, amount = 0, temporary = true)
                shop.items[freeSlot]!!.currentAmount = sold
            }
            shop.refresh(p.world)
        } else {
            p.inventory.add(item.id, sold, assureFullInsertion = false, applyCreationRedirect = false) // stateless exemplars only
            p.message("You don't have enough inventory space.")
        }
    }

    /**
     * Audit E-09: how many of [itemId] the inventory can take now, before any currency leaves it. Conservative: a
     * currency stack that the purchase would empty does not count as a free slot.
     */
    private fun room(
        p: Player,
        itemId: Int,
    ): Int {
        val def = p.world.definitions.get(ItemDef::class.java, itemId)
        if (!def.stackable && !def.noted) return p.inventory.freeSlotCount
        val held = p.inventory.getItemCount(itemId)
        return when {
            held > 0 -> Int.MAX_VALUE - held
            p.inventory.freeSlotCount > 0 -> Int.MAX_VALUE
            else -> 0
        }
    }

    override val currencyItem = itemCurrency

    companion object : mu.KLogging() {
        /**
         * N220: what buying [shopItem] hands out - the item itself, or its banknote for a [ShopItem.deliverNoted] row whose item has
         * one (not for an item that stacks by itself, nor a note link that does not point back).
         */
        fun deliveredId(
            definitions: gg.rsmod.game.fs.DefinitionSet,
            shopItem: ShopItem,
        ): Int {
            if (!shopItem.deliverNoted) return shopItem.item
            val def = definitions.getNullable(ItemDef::class.java, shopItem.item) ?: return shopItem.item
            return noteOf(definitions, def)
        }

        /** The banknote of [def] when it has one and does not stack by itself; otherwise the item itself. */
        fun noteOf(
            definitions: gg.rsmod.game.fs.DefinitionSet,
            def: ItemDef,
        ): Int {
            if (def.stacks || def.noteTemplateId != 0 || def.noteLinkId <= 0) return def.id
            val note = definitions.getNullable(ItemDef::class.java, def.noteLinkId) ?: return def.id
            return if (note.noted && note.noteLinkId == def.id) note.id else def.id
        }

        /** High-alchemy value of an item with cache value [cost]: `ceil(0.6 * cost)`, in Long. */
        fun highAlchValue(cost: Int): Long = (cost.coerceAtLeast(0).toLong() * 3 + 4) / 5
    }
}
