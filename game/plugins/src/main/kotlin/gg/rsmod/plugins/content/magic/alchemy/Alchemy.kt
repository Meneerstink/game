package gg.rsmod.plugins.content.magic.alchemy

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachIds

/**
 * Coins an alchemy spell pays for one item: 60 % (high) or 40 % (low) of the item's cache value, rounded down. The one
 * formula for the spell itself (alchemy.plugin.kts) and for the Ground Items overlay's "HA" price (ClientHud).
 *
 * N191 (owner 2026-10-22, "alch max = GE-prijs"): never more than the item's Grand Exchange price [gePrice] (the OSRS price,
 * [gg.rsmod.plugins.content.mechanics.exchange.GePrice]) - the 667 cache values are often far above the OSRS prices the shops
 * and the GE now charge (Halibut: 170 coins, high alchemy 2,204), so buying and alching would print coins.
 */
object Alchemy {
    internal const val EMBLEM_REFUSAL_MESSAGE = "The emblem resists your magic."
    private val archaicEmblemNames = (1..10).mapTo(HashSet()) { "Archaic emblem (tier $it)" }

    fun refuseEmblem(player: Player, item: Item): Boolean {
        val definitions = player.world.definitions
        val unnoted = item.toUnnoted(definitions)
        // Tier 5 is the only tier mapped locally. Match imported tiers by their cache name too.
        if (unnoted.id != BreachIds.ARCHAIC_EMBLEM_TIER_5 &&
            definitions.get(ItemDef::class.java, unnoted.id).name !in archaicEmblemNames
        ) return false
        player.message(EMBLEM_REFUSAL_MESSAGE)
        return true
    }

    /** The question before a valuable item is alched: what the spell pays, next to what the item is worth. */
    fun warning(name: String, pays: Int, gePrice: Long): String =
        "Alch $name for ${"%,d".format(java.util.Locale.US, pays)} gp? (GE price ${"%,d".format(java.util.Locale.US, gePrice)} gp)"

    fun coins(
        def: ItemDef,
        highAlchemy: Boolean,
        gePrice: Int? = null,
    ): Int {
        val value = (def.cost * (if (highAlchemy) 0.6 else 0.4)).toInt()
        return if (gePrice != null && gePrice > 0) minOf(value, gePrice) else value
    }
}
