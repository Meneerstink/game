package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.Tile

/**
 * Deadman Mode guarded (safe) zones - owner instruction 2026-09-16/17: safe and death zones follow
 * the OSRS Deadman Mode map exactly ("zie https://oldschool.runescape.wiki/w/Deadman_Mode#mapFullscreen
 * voor waar het safe en dangerous is").
 *
 * SOURCE VERIFIED: every polygon below is the wiki's own map data, fetched 2026-09-17 from
 * `https://oldschool.runescape.wiki/api.php?action=query&prop=mapdata&titles=Deadman%20Mode`
 * (the GeoJSON behind that map view), vertex for vertex, in real tile coordinates. The earlier
 * hand-estimated rectangles (calibrated from screenshots) were too generous: they reached streets
 * outside the city walls, which is why guards "teleported onto you in a dangerous zone" - those
 * tiles were inside a rectangle but outside the real Deadman city.
 *
 * Wiki areas that do not exist in this world (Prifddinas) are omitted; Kourend Castle was added 17-12 after the
 * Great Kourend import.
 * Wiki: "No dungeons or Rooftop Agility Courses are considered safezones, even if
 * accessible from safe city limits" - the course roofs are left out in [zoneAt]; dungeons live at z >= 6400 in this map data, outside every
 * polygon; upper floors (height 1-3) of buildings inside a city are treated as part of the city.
 */
object GuardedZones {
    /**
     * A simple polygon in tile coordinates (closed implicitly). Containment is tested for the
     * tile's centre (x + 0.5, z + 0.5) with the even-odd rule, so a wiki edge that runs exactly
     * along a wall line puts the wall's own tile on the inside.
     */
    class Zone(
        val name: String,
        /** Flattened x0, z0, x1, z1, ... vertices. */
        private val vertices: IntArray,
        /** Heights considered part of the zone; upper floors count as the city. */
        val heights: IntRange = 0..3,
    ) {
        val minX: Int = (vertices.indices step 2).minOf { vertices[it] }
        val maxX: Int = (vertices.indices step 2).maxOf { vertices[it] }
        val minZ: Int = (1 until vertices.size step 2).minOf { vertices[it] }
        val maxZ: Int = (1 until vertices.size step 2).maxOf { vertices[it] }

        /** A tile guaranteed to be inside the polygon (for tests/tools): the first inside tile
         * scanning the bounding box from its centre outward. */
        val sample: Tile by lazy {
            val cx = (minX + maxX) / 2
            val cz = (minZ + maxZ) / 2
            var found: Tile? = null
            var r = 0
            while (found == null && r <= maxOf(maxX - minX, maxZ - minZ)) {
                for (dx in -r..r) {
                    for (dz in -r..r) {
                        if (maxOf(kotlin.math.abs(dx), kotlin.math.abs(dz)) != r) continue
                        val t = Tile(cx + dx, cz + dz, 0)
                        if (contains(t)) {
                            found = t
                            break
                        }
                    }
                    if (found != null) break
                }
                r++
            }
            found ?: error("zone $name has no interior tile")
        }

        fun contains(tile: Tile): Boolean {
            if (tile.height !in heights) return false
            if (tile.x < minX || tile.x > maxX || tile.z < minZ || tile.z > maxZ) return false
            val px = tile.x + 0.5
            val pz = tile.z + 0.5
            var inside = false
            val n = vertices.size / 2
            var j = n - 1
            for (i in 0 until n) {
                val xi = vertices[i * 2].toDouble()
                val zi = vertices[i * 2 + 1].toDouble()
                val xj = vertices[j * 2].toDouble()
                val zj = vertices[j * 2 + 1].toDouble()
                if ((zi > pz) != (zj > pz)) {
                    val cross = (xj - xi) * (pz - zi) / (zj - zi) + xi
                    if (px < cross) inside = !inside
                }
                j = i
            }
            return inside
        }
    }

