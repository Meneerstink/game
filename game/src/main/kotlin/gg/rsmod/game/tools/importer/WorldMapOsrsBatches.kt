package gg.rsmod.game.tools.importer

import gg.rsmod.game.tools.importer.WildernessDungeonsMapTool.Chunk
import gg.rsmod.game.tools.importer.WorldMapSquareTool.Label

/**
 * KOUREND-WERELDKAART-ONTBREEKT-2412 (owner 24-12: 'vergelijk de worldmap met osrs versie ... aanvullen van de osrs worldmap wat wij
 * missen'; his choice the same day: Kourend on its real OSRS place). The data of the OSRS world map for the squares we imported, read from
 * the OSRS cache (openrs2-2686 index 19): group `details` gives each piece's place on its map, group `compositemap` the labels. A label's
 * tile is turned back from the map to the world through its piece, because 667 stores labels by world tile.
 *
 * Pieces: level, world x1, z1, x2, z2, map x1, z1, x2, z2. Labels: text, OSRS size, world x, z, level of the piece.
 * Left out: 'Clan Wars' (we have no Clan Wars at Ferox), 'Mount Quidamortem' (KebosWorldMapTool wrote it) and every square we did not
 * import.
 */
object WorldMapOsrsBatches {
    val KOUREND_PIECES =
        listOf(
            Chunk(0, 1088, 3392, 1407, 3455, 1088, 3392, 1407, 3455),
            Chunk(0, 1152, 3456, 1471, 3839, 1152, 3456, 1471, 3839),
            Chunk(0, 1216, 3840, 1343, 3903, 1216, 3840, 1343, 3903),
            Chunk(0, 1408, 3840, 1471, 3967, 1408, 3840, 1471, 3967),
            Chunk(0, 1472, 3392, 1855, 3967, 1472, 3392, 1855, 3967),
            Chunk(0, 1600, 3968, 1663, 4031, 1600, 3968, 1663, 4031),
            Chunk(0, 1728, 3968, 1791, 4031, 1728, 3968, 1791, 4031),
            Chunk(0, 1856, 3456, 1919, 3583, 1856, 3456, 1919, 3583),
            Chunk(0, 1856, 3840, 1919, 3903, 1856, 3840, 1919, 3903),
        )
    val KOUREND_LABELS =
        listOf(
            Label("Kingdom of<br>Great Kourend", 2, 1600, 3700), Label("Arceuus", 1, 1678, 3752),
            Label("Hosidius", 1, 1750, 3607), Label("Lovakengj", 1, 1503, 3798),
            Label("Port<br>Piscarilius", 1, 1824, 3704), Label("Shayzien", 1, 1536, 3552),
            Label("Library", 0, 1624, 3826), Label("Dark<br>Altar", 0, 1696, 3880),
            Label("Sulphur<br>Mine", 0, 1446, 3885), Label("Blast Mine", 0, 1496, 3846),
            Label("Lovakite<br>Mine", 0, 1428, 3840), Label("Tower of<br>Magic", 0, 1573, 3822),
            Label("Mess", 0, 1640, 3626), Label("Saltpetre", 0, 1702, 3520),
            Label("Tithe Farm", 0, 1806, 3507), Label("Charcoal<br>Burners", 0, 1718, 3470),
            Label("Infirmary", 0, 1509, 3617), Label("Lizardman<br>Canyon", 0, 1503, 3707),
            Label("Combat<br>Ring", 0, 1546, 3633), Label("Graveyard of<br>Heroes", 0, 1495, 3561),
            Label("Shamans", 0, 1435, 3710), Label("Vinery", 0, 1808, 3560),
            Label("Woodcutting<br>Guild", 0, 1613, 3490), Label("Doors of<br>Dinh", 0, 1630, 3968),
            Label("The<br>Wintertodt", 0, 1630, 4011), Label("Settlement<br>Ruins", 0, 1558, 3892),
            Label("Fishing Hamlet", 0, 1696, 3936), Label("Land's<br>End", 0, 1510, 3434),
            Label("Xeric's<br>Look out", 0, 1580, 3530), Label("Kourend<br>Woodland", 1, 1553, 3456),
            Label("Unmarked<br>Grave", 0, 1570, 3940), Label("Crabclaw<br>Isle", 0, 1760, 3424),
            Label("Shayziens'<br>Wall", 0, 1395, 3539), Label("Lacerta<br>Falls", 0, 1381, 3470),
            Label("Xeric's<br>Shrine", 0, 1311, 3618), Label("Lizardman<br>Settlement", 0, 1308, 3548),
            Label("Chasm of Fire", 0, 1445, 3679), Label("Shayzien<br>Encampment", 1, 1510, 3664),
            Label("War Tent", 0, 1488, 3636), Label("Foodhall", 0, 1842, 3748),
            Label("Kourend<br>Castle", 0, 1626, 3676), Label("Kebos<br>Lowlands", 2, 1265, 3649),
            Label("Lovakengj<br>Assembly", 0, 1483, 3758), Label("The Forsaken<br>Tower", 0, 1385, 3830),
            Label("Mount<br>Karuulm", 1, 1311, 3808), Label("Farming Guild", 0, 1249, 3739),
            Label("Battlefront", 0, 1368, 3718), Label("Molch", 1, 1312, 3670),
            Label("Kebos Swamp", 1, 1255, 3622), Label("Lake Molch", 0, 1374, 3650),
            Label("River Molch", 0, 1260, 3672), Label("Forthos Ruin", 0, 1675, 3575),
            Label("Kingstown", 1, 1668, 3675), Label("River<br>Hos", 0, 1615, 3594),
            Label("Giant<br>Pit", 0, 1445, 3615), Label("Ruins<br>of Morra", 0, 1449, 3514),
            Label("Shayzia<br>Ruin", 0, 1583, 3602), Label("Northern<br>Tundras", 1, 1630, 3930),
            Label("River<br>of Souls", 0, 1842, 3892), Label("Temple", 0, 1175, 3430),
            Label("Ritual<br>Site", 0, 1130, 3420), Label("Custodia<br>Mountains", 1, 1272, 3414),
            Label("The<br>Dibber", 0, 1836, 3627), Label("The White<br>Cliffs of Lova", 0, 1503, 3960),
            Label("Talon's<br>Grasp", 0, 1173, 3489), Label("Crabclaw<br>Bay", 1, 1687, 3427),
            Label("Kebos<br>Shore", 1, 1163, 3734),
        )
    val KEBOS_UNDERGROUND_PIECES =
        listOf(
            Chunk(0, 1216, 10048, 1279, 10111, 1152, 10032, 1215, 10095),
            Chunk(0, 1216, 10112, 1343, 10239, 1216, 10112, 1343, 10239),
            Chunk(0, 1280, 9920, 1343, 9983, 1280, 9904, 1343, 9967),
            Chunk(0, 1280, 10240, 1407, 10303, 1280, 10240, 1407, 10303),
            Chunk(0, 1344, 10208, 1367, 10239, 1344, 10208, 1367, 10239),
            Chunk(1, 1264, 10184, 1279, 10223, 1112, 10144, 1127, 10183),
            Chunk(1, 1280, 10048, 1343, 10111, 1280, 10000, 1343, 10063),
            Chunk(1, 1280, 10176, 1343, 10239, 1128, 10136, 1191, 10199),
            Chunk(1, 1288, 10240, 1343, 10271, 1136, 10200, 1191, 10231),
            Chunk(1, 1312, 10160, 1343, 10175, 1160, 10120, 1191, 10135),
            Chunk(1, 1344, 10176, 1367, 10263, 1192, 10136, 1215, 10223),
            Chunk(2, 1264, 10176, 1359, 10231, 1120, 10240, 1215, 10295),
        )
    val KEBOS_UNDERGROUND_LABELS =
        listOf(
            Label("Lizardman<br>Caves", 0, 1308, 9963), Label("Lizardman<br>Temple", 0, 1312, 10079, 1),
            Label("Hespori", 0, 1248, 10089), Label("Wyrms", 0, 1273, 10189),
            Label("Wyrms", 0, 1263, 10158), Label("Drakes", 0, 1312, 10242, 1),
            Label("Drakes", 0, 1348, 10241, 1), Label("Hydras", 0, 1311, 10241),
            Label("Hydras", 0, 1310, 10269), Label("Tasakaal", 0, 1312, 10207),
            Label("Alchemical<br>Hydra", 0, 1368, 10270), Label("Sulphur<br>lizards", 0, 1335, 10185, 1),
            Label("Greater<br>demons", 0, 1280, 10208, 1), Label("Fire<br>giants", 0, 1282, 10212, 2),
            Label("Hellhounds", 0, 1342, 10201, 2), Label("Upper level", 1, 1310, 10228, 2),
            Label("Middle level", 1, 1318, 10268, 1), Label("Lower level", 1, 1312, 10292),
        )
    val KOUREND_UNDERGROUND_PIECES =
        listOf(
            Chunk(0, 1600, 9984, 1727, 10111, 1600, 9984, 1727, 10111),
            Chunk(0, 1792, 9856, 1855, 9983, 1792, 9856, 1855, 9983),
        )
    val KOUREND_UNDERGROUND_LABELS =
        listOf(
            Label("Lesser demons", 0, 1719, 10068), Label("Black<br>demons", 0, 1722, 10087),
            Label("Brutal black, blue<br>& red dragons", 0, 1622, 10084), Label("Bronze & iron<br>dragons", 0, 1648, 10095),
            Label("Steel<br>dragons", 0, 1602, 10059), Label("Fire<br>giants", 0, 1634, 10068),
            Label("Hellhounds", 0, 1650, 10065), Label("Skeletons", 0, 1639, 10048),
            Label("Hill giants", 0, 1663, 10075), Label("Hill giants", 0, 1653, 10037),
            Label("Hill giants", 0, 1635, 10012), Label("Altar", 0, 1664, 10048),
            Label("Altar", 0, 1801, 9950), Label("Abyssal<br>demons", 0, 1670, 10091),
            Label("Greater demons", 0, 1701, 10102), Label("Bloodvelds", 0, 1681, 10073),
            Label("Bloodvelds", 0, 1691, 10017), Label("Bloodvelds", 0, 1626, 10028),
            Label("Nechryael", 0, 1700, 10083), Label("Ghosts", 0, 1694, 10064),
            Label("Ghosts", 0, 1664, 10025), Label("Moss giants", 0, 1686, 10044),
            Label("Moss giants", 0, 1660, 10008), Label("Jellies", 0, 1724, 10054),
            Label("Jellies", 0, 1688, 9999), Label("Dust devils", 0, 1715, 10025),
            Label("Sand<br>crabs", 0, 1714, 9997), Label("Dagannoth", 0, 1664, 9997),
            Label("Shades", 0, 1603, 10044), Label("Spectres", 0, 1613, 10010),
            Label("Banshees", 0, 1615, 9994), Label("Ankou", 0, 1642, 9994),
            Label("Cyclopes<br>& Axes", 0, 1650, 10018), Label("Animated<br>axes", 0, 1640, 10033),
            Label("Undead<br>druids", 0, 1850, 9939), Label("Undead<br>druids", 0, 1811, 9968),
            Label("Undead<br>druids", 0, 1801, 9939), Label("Red dragons", 0, 1822, 9936),
            Label("Bone<br>Burner", 0, 1811, 9951), Label("Temple Spiders", 0, 1842, 9960),
            Label("Sarachnis", 0, 1844, 9902),
        )
    /**
     * KOUREND-RESTEN-2512: the dungeons that came in on 25-12. They stand on the map 'Kourend Underground' west of the Catacombs, each at a
     * place of its own (OSRS gives most of them a map of their own); several floors of one dungeon stand side by side.
     */
    val KOUREND_DUNGEON_PIECES =
        listOf(
            // Giants' Den 22,154; ent dungeon 24,154; Crabclaw Caves 25,153 and 26,153.
            Chunk(0, 1408, 9856, 1471, 9919, 1408, 9856, 1471, 9919),
            Chunk(0, 1536, 9856, 1599, 9919, 1536, 9984, 1599, 10047),
            Chunk(0, 1600, 9792, 1727, 9855, 1600, 9792, 1727, 9855),
            // Chasm of Fire 22,157, the top floor west and the two below it to the east.
            Chunk(3, 1408, 10048, 1471, 10111, 1344, 10048, 1407, 10111),
            Chunk(2, 1408, 10048, 1471, 10111, 1408, 10048, 1471, 10111),
            Chunk(1, 1408, 10048, 1471, 10111, 1472, 10048, 1535, 10111),
            // Shayzien Crypts 23,155.
            Chunk(3, 1472, 9920, 1535, 9983, 1344, 9920, 1407, 9983),
            Chunk(2, 1472, 9920, 1535, 9983, 1408, 9920, 1471, 9983),
            Chunk(1, 1472, 9920, 1535, 9983, 1472, 9920, 1535, 9983),
        )
    val KOUREND_DUNGEON_LABELS =
        listOf(
            Label("Giants' Den", 1, 1440, 9890), Label("Woodcutting<br>Guild Dungeon", 1, 1568, 9890),
            Label("Crabclaw<br>Caves", 1, 1680, 9824), Label("Chasm of Fire<br>Lesser demons", 1, 1440, 10080, 3),
            Label("Greater<br>demons", 0, 1440, 10080, 2), Label("Black<br>demons", 0, 1440, 10080, 1),
            Label("Shayzien<br>Crypts", 1, 1504, 9952, 3),
        )
    val ABYSS_PIECES =
        listOf(
            Chunk(0, 2944, 4736, 3135, 4863, 2944, 4736, 3135, 4863),
        )
    val ABYSS_LABELS =
        listOf(
            Label("Sire", 0, 2970, 4794), Label("Sire", 0, 2980, 4857),
            Label("Sire", 0, 3105, 4858), Label("Sire", 0, 3110, 4793),
        )
    val MAIN_LABELS =
        listOf(
            Label("Zulrah's<br>shrine", 0, 2270, 3074), Label("Larran's<br>Chest", 0, 3279, 3659),
            Label("Larran's<br>Chest", 0, 3019, 3959), Label("Jaltevas<br>Pyramid", 0, 3365, 2705),
            Label("Elid<br>Delta", 0, 3269, 2718), Label("Bay of<br>Elidinis", 1, 3282, 2667),
        )
}
