package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import java.util.Locale

/** OSRS cache 2686 scripts 6004–6006: examine price details appear on a separate chat line. */
object ItemExaminePrice {
    val SHOW_GE = AttributeKey<Boolean>(persistenceKey = "examine_show_ge")

    fun line(player: Player, itemId: Int, quantity: Int): String? {
        if (player.attr[SHOW_GE] != true) return null
        val definitions = player.world.definitions
        val unnoted = Item(itemId, 1).toUnnoted(definitions).id
        val item = definitions.getNullable(ItemDef::class.java, unnoted) ?: return null
        if (!GrandExchangeInterface.exchangeable(item)) return null
        val price = GePrice.unit(player.world, unnoted)
        if (price <= 0) return null
        return format(item.name, quantity.coerceAtLeast(1), listOf("GE" to price))
    }

    private fun format(name: String, quantity: Int, prices: List<Pair<String, Int>>): String? {
        val parts = mutableListOf<String>()
        var plainLength = 0
        for ((label, price) in prices) {
            val total = coins(price.toLong() * quantity)
            val perItem = if (quantity > 1) " (${coins(price.toLong())}ea)" else ""
            val plainPart = "$label $total$perItem"
            val nextLength = plainLength + plainPart.length + if (parts.isEmpty()) 0 else 2
            if (nextLength >= 80) continue
            val suffix = if (quantity > 1) " (<col=ef1020>${coins(price.toLong())}</col>ea)" else ""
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
