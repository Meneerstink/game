package gg.rsmod.plugins.content.drops

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.hasItem

/**
 * DROPS-OSRS-DIFF-REST2/53 (18-12): the essence pouch drop of the Abyss creatures, as OSRS.
 * OSRS Wiki "Essence pouch": the pouches are dropped in increasing size - the creature drops the smallest pouch the player
 * does not own yet (inventory or bank; a degraded pouch counts as owned), and once all four are owned it drops none.
 * One separate roll per kill: Abyssal guardian 1/8, Abyssal walker 1/5, Abyssal leech 1/42 (Wiki drop tables).
 * The 667/donor tables (pablomgp-osrs abyssal_*.plugin.kts) had 4 pouch slots of 6/256 inside the main table instead.
 */
object AbyssalPouchDrop {
    /** Smallest first; each pouch with its degraded variant. */
    val ORDER: List<IntArray> =
        listOf(
            intArrayOf(Items.SMALL_POUCH),
            intArrayOf(Items.MEDIUM_POUCH, Items.MEDIUM_POUCH_5511),
            intArrayOf(Items.LARGE_POUCH, Items.LARGE_POUCH_5513),
            intArrayOf(Items.GIANT_POUCH, Items.GIANT_POUCH_5515),
        )

    /** The pouch the next pouch drop gives, or null when every pouch is owned. */
    fun next(owns: (Int) -> Boolean): Int? = ORDER.firstOrNull { ids -> ids.none(owns) }?.first()

    fun next(player: Player): Int? = next { player.hasItem(it) }

    /** Adds the pouch roll ("1 in [chance]") as its own table. */
    fun DropTableBuilder.pouchRoll(chance: Int) {
        table("Pouch") {
            total(chance)
            val pouch = next(player)
            if (pouch != null) {
                obj(pouch, slots = 1)
                nothing(chance - 1)
            } else {
                nothing(chance)
            }
        }
    }
}
