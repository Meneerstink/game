package gg.rsmod.game.model

/**
 * 78legacy INTRO-NIEUW/17 + /29: de Legendary Looks (tier '78 Legendary Member') = eigen identity kits in de cache
 * (AnkouLookKitTool schrijft ze). Kit-id = FIRST_KIT + (look * 2 + vrouw) * PARTS + deel
 * (deel 0 kop, 1 kaak, 2 romp, 3 armen, 4 handen, 5 benen, 6 voeten = de volgorde van Appearance.looks).
 */
object LegendaryLooks {
    const val FIRST_KIT = 652
    const val PARTS = 7

    /** Looks 0-8 have the kits 652-777, [BareKits] has 778-783, the looks of 1-1-2027 start behind those. */
    const val FIRST_BLOCK = 9
    const val SECOND_KIT = 784

    const val OWN_SKIN = -1

    /**
     * [skin] (INTRO-NIEUW/28, 11-12): de huidkleur (SkinColours-index) die bij de look hoort. Een helm die de kop vervangt (coif,
     * kap) heeft een eigen gezicht in de huidkleur van de speler; met deze kleur is dat gezicht Ankou-gekleurd i.p.v. mensenhuid.
     * [OWN_SKIN]: a costume that shows the player's own skin (Witchdoctor).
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
            // owner 1-1-2027: 'en meer special looks' - whole costumes of the game, and two of them in another colour
            Look(9, "Skeleton", false, 27), // Shadow
            Look(10, "Blood Skeleton", false, 27), // Shadow
            Look(11, "Zombie", false, SkinColours.GOBLIN),
            Look(12, "Crimson Ankou", false, 20), // Hellfire
            Look(13, "Reaper", false, 27), // Shadow
            Look(14, "Witch Doctor", false, OWN_SKIN),
        )

    val LAST_KIT = kitId(LOOKS.size - 1, true, PARTS - 1)

    /** The Chicken was a look for one night (owner 2-1-2027: 'chicken look verwijderen'). Its kits stay in the cache; the next look takes their place. */
    val RETIRED_KITS = 868..881

    /** [looks] without a retired look: who still has it on gets the plain body. */
    fun withoutRetired(
        looks: IntArray,
        female: Boolean,
    ): IntArray = if (looks.none { it in RETIRED_KITS }) looks else (if (female) Appearance.DEFAULT_FEMALE else Appearance.DEFAULT).looks.copyOf()

    fun kitId(
        look: Int,
        female: Boolean,
        part: Int,
    ): Int =
        (if (look < FIRST_BLOCK) FIRST_KIT + look * 2 * PARTS else SECOND_KIT + (look - FIRST_BLOCK) * 2 * PARTS) +
            (if (female) PARTS else 0) + part

    fun isLegendaryKit(kit: Int): Boolean = kit in FIRST_KIT until FIRST_KIT + FIRST_BLOCK * 2 * PARTS || kit in SECOND_KIT..LAST_KIT

    /** de look van een romp-kit (deel 2), of null als het geen Legendary-kit is */
    fun lookOfKit(kit: Int): Look? =
        when {
            !isLegendaryKit(kit) -> null
            kit >= SECOND_KIT -> LOOKS.getOrNull(FIRST_BLOCK + (kit - SECOND_KIT) / (PARTS * 2))
            else -> LOOKS.getOrNull((kit - FIRST_KIT) / (PARTS * 2))
        }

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
