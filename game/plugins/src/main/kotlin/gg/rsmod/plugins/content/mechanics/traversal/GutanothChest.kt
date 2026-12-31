package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs

/**
 * The chest in the south of Gu'Tanoth, near the ogre chieftain (loc 2827). OSRS Wiki "Chest (Gu'Tanoth)": "It spawns random items and may
 * be opened once every three minutes. This timer is dependent on the world"; eight finds of 1/8 each. The lines are those of
 * "Transcript:Chest (Gu'Tanoth)"; the npcs and the open chest 2828 are 2009scape's (GutanothChestPlugin.kt).
 */
object GutanothChest {
    const val CLOSED = 2827
    const val OPENED = 2828
    const val RESET_TICKS = 300

    class Find(val line: String, val item: Int = -1, val npc: Int = -1)

    val FINDS =
        listOf(
            Find("Oh great, some bones!", item = Items.BONES),
            Find("Wow, look at the size of this emerald.", item = Items.EMERALD),
            Find("Oh dear, I bet these apples taste disgusting.", item = Items.ROTTEN_APPLE),
            Find("Nothing in here; why did I bother?"),
            Find("How on earth did this dwarf get in here?", npc = Npcs.CHAOS_DWARF),
            Find("Ugh! A dirty rat.", npc = Npcs.RAT),
            Find("Hey! A scorpion is in here!", npc = Npcs.SCORPION_1477),
            Find("Oh no, not one of these spider things!", npc = Npcs.SPIDER_1004),
        )

    /** World tick from which the chest holds something again. */
    var nextFind = 0

    fun ready(tick: Int): Boolean = tick >= nextFind
}
