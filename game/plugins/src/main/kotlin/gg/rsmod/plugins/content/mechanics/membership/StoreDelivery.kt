package gg.rsmod.plugins.content.mechanics.membership

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.PointBalance
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.service.store.PurchaseLedger
import gg.rsmod.game.service.store.PurchaseLedger.Status
import gg.rsmod.game.service.store.StoreProducts
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules
import gg.rsmod.plugins.content.mechanics.practicepvp.PracticePvp
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.skills.summoning.FightingPet
import gg.rsmod.plugins.content.skills.summoning.Pets

/**
 * TIERS-2612 (owner 2026-12-26): hands out what was bought on the website - a tier with its crown, tokens and a pack's items into the
 * inventory - the moment the player is online, otherwise at his next login. ::claim asks again when he had no room.
 */
object StoreDelivery {
    /** Comma separated ids of the once-per-account products he had. */
    val BOUGHT_ONCE = AttributeKey<String>(persistenceKey = "store_once78")

    /** The Starter Pack staff can give as well (::givestarter): one per account, whichever way it came. */
    private const val STARTER = "starter"

    fun deliver(
        player: Player,
        ledger: PurchaseLedger? = PurchaseLedger.instance,
        products: (String) -> StoreProducts.Product? = { StoreProducts.find(it) },
    ): Int {
        ledger ?: return 0
        var done = 0
        for (order in ledger.waiting(player.username)) {
            val product = products(order.product)
            if (product == null) {
                problem(player, order, "unknown product")
                continue
            }
            if (order.status == Status.TAKE_BACK) {
                ledger.mark(order.id, Status.CANCELLED)
                takeBack(player, product)
                problem(player, order, "money went back, product taken back")
                continue
            }
            if (product.pets.any { variant(it) == null }) {
                // Not in this cache or a typing error: paid for, so it waits for staff instead of arriving without the pet.
                problem(player, order, "unknown pet in ${product.pets}")
                continue
            }
            if (owned(player, product)) {
                ledger.mark(order.id, Status.ALREADY_OWNED)
                player.message("<col=ff0000>You already have ${product.name}, so this payment gave you nothing. Contact staff to get your money back.</col>")
                problem(player, order, "already owned, pay it back")
                continue
            }
            // In a Practice PvP match his inventory is borrowed and disappears afterwards.
            if (product.items.isNotEmpty() && PracticePvp.isHoldingTempGear(player)) {
                player.message("Your ${product.name} is waiting. Type ::claim after your match.")
                continue
            }
            if (!hasRoom(player, product)) {
                player.message("<col=ff0000>Your ${product.name} is waiting, but you have no room for it. Make room and type ::claim.</col>")
                continue
            }
            // Marked before giving: whatever goes wrong below, an order is never handed out twice (staff can see it in ::orders).
            ledger.mark(order.id, Status.DELIVERED)
            give(player, product)
            done++
            Trace.log(Trace.Cat.PLUGIN) { "store: order ${order.id} (${product.id}) handed to ${player.username}" }
        }
        if (done > 0) player.persistNow()
        return done
    }

    private fun owned(
        player: Player,
        product: StoreProducts.Product,
    ): Boolean = (product.member && player.attr[CharacterCreatorRules.MEMBER78] == true) || (product.once && product.id in boughtOnce(player)) ||
            (product.id == STARTER && player.attr[Membership.STARTER_PACK] == true) || hasPets(player, product)

    private fun variant(pet: String): Pets.Variant? = FightingPet.named(pet)?.variant

    /** Nothing but pets, and he has every one of them already: out, put away, or waiting at Perdu. A pack with something else in it still comes. */
    private fun hasPets(
        player: Player,
        product: StoreProducts.Product,
    ): Boolean {
        if (product.pets.isEmpty() || product.member || product.legendaryMonths > 0 || product.tokens > 0 || product.items.isNotEmpty()) return false
        val had = Pets.ownedOnce(player)
        return product.pets.all { name -> variant(name)?.let { it.pet in had || Pets.owns(player, it.pet) } == true }
    }

    private fun boughtOnce(player: Player): Set<String> = player.attr[BOUGHT_ONCE].orEmpty().split(',').filter { it.isNotEmpty() }.toSet()

