package gg.rsmod.plugins.content.items.combine

import gg.rsmod.plugins.api.Skills

/**
 * SPELER-20270102-12 (owner 2027-01-02: "controleer elke item die je kunt combinen ho doet osrs dit"): the recipes of the OSRS Wiki that are
 * made by using one item on the other and did nothing here. Amounts, levels and experience are those of the Wiki's recipe of the product.
 * ADAPTED: the Wiki gives no message for these, so the line names what was made.
 */
object HandRecipes {
    /** [tool] is kept; each of [uses] is spent once; [back] is what is left over; [xp] goes to [skill] and, when set, to [also] (same level). */
    data class Recipe(
        val product: Int,
        val amount: Int = 1,
        val tool: Int = -1,
        val uses: List<Int>,
        val back: Int = -1,
        val skill: Int = -1,
        val level: Int = 1,
        val xp: Double = 0.0,
        val also: Int = -1,
    ) {
        /** The item pairs that start the recipe: the tool on each part, or any part on any other. */
        val pairs: List<Pair<Int, Int>>
            get() = if (tool != -1) uses.map { tool to it } else uses.flatMapIndexed { i, a -> uses.drop(i + 1).map { b -> a to b } }
        val skills: List<Int> get() = listOf(skill, also).filter { it != -1 }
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
            Recipe(22680, uses = listOf(22682, 22683, 22684), skill = Skills.SMITHING, level = 72, xp = 100.0, also = Skills.CRAFTING), // noxious halberd
            Recipe(23026, 5_000, PESTLE, listOf(22973)), // ancient essence from an ancient icon
            Recipe(23026, 50_000, PESTLE, listOf(23021)), // and from a venator shard
            Recipe(2341, uses = listOf(2339, 2337), skill = Skills.COOKING, level = 50, xp = 10.0), // wrapped oomlie
            Recipe(9019, uses = listOf(9017, 227), skill = Skills.HERBLORE, level = 57), // magic essence, unfinished
            Recipe(9022, uses = listOf(9018, 9019), skill = Skills.HERBLORE, level = 57, xp = 130.0),
            Recipe(23334, uses = listOf(24736, 109), skill = Skills.HERBLORE, level = 88, xp = 200.0), // Menaphite remedy
            Recipe(23942, uses = listOf(7418, 23943)), // mole skin: the Baby Mole again
            Recipe(23943, uses = listOf(7416, 23942)), // mole claw: the Baby Mole-rat
            // Nettle tea is a bowl of tea: the bowl comes back when it is poured, the bucket when milk goes in.
            Recipe(4242, uses = listOf(4239, 1980), back = 1923, skill = Skills.COOKING, level = 20, xp = 52.0),
            Recipe(4243, uses = listOf(4240, 1980), back = 1923),
            Recipe(4240, uses = listOf(4239, 1927), back = 1925),
            Recipe(4243, uses = listOf(4242, 1927), back = 1925),
            // Another lens in a lantern: the old one comes back.
            Recipe(4546, uses = listOf(4542, 4700), back = 1607),
            Recipe(4548, uses = listOf(4542, 4701), back = 1607),
            Recipe(4546, uses = listOf(4542, 9064), back = 9066),
            Recipe(9064, uses = listOf(9066, 4700), back = 1607),
            Recipe(4700, uses = listOf(1607, 9064), back = 9066, skill = Skills.CRAFTING, level = 20),
            Recipe(4700, uses = listOf(1607, 4544), skill = Skills.CRAFTING, level = 20),
            Recipe(4700, uses = listOf(1607, 4546), back = 4542, skill = Skills.CRAFTING, level = 20),
            Recipe(4701, uses = listOf(1607, 4548), back = 4542, skill = Skills.CRAFTING, level = 20),
        ) +
            // OSRS: every raw fish of these gives one piece of bait under the knife.
            listOf(317, 321, 335, 331, 377, 341, 349, 353, 363, 345, 7944, 327, 371, 359).map { Recipe(11334, tool = KNIFE, uses = listOf(it), skill = Skills.COOKING, xp = 2.0) } +
            listOf(7404 to 7329, 7405 to 7330, 7406 to 7331, 10329 to 10326, 10328 to 10327).map { (logs, lighter) -> Recipe(logs, uses = listOf(lighter, LOGS)) } +
            listOf(9054 to 1763, 9056 to 1765, 9057 to 1771, 9058 to 1773, 9059 to 6955).map { (mail, dye) -> Recipe(mail, uses = listOf(dye, GOBLIN_MAIL)) }
}
