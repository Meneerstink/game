package gg.rsmod.game.tools.importer

/**
 * N529/N531: OSRS loc map scene (op68) -> 667 msi (op102) and OSRS map area (op82) -> 667 mapelement (op107), every pair
 * pixel-proven by [OsrsLocMapDataTool] (sprite diff <= 0.01, or the [FeroxMinimapTool] contact-sheet proof for areas 5, 33, 40).
 * [Rev667LocType.encodeFromModern] writes these so a new OSRS loc import keeps its minimap / world-map picture; anything not
 * listed stays dropped (and reported) - never a guessed id.
 */
object OsrsMapIconTable {
    // N462 07-11: + 26 (square 13098 import; OsrsLocMapDataTool pixel proof)
    // N625 18-11: + 25, 33 (OsrsLocMapDataTool plan 18-11 00:16: 'SCENE osrs=25 -> msi=25 (diff 0,010)', '33 -> 33 (diff 0,002)'); cache in the same round.
    // NACHTSUITE-ROOD-REST 02-12: OsrsLocMapDataTool plan over every import since 18-11 (CoX, quests, wildy lairs ...): pixel proof <= 0.01.
    val SCENE_TO_MSI =
        mapOf(
            1 to 1, 3 to 3, 4 to 4, 5 to 5, 6 to 6, 7 to 7, 8 to 8, 9 to 9, 11 to 11, 12 to 12, 15 to 15, 21 to 21, 25
            to 25, 26 to 26, 27 to 27, 31 to 31, 32 to 32, 33 to 33, 34 to 34, 46 to 46, 51 to 51, 64 to 64, 65 to 65,
            67 to 67, 68 to 68, 70 to 70,
            // RUN-2512-REST 28-12 (OsrsLocMapDataTool plan): the regions imported in December use these three as well.
            14 to 14, 69 to 69, 75 to 75,
        )

    val AREA_TO_MAP_ELEMENT =
        mapOf(
            5 to 560, 8 to 563, 9 to 564, 12 to 567, 21 to 575, 28 to 582, 33 to 587, 36 to 590, 37 to 591, 40 to 594,
            41 to 595, 42 to 596, 53 to 607, 58 to 612, 65 to 618,
            // N462 07-11 (square 13098 import): OSRS area 970 sprite 1504 = mapelement 612 (OsrsLocMapDataTool pixel proof diff 0,007).
            970 to 612,
            // N625 18-11 (same plan): 55 -> 611 (diff 0,004), 91 -> 1149 (diff 0,001; was blocked before 1149 existed), 1015 -> 612 (diff 0,007).
            55 to 611, 91 to 1149, 1015 to 612,
            // NACHTSUITE-ROOD-REST 02-12, the same plan.
            1 to 556, 2 to 557, 3 to 558, 10 to 565, 15 to 569, 19 to 573, 27 to 581, 35 to 589, 45 to 599, 46 to 600,
            47 to 601, 48 to 602, 51 to 605, 52 to 606, 61 to 614, 63 to 616, 69 to 623, 75 to 629,
            // RUN-2512-REST 28-12, the same plan.
            13 to 1043, 978 to 612,
        )

    /** SOURCE_BLOCKED scenes: 22 is an empty OSRS frame, the rest have no 667 picture (nearest diff >= 0.11). */
    // N625 (18-11): + 151 (Clay rocks 65339, Necropolis/ToA import) - OsrsLocMapDataTool plan 18-11: 'SCENE osrs=151 -> msi=BLOCKED (nearest 92
    // diff 0,305)', no 667 picture.
    val BLOCKED_SCENES =
        setOf(
            0, 2, 22, 24, 78, 79, 80, 81, 82, 88, 94, 95, 96, 97, 101, 102, 103, 104, 105, 106, 107, 108, 111, 112, 113,
            114, 115, 116, 117, 118, 119, 120, 121, 122, 128, 129, 130, 131, 132, 143, 144, 145, 146, 147, 148, 149,
            151, 154, 196, 232, 234, 235, 236, 250, 251, 260,
            // RUN-2512-REST 28-12: the plan over the regions imported in December.
            23, 76, 92, 93, 160, 161, 162, 163, 164, 165, 166, 167, 168, 169, 170, 171, 172, 173, 174, 175, 176, 178, 179, 203,
            204, 205, 206, 207,
        )

    /** SOURCE_BLOCKED areas (no 667 picture), the OSRS quest-start icons 792/831 (= our quest icon 1116; owner N227: no quest icons on the map - OsrsLocMapDataTool skips them) and 652 (Death's Office: DeathsOfficeMapImportTool puts 1108 on one loc per entrance). */
    // N625 18-11: 91 now proven (-> 1149); + 263 = quest icon like 792/831 (plan: 'SKIPPED (quest icon, N227)').
    val BLOCKED_AREAS =
        setOf(
            0, 24, 29, 31, 38, 59, 60, 66, 68, 71, 263, 596, 598, 703, 711, 722, 747, 753, 772, 792, 801, 830, 831,
            901,
            OsrsLocMapDataTool.DEATHS_OFFICE_AREA,
        )
}
