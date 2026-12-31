package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * OSRS loc (scenery) type import into both rev-667 caches, for locs that are spawned at runtime rather than placed in a map square.
 * The model and LocType steps are the ones [FeroxImportTool] proved live: models go into census-proven free model holes with
 * textured faces flattened ([stripTextures]), the LocType is written by [Rev667LocType.encodeFromModern] after the next free loc id.
 * A loc animation is kept only when the OSRS sequence is a classic one already imported (asset map `seq:<id>`); skeletal ones are
 * dropped and reported, because rev 667 cannot represent them.
 *
 * Usage: `<batch> [--apply]` - without `--apply` only plan + preflight run.
 */
object OsrsLocImportTool {
    internal fun requireMarkerSequence(batch: String, imported: Map<String, Int>) {
        if (batch == "toa-akkha-markers") check(imported.containsKey("seq:9759")) {
            "Akkha markers require seq9759; apply OsrsFxImportTool toa-akkha-marker-seq first (refusing static markers)."
        }
        if (batch == "dmm2-advanced-loot") check(imported.containsKey("seq:10426")) {
            "Deadman loot objects require seq10426; apply OsrsFxImportTool dmm2-advanced-loot first (refusing static loot)."
        }
    }

    val BATCHES: Map<String, List<Int>> =
        mapOf(
            // DMM2: three OSRS Armageddon rug pieces (cache 2686); no custom POH assets.
            // O26 PROJECT48 23-11: Fountain of Rune (OSRS cache 2499 square 13372: multiloc 26782 -> 31941 desktop at 3373,3892,0 rot 0, 3x3,
            // plus the gushing energy 26783 (anim 7141) on plane 1 of the same tile). Not on the rev-667 map; the server places both.
            "fountain-of-rune" to listOf(31941, 26783),
            "dmm2-locs" to listOf(54114, 54115, 54116),
            // Cache2686/gameval: Loot! cycling and chosen-weapon objects. Import seq10426 first; no guessed player animation.
            "dmm2-advanced-loot" to listOf(49564, 49565),
            // Apply OsrsFxImportTool toa-akkha-marker-seq first; reuses these four existing loc/model ids and restores seq9759.
            "toa-akkha-markers" to listOf(45868, 45869, 45870, 45871),
            // TOA-1911 20-11: Wardens P1 UFO pyramids (45748/45749 appear, 45750/45751 load = red/yellow); apply OsrsFxImportTool toa-wardens-pyramid-seq first.
            "toa-wardens-pyramids" to listOf(45748, 45749, 45750, 45751),
            // RAID-REWARDS-OPTIES 12: the loot above the open sarcophagus; apply OsrsFxImportTool toa-sarcophagus-seq first (restores idle seq 9523).
            "toa-sarcophagus-loot" to listOf(44935),
            // N462 07-11: the empty rocks of the OSRS ore rocks imported with the Necropolis (RuneLite gameval ObjectID ROCKS1 11390 /
            // ROCKS2 11391; CLAYROCK1..ADAMANTITEROCK2 deplete to them) - OsrsImportedRocks sets them as the depleted form.
            "necropolis-rocks" to listOf(11390, 11391),
            // CoX (dossier COX.txt): server-placed locs that are not on the cache map - RAIDS_REWARD_CHEST 30028 'Ancient chest' (Search; the
            // crystal 30027 by the steps turns into it when the Olm dies, tsps), RAIDS_REWARD_LOOTBEAM_BASIC 30029 / _SPECIAL 30030, and the
            // first room's closed bank chest 47419 (47420 -> 47419 as the raid begins, tsps rsprox).
            "cox-locs" to listOf(30028, 30029, 30030, 47419),
            // CoX first-room steps for the leader before the start (gameval RAIDS_EXIT_STEPS_RELOAD 50000; child of the multiloc 49999, tsps Reload).
            // 16-11 18:xx: ONLY 50000 - the multiloc 49999 cannot point at ids >= 65535 (u16, rolled back); the leader is shown it per player.
            "cox-reload" to listOf(50000),
            // CoX rooms (dossier COX.txt 15-11 23:xx): the locs the rooms' encounters place (not on the cache map), ids from the tsps room
            // units (rsprox captures) = gameval RAIDS_*: crab crystals 29753/29762, guardian blocker 26209, ice-demon lit brazier/storm
            // 29748/29876, muttadile tendrils/rocks/felled tree 29767/30012/30013, mystics' Mark of Power + portals 29741/49996-49998, Olm
            // rising/risen head + claws 29880/29881/29883/29884/29886/29887, acid/crystal clusters 30032-30034, bomb 29766, resources stump
            // 29764, scavenger shortcuts 29736-29740, shaman tendrils 29768, Tekton crystal/fire/block 30017/30021/30023, thieving chest/
            // trough states 29743/29745/29874, tightrope barrier 29749, Vasa crystals/exit/fire 29774/29775/30016/30019, Vespula
            // tendrils/root/boils/pillars 30024/30068/30070/30071/30073.
            "cox-rooms" to listOf(29753, 29762, 26209, 29748, 29876, 29767, 30012, 30013, 29741, 49996, 49997, 49998, 29880, 29881, 29883,
                29884, 29886, 29887, 30032, 30033, 30034, 29766, 29764, 29736, 29737, 29738, 29739, 29740, 29768, 30017, 30021, 30023, 29743,
                29745, 29874, 29749, 29774, 29775, 30016, 30019, 30024, 30068, 30070, 30071, 30073),
            // CoX crab puzzle: the dark crystal brightening a step per lit crystal (gameval RAIDS_LASERCRABS_* 29754-29757, tsps OBJECT.DARK + lit).
            "cox-rooms2" to listOf(29754, 29755, 29756, 29757),
            // CoX herb patches: the growing / grown patch per herb and stage (tsps Resources GROWING_PATCHES 29997-30011: noxifer 29997, golpar
            // 29998, buchu 29999, + 3 a stage to stage 4).
            "cox-patches" to (29997..30011).toList(),
            // CoX storage units, the upgraded tiers (Wiki: small 29770, medium 29779, large 29780, massive 37978; tiny 29769 is on the map).
            "cox-storage" to listOf(29770, 29779, 29780, 37978),
            // Owner 2026-09-19 (exact OSRS Deadman breaches): OSRS Wiki "Breach (scenery)" id 49561 and "Boss Spawn" id 49563.
            "deadman-breach" to listOf(49561, 49563),
            // Owner 2026-10-10 ("de rejuvenation pool model van osrs importeren en die in de poh plaatsen"): OSRS loc 29241
            // "Ornate pool of Rejuvenation", the pool every house's Superior Garden holds (PlayerHouse.POOL). Its water
            // animation 7304 comes from OsrsFxImportTool batch "poh-pool", which must be applied first.
            "poh-pool" to listOf(29241),
            // CONSTRUCTION-99 nachtrun 27-11 (C6, owner 27-11 'Construction = ALLES, ook de OSRS-only kamers'): the Superior garden's
            // buildable pieces (RuneLite gameval ObjectID POH_*; the room template + hotspots came with the Wilderness theme import,
            // 67034-67051, and 29241/29229/29248-29253 are in already): pools restoration..recovery 29237-29240, spirit tree 29227, fairy
            // ring 29228, Wilderness obelisk 31554, topiaries 29230-29236, Zen theme 29242-29247, TzHaar (volcanic) theme 29254-29261,
            // redwood 29262-29264 + obsidian 29267-29269 fences, garden benches teak/gnome/marble/obsidian 29270-29277.
            "poh-superior-garden" to listOf(29237, 29238, 29239, 29240, 29227, 29228, 31554, 29230, 29231, 29232, 29233, 29234, 29235, 29236,
                29242, 29243, 29244, 29245, 29246, 29247, 29254, 29255, 29256, 29257, 29258, 29259, 29260, 29261,
                29262, 29263, 29264, 29267, 29268, 29269, 29270, 29271, 29272, 29273, 29274, 29275, 29276, 29277),
            // Nachtrun 27-11: the Superior garden's marble wall (fence 29265 + post 29266; its fence spaces differ from the formal garden's).
            "poh-superior-garden-2" to listOf(29265, 29266),
            // Nachtrun 27-11 (C6): the Achievement gallery's pieces (OSRS Wiki infobox ids): Ancient / Lunar altar 29147/29148, the three
            // adventure logs 29151-29153, the basic / fancy jewellery box 37492 / 37501 (the ornate one is 62926, batch poh-house), the boss
            // lair display 29157 and its six boss variants 29158-29163, mounted emblem / coins 29164/29165, cape hanger 29166, quest list 29226.
            // Nachtrun 27-11 (CONSTRUCTION-99 C7): Mahogany Homes - every variant of the OSRS contract multilocs (varbits 10554-10561) in
            // the 9 Falador/Varrock/East Ardougne homes (con99\mh_spots.tsv, OSRS cache 2686). Imported as plain locs: the client is
            // shown a variant per player (LocAddChange + LOC_ALIAS_ATTR, as CoX 'Reload') because 667 multiloc variants are u16.
            "mahogany-homes" to listOf(373, 594, 683, 689, 1013, 2396, 2493, 3028, 4505, 7169, 7175, 7176, 7182, 7194, 7196, 7197, 7327, 7401, 7406, 7419, 7420, 7431, 7434, 7442, 23966, 24025, 24081, 39891, 39892, 39893, 39894, 39895, 39896, 39897, 39898, 39899, 39900, 39901, 39902, 39903, 39904, 39905, 39906, 39907, 39908, 39909, 39910, 39911, 39912, 39913, 39914, 39915, 39916, 39917, 39918, 39919, 39920, 39921, 39922, 39923, 39924, 39925, 39926, 39927, 39928, 39929, 39930, 39931, 39932, 39933, 39934, 39935, 39936, 39937, 39938, 39939, 39940, 39941, 39942, 39943, 39944, 39945, 39946, 39947, 39948, 39949, 39950, 39951, 39952, 39953, 39954, 39955, 39956, 39957, 39958, 39959, 39960, 39961, 39962, 39963, 39964, 39965, 39966, 39967, 39968, 39969, 39970, 39971, 39972, 39973, 39974, 39975, 39976, 39977, 39978, 40023, 40069, 40070, 40071, 40073, 40074, 40075, 40076, 40077, 40078, 40079, 40080, 40081, 40082, 40100, 40101, 40102, 40103, 40104, 40105, 40106, 40107, 40108, 40109, 40110, 40111, 40112, 40113, 40114, 40115, 40116, 40117, 40118, 40119, 40120, 40121, 40122, 40123, 40124, 40125, 40126, 40127, 40128, 40129, 40130, 40131, 40132, 40133, 40134, 40135, 40136, 40137, 40138, 40139, 40140, 40141, 40142, 40143, 40144, 40145, 40146, 40147, 40148, 40149, 40150, 40151, 40152, 40153, 40154, 40155, 40179, 40180, 40181, 40182, 40183, 40184, 40185, 40186, 40187, 40188, 40189, 40190, 40191, 40192, 40193, 40194, 40195, 40196, 40197, 40198, 40199, 40200, 40201, 40202, 40203, 40204, 40205, 40206, 40207, 40208, 40209, 40210, 40211, 40212, 40213, 40282),
            "poh-gallery" to listOf(29147, 29148, 29151, 29152, 29153, 37492, 37501, 29157, 29158, 29159, 29160, 29161, 29162, 29163, 29164, 29165, 29166, 29226),
            // Owner 2026-10-10 (POH: only teleports and PvP/PvM functions, OSRS pieces): Altar of the Occult - variants 31858
            // standard / 31859 ancient / 31860 lunar and their multiloc 29150 (variants first, the multiloc points at them) -
            // the crystalline Portal Nexus 33410, the Ornate Jewellery Box 37520 and the Spiritual fairy tree 29229.
            "poh-house" to listOf(31858, 31859, 31860, 29150, 33410, 37520, 29229),
            // Owner 2026-10-10 night run (build mode): the Superior Garden's theme space - the 2x2 "Theme space" 29130 (Build) and
            // the seven ground-edging "Theme space" spaces 29123-29129 (OSRS 2499 region 7534 chunk 5,0) - and the Otherworldly
            // theme built on them: the five "Otherworldly garden" edgings 29248-29252 and the "Otherworldly theme" 29253 (Remove).
            // The house pieces that were still missing (owner 30-12 "spelers moeten alles kunnen bouwen"): the marble and gilded portal nexus,
            // the mounted Xeric's talisman, rune case 3, the mounted mythical cape, the menagerie's scratching posts and its pet list.
            "poh-build-3012" to listOf(33408, 33409, 13509, 26858, 26859, 26860, 26868),
            "poh-build-3012-mounted" to listOf(33419, 31986),
            // CAPE HANGER (31-12, gallery piece 71380 = OSRS 29166): what hangs on it, gameval poh_mounted_<cape>. Order = local ids, PohCapeHanger reads
            // them in this order: infernal, fire, max, its variants, quest, then agility .. woodcutting, each plain and trimmed.
            "poh-mounted-capes" to listOf(26713, 29169, 29170, 29171, 26714, 31979, 31980, 31981, 29175, 31982, 46226, 50706, 29178, 29179) + (29180..29225),
            "poh-theme" to listOf(29130, 29123, 29124, 29125, 29126, 29127, 29128, 29129, 29248, 29249, 29250, 29251, 29252, 29253),
            // N522 nachtrun deel 2: Artio's / Callisto's bear trap - RuneLite gameval ObjectID CALLISTO_TRAP_LOC 47146 (Near Reality
            // Callisto.addTrapsAtCoords spawns it; its idle 10000 / snap 9999 animations are skeletal and dropped).
            "artio" to listOf(47146),
            // N522 nachtrun deel 3: Larran's small chest 33343 (closed) / 34828 (open) and Larran's big chest 34829 / 34830 (OSRS Wiki
            // infobox ids; Unlock / Check on the closed ones).
            "larran" to listOf(33343, 34828, 34829, 34830),
            // DMM2 Deadman rug (wiki 'Deadman rug': objects 54114-54116, built in a rug space with the Armageddon rug; Claude 18-11).
            "dmm2-deadman-rug" to listOf(54114, 54115, 54116),
            // DMM2 Annihilation exit portal (wiki 'Annihilation exit portal blueprints': built in the garden centrepiece space with
            // 10 iron bars + the blueprints; RuneLite gameval POH_EXIT_PORTAL_WILDERNESS = 60789; Claude 18-11).
            "dmm2-exit-portal" to listOf(60789),
            // DONOR-2312-KOUREND-MONSTERS (owner 23-12): the shapes of the multilocs the Kourend dungeon imports left invisible (names of
            // cache 2686): barriers of the Lizardman Temple green / orange / red, the Strange passage of Forthos to the Catacombs, its
            // altar, grubby chest closed / open, lever, stone relief + passage, door of the temple, the Karuulm machines and Skotizo's exit.
            "kourend-barriers" to listOf(34432, 34433, 34434),
            // Restlijst 24-12 punt 8 (owner: 'Kourend-deuren ... toevoegen met de open/dicht-paren uit de OSRS-locs'): the Kourend/Kebos map
            // import brought in only the locs that stand on the map, so every shut door came without its open half and "Open" answered
            // nothing. These are the open halves (Joshua-F osrs-dumps loc.sym: <door> -> <door>_open; farming_shed_poordoor 15056 and its
            // twin hos_grape_odddoor 11763 -> fai_barbarian_poordooropen 11617, OpenRune doors.toml). Singles first, then the leaves of the
            // double doors (left, right). The local ids go into data/cfg/doors/single-doors.json and double-doors.json.
            "kourend-doors" to listOf(
                4248, 8696, 11772, 13002, 11617, 18490, 24368, 28481, 28482, 33557, 1547, 42117, 42119, 42121, 42123,
                42125, 42127, 1522, 1525, 11625, 11624, 33573, 33571, 28464, 28468, 28465, 28469, 28466, 28470, 28467, 28471,
            ),
            // OSRS-GEBIED-WERKING-2412: the empty halves of the redwoods of the Woodcutting Guild (29668 -> 29669, 29670 -> 29671).
            "kourend-redwood" to listOf(29669, 29671),
            // ... and the open halves of two field gates (farming_openfencegate_l / _r, wcguild_gatel_open / wcguild_gater_open); the third
            // gate opens into the rev-667 15515 / 15517. The local ids go into data/cfg/gates/gates.json.
            "kourend-gates" to listOf(1563, 1564, 28853, 28854),
            // ... and the Brimstone chest next to Konar (closed 34660, open 34661); the map only has its empty multiloc 34662 at 1309,3783.
            "konar" to listOf(34660, 34661),
            // Rooftop agility courses of Varrock, Seers' Village, Pollnivneach and Rellekka: obstacles, ropes, planks, railings and the invisible
            // blocking walls (14842); OsrsRooftopMapTool places them on our own city squares.
            "rooftops" to listOf(85, 269, 11395, 11396, 11397, 11402, 14412, 14413, 14414) + (14832..14836) + listOf(14841, 14842) + (14926..14947) + 14987 +
                (14989..14994) + listOf(39522, 39626, 39627, 39628, 39632),
            // Champions' Challenge: the Chest of Champions, closed and open (OSRS Wiki); champions_challenge.plugin.kts places it.
            "champions" to listOf(22456, 31944),
            "kourend-objects" to listOf(34432, 34433, 34434, 34860, 34837, 34838, 34839, 34845, 34852, 34853, 41869, 33495, 33501, 28925),
            // N462 ToA: every TOA_ / WARDENS / AKKHA / KEPHRI loc of RuneLite gameval ObjectID that the 'toa-map' region import did not
            // bring (not placed on the map - the raid places/swaps them: open/closed path doors, Wardens door open 46168, vault chests and
            // sarcophagi, Het mirrors/barriers/statues, Scabaras tiles/buttons, Kephri dung, Zebak water, Wardens platforms/warning tiles,
            // lobby NOOP/OP variants). Leagues/Trailblazer-reloaded/voucher/loot-tracker dummies left out. 382 ids (2026-11-06).
            "toa-locs" to
                listOf(
                    41696, 44008, 44009, 44010, 44417, 44418, 44419, 44449, 44450, 44470, 44471, 44472, 44473, 44786,
                    44787, 44788, 44789, 44790, 44791, 44792, 44793, 44825, 44826, 44934, 44935, 44938, 44939, 44996,
                    44997, 44998, 45001, 45011, 45012, 45015, 45016, 45019, 45021, 45025, 45026, 45034, 45035, 45036,
                    45037, 45042, 45044, 45045, 45048, 45049, 45050, 45051, 45052, 45053, 45054, 45056, 45057, 45058,
                    45059, 45060, 45061, 45062, 45063, 45064, 45065, 45066, 45067, 45068, 45069, 45070, 45071, 45072,
                    45073, 45074, 45075, 45076, 45077, 45078, 45079, 45080, 45081, 45082, 45083, 45084, 45086, 45088,
                    45089, 45093, 45094, 45102, 45103, 45104, 45105, 45106, 45110, 45111, 45119, 45130, 45132, 45134,
                    45136, 45137, 45138, 45145, 45146, 45161, 45162, 45163, 45168, 45169, 45186, 45188, 45189, 45194,
                    45195, 45196, 45197, 45198, 45199, 45200, 45201, 45202, 45203, 45204, 45269, 45272, 45279, 45283,
                    45289, 45290, 45312, 45313, 45336, 45338, 45339, 45340, 45341, 45342, 45344, 45345, 45346, 45347,
                    45348, 45349, 45350, 45351, 45352, 45353, 45354, 45355, 45356, 45357, 45358, 45359, 45360, 45361,
                    45362, 45363, 45364, 45365, 45366, 45367, 45368, 45369, 45370, 45371, 45372, 45373, 45374, 45384,
                    45385, 45386, 45387, 45388, 45389, 45390, 45391, 45392, 45393, 45394, 45395, 45399, 45403, 45414,
                    45421, 45426, 45429, 45430, 45434, 45436, 45442, 45443, 45444, 45455, 45456, 45457, 45458, 45459,
                    45460, 45461, 45462, 45463, 45464, 45465, 45466, 45467, 45469, 45470, 45471, 45472, 45473, 45474,
                    45475, 45476, 45477, 45478, 45479, 45480, 45481, 45482, 45483, 45484, 45485, 45486, 45487, 45488,
                    45489, 45490, 45491, 45493, 45495, 45503, 45504, 45507, 45508, 45515, 45521, 45531, 45544, 45570,
                    45571, 45572, 45573, 45574, 45575, 45576, 45577, 45578, 45580, 45581, 45602, 45604, 45606, 45607,
                    45608, 45609, 45610, 45611, 45612, 45613, 45614, 45615, 45616, 45617, 45618, 45619, 45620, 45621,
                    45622, 45623, 45624, 45625, 45626, 45637, 45638, 45729, 45733, 45739, 45740, 45741, 45742, 45743,
                    45744, 45745, 45746, 45748, 45749, 45750, 45751, 45753, 45755, 45777, 45779, 45783, 45784, 45856,
                    45868, 45869, 45870, 45871, 45981, 45982, 46016, 46017, 46038, 46060, 46061, 46062, 46063, 46064,
                    46065, 46066, 46067, 46069, 46072, 46074, 46075, 46076, 46079, 46081, 46082, 46083, 46084, 46085,
                    46086, 46088, 46090, 46093, 46096, 46097, 46098, 46099, 46101, 46102, 46137, 46156, 46157, 46159,
                    46160, 46162, 46163, 46165, 46166, 46168, 46173, 46174, 46175, 46176, 46180, 46181, 46182, 46183,
                    46184, 46185, 46186, 46187, 46188, 46189, 46196, 46229, 46230, 46231, 46238, 46239, 49568, 49569,
                    49570, 49571, 49572, 49573, 49574, 49575, 49576, 49577, 49578, 49579, 49580, 49581, 49582, 49583,
                    // 62519-62521 removed 2026-11-07: in neither cache 2686 nor RuneLite gameval ObjectID (not real ToA locs).
                    58525,
                ),
        )

