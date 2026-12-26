package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.slayer.LarransChests

/** OSRS Wiki "Muddy chest" (Lava Maze), read 26-12-2026. */
object MuddyChest {
    val ALWAYS =
        listOf(
            Item(Items.UNCUT_RUBY, 1), Item(Items.MITHRIL_BAR_NOTED, 2), Item(Items.LAW_RUNE, 5), Item(Items.DEATH_RUNE, 5), Item(Items.CHAOS_RUNE, 15),
        )

    /** "There is a 3/40 chance to receive one additional drop": slots of 280. */
    private val RARE =
        listOf(
            3 to Item(Items.BLIGHTED_MANTA_RAY_NOTED, 25),
            3 to Item(Items.BLIGHTED_KARAMBWAN_NOTED, 25),
            3 to Item(Items.BLIGHTED_ANCIENT_ICE_SACK, 25),
            3 to Item(Items.BLIGHTED_ANGLERFISH_NOTED, 15),
            3 to Item(Items.BLIGHTED_SUPER_RESTORE4_NOTED, 3),
            6 to Item(LarransChests.KEY, 1),
        )
    const val RARE_TOTAL = 280

    /** [roll] is 0 until [RARE_TOTAL]. */
    fun rare(roll: Int): Item? {
        var left = roll
        return RARE.firstOrNull { (slots, _) -> left < slots || run { left -= slots; false } }?.second?.let { Item(it) }
    }
}
