package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.magic.alchemy.Alchemy
import java.util.Locale

/** OSRS cache 2686 scripts 6004–6006: examine price details appear on a separate chat line. */
object ItemExaminePrice {
    val SHOW_GE = AttributeKey<Boolean>(persistenceKey = "examine_show_ge")
    val SHOW_ALCHEMY = AttributeKey<Boolean>(persistenceKey = "examine_show_alchemy")

    fun line(player: Player, itemId: Int, quantity: Int): String? {
        val showGe = player.attr[SHOW_GE] == true
        val showAlchemy = player.attr[SHOW_ALCHEMY] == true
        if (!showGe && !showAlchemy) return null
        val definitions = player.world.definitions
        val unnoted = Item(itemId, 1).toUnnoted(definitions).id
        val item = definitions.getNullable(ItemDef::class.java, unnoted) ?: return null
        val gePrice = GePrice.unit(player.world, unnoted)
        val prices = buildList {
            if (showGe && gePrice > 0 && GrandExchangeInterface.exchangeable(item)) add("GE" to gePrice)
            if (showAlchemy && item.tradeable && unnoted != Items.COINS_995) {
                val high = Alchemy.coins(item, highAlchemy = true, gePrice = gePrice)
                val low = Alchemy.coins(item, highAlchemy = false, gePrice = gePrice)
                if (high > 0) add("HA" to high)
                if (low > 0) add("LA" to low)
            }
        }
        return format(item.name, quantity.coerceAtLeast(1), prices)
    }

    internal fun format(name: String, quantity: Int, prices: List<Pair<String, Int>>): String? {
        val parts = mutableListOf<String>()
        var plainLength = 0
        for ((label, price) in prices) {
            val total = coins(price.toLong() * quantity)
            val unit = coins(price.toLong())
            val perItem = if (quantity > 1) " (${unit}ea)" else ""
            val nextLength = plainLength + "$label $total$perItem".length + if (parts.isEmpty()) 0 else 2
            if (nextLength >= 80) continue
            val suffix = if (quantity > 1) " (<col=ef1020>${unit}</col>ea)" else ""
            parts += "$label <col=ef1020>$total</col>$suffix"
            plainLength = nextLength
        }
        if (parts.isEmpty()) return null
        val prefix = when {
            quantity >= 100_000 -> "Price"
            quantity > 1 -> "Price of ${coins(quantity.toLong())} x $name"
            else -> "Price of $name"
        }
        return "$prefix: ${parts.joinToString("  ")}"
    }

    private fun coins(value: Long) = String.format(Locale.US, "%,d", value)
}
