package gg.rsmod.game.model

/**
 * 78legacy INTRO-NIEUW/17 + /29: de Legendary Looks (tier '78 Legendary Member') = eigen identity kits in de cache
 * (AnkouLookKitTool schrijft ze). Kit-id = FIRST_KIT + (look * 2 + vrouw) * PARTS + deel
 * (deel 0 kop, 1 kaak, 2 romp, 3 armen, 4 handen, 5 benen, 6 voeten = de volgorde van Appearance.looks).
 */
object LegendaryLooks {
    const val FIRST_KIT = 652
    const val PARTS = 7

    /**
     * [skin] (INTRO-NIEUW/28, 11-12): de huidkleur (SkinColours-index) die bij de look hoort. Een helm die de kop vervangt (coif,
     * kap) heeft een eigen gezicht in de huidkleur van de speler; met deze kleur is dat gezicht Ankou-gekleurd i.p.v. mensenhuid.
     */
    data class Look(val index: Int, val name: String, val candidate: Boolean, val skin: Int) {
        /** CHARCUST-SETS-1912: the name on the small 3x3 tile in the creator (the full name shows under the grid) */
        val tile: String get() = name.substringBefore(' ')
    }

    val LOOKS =
        listOf(
            Look(0, "Toxic Ankou", false, 13), // Toxic Green
            Look(1, "Frost Ankou", false, 17), // Aqua Spirit
            Look(2, "Void Ankou", false, 16), // Void
            Look(3, "Gilded Ankou", false, 18), // Royal Gold
            // CHARCUST-SETS-1912 (eigenaar 19-12): mummy- en ghost-sets onder Special, elk in kleuren
            Look(4, "Mummy", false, 18), // Royal Gold (windselkleur; de kop is helemaal ingepakt)
            Look(5, "Pharaoh Mummy", false, 18), // Royal Gold
            Look(6, "Ghost", false, 19), // Ghost
            Look(7, "Ecto Ghost", false, 13), // Toxic Green
            Look(8, "Shadow Ghost", false, 21), // Midnight
        )

    val LAST_KIT = kitId(LOOKS.size - 1, true, PARTS - 1)

    fun kitId(
        look: Int,
        female: Boolean,
        part: Int,
    ): Int = FIRST_KIT + (look * 2 + (if (female) 1 else 0)) * PARTS + part

    fun isLegendaryKit(kit: Int): Boolean = kit in FIRST_KIT..LAST_KIT

    /** de look van een romp-kit (deel 2), of null als het geen Legendary-kit is */
    fun lookOfKit(kit: Int): Look? = if (isLegendaryKit(kit)) LOOKS.getOrNull((kit - FIRST_KIT) / (PARTS * 2)) else null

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
