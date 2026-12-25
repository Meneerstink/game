package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*

/**
 * AUDIT 25-12: the dairy churns answered nothing. OSRS Wiki "Dairy churn", "Pot of cream", "Pat of butter" and "Cheese" (levels,
 * experience and ticks per starting item); animation and messages of the Void donor (DairyChurn.kt).
 */
object DairyChurn {
    class Way(val from: Int, val xp: Double, val ticks: Int)

    enum class Product(val item: Int, val level: Int, val named: String, vararg val ways: Way) {
        CREAM(Items.POT_OF_CREAM, 21, "a pot of cream", Way(Items.BUCKET_OF_MILK, 18.0, 10)),
        BUTTER(Items.PAT_OF_BUTTER, 38, "a pat of butter", Way(Items.POT_OF_CREAM, 22.5, 10), Way(Items.BUCKET_OF_MILK, 40.5, 19)),
        CHEESE(Items.CHEESE, 48, "some cheese", Way(Items.PAT_OF_BUTTER, 23.5, 10), Way(Items.POT_OF_CREAM, 46.0, 19), Way(Items.BUCKET_OF_MILK, 64.0, 26)),
        ;

        /** The way that needs the least churning with what the player carries. */
        fun way(player: Player): Way? = ways.firstOrNull { player.inventory.contains(it.from) }
    }

    const val ANIM = 2793
    val INPUTS = intArrayOf(Items.BUCKET_OF_MILK, Items.POT_OF_CREAM, Items.PAT_OF_BUTTER)

    fun open(player: Player) {
        val products = Product.values().filter { it.way(player) != null }
        if (products.isEmpty()) {
            player.message("You need some milk, cream or butter to use in the churn.")
            return
        }
        player.queue {
            produceItemBox(
                *products.map { it.item }.toIntArray(),
                maxItems = INPUTS.sumOf { player.inventory.getItemCount(it) },
                logic = { item, amount -> products.firstOrNull { it.item == item }?.let { churn(this, it, amount) } },
            )
        }
    }

    private fun churn(player: Player, product: Product, amount: Int) {
        if (player.skills.getCurrentLevel(Skills.COOKING) < product.level) {
            player.message("You need a Cooking level of ${product.level} to make ${product.named}.")
            return
        }
        player.queue {
            repeat(amount) {
                val way = product.way(player) ?: return@queue
                var ticks = way.ticks
                while (ticks > 0) {
                    player.animate(ANIM)
                    wait(minOf(ticks, 3))
                    ticks -= 3
                }
                player.animate(-1)
                if (!finish(player, product, way)) return@queue
                wait(1)
            }
        }
    }

    /** One churned item: the input goes, the product comes, and milk leaves its bucket (on the ground when the pack is full). */
    fun finish(player: Player, product: Product, way: Way): Boolean {
        if (!player.inventory.remove(way.from, 1, assureFullRemoval = true).hasSucceeded()) return false
        player.inventory.add(product.item)
        if (way.from == Items.BUCKET_OF_MILK && player.inventory.add(Items.BUCKET).hasFailed()) {
            player.world.spawn(GroundItem(Items.BUCKET, 1, player.tile, player))
        }
        player.addXp(Skills.COOKING, way.xp)
        player.filterableMessage("You make ${product.named}.")
        return true
    }
}
