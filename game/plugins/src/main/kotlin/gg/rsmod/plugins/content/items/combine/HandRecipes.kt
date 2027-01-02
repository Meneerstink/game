package gg.rsmod.plugins.content.items.combine

import gg.rsmod.plugins.api.Skills

/**
 * SPELER-20270102-12 (owner 2027-01-02: "controleer elke item die je kunt combinen ho doet osrs dit"): the recipes of the OSRS Wiki that are
 * made by using one item on the other and did nothing here. Amounts, levels and experience are those of the Wiki's recipe of the product.
 * ADAPTED: the Wiki gives no message for these, so the line names what was made.
 */
object HandRecipes {
    /** [tool] is kept; each of [uses] is spent once; [back] is what is left of a container. */
    data class Recipe(
        val product: Int,
        val amount: Int = 1,
        val tool: Int = -1,
        val uses: List<Int>,
        val back: Int = -1,
        val skill: Int = -1,
        val level: Int = 1,
        val xp: Double = 0.0,
    ) {
        val first: Int get() = if (tool != -1) tool else uses[0]
        val second: Int get() = uses.last()
    }

    private const val KNIFE = 946
    private const val CHISEL = 1755
    private const val PESTLE = 233
    private const val TINDERBOX = 590
    private const val LOGS = 1511
    private const val GOBLIN_MAIL = 288

    private fun cut(product: Int, from: Int, amount: Int = 1) = Recipe(product, amount, KNIFE, listOf(from))

    val ALL: List<Recipe> =
        listOf(
            cut(1975, 1973), // chocolate dust
            cut(3162, 1963), // sliced banana
            cut(7574, 7572), // sliced red banana
            cut(5984, 5982, 3), // watermelon slices
            cut(5769, 5980), // calquat keg
            cut(7515, 2309), // breadcrumbs
            Recipe(4608, uses = listOf(4610, 1971)), // super kebab
            Recipe(4608, uses = listOf(4610, 1883)),
            Recipe(6293, uses = listOf(6305, 6291)), // spider on a stick, raw
            Recipe(6295, uses = listOf(52, 6291)), // spider on a shaft, raw
            Recipe(1940, uses = listOf(1939, 1933), back = 1931), // raw swamp paste
            Recipe(3155, tool = PESTLE, uses = listOf(3150)), // karambwanji paste
            Recipe(3155, tool = PESTLE, uses = listOf(3151)),
            Recipe(3127, tool = TINDERBOX, uses = listOf(3125), skill = Skills.FIREMAKING, level = 30, xp = 90.0), // burnt jogre bones
            Recipe(46, 24, CHISEL, listOf(413), skill = Skills.FLETCHING, level = 41, xp = 3.2), // pearl bolt tips
            Recipe(10159, 12, CHISEL, listOf(10107), skill = Skills.FLETCHING, level = 42, xp = 7.9), // long kebbit bolts
        ) +
            listOf(7404 to 7329, 7405 to 7330, 7406 to 7331, 10329 to 10326, 10328 to 10327).map { (logs, lighter) -> Recipe(logs, uses = listOf(lighter, LOGS)) } +
            listOf(9054 to 1763, 9056 to 1765, 9057 to 1771, 9058 to 1773, 9059 to 6955).map { (mail, dye) -> Recipe(mail, uses = listOf(dye, GOBLIN_MAIL)) }
}
