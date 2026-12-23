package gg.rsmod.plugins.content.quests.tab

/**
 * The ranks on the Collection Log's overview (OSRS: Bronze at 100 of the 1738 items ... Dragon at 1200, Gilded at 90% of the log rounded
 * down to 25; names, staff order and border colours of the OSRS cache). Owner 23-12: the limits scaled to the size of our own log.
 */
object CollectionLogRanks {
    /** [from]: the items needed. */
    class Rank(val index: Int, val numeral: String, val title: String, val from: Int, val colour: Int)

    private const val OSRS_TOTAL = 1738
    private class Osrs(val numeral: String, val title: String, val from: Int, val colour: Int)

    private val OSRS = listOf(
        Osrs("I", "Bronze", 100, 5382161),
        Osrs("II", "Iron", 300, 3880757),
        Osrs("III", "Steel", 500, 11772573),
        Osrs("IV", "Black", 700, 0),
        Osrs("V", "Mithril", 900, 3491734),
        Osrs("VI", "Adamant", 1000, 1399064),
        Osrs("VII", "Rune", 1100, 2069173),
        Osrs("VIII", "Dragon", 1200, 9176857),
        Osrs("IX", "Gilded", 0, 14931984),
    )

    /** The nine ranks for a log of [total] items: OSRS' share of the log, rounded to 5; Gilded 90%, rounded down to 25. */
    fun of(total: Int): List<Rank> {
        var last = 0
        return OSRS.mapIndexed { i, r ->
            val from = if (r.from == 0) total * 9 / 10 / 25 * 25 else (r.from.toLong() * total + OSRS_TOTAL * 5 / 2) / (OSRS_TOTAL * 5) * 5
            last = maxOf(from.toInt(), last + 1)
            Rank(i, r.numeral, r.title, last, r.colour)
        }
    }
}