    /** Every stack of the pack fits into the inventory or the bank. */
    private fun hasRoom(
        player: Player,
        product: StoreProducts.Product,
    ): Boolean = product.items.sumOf { if (player.world.definitions.get(ItemDef::class.java, it.id).stackable) 1 else it.amount } <= player.inventory.freeSlotCount + player.bank.freeSlotCount

    private fun give(
        player: Player,
        product: StoreProducts.Product,
    ) {
        if (product.id == STARTER) player.attr[Membership.STARTER_PACK] = true
        if (product.once) player.attr[BOUGHT_ONCE] = (boughtOnce(player) + product.id).joinToString(",")
        if (product.member) Membership.giveMember(player)
        if (product.legendaryMonths > 0) Membership.giveLegendary(player, product.legendaryMonths)
        if (product.tokens > 0) PointBalance.add(player.attr, StoreCatalogue.Currency.DONATOR.attr, product.tokens)
        var banked = false
        product.items.forEach { item ->
            val left = player.inventory.add(item.id, item.amount, assureFullInsertion = false).let { item.amount - it.completed }
            if (left > 0) {
                banked = true
                val lost = left - player.bank.add(item.id, left, assureFullInsertion = false).completed
                if (lost > 0) Trace.problem(Trace.Cat.ITEM) { "store: ${player.username} did not get $lost x ${item.id} of ${product.id}" }
            }
        }
        // The way every pet comes: following, in the backpack or the bank, or kept by Perdu; it is on his account for good.
        val pets = product.pets.filter { name -> variant(name)?.let { it.pet !in Pets.ownedOnce(player) && !Pets.owns(player, it.pet) } == true }
        pets.forEach { name -> variant(name)?.let { Pets.award(player, it.pet, it.item, purchased = true) } }
        if (pets.isNotEmpty()) player.message("<col=00ff00>Thank you for your purchase! ${pets.joinToString(" and ")} ${if (pets.size == 1) "is" else "are"} yours for good.</col>")
        if (product.tokens > 0 || product.items.isNotEmpty()) {
            val got = listOfNotNull(
                "%,d 78 Tokens have been added to your account".format(java.util.Locale.US, product.tokens).takeIf { product.tokens > 0 },
                "your items are in your inventory${if (banked) " and bank" else ""}".takeIf { product.items.isNotEmpty() },
            ).joinToString(" and ")
            // A token pack is called after its tokens: once is enough.
            val name = if (product.items.isEmpty() && product.name.endsWith("78 Tokens")) "" else "${product.name}: "
            player.message("<col=00ff00>Thank you for your purchase! $name$got.</col>")
        }
    }

    /** A refund or a disputed payment: the tier or the tokens go; items already used or traded cannot be found back. */
    private fun takeBack(
        player: Player,
        product: StoreProducts.Product,
    ) {
        if (product.member) player.attr[CharacterCreatorRules.MEMBER78] = false
        if (product.legendaryMonths > 0) Membership.takeLegendary(player, product.legendaryMonths)
        if (product.tokens > 0) {
            val key = StoreCatalogue.Currency.DONATOR.attr
            PointBalance.take(player.attr, key, product.tokens.coerceAtMost(PointBalance.of(player.attr, key).coerceAtLeast(0)))
        }
        product.pets.forEach { name -> variant(name)?.let { Pets.takeBack(player, it.pet) } }
        Membership.refresh(player)
        player.message("The payment for your ${product.name} was returned, so it has been removed from your account.")
        player.persistNow()
    }

    private fun problem(
        player: Player,
        order: PurchaseLedger.Order,
        why: String,
    ) = Trace.problem(Trace.Cat.PLUGIN) { "store: order ${order.id} (${order.product}) of ${player.username}: $why" }

    fun install(world: World) {
        // A test server has no website; ::storeorder tries the same path there.
        if (PurchaseLedger.instance == null) PurchaseLedger.instance = PurchaseLedger(null)
        PurchaseLedger.onOrder = { name -> world.getPlayerForName(name)?.let { deliver(it) } }
    }

    fun line(order: PurchaseLedger.Order): String =
        "${order.id.takeLast(10)} | ${order.account} | ${order.product} | ${order.status.name.lowercase().replace('_', ' ')} | " +
            java.time.Instant.ofEpochMilli(order.at).toString().take(16).replace('T', ' ')
}
