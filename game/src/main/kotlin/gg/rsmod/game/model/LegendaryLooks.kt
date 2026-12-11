package gg.rsmod.game.model

/**
 * 78legacy INTRO-NIEUW/17 + /29: de Legendary Looks (tier '78 Legendary Member') = eigen identity kits in de cache
 * (AnkouLookKitTool schrijft ze). Kit-id = FIRST_KIT + (look * 2 + vrouw) * PARTS + deel
 * (deel 0 kop, 1 kaak, 2 romp, 3 armen, 4 handen, 5 benen, 6 voeten = de volgorde van Appearance.looks).
 */
object LegendaryLooks {
    const val FIRST_KIT = 652
    const val PARTS = 7

    data class Look(val index: Int, val name: String, val candidate: Boolean)

    val LOOKS =
        listOf(
            Look(0, "Toxic Ankou", false),
            Look(1, "Frost Ankou", false),
            Look(2, "Void Ankou", true),
            Look(3, "Gilded Ankou", true),
        )

    val LAST_KIT = kitId(LOOKS.size - 1, true, PARTS - 1)

    fun kitId(
        look: Int,
        female: Boolean,
        part: Int,
    ): Int = FIRST_KIT + (look * 2 + (if (female) 1 else 0)) * PARTS + part

    fun isLegendaryKit(kit: Int): Boolean = kit in FIRST_KIT..LAST_KIT

    /** de looks-array (7 delen) van een Legendary Look */
    fun looksFor(
        look: Int,
        female: Boolean,
    ): IntArray = IntArray(PARTS) { kitId(look, female, it) }

    /** welke look draagt [looks] helemaal (alle 7 delen van dezelfde look en hetzelfde geslacht), anders null */
    fun lookOf(
        looks: IntArray,
        female: Boolean,
    ): Look? = LOOKS.firstOrNull { l -> looks.size >= PARTS && (0 until PARTS).all { looks[it] == kitId(l.index, female, it) } }
}
