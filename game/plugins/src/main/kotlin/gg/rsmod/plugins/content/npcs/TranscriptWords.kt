package gg.rsmod.plugins.content.npcs

/**
 * The open spots of the wiki transcripts, filled in for the player who is talking (SPELER-20261227-1, owner 27-12: Wisp said
 * "You can trust me, [player name]."). The transcripts write what differs per player between brackets: the name, and the two forms
 * of a word that follows the character ("[sir/madam]", "[lass/lad]", in either order).
 *
 * A bracket without a choice in it stays as it is: "[Previous options]" is a real menu line.
 */
object TranscriptWords {
    private val SPOT = Regex("""\[([^\[\]]+)]""")

    /** The words of a woman; the other form of the pair is the man's, whatever order the page has them in. */
    private val FEMALE =
        setOf(
            "madam", "lady", "miss", "missus", "m'lady", "m'laddy", "milady", "ma'am", "lass", "lassy", "woman", "girl", "sister", "heroine",
            "love", "her", "she", "she's", "herself", "good lady", "mistress",
        )

    private val MALE =
        setOf(
            "sir", "good sir", "guv", "mister", "sirrah", "lad", "laddy", "man", "guy", "chap", "boy", "brother", "hero", "pal", "his", "him",
            "he", "he's", "himself", "fine fellow",
        )

    private val NAMES = setOf("player name", "fremennik name", "fremennik name/player", "name")

    fun fill(
        text: String,
        name: String,
        female: Boolean,
    ): String {
        if ('[' !in text) return text
        // The TzHaar call every fighter JalYt and close with the name: "You want help, JalYt-Ket-Durial?".
        val tzhaar =
            text
                .replace(Regex("""\[(Title|Race)]-\[Caste]-Player\b"""), "JalYt-Ket-$name".escaped())
                .replace(Regex("""\[TzHaar caste]-Player\b"""), "JalYt-Ket-$name".escaped())
                .replace(Regex("""\[(Title|Race)]-\[Caste]"""), "JalYt-Ket")
                .replace("[TzHaar caste]", "JalYt")
        return SPOT.replace(tzhaar) { m -> word(m.groupValues[1], name, female) ?: m.value }
    }

    private fun word(
        spot: String,
        name: String,
        female: Boolean,
    ): String? {
        if (spot.lowercase() in NAMES) return name
        if ('/' !in spot) return null
        val forms = spot.split('/').map { it.trim() }
        val his = forms.firstOrNull { it.lowercase() in MALE }
        val hers = forms.firstOrNull { it.lowercase() in FEMALE }
        // "[one/two/three]", "[new/old]": what the page leaves open and nobody keeps track of here is its first form, never the brackets.
        if (his == null || hers == null) return forms.first()
        return if (female) hers else his
    }

    private fun String.escaped(): String = Regex.escapeReplacement(this)
}