    val ZONES: List<Zone> =
        listOf(
            Zone(
                "Varrock",
                intArrayOf(
                    3182, 3382, 3242, 3381, 3242, 3380, 3245, 3380, 3245, 3382, 3253, 3382, 3253, 3380, 3265, 3380,
                    3265, 3376, 3287, 3376, 3290, 3379, 3290, 3384, 3289, 3385, 3289, 3390, 3288, 3391, 3288, 3407,
                    3287, 3408, 3277, 3408, 3274, 3411, 3274, 3420, 3274, 3437, 3271, 3437, 3271, 3464, 3263, 3472,
                    3263, 3492, 3262, 3493, 3255, 3493, 3252, 3496, 3252, 3502, 3235, 3502, 3229, 3508, 3200, 3508,
                    // Owner 2026-09-20: "in some part of the ge is dangerous this is a big bug ! 3164, 3516, 0 is the
                    // location [...] the whole grand ex should be safe". The wiki polygon's north edge dips to
                    // z 3515 between x 3162 and x 3167 - the recess of the Grand Exchange's north gateway - which
                    // left a 6x3 wedge of dangerous tiles (3160..3167, 3515..3517) standing in the middle of the
                    // Grand Exchange courtyard. The edge is run straight along z 3518 instead, so the whole
                    // enclosure is one safe zone; `GuardedZonesTests` sweeps every tile of it as a guard.
                    // Owner 2026-10-08 (intro scene: "got attacked outside the shortcut by the guards"): the north-west corner
                    // ran along the wall's OUTER corner pieces (x - z = -376: 3139,3515 .. 3142,3518, cache map square 12598
                    // locs 23795 type 1), so the walkable tiles at the underwall tunnel's outer mouth counted as the Exchange
                    // and the guards came for a skulled player before he crawled. The edge now runs on the wall body
                    // (x - z = -375, locs 23795 type 9): outside the wall is Dangerous, the tunnel's inner end (3143,3514) Guarded.
                    3190, 3518, 3143, 3518, 3138, 3513, 3138, 3494,
                    3141, 3491, 3141, 3486, 3138, 3483, 3138, 3472, 3142, 3467,
                    // Owner 2026-09-23: "in grand exchange mag nooit dangerous zijn" (3158,3465 was Dangerous). The wiki
                    // edge ran along z 3467, leaving the strip inside the south wall and the gate passage Dangerous. The
                    // edge now follows the inside of the GE south wall (z 3465, with its diagonal corners) and, at the
                    // gatehouse, the gatehouse front (z 3462) - the owner's "red line" where Dangerous turns Safe.
                    3149, 3467, 3151, 3465, 3159, 3465, 3159, 3462, 3171, 3462, 3171, 3465, 3179, 3465, 3181, 3467,
                    3187, 3467, 3187, 3464, 3185, 3462,
                    3185, 3458, 3186, 3457, 3190, 3457, 3198, 3448, 3180, 3448, 3174, 3448, 3174, 3399, 3182, 3399,
                ),
            ),
            Zone(
                "Falador",
                intArrayOf(
                    2936, 3320, 2936, 3354, 2937, 3354, 2937, 3357, 2936, 3357, 2936, 3388, 2941, 3393, 2943, 3393,
                    2945, 3395, 2949, 3395, 2950, 3394, 2956, 3394, 2957, 3395, 2985, 3395, 2987, 3393, 2996, 3393,
                    2997, 3394, 3002, 3394, 3003, 3395, 3008, 3395, 3011, 3392, 3020, 3392, 3022, 3390, 3040, 3390,
                    3041, 3389, 3047, 3389, 3048, 3390, 3061, 3390, 3066, 3385, 3066, 3369, 3060, 3363,
                    // SPELER-20261210-11 (owner 10-12: the green safe zone does not cover all of Falador at the Artisans
                    // Workshop). The 667 city wall bulges out around the workshop (outer wall x 3065, z 3329..3347); OSRS has no
                    // workshop and its wall, which the wiki edge follows, runs straight down x 3060. The strip inside our wall,
                    // with the workshop's east side, was Dangerous. The edge now follows our outer wall like everywhere else.
                    3060, 3348, 3064, 3348, 3065, 3347, 3065, 3329, 3025, 3329, 3023, 3327, 3016, 3327,
                    3012, 3323, 3008, 3323, 3008, 3324, 3005, 3324, 3005, 3323, 3002, 3323, 2995, 3316, 2992, 3316,
                    2985, 3309, 2967, 3309, 2966, 3310, 2957, 3310, 2956, 3311, 2942, 3311, 2940, 3313, 2940, 3320,
                ),
            ),
            Zone(
                "Lumbridge",
                intArrayOf(
                    3233, 3264, 3213, 3264, 3213, 3257, 3201, 3257, 3201, 3219, 3200, 3219, 3200, 3218, 3201, 3218,
                    3201, 3204, 3204, 3201, 3213, 3201, 3215, 3203, 3221, 3203, 3226, 3208, 3228, 3206, 3227, 3205,
                    3227, 3202, 3228, 3201, 3230, 3201, 3230, 3195, 3238, 3195, 3238, 3191, 3247, 3191, 3247, 3190,
                    3255, 3190, 3257, 3194, 3258, 3200, 3259, 3204, 3258, 3208, 3256, 3214, 3252, 3216, 3251, 3219,
                    3245, 3219, 3243, 3221, 3243, 3227, 3239, 3230, 3238, 3233, 3238, 3235, 3237, 3236, 3237, 3239,
                    3236, 3241, 3236, 3243, 3236, 3247, 3235, 3249, 3235, 3257, 3233, 3257,
                ),
            ),
            Zone("Catherby bank", intArrayOf(2806, 3438, 2806, 3446, 2813, 3446, 2813, 3438)),
            Zone(
                "Seers' Village bank",
                intArrayOf(2721, 3498, 2721, 3497, 2719, 3497, 2719, 3494, 2721, 3494, 2721, 3490, 2724, 3490, 2724, 3487, 2728, 3487, 2728, 3490, 2731, 3490, 2731, 3498),
                // OSRS Wiki Deadman Mode: "Seers' Village bank (Floor 0)" - the ground floor only.
                heights = 0..0,
            ),
            Zone(
                "East Ardougne",
                intArrayOf(
                    2559, 3265, 2559, 3328, 2560, 3328, 2560, 3338, 2564, 3342, 2615, 3342, 2617, 3340, 2668, 3340,
                    2674, 3334, 2682, 3334, 2688, 3328, 2688, 3314, 2687, 3313, 2687, 3312, 2688, 3311, 2688, 3306,
                    2688, 3299, 2686, 3297, 2686, 3290, 2688, 3288, 2688, 3283, 2688, 3274, 2685, 3274, 2685, 3266,
                    2683, 3266, 2683, 3274, 2676, 3274, 2676, 3271, 2675, 3270, 2675, 3269, 2672, 3266, 2671, 3266,
                    2670, 3265, 2667, 3265, 2662, 3267, 2659, 3268, 2658, 3269, 2655, 3269, 2653, 3266, 2650, 3265,
                    2648, 3264, 2638, 3264, 2637, 3263, 2626, 3263, 2625, 3264, 2612, 3264, 2611, 3263, 2611, 3258,
                    2610, 3257, 2603, 3257, 2602, 3258, 2602, 3264, 2586, 3264, 2586, 3263, 2583, 3262, 2581, 3259,
                    2573, 3259, 2571, 3262, 2568, 3262, 2568, 3265,
                ),
            ),
            Zone(
                "Rellekka",
                intArrayOf(
                    2603, 3655, 2607, 3654, 2611, 3653, 2616, 3653, 2628, 3646, 2635, 3646, 2638, 3645, 2645, 3645,
                    2648, 3644, 2652, 3645, 2657, 3644, 2659, 3645, 2667, 3645, 2670, 3645, 2672, 3644, 2676, 3645,
                    2685, 3645, 2692, 3649, 2693, 3653, 2689, 3661, 2689, 3664, 2691, 3667, 2691, 3670, 2690, 3672,
                    2690, 3677, 2693, 3684, 2693, 3690, 2690, 3698, 2693, 3703, 2693, 3706, 2691, 3710, 2691, 3712,
                    2656, 3713, 2655, 3712, 2655, 3711, 2652, 3711, 2652, 3709, 2655, 3709, 2655, 3708, 2654, 3707,
                    2654, 3706, 2655, 3705, 2655, 3704, 2654, 3703, 2654, 3702, 2652, 3700, 2652, 3694, 2650, 3693,
                    2649, 3692, 2647, 3692, 2646, 3691, 2646, 3690, 2644, 3688, 2642, 3688, 2642, 3692, 2640, 3692,
                    2640, 3688, 2639, 3688, 2637, 3686, 2637, 3684, 2636, 3684, 2635, 3683, 2634, 3683, 2633, 3684,
                    2633, 3686, 2632, 3686, 2632, 3685, 2629, 3685, 2629, 3684, 2628, 3683, 2628, 3682, 2627, 3681,
                    2626, 3681, 2625, 3680, 2622, 3680, 2622, 3682, 2620, 3682, 2620, 3679, 2619, 3678, 2617, 3678,
                    2615, 3676, 2613, 3676, 2611, 3674, 2611, 3673, 2609, 3672, 2609, 3671, 2606, 3671, 2606, 3667,
                    2600, 3661, 2600, 3659, 2603, 3656,
                ),
            ),
            Zone(
                "Tree Gnome Stronghold",
                intArrayOf(
                    2459, 3384, 2464, 3384, 2466, 3386, 2466, 3389, 2468, 3391, 2471, 3391, 2472, 3390, 2476, 3390,
                    2477, 3389, 2481, 3389, 2482, 3390, 2485, 3390, 2486, 3389, 2488, 3389, 2488, 3390, 2489, 3391,
                    2493, 3391, 2494, 3390, 2501, 3390, 2502, 3391, 2505, 3391, 2506, 3392, 2506, 3395, 2505, 3396,
                    2502, 3396, 2494, 3404, 2494, 3408, 2495, 3409, 2495, 3412, 2496, 3413, 2496, 3416, 2498, 3418,
                    2498, 3429, 2494, 3433, 2494, 3438, 2496, 3440, 2496, 3456, 2492, 3456, 2491, 3457, 2491, 3459,
                    2490, 3461, 2490, 3469, 2488, 3471, 2488, 3474, 2487, 3474, 2487, 3480, 2488, 3482, 2490, 3484,
                    2493, 3484, 2493, 3494, 2491, 3496, 2491, 3497, 2493, 3499, 2493, 3505, 2488, 3509, 2488, 3517,
                    2479, 3517, 2475, 3513, 2474, 3513, 2472, 3511, 2470, 3511, 2469, 3510, 2465, 3510, 2464, 3511,
                    2461, 3511, 2459, 3513, 2457, 3513, 2453, 3517, 2448, 3517, 2448, 3520, 2432, 3520, 2429, 3523,
                    2428, 3523, 2424, 3521, 2415, 3521, 2413, 3522, 2407, 3522, 2402, 3525, 2400, 3525, 2399, 3524,
                    2394, 3524, 2393, 3523, 2385, 3523, 2384, 3522, 2383, 3522, 2382, 3521, 2381, 3521, 2380, 3520,
                    2380, 3509, 2377, 3506, 2377, 3500, 2375, 3498, 2375, 3487, 2377, 3485, 2377, 3479, 2380, 3476,
                    2381, 3473, 2381, 3464, 2375, 3458, 2375, 3447, 2371, 3443, 2369, 3432, 2369, 3423, 2375, 3417,
                    2375, 3414, 2376, 3412, 2378, 3410, 2381, 3408, 2384, 3407, 2390, 3407, 2392, 3407, 2396, 3410,
                    2398, 3410, 2400, 3405, 2401, 3404, 2405, 3404, 2407, 3407, 2407, 3410, 2403, 3412, 2410, 3412,
                    2414, 3401, 2416, 3399, 2416, 3398, 2421, 3393, 2427, 3393, 2429, 3391, 2435, 3388, 2439, 3388,
                    2440, 3389, 2441, 3389, 2443, 3391, 2446, 3391, 2447, 3390, 2449, 3390, 2450, 3391, 2455, 3391,
                    2457, 3389, 2457, 3386,
                ),
            ),
            Zone(
                "Yanille",
                intArrayOf(
                    2543, 3109, 2541, 3107, 2539, 3107, 2539, 3077, 2541, 3077, 2543, 3075, 2582, 3075, 2584, 3073,
                    2589, 3073, 2591, 3075, 2619, 3075, 2620, 3076, 2620, 3097, 2608, 3109,
                ),
            ),
            Zone(
                "Jatizso",
                intArrayOf(
                    2407, 3797, 2421, 3797, 2423, 3799, 2423, 3821, 2424, 3822, 2424, 3825, 2423, 3826, 2420, 3826,
                    2418, 3824, 2413, 3824, 2413, 3825, 2412, 3826, 2409, 3826, 2408, 3825, 2407, 3824, 2406, 3823,
                    2406, 3819, 2403, 3819, 2402, 3818, 2402, 3809, 2389, 3809, 2388, 3808, 2388, 3807, 2387, 3807,
                    2386, 3806, 2386, 3803, 2387, 3802, 2388, 3802, 2388, 3796, 2387, 3796, 2386, 3795, 2386, 3792,
                    2386, 3791, 2390, 3791, 2391, 3792, 2398, 3792, 2399, 3793, 2406, 3793, 2407, 3794,
                ),
            ),
            Zone(
                "Neitiznot",
                intArrayOf(
                    2329, 3799, 2329, 3812, 2333, 3812, 2335, 3814, 2335, 3815, 2338, 3815, 2339, 3816, 2339, 3817,
                    2347, 3817, 2347, 3813, 2349, 3811, 2350, 3811, 2351, 3810, 2355, 3809, 2357, 3806, 2358, 3806,
                    2360, 3808, 2363, 3808, 2366, 3804, 2367, 3802, 2367, 3798, 2366, 3797, 2366, 3796, 2364, 3794,
                    2364, 3792, 2363, 3791, 2361, 3791, 2357, 3787, 2354, 3786, 2353, 3786, 2351, 3788, 2351, 3796,
                    2344, 3796, 2343, 3795, 2331, 3795, 2331, 3797,
                ),
            ),
            Zone(
                "Port Phasmatys",
                intArrayOf(
                    3661, 3509, 3655, 3509, 3652, 3506, 3652, 3474, 3649, 3471, 3649, 3458, 3651, 3456, 3659, 3456,
                    3661, 3454, 3664, 3454, 3665, 3453, 3674, 3453, 3677, 3455, 3692, 3455, 3694, 3453, 3701, 3453,
                    3703, 3454, 3708, 3454, 3711, 3457, 3711, 3461, 3709, 3463, 3709, 3466, 3702, 3473, 3702, 3477,
                    3700, 3477, 3700, 3481, 3699, 3481, 3699, 3482, 3698, 3482, 3698, 3480, 3690, 3484, 3690, 3486,
                    3691, 3487, 3691, 3493, 3690, 3493, 3690, 3494, 3689, 3494, 3689, 3491, 3688, 3491, 3687, 3492,
                    3687, 3493, 3686, 3494, 3686, 3500, 3685, 3501, 3685, 3502, 3687, 3502, 3687, 3504, 3684, 3504,
                    3683, 3505, 3683, 3506, 3682, 3507, 3681, 3507, 3681, 3518, 3677, 3518, 3668, 3509,
                ),
            ),
            Zone("Sophanem", intArrayOf(3273, 2810, 3324, 2811, 3324, 2747, 3273, 2748)),
            Zone(
                "Tutorial Island",
                // Owner 2027-01-02 (SPELER-20270102-1 "de groen niet netjes"): the wiki shape is one rough block far over the sea; this line
                // follows the coast of the island with two tiles of margin. Same points in the client: DeadmanWorldMapOverlay.
                intArrayOf(
                    3075, 3138, 3093, 3137, 3101, 3134, 3103, 3136, 3111, 3134, 3121, 3137, 3137, 3137, 3140, 3135, 3147, 3128,
                    3145, 3120, 3154, 3106, 3154, 3103, 3151, 3100, 3152, 3095, 3157, 3095, 3167, 3087, 3165, 3073, 3161, 3070,
                    3152, 3073, 3143, 3070, 3136, 3071, 3131, 3066, 3125, 3066, 3119, 3060, 3110, 3060, 3111, 3055, 3109, 3053,
                    3103, 3054, 3099, 3050, 3094, 3053, 3095, 3058, 3090, 3057, 3085, 3053, 3076, 3063, 3073, 3063, 3070, 3059,
                    3064, 3061, 3060, 3066, 3062, 3078, 3059, 3085, 3061, 3087, 3052, 3096, 3053, 3100, 3058, 3105, 3061, 3105,
                    3060, 3107, 3063, 3109, 3062, 3112, 3056, 3115, 3061, 3122, 3058, 3123, 3055, 3128, 3063, 3137, 3067, 3134,
                    3068, 3136,
                ),
            ),
            // Owner 2026-10-10: "the pest control island fully guarded", north tip, east shore and islets included. Owner 2027-01-02: no rough block
            // over the sea - the line follows the coast and the piers with three tiles of margin, and the Pest Control field has its own.
            Zone(
                "Void Knights' Outpost",
                intArrayOf(
                    2644, 2690, 2655, 2690, 2659, 2686, 2659, 2683, 2663, 2680, 2663, 2677, 2666, 2674, 2671, 2674, 2679, 2682,
                    2684, 2682, 2685, 2680, 2691, 2678, 2698, 2670, 2701, 2670, 2705, 2666, 2705, 2659, 2700, 2659, 2696, 2655,
                    2696, 2651, 2694, 2650, 2694, 2644, 2684, 2645, 2679, 2639, 2676, 2639, 2673, 2636, 2673, 2632, 2671, 2631,
                    2671, 2626, 2664, 2626, 2658, 2633, 2649, 2632, 2643, 2639, 2638, 2639, 2634, 2643, 2634, 2645, 2628, 2650,
                    2628, 2652, 2636, 2659, 2635, 2665, 2637, 2666, 2637, 2670, 2634, 2672, 2634, 2677, 2636, 2678, 2637, 2683,
                ),
            ),
            Zone(
                "Pest Control",
                intArrayOf(
                    2629, 2623, 2632, 2623, 2633, 2621, 2639, 2621, 2640, 2619, 2644, 2619, 2646, 2621, 2651, 2615, 2656, 2615,
                    2658, 2618, 2660, 2618, 2665, 2612, 2670, 2612, 2674, 2617, 2677, 2617, 2682, 2623, 2686, 2623, 2689, 2620,
                    2689, 2612, 2686, 2610, 2686, 2608, 2689, 2606, 2689, 2598, 2687, 2596, 2690, 2594, 2690, 2583, 2688, 2581,
                    2690, 2561, 2683, 2561, 2682, 2563, 2680, 2563, 2678, 2560, 2660, 2560, 2660, 2561, 2654, 2562, 2653, 2560,
                    2650, 2560, 2649, 2558, 2642, 2558, 2640, 2561, 2637, 2558, 2628, 2558, 2626, 2560, 2629, 2563, 2629, 2567,
                    2623, 2572, 2625, 2574, 2625, 2579, 2627, 2580, 2627, 2585, 2623, 2588, 2623, 2591, 2624, 2591, 2623, 2598,
                    2626, 2600, 2626, 2603, 2629, 2605, 2628, 2613, 2624, 2616, 2624, 2618,
                ),
            ),
            // DMM-OSRS-GELIJK/52 (17-12): Kourend Castle was left out while Great Kourend was not in this world; the 'kourend-kebos'
            // import (OsrsRegionImportTool, square 6457) added it. Wiki mapdata 'Kourend Castle' (fetched 17-12), vertex for vertex.
            // Donor Zenyte MapLocations.defineDeadmanSafeZones has the older RuneLite outline of the same castle (stepped
            // corners); the wiki line is the measure. The wiki lists no stationed Kourend guards: they "only spawn if a skulled
            // player enters" - our reactive guard (CityGuards) does exactly that for every guarded zone.
            Zone(
                "Kourend Castle",
                intArrayOf(
                    1623, 3678, 1623, 3668, 1618, 3663, 1619, 3661, 1627, 3661, 1627, 3658, 1620, 3658, 1618, 3656, 1615, 3656,
                    1613, 3658, 1613, 3661, 1611, 3663, 1600, 3663, 1598, 3661, 1595, 3661, 1593, 3663, 1593, 3666, 1595, 3668,
                    1595, 3671, 1598, 3671, 1598, 3676, 1595, 3676, 1595, 3679, 1593, 3681, 1593, 3684, 1595, 3686, 1598, 3686,
                    1600, 3684, 1613, 3684, 1613, 3689, 1615, 3691, 1618, 3691, 1620, 3689, 1627, 3689, 1627, 3686, 1620, 3686,
                    1619, 3685, 1619, 3683, 1623, 3679,
                ),
            ),
            // SPELER-20270102-21 (owner 2027-01-02: "duel arena volledig safe maken"; the OSRS map leaves it Dangerous): everything behind
            // the fence - the courtyard, the path before the west gate (he stood at 3309,3235), the six arenas, the stands and the hospital. Duellists still fight
            // each other (AreaState: DuelArenaRules.areOpponents).
            Zone(
                "Duel Arena",
                intArrayOf(
                    3303, 3224, 3303, 3247, 3323, 3247, 3323, 3273, 3352, 3273, 3352, 3288, 3392, 3288, 3392, 3200, 3323, 3200,
                    3323, 3224,
                ),
            ),
        )