    /**
     * Multilocs whose variant table is kept, by OSRS loc: the rev-667 varbit that replaces the OSRS one. 29150 Altar of the
     * Occult switches on OSRS varbit 4070 (the spellbook, 0 standard / 1 ancient / 2 lunar / 3 arceuus); the 667 client's own
     * spellbook varbit 357 has the same 0-2 values (api/Spellbook.kt). A variant the batch does not import (31861, Arceuus -
     * a spellbook this revision does not have) falls back to the table's default.
     */
    private val MULTILOC_VARBITS: Map<Int, Int> = mapOf(29150 to 357)

    /**
     * Multilocs kept on a whole 667 VARP (no fitting varbit): CoX first-room steps RAIDS_EXIT_STEPS_MULTI 49999 -> 29778 steps / 50000
     * Reload (the leader before the start, tsps). Varp 2386: defined in the 667 cache, used by no clientscript (CS2 scan 16-11), the
     * client source nor the server (dossier COX.txt 16:3x) - the server sets it to 1 for the raid's leader (CoxRaids).
     */
    private val MULTILOC_VARPS: Map<Int, Int> = mapOf(49999 to 2386)

    /**
     * Variants that take the footprint and the idle animation of the multiloc they belong to: OSRS draws a variant with the frame of its
     * multiloc, and here the variant itself is what stands on the map. The barriers of the Lizardman Temple (2x1, sequence 7503).
     */
    private val FRAME_FROM: Map<Int, Int> = mapOf(34432 to 34642, 34433 to 34642, 34434 to 34642)

