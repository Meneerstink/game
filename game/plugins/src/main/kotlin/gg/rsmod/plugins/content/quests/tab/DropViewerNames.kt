package gg.rsmod.plugins.content.quests.tab

/**
 * The names the Drop Viewer's search knows an entry by (SPELER-20261229-6: "even de search functie volledig nakijken"): its own, written with or
 * without the apostrophe, and what players call it. The short names are RuneLite's own (ChatCommandsPlugin.longBossName, the `!kc` command).
 */
object DropViewerNames {
    private val SHORT: Map<String, List<String>> =
        mapOf(
            "corporeal beast" to "corp",
            "tztok-jad" to "jad, tzhaar fight cave",
            "kalphite queen" to "kq",
            "chaos elemental" to "chaos ele",
            "dusk" to "dusk, dawn, gargs, ggs, gg, grotesque guardians",
            "crazy archaeologist" to "crazy arch",
            "giant mole" to "mole",
            "vet'ion" to "vetion",
            "calvar'ion" to "calvarion, calv",
            "venenatis" to "vene",
            "king black dragon" to "kbd",
            "vorkath" to "vork",
            "abyssal sire" to "sire",
            "thermonuclear smoke devil" to "smoke devil, thermy",
            "cerberus" to "cerb",
            "alchemical hydra" to "hydra",
            "commander zilyana" to "sara, saradomin, zilyana, zily",
            "k'ril tsutsaroth" to "zammy, zamorak, kril, kril tsutsaroth",
            "kree'arra" to "arma, kree, kreearra, armadyl",
            "general graardor" to "bando, bandos, graardor",
            "dagannoth supreme" to "supreme",
            "dagannoth rex" to "rex",
            "dagannoth prime" to "prime",
            "barrows chest" to "barrows, barrows chests",
            "chambers of xeric" to "cox, xeric, chambers, olm, raids",
            "tombs of amascut" to "toa, tombs, amascut, warden, wardens, raids 3",
            "tempoross" to "fishingtodt, fishtodt",
        ).mapValues { (_, names) -> names.split(", ") }

    /** Lower case, only letters, figures and single spaces: "K'ril" = "kril", "Tz-Tok" = "tz tok". */
    fun plain(text: String): String =
        text.lowercase().replace("'", "").replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun short(name: String): List<String> = SHORT[name.lowercase()].orEmpty()

    /** [query] is part of the entry's name, or the start (three letters and more) of a short one. */
    fun matches(
        title: String,
        name: String,
        query: String,
    ): Boolean {
        val q = plain(query)
        return q.isNotEmpty() && (plain(title).contains(q) || short(name).any { it == q || q.length >= 3 && it.startsWith(q) })
    }

    /** One of its words starts with [query], or it is its short name. */
    fun meant(
        title: String,
        name: String,
        query: String,
    ): Boolean {
        val q = plain(query)
        return " ${plain(title)}".contains(" $q") || q in short(name)
    }
}
