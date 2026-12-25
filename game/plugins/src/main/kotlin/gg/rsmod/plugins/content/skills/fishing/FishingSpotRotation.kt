package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.game.model.Tile

/**
 * FISHING-CONTROLE-2412 point 50: fishing spots move. Wiki Fishing spots: most spots move to another tile of their area on a hidden
 * timer of 250-530 ticks. The tile sets are the ones of donor 2009scape (FishSpots.kt); every tile is water in our map (terrain
 * flags checked 24-12). A spot whose start tile is in no set stays where it is.
 * Audit 25-12: four tiles of the donor belonged to another place (a Shilo Village spot could move to Castle Wars, a Lumbridge river
 * spot to the swamp) and are out; a tile is in one area only (FishingSpotRotationTests).
 */
object FishingSpotRotation {
    const val MIN_TICKS = 250
    const val MAX_TICKS = 530

    val AREAS: Map<String, List<Tile>> = mapOf(
        "CATHERBY" to listOf(
            Tile(2836, 3431, 0), Tile(2837, 3431, 0), Tile(2838, 3431, 0), Tile(2839, 3431, 0), Tile(2840, 3431, 0), Tile(2844, 3429, 0), Tile(2845, 3429, 0),
            Tile(2846, 3429, 0), Tile(2853, 3423, 0), Tile(2854, 3423, 0), Tile(2855, 3423, 0), Tile(2859, 3426, 0), Tile(2860, 3426, 0),
        ),
        "ENTRANA" to listOf(
            Tile(2842, 3359, 0), Tile(2843, 3359, 0), Tile(2844, 3359, 0), Tile(2847, 3361, 0), Tile(2848, 3361, 0), Tile(2849, 3361, 0), Tile(2850, 3361, 0),
        ),
        "ENTRANA_PLATFORM" to listOf(
            Tile(2875, 3331, 0), Tile(2875, 3342, 0), Tile(2876, 3331, 0), Tile(2876, 3342, 0), Tile(2877, 3331, 0), Tile(2877, 3342, 0), Tile(2879, 3334, 0),
            Tile(2879, 3335, 0), Tile(2879, 3338, 0), Tile(2879, 3339, 0),
        ),
        "SEERS" to listOf(
            Tile(2714, 3532, 0), Tile(2714, 3533, 0), Tile(2726, 3524, 0), Tile(2727, 3524, 0), Tile(2728, 3524, 0),
        ),
        "DRAYNOR" to listOf(
            Tile(3085, 3230, 0), Tile(3086, 3227, 0),
        ),
        "BARBARIAN" to listOf(
            Tile(3104, 3424, 0), Tile(3104, 3425, 0), Tile(3110, 3432, 0), Tile(3110, 3433, 0), Tile(3110, 3434, 0),
        ),
        "LUMBRIDGE" to listOf(
            Tile(3238, 3251, 0), Tile(3238, 3252, 0), Tile(3238, 3253, 0), Tile(3239, 3241, 0), Tile(3239, 3242, 0), Tile(3239, 3243, 0),
        ),
        "LUMBRIDGE_SWAMP" to listOf(
            Tile(3240, 3146, 0), Tile(3240, 3147, 0), Tile(3241, 3148, 0), Tile(3242, 3143, 0), Tile(3242, 3148, 0), Tile(3244, 3150, 0),
            Tile(3245, 3152, 0), Tile(3246, 3155, 0), Tile(3246, 3156, 0),
        ),
        "LUMBRIDGE_MARSH" to listOf(
            Tile(3168, 3266, 0), Tile(3169, 3266, 0), Tile(3173, 3274, 0), Tile(3174, 3274, 0),
        ),
        "ALKHARID" to listOf(
            Tile(3267, 3148, 0), Tile(3268, 3147, 0), Tile(3275, 3140, 0), Tile(3276, 3140, 0),
        ),
        "FISHING_GUILD" to listOf(
            Tile(2599, 3419, 0), Tile(2600, 3419, 0), Tile(2601, 3422, 0), Tile(2602, 3411, 0), Tile(2602, 3412, 0), Tile(2602, 3414, 0), Tile(2602, 3415, 0),
            Tile(2602, 3419, 0), Tile(2602, 3422, 0), Tile(2602, 3423, 0), Tile(2602, 3426, 0), Tile(2603, 3417, 0), Tile(2603, 3419, 0), Tile(2603, 3422, 0),
            Tile(2603, 3426, 0), Tile(2604, 3417, 0), Tile(2604, 3419, 0), Tile(2604, 3422, 0), Tile(2604, 3426, 0), Tile(2605, 3410, 0), Tile(2605, 3416, 0),
            Tile(2605, 3420, 0), Tile(2605, 3421, 0), Tile(2605, 3424, 0), Tile(2605, 3425, 0), Tile(2606, 3410, 0), Tile(2606, 3416, 0), Tile(2607, 3410, 0),
            Tile(2607, 3416, 0), Tile(2608, 3416, 0), Tile(2609, 3416, 0), Tile(2610, 3416, 0), Tile(2611, 3416, 0), Tile(2612, 3411, 0), Tile(2612, 3414, 0),
            Tile(2612, 3415, 0),
        ),
        "GNOME" to listOf(
            Tile(2382, 3413, 0), Tile(2382, 3414, 0), Tile(2382, 3415, 0), Tile(2388, 3424, 0), Tile(2390, 3422, 0), Tile(2391, 3421, 0),
        ),
        "CASTLEWAR" to listOf(
            Tile(2461, 3150, 0), Tile(2461, 3151, 0), Tile(2462, 3145, 0), Tile(2464, 3155, 0), Tile(2465, 3156, 0), Tile(2468, 3157, 0), Tile(2469, 3157, 0),
            Tile(2471, 3158, 0), Tile(2472, 3156, 0),
        ),
        "SHILO" to listOf(
            Tile(2852, 2973, 0), Tile(2853, 2977, 0), Tile(2854, 2977, 0), Tile(2855, 2974, 0),
            Tile(2855, 2977, 0), Tile(2856, 2977, 0), Tile(2858, 2976, 0), Tile(2859, 2976, 0), Tile(2860, 2972, 0), Tile(2860, 2976, 0), Tile(2863, 2975, 0),
            Tile(2864, 2975, 0), Tile(2865, 2972, 0),
        ),
        "KARAMJA" to listOf(
            Tile(2923, 3178, 0), Tile(2923, 3179, 0), Tile(2923, 3180, 0), Tile(2924, 3181, 0), Tile(2925, 3181, 0), Tile(2926, 3176, 0), Tile(2926, 3177, 0),
            Tile(2926, 3178, 0), Tile(2926, 3179, 0), Tile(2926, 3180, 0),
        ),
        "PISCATORIS" to listOf(
            Tile(2341, 3702, 0), Tile(2342, 3702, 0), Tile(2343, 3702, 0), Tile(2344, 3702, 0), Tile(2345, 3702, 0), Tile(2346, 3702, 0), Tile(2347, 3702, 0),
            Tile(2349, 3702, 0), Tile(2352, 3703, 0),
        ),
    )

    private val byTile: Map<Tile, List<Tile>> = AREAS.values.flatMap { area -> area.map { it to area } }.toMap()

    /** The tiles a spot standing on [tile] rotates over, or null when it never moves. */
    fun areaOf(tile: Tile): List<Tile>? = byTile[tile]

    fun delay(): Int = java.util.concurrent.ThreadLocalRandom.current().nextInt(MIN_TICKS, MAX_TICKS + 1)

    /** A random tile of the area that no other spot stands on ([occupied]), or null when there is none (2009scape FishingNPC.moveSpot). */
    fun next(from: Tile, occupied: (Tile) -> Boolean): Tile? {
        val free = (areaOf(from) ?: return null).filter { it != from && !occupied(it) }
        return if (free.isEmpty()) null else free[java.util.concurrent.ThreadLocalRandom.current().nextInt(free.size)]
    }
}
