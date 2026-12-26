package gg.rsmod.plugins.content.mechanics.membership

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import kotlin.random.Random

/**
 * TIERS-2612 (owner 2026-12-26: "custom mystery packs custom caskets"): the two caskets of the website store. Inside is one item of the 78
 * Token store, never worth less than the casket, and never one he already has as long as something is left. Everything in them can also be
 * bought directly. The website shows these chances (lib/store.ts, CASKETS): change them in both places.
 */
object MysteryCasket {
    /** [chance] in percent for an item that costs [price] tokens in the store. */
    class Prize(
        val chance: Int,
        val price: Int,
    )

    enum class Casket(
        val item: Int,
        val title: String,
        val prizes: List<Prize>,
    ) {
        MYSTERY(Items.CASKET_HARD_2746, "Mystery casket", listOf(Prize(85, 250), Prize(13, 500), Prize(2, 1_000))),
        ROYAL(Items.CASKET_HARD_2744, "Royal casket", listOf(Prize(80, 500), Prize(16, 1_000), Prize(4, 2_500))),
    }

    /** The kits of that price, and at 2,500 tokens the 3rd Age pieces. */
    fun pool(price: Int): List<StoreCatalogue.Entry> =
        StoreCatalogue.entries(StoreCatalogue.Shop.DONATOR).filter {
            it.price == price && (it.kind == StoreCatalogue.Kind.KIT || (price == THIRD_AGE_PRICE && it.category == "3rd Age"))
        }

    private const val THIRD_AGE_PRICE = 2_500

    private fun has(
        player: Player,
        entry: StoreCatalogue.Entry,
    ): Boolean = Possessions.whereOwned(player, (entry.resultItems + entry.purchaseItem).toSet()) != null

    /** The rolled price first; when he has all of those, the better ones, then the lesser ones; with everything owned any of the rolled price. */
    internal fun draw(
        casket: Casket,
        random: Random,
        owned: (StoreCatalogue.Entry) -> Boolean,
    ): StoreCatalogue.Entry {
        var roll = random.nextInt(100)
        val rolled = casket.prizes.indexOfFirst { prize -> (roll < prize.chance).also { roll -= prize.chance } }
        val order = (rolled until casket.prizes.size) + (0 until rolled).reversed()
        return order.asSequence().map { i -> pool(casket.prizes[i].price).filterNot(owned) }.firstOrNull { it.isNotEmpty() }?.random(random)
            ?: pool(casket.prizes[rolled].price).random(random)
    }

    fun open(
        player: Player,
        slot: Int,
        random: Random = Random.Default,
    ): Boolean {
        val held = player.inventory[slot] ?: return false
        val casket = Casket.values().firstOrNull { it.item == held.id } ?: return false
        // The last casket makes its own room.
        if (held.amount > 1 && player.inventory.freeSlotCount == 0) {
            player.message("You need a free inventory space to open the ${casket.title.lowercase()}.")
            return false
        }
        val prize = draw(casket, random) { has(player, it) }
        if (!player.inventory.remove(casket.item, 1, assureFullRemoval = true, beginSlot = slot).hasSucceeded()) return false
        if (!player.inventory.add(prize.purchaseItem, 1, assureFullInsertion = true).hasSucceeded()) {
            player.inventory.add(casket.item, 1, beginSlot = slot)
            return false
        }
        val name = player.world.definitions.get(ItemDef::class.java, prize.purchaseItem).name
        player.message("<col=00ff00>You open the ${casket.title.lowercase()} and find: $name!</col>")
        if (prize.price == casket.prizes.last().price) {
            player.world.players.forEach { it.message("<col=ff981f>${player.username} found $name in a ${casket.title}!</col>") }
        }
        Trace.log(Trace.Cat.ITEM) { "store: ${player.username} opened a ${casket.title}: ${prize.purchaseItem} $name" }
        player.persistNow()
        return true
    }
}
