package gg.rsmod.plugins.content.areas.draynor

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs

/**
 * AREA-1695-5465-1812: the Runecrafting Guild above the Wizards' Tower. Ported from the donor Darkan
 * (areas/runecrafting_guild/RunecraftingGuild.kt); ids and window components read from our own 667 cache.
 */
object RunecraftingGuild {
    /** The altar map of the map table. */
    const val MAP_INTERFACE = 780

    /** Text box in the bottom right corner of the map (79 in Darkan's newer revision, 33 in 667). */
    const val MAP_TEXT = 33

    /** Enum: talisman -> marker component on [MAP_INTERFACE] (packed interface and component). */
    const val MARKER_ENUM = 1681

    /** Enum: talisman -> description of where its altar is. */
    const val LOCATION_ENUM = 1682

    const val NO_TALISMAN = "Use a talisman on the map to display its altar's location."
    const val WRONG_ITEM = "You can only use an altar talisman on the map."

    private val ELEMENTAL = setOf(Items.AIR_TALISMAN, Items.WATER_TALISMAN, Items.EARTH_TALISMAN, Items.FIRE_TALISMAN)

    /** Machine -> its 'activated' animation (the sequence after its idle one, in the same frame set). */
    val MACHINES =
        mapOf(
            Objs.CONTAINMENT_UNIT to 10194,
            Objs.RUNESTONE_ACCELERATOR to 10196,
            Objs.GYROSCOPE to 10201,
            Objs.GLASS_SPHERES to 10130,
        )

    val BOOKCASES = intArrayOf(Objs.BOOKCASE_38322, Objs.BOOKCASE_38323, Objs.BOOKCASE_38324)

    /** The talismans whose marker is shown when [talisman] is used on the map; [marked] = every talisman that has a marker. */
    fun shown(
        talisman: Int?,
        marked: Set<Int>,
    ): Set<Int> =
        when (talisman) {
            null -> emptySet()
            Items.OMNITALISMAN -> marked
            Items.ELEMENTAL_TALISMAN -> ELEMENTAL
            else -> setOf(talisman).intersect(marked)
        }
}
