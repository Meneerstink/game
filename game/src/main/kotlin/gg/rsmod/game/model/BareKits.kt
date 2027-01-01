package gg.rsmod.game.model

/**
 * No top and no trousers (owner 2026-12-29: "optie in de character customizator om de broek en top uit te doen"): six body parts of our own in the
 * identity kits, behind the Legendary looks; BareKitTool writes them. A man's bare chest, a woman's sports top, bare arms, and shorts for both.
 */
object BareKits {
    const val COUNT = 6
    /** In the saves of players: this number never moves, later looks come behind these six ([LegendaryLooks.SECOND_KIT]). */
    const val FIRST = 778

    fun top(female: Boolean): Int = FIRST + if (female) 3 else 0

    fun arms(female: Boolean): Int = FIRST + if (female) 4 else 1

    fun legs(female: Boolean): Int = FIRST + if (female) 5 else 2

    fun isTop(kit: Int): Boolean = kit == top(false) || kit == top(true)

    fun isLegs(kit: Int): Boolean = kit == legs(false) || kit == legs(true)
}
