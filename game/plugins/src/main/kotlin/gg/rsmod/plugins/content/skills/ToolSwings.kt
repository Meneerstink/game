package gg.rsmod.plugins.content.skills

import gg.rsmod.plugins.content.areas.kourend.KourendItems
import gg.rsmod.plugins.content.skills.fishing.FishingItems
import gg.rsmod.plugins.api.cfg.Items

/** SPELER-20270102-33: the swing of every imported tool with the tool itself in hand; the sequences come from the cache tool ToolSwingTool. */
object ToolSwings {
    const val CHOP_GILDED = 18586
    const val IVY_GILDED = 18587
    const val CHOP_THIRD_AGE = 18588
    const val IVY_THIRD_AGE = 18589
    const val MINE_GILDED = 18590
    const val MINE_THIRD_AGE = 18591
    const val MINE_DRAGON_OR_UPGRADED = 18592
    const val MINE_DRAGON_OR = 18593
    const val BARBTAIL_HARPOON = 18599

    private val HARPOONS =
        mapOf(
            FishingItems.CRYSTAL_HARPOON to 18594, FishingItems.CRYSTAL_HARPOON_INACTIVE to 18595,
            FishingItems.INFERNAL_HARPOON to 18596, FishingItems.INFERNAL_HARPOON_UNCHARGED to 18597,
            KourendItems.DRAGON_HARPOON to 18598, Items.BARBTAIL_HARPOON to BARBTAIL_HARPOON,
        )

    /** The sequence that shows [harpoon], or null for the ordinary one. */
    fun harpoon(harpoon: Int): Int? = HARPOONS[harpoon]
}
