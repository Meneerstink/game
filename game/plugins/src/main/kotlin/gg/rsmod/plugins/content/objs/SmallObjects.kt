package gg.rsmod.plugins.content.objs

/** Tables of small_objects_3112.plugin.kts. */
object SmallObjects {
    const val STAR_CHART = 104
    const val STAR_CHART_MODEL = 55
    const val STAR_CHART_NAME = 57

    /** Button of interface 104 -> name and model (2009scape ObservatoryQuestInterfaces; 27064, Aquarius, is also what the 667 window opens with). */
    val CONSTELLATIONS =
        mapOf(
            19 to ("Aquarius" to 27064),
            20 to ("Aries" to 27066),
            21 to ("Cancer" to 27067),
            22 to ("Capricorn" to 27061),
            23 to ("Gemini" to 27068),
            24 to ("Leo" to 27058),
            25 to ("Libra" to 27057),
            26 to ("Pisces" to 27062),
            27 to ("Sagittarius" to 27056),
            28 to ("Scorpio" to 27055),
            29 to ("Taurus" to 27059),
            30 to ("Virgo" to 27060),
        )

    const val MUSEUM_BASEMENT = 81
    const val MUSEUM_GROUND = 83
    const val MUSEUM_FIRST = 80
    const val MUSEUM_TOP = 82

    /** The 667 windows of the museum map, one per floor, and where their stair buttons go (interface to component -> interface). */
    val MUSEUM_STAIRS =
        mapOf(
            (MUSEUM_BASEMENT to 38) to MUSEUM_GROUND,
            (MUSEUM_BASEMENT to 39) to MUSEUM_GROUND,
            (MUSEUM_GROUND to 35) to MUSEUM_BASEMENT,
            (MUSEUM_GROUND to 39) to MUSEUM_BASEMENT,
            (MUSEUM_GROUND to 36) to MUSEUM_FIRST,
            (MUSEUM_GROUND to 38) to MUSEUM_FIRST,
            (MUSEUM_FIRST to 40) to MUSEUM_GROUND,
            (MUSEUM_FIRST to 43) to MUSEUM_GROUND,
            (MUSEUM_FIRST to 41) to MUSEUM_TOP,
            (MUSEUM_FIRST to 42) to MUSEUM_TOP,
            (MUSEUM_TOP to 28) to MUSEUM_FIRST,
            (MUSEUM_TOP to 29) to MUSEUM_FIRST,
        )

    /** The map on the wall shows the floor it hangs on (OSRS Wiki "Map (Varrock Museum)": on every floor but the basement). */
    fun museumMap(height: Int): Int =
        when (height) {
            1 -> MUSEUM_FIRST
            2 -> MUSEUM_TOP
            else -> MUSEUM_GROUND
        }

    /** Barrels that hand out one thing and run dry one time in three: object -> item and the empty barrel. */
    val BARRELS =
        mapOf(
            16885 to (1955 to 16886), // cooking apple
            16884 to (1984 to 16886), // rotten apple
            16860 to (1939 to 16688), // swamp tar
        )

    /** 24 seconds (OSRS Wiki "Tar barrel"). */
    const val BARREL_REFILL_TICKS = 40
}