    /**
     * Construction build-mode options a batch drops: the house is furnished, never built, so "Remove"/"Upgrade" would be
     * dead menu entries (the same clean-up [PohObjectOptionTool] does for the rev-667 POH locs).
     */
    private val STRIPPED_OPTIONS: Map<String, Set<String>> =
        mapOf("poh-pool" to setOf("Remove", "Upgrade"), "poh-house" to setOf("Remove", "Upgrade", "Arceuus", "Configuration"),
            // The mounted cape's Teleport goes to the Myths' Guild, which this world does not have; the mounted talisman always opens
            // its menu, so it has no left-click destination to configure.
            "poh-build-3012-mounted" to setOf("Teleport", "Configuration"))

    /** The mounted farming capes: their teleport goes to the Farming Guild, which this world does not have. */
    private val NO_TELEPORT = setOf(29192, 29193)

    /** The raid's id table (data/cfg/cox/ids.tsv, 'loc<TAB>osrs<TAB>local<TAB>...') for a 'cox-' batch; empty otherwise. */
    internal fun raidIds(batch: String): Map<String, Int> {
        if (!batch.startsWith("cox-")) return emptyMap()
        val file = File(gg.rsmod.game.RspsPaths.data("cfg/cox/ids.tsv"))
        if (!file.isFile) return emptyMap()
        return file.readLines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 3) null else p[2].toIntOrNull()?.let { "${p[0]}:${p[1]}" to it }
        }.toMap()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val batch = BATCHES[args.getOrNull(0)] ?: error("Usage: <${BATCHES.keys.joinToString("|")}> [--apply]")
        val stripped = STRIPPED_OPTIONS[args[0]].orEmpty()
        val apply = "--apply" in args
        val assetMap = File(OsrsItemImportTool.ASSET_MAP)
        val mutations = ArrayList<CacheMutation>()
        val dropped = ArrayList<String>()
        val records = ArrayList<String>()
        // The barriers move with a sequence that came in with the CoX map, so only the raid's id table knows it.
        val importedSeqs =
            OsrsFxImportTool.existingFx(assetMap) + (if (args[0] == "kourend-barriers") raidIds("cox-").filterKeys { it == "seq:7503" } else emptyMap())
        requireMarkerSequence(args[0], importedSeqs)

        ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { modern ->
            val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
            try {
                val modernLocs = modern.files(ModernCacheReader.INDEX_CONFIG, 6)
                val localTypes = Rev667RegionProbeTool.locTypes(library)
                var nextLocId = (localTypes.keys.maxOrNull() ?: -1) + 1
                val census = ModelNamespaceCensusTool.census(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE, assetMap)
                // N462 (toa-locs 2026-11-06): the ToA boss import used up the holes below the ceiling; after the holes the census's safe range
                // above every physical, referenced and mapped model id (ModelNamespaceCensusTool.safeFreeRange) is just as proven free.
                val free = (census.provenFreeHoles.asSequence() + census.safeFreeRange.asSequence()).iterator()
                val modelIdMap = LinkedHashMap<Int, Int>()
                val locIdMap = LinkedHashMap<Int, Int>()

                batch.forEach { osrsId ->
                    val src = ModernObjectDef.decode(osrsId, modernLocs[osrsId] ?: error("OSRS loc $osrsId missing"))
                    FRAME_FROM[osrsId]?.let { parent ->
                        val frame = ModernObjectDef.decode(parent, modernLocs.getValue(parent))
                        src.sizeX = frame.sizeX
                        src.sizeY = frame.sizeY
                        src.animationId = frame.animationId
                    }
                    val anim = src.animationId
                    val keepAnim = anim >= 0 && importedSeqs.containsKey("seq:$anim")
                    if (anim >= 0 && !keepAnim) dropped += "loc $osrsId: animation $anim (not an imported classic sequence)"
                    if (!keepAnim) src.animationId = -1
                    src.options.indices.filter { src.options[it] in stripped || osrsId in NO_TELEPORT && src.options[it] == "Teleport" }.forEach { src.options[it] = null }
                    val def = src
                    def.models.forEach { modernId ->
                        if (modelIdMap.containsKey(modernId)) return@forEach
                        // A model an earlier run of this tool already imported stays where it is (asset map `osrs_loc_model`).
                        importedSeqs["osrs_loc_model:$modernId"]?.let { modelIdMap[modernId] = it; return@forEach }
                        check(free.hasNext()) { "Out of proven-free model ids." }
                        val localId = free.next()
                        val raw = ModernModelDecoder.decode(modern.file(FeroxImportTool.MODEL_INDEX, modernId, 0) ?: error("model $modernId missing"), flattenTextures = args[0] == "poh-build-3012")
                        val decoded =
                            if ((raw.faceTexture?.count { it.toInt() != -1 } ?: 0) == 0 && raw.texSpaceCount == 0) {
                                raw
                            } else {
                                dropped += "model $modernId: textured faces flattened to the textures' average colour"
                                stripTextures(raw) { tex ->
                                    val t = modern.file(9, 0, tex) ?: error("texture $tex missing")
                                    osrsTextureAverageHsl(t)
                                }
                            }
                        if (decoded.droppedAnimayaSkinning) dropped += "model $modernId: animaya skinning (no rev-667 equivalent)"
                        val converted = Rev667ModelEncoder.encode(decoded)
                        val back = Rev667ModelDecoder.decode(converted)
                        check(back.vertexCount == decoded.vertexCount && back.faceCount == decoded.faceCount) { "model $modernId lost geometry" }
                        modelIdMap[modernId] = localId
                        mutations += CacheMutation(FeroxImportTool.MODEL_INDEX, localId, 0, converted, "osrs loc model $modernId -> $localId")
                        records += "model|$modernId|$localId"
                    }
                    // A re-import rewrites the loc id the asset map already records, pinned to the bytes it replaces, so
                    // fixing a batch never leaves the first import behind as an orphan loc.
                    // 16-11: locs that came in with a REGION import (CoX map: 29778 -> 66678, 49999 -> 66835) are only in the raid's id
                    // table, not in the asset map - re-use them too, or the batch makes a second copy and the map keeps the old one.
                    val previous = importedSeqs["osrs_loc_loc:$osrsId"] ?: raidIds(args[0])["loc:$osrsId"]
                    val localId = previous ?: nextLocId++
                    locIdMap[osrsId] = localId
                    val multilocVarp = osrsId in MULTILOC_VARPS
                    val multiloc =
                        (MULTILOC_VARBITS[osrsId] ?: MULTILOC_VARPS[osrsId])?.let { varbit ->
                            val table = def.transforms ?: error("loc $osrsId has no transform table")
                            val default = table.last().let { if (it == -1) -1 else locIdMap[it] ?: error("loc $osrsId: default variant $it not in this batch") }
                            varbit to IntArray(table.size) { i -> if (i == table.size - 1 || table[i] == -1) default else locIdMap[table[i]] ?: default }
                        }
                    // 16-11 (CoX Reload, rolled back): the rev-667 loc type stores every transform as an UNSIGNED SHORT (65535 = none) and
                    // the client reads it so - a variant id >= 65535 silently wraps (66678 -> 1142). Refuse instead of writing a wrong loc.
                    multiloc?.let { (_, dest) ->
                        check(dest.all { it == -1 || it < 65535 }) { "loc $osrsId: multiloc variants ${dest.toList()} - ids >= 65535 do not fit the 667 loc type (u16)" }
                    }
                    multiloc?.let { (varbit, dest) -> println("PLAN multiloc $osrsId ${if (multilocVarp) "varp" else "varbit"} ${def.varbitId}->$varbit transforms=${def.transforms?.toList()}->${dest.toList()}") }
                    // The loc's idle animation points at the local id OsrsFxImportTool gave the OSRS sequence.
                    val bytes = Rev667LocType.encodeFromModern(def, { modelIdMap.getValue(it) }, dropped, multiloc, multilocVarp) { importedSeqs["seq:$it"] }
                    check(Rev667LocType.decode(localId, bytes).allModels == def.models.map { modelIdMap.getValue(it) }) { "loc $osrsId model mismatch" }
                    val current = if (previous == null) null else library.data(FeroxImportTool.LOC_INDEX, localId ushr 8, localId and 0xFF)
                    mutations +=
                        CacheMutation(
                            FeroxImportTool.LOC_INDEX,
                            localId ushr 8,
                            localId and 0xFF,
                            bytes,
                            "osrs loc $osrsId '${def.name}' -> $localId",
                            expectedCurrentSha1 = current?.let { CacheItemProbeTool.sha1(it) },
                        )
                    if (previous == null) records += "loc|$osrsId|$localId"
                    println(
                        "PLAN loc $osrsId '${def.name}' -> $localId models=${def.models}->${def.models.map { modelIdMap[it] }} size=${def.sizeX}x${def.sizeY} " +
                            "interact=${def.interactType} anim=${if (keepAnim) anim else -1} options=${def.options.toList()}",
                    )
                }
            } finally {
                library.close()
            }
        }
        dropped.distinct().forEach { println("DROPPED $it") }
        val tx = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        val blocking = tx.blockingErrors(preflight)
        println("PREFLIGHT transaction=${tx.id} mutations=${mutations.size} outcomes=${preflight.groupingBy { it.outcome }.eachCount()}")
        blocking.forEach { println("  BLOCKING: $it") }
        if (!apply) {
            println("DRY_RUN records=${records.size}")
            return
        }
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        val verify = tx.verify()
        if (verify.isNotEmpty()) {
            verify.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${tx.rollback()}")
            return
        }
        println("APPLIED transaction=${tx.id} writes=${result.applied} skipped=${result.skipped}")
        val block = StringBuilder()
        records.forEach { r ->
            val (kind, upstream, local) = r.split('|')
            block.append("  - fx_kind: osrs_loc_$kind\n    upstream_fx_id: $upstream\n    local_fx_id: $local\n    status: IMPORTED_BY_OSRS_LOC_TOOL\n    transaction: ${tx.id}\n")
        }
        val text = assetMap.readText()
        assetMap.writeText(if (text.endsWith("\n")) text + block else "$text\n$block")
        println("ASSET_MAP appended ${records.size} loc import entries")
    }
}