    fun zoneAt(tile: Tile): Zone? =
        // "Rooftop Agility Courses are not safezones, even if accessible from safe city limits" (Wiki, above).
        if (gg.rsmod.plugins.content.skills.agility.RooftopCourses.onRoof(tile)) null else ZONES.firstOrNull { it.contains(tile) }


    /**
     * Owner 2026-09-21: "make sure the poh is a safezone just like osrs deadmanmode poh". A player-owned house is not
     * a polygon on the world map - it is a private instance - so it is folded in here rather than added to [ZONES],
     * which makes it safe everywhere this one predicate is already consulted: the PvP gate, the guards, the danger
     * warning and the HUD. (The PK skull already stops counting down inside any instance - see
     * `PvpSkull.tickPauseTracking` - so no separate skull rule is needed.)
     */
    fun contains(tile: Tile): Boolean =
        zoneAt(tile) != null || gg.rsmod.plugins.content.areas.watson.MimicEncounter.contains(tile) || gg.rsmod.plugins.content.areas.poh.PlayerHouse.isSafeTile(tile) ||
            // Death's Office (2026-09-26) is a private instance in OSRS and "a safe area"; here it is one shared map square,
            // so it is folded in like the house: nobody can attack anybody there.
            gg.rsmod.plugins.content.areas.deathsoffice.DeathsOfficeArea.inOffice(tile) ||
            // The AFK skill basement under the Grand Exchange hall (owner 2026-09-26, "safe zone"): its own map square.
            gg.rsmod.plugins.content.newplayer.AfkArea.contains(tile) ||
            // Pest Control (2026-10-02): the lander decks and every game instance - players fight the pests, never each other.
            gg.rsmod.plugins.content.activity.pest_control.PestControlHandler.isSafeTile(tile) ||
            // Tempoross: the cove and the waiting ship - the players work together there.
            gg.rsmod.plugins.content.activity.tempoross.Tempoross.isSafeTile(tile) ||
            // Tombs of Amascut (N462 08-11): the raid instance - party members fight the tomb, never each other.
            gg.rsmod.plugins.content.activity.toa.ToaLobby.isRaidTile(tile) ||
            // Chambers of Xeric (dossier COX.txt): the raid instance, like ToA - the party fights the chambers, never each other.
            gg.rsmod.plugins.content.activity.cox.CoxRaids.isRaidTile(tile) ||
            // CoX entrance plateau (CoxRaids.inLobby): where CoX parties gather, guarded like the ToA lobby below.
            gg.rsmod.plugins.content.activity.cox.CoxRaids.inLobby(tile) ||
            // N609 14-11 (owner report: 'de entree lobby toa dangerous zone'): the ToA lobby where parties gather (Grouping obelisk,
            // Scoreboard, Invocation Board) is guarded like the Pest Control lander decks above - nobody fights each other there.
            gg.rsmod.plugins.content.activity.toa.ToaMap.inLobby(tile)
}
