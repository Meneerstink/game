package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * OSRS npc type import into both rev-667 caches (RCV-012 decision 3: Ferox Enclave npcs).
 *
 * One OSRS npc brings its body and chathead models (index 7, converted like item models by [OsrsModelConversion]), a 667 BASType
 * (config group 32) holding its movement sequences, and a 667 NPCType (index 18, group = id ushr 7). OSRS fields map onto 667 opcodes
 * only where the meaning is proven:
 *
 * - NPCType 1/2/12/30-34/40/60/93/95/97/98/99/100/103/107 carry the same values in both clients (RuneLite `NpcLoader`,
 *   2011scape-client `NPCType.decode`); 101 contrast is the same byte in both ([OsrsItemImportTool.rev667Contrast]);
 *   100 ambient is converted from OSRS additive to 667 multiplicative lighting ([OsrsItemImportTool.rev667Ambient]).
 * - Movement: OSRS keeps stand/walk/turn sequences on the npc, 667 on a BASType. The mapping is proven by the Man pair: 667 npc 1
 *   uses BAS 4 = ready 808, walk 819, opcode 40 = 820, 41 = 821, 42 = 822; OSRS Man 3106 = stand 808, walk 819, walk180 820,
 *   walkLeft 821, walkRight 822. So walk180 -> 40, walkLeft -> 41 (walkFollowTurnCcw), walkRight -> 42; the run (7/8/9) and crawl
 *   (3/4/5) triples follow the same 180/left/right order in both clients.
 * - Sequence ids 808/819/820/821/822 are used by the 667 Man BAS for exactly the roles OSRS gives them, so those ids are reused; every
 *   other sequence is imported with its framesets, bases and synth sounds through the [OsrsFxImportTool] conversion (shared asset-map
 *   keys, so a sequence is never imported twice).
 * - Dropped (reported): OSRS stats, category, head icons, params, varbit transforms, follower flags, height/footprint, sub-ops and
 *   retextures (textures are flattened into model colours).
 *
 * Usage: `<batch> [--apply]` - without `--apply` only plan + preflight run.
 */
object OsrsNpcImportTool {
    val TARGETS = OsrsItemImportTool.TARGETS
    const val INDEX_NPC = 18
    const val INDEX_CONFIG = 2
    const val GROUP_BAS = 32
    const val MODEL_ID_LIMIT = ModelArchive.MAX_MODEL_ID

    /** Sequence ids proven to mean the same movement role in both caches (667 BAS 4 vs OSRS Man 3106). */
    val SHARED_MOVEMENT_SEQS = setOf(808, 819, 820, 821, 822)

    /**
     * Npcs whose OSRS definition has no movement sequences take them from an OSRS npc with the same body models (OsrsNpcProbeTool
     * "samebody", 2026-09-24). Deadman guards: the gnome guards 6574/11199 = Gnome guard 6082 (2331/12042), the desert guards
     * 6699/11206 = Sophanem Guard 3881 (813/1205-1208), 6702/11209 = Honour guard 2981 (813 ready stance). Every other Deadman guard's
     * same-body OSRS guard uses 808/819/820/821/822 - the humanoid default they already have.
     */
    val RIG_DONORS: Map<Int, Int> = mapOf(6574 to 6082, 11199 to 6082, 6699 to 3881, 11206 to 3881, 6702 to 2981, 11209 to 2981)

    /**
     * Npcs that must NOT reuse [SHARED_MOVEMENT_SEQS]: their combat sequences animate the imported OSRS human skeleton, so their
     * stand/walk must be the OSRS sequences too (else the server's skeleton check swaps their attacks for rev-667 ones).
     * 13660 Jaguar warrior (owner 2026-09-19 "fix everything"): NPC_JAGUAR_RANGER_CLAWS_ATTACK / HUMAN_UNARMED_DEF / HUMAN_DEATH.
     */
    val OWN_OSRS_MOVEMENT_NPCS = setOf(13660)

    /**
     * Lazy (T17): the "pets" batch reads [OsrsPetRoster.SOURCE]; no class initialiser may open a file - plugin code touches these
     * tool objects as layout holders on every host (the VPS crashed at logout when this was eager).
     */
    val BATCHES: Map<String, List<Int>> by lazy {
        mapOf(
            // DMM2 cache 2686: six classic actors, preserving bundle-npc-classic allocation order.
            // Lil Wisp 15571 is skeletal (animaya), exclusively in OsrsPetImportTool dmm2-wisp.
            "dmm2-npcs" to listOf(6516, 6485, 8391, 8390, 15569, 15570),
            // N415: regular MA1/MA2 actors, deliberately separate from the Deadman breach definitions below.
            // RuneLite gameval KOLHUMAN/KOLOGRE/KOLSPIDER/KOLETHEREAL/KOLDEMON; MA2_BOSS_* and MA2_GUTHIX_HEALER.
            // This batch only plans imports unless Claude explicitly runs --apply through CacheTransaction.
            // Grace in the Rogues' Den, who sells the graceful outfit for marks of grace (rooftop agility).
            "grace" to listOf(5919),
            // KOUREND-RESTEN-2512: Veos on the docks of Port Sarim (8630) and Port Piscarilius (10727), the gas of the sulphur mine (7070).
            "kourend-veos" to listOf(8630, 10727, 7070),
            // Tempoross (gameval NpcID TEMPOROSS_*): the fire, fishing spots and spirit pools, the boss's four forms, ammunition crates, storm
            // clouds, the crew and the people of the Ruins of Unkah.
            "tempoross" to listOf(8643, 10563, 10565) + (10568..10581) + (10583..10588) + listOf(10593, 10595, 10596, 10597) + (10599..10602) + (10604..10618),
            "mage-arena" to listOf(1605, 1606, 1607, 1608, 1609, 5977, 7513, 7514, 7515, 7858, 7859, 7860),
            // OSRS Wiki "Ferox Enclave" personalities, ids from each npc's infobox.
            "ferox" to
                listOf(
                    10377, 10378, 10379, 10380, 10381, 10382, 10383, 10384, 10385, 10386, 10387, 10388, 10389, 10390, 10392,
                    10370, 6590, 7456, 8721, 7316, 7317, 10371, 10372, 10373,
                ),
            // Owner answer Q10: The Mimic encounter (RuneLite gameval NpcID TRAIL_MIMIC_NONCOMBAT 7979, TRAIL_MIMIC_COMBAT 8633,
            // TRAIL_MIMIC_SPAWN_MELEE / RANGER / MAGE 8635-8637) and Watson (TRAIL_WATSON_PRE_TALK 7303, OSRS Wiki infobox 7303,7304).
            "mimic" to listOf(7979, 8633, 8635, 8636, 8637, 7303),
            // PROJECT48 Q41 Secrets of the North (owner 21-11: "JA, NPC's importeren"; OSRS Wiki infobox ids): Evelot 12047 (the
            // attackable one, level 148), Assassin 12062 (level 262), Big Fish 12053 (Hazeel at Weiss). The Carnillean guard is the
            // rev-667 npc 887 already at the mansion door. The Strange Creature 12073 is skeletal: OsrsPetImportTool skeletal-npc sotn.
            "sotn" to listOf(12047, 12062, 12053),
            // PROJECT48 X1-X6 (owner choice a 22-11: the OSRS story and npcs, nearest existing place; RuneLite gameval NpcID):
            // The Fremennik Exiles: VIKINGEXILE_YOUNGLING 9282, VIKINGEXILE_BASILISK_SUPERIOR 9287 (Monstrous Basilisk), TYPHOR 9296,
            // JORMUNGAND 9291; A Taste of Hope: MYQ4_ABOMINATION 8262; A Night at the Theatre: TOB_STRANGER_1OP 10875 (Mysterious
            // Stranger), ARAXYTE_NORMAL 11175, TOBQUEST_HESPORI 11192; Making Friends with My Arm: MY2ARM_MOTHER_BATTLE_MELEE 8428,
            // MY2ARM_DONTKNOWWHAT_BATTLE 8439. Basilisk, Vyrewatch, Ranis, Garth, the Barrows brothers, Bouncer and Khazard exist in 667.
            "p48x" to listOf(9282, 9287, 9296, 9291, 8262, 10875, 11175, 11192, 8428, 8439, 8244, 8207),
            // PROJECT48 O03 Fairy Tale I/II + Roving Elves (OSRS Wiki infobox ids; none of them is in the 667 cache): Fairy Nuff 1841
            // (Zanaris version), Fairy Queen 1842 (hideout version: same model, but 1161 has no movement sequences), Fairy Very Wise 1847,
            // Moss Guardian 891 (Glarial's Tomb, level 84).
            "p48-fairy" to listOf(1841, 1842, 1847, 891),
            // CLUE: individually pinned Wiki NPCs, verified against cache 2686
            // by ClueStepAssetProbe (docs/CLUE/cache/step-assets.json). Existing
            // Uri, hard agents and god wizards are reused, never duplicated.
            "clue-steps" to listOf(306, 6586, 7306, 7312, 6587, 6588, 7307, 7308, 7309, 7310),
            // Owner 2026-09-17 ("gebruik exact de deadmanmode guard van osrs"): OSRS Wiki "Guard (Deadman Mode)" Varrock
            // variants 6582 (slash) and 11203 (ranged), and "Wizguard" 14792. Combat stats/anims are server-side (city_guards.plugin.kts).
            // Owner 2026-09-19 (100 % OSRS): every per-city melee/ranged variant from the same infobox (ids 6574-6583, 6698-6702,
            // 11199-11209), imported with their OSRS names and "Attack" op. Re-running restores 6582/11203/14792 to the OSRS definition.
            "deadman-guard" to
                listOf(
                    6582, 11203, 14792,
                    6574, 11199, 6575, 6576, 6579, 11200, 6580, 11201, 6581, 11202, 6583, 11204,
                    6698, 11205, 6699, 11206, 6700, 11207, 6701, 11208, 6702, 11209,
                ),
            // DMM-ZEAH-WACHTERS-1712 / DMM-KOUREND-BEWAKERS: the Kourend Castle pair of the same infobox, RuneLite gameval NpcID
            // DEADMAN_GUARD_ZEAH_VIS 3361 (melee) and DEADMAN_GUARD_ZEAH_RANGE_VIS 11210 (same _VIS kind as Lumbridge 6583/11204).
            "deadman-guard-zeah" to listOf(3361, 11210),
            // Owner 2026-09-19 ("import the exact osrs deadman breaches ... fully workable"): every OSRS Wiki breach monster with a
            // "Permanent" infobox version (ids from each infobox = RuneLite gameval NpcID DEADMAN_BREACH_*), plus the six Zemouregal
            // Summons (NpcID DEADMAN_BREACH_*_MINION 15558-15563). Not imported: Kree'arra 12443 (no Permanent version) and the seven
            // monsters whose every sequence is skeletal/animaya (13656 Vardorvis, 15548 Scurrius, 15549 Phantom Muspah, 15551/15552
            // Wardens, 15554 Sol Heredit, 15555 Yama - probe 2026-09-19: "skeletal (animaya) sequence cannot be represented in 667").
            "deadman-breach" to
                listOf(
                    12439, 12440, 12441, 12442, 12444, 12445, 12446, 12447, 12448, 12449, 12450, 12451, 12452, 12453, 12454, 12455, 12456,
                    12457, 12458, 12459, 13657, 13658, 13659, 13660, 13661, 13662, 13663, 13664, 15237, 15547, 15550, 15553, 15556,
                    15558, 15559, 15560, 15561, 15562, 15563,
                ),
            // Owner 2026-09-23 ("exact stats as deadmanmode anihilation"): OSRS Wiki "TzTok-Jad-Rek" 15557, summoned by the breach
            // TzTok-Jad in Deadman: Annihilation - TzTok-Jad's model and sequences at 70 % scale (probe 2026-09-23).
            "deadman-jad-rek" to listOf(15557),
            // Death's Domain (2026-09-26): RuneLite gameval NpcID DEATH_OFFICE_DEATH 9855 (OSRS Wiki "Death (NPC)" infobox 9855),
            // GRAVESTONE_DEFAULT 9856 and GRAVESTONE_ANGEL 9857 (OSRS Wiki "Grave" basic / angel).
            "deaths-office" to listOf(9855, 9856, 9857),
            // Owner 2026-09-30 ("import all osrs pets ... just like summoning"): the follower npc of every pet variant whose movement
            // uses classic frames (OsrsPetRoster; the skeletal ones: OsrsPetImportTool skeletal).
            "pets" to OsrsPetRoster.load().filterNot { it.skeletal }.map { it.osrsFollower }.distinct(),
            // Owner 2026-10-10 (POH: the OSRS combat dummy): OSRS Wiki "Ornate undead combat dummy" 10507 and the variants its
            // Swap option changes to - Ornate combat dummy 8598, wilderness 10508, kalphite 10509, kurask 10510, vampyre 10511,
            // dragon 10512 (npc ids from the wiki's variant table).
            "poh-dummy" to listOf(10507, 8598, 10508, 10509, 10510, 10511, 10512),
            // SPELER-20261229-21 (30-12): the two dummies below the ornate one, built in a combat room (OSRS Wiki infobox ids).
            "poh-dummy-2" to listOf(2668, 7413),
            // Nachtrun 27-11 (CONSTRUCTION-99 C7): Mahogany Homes - Amy (Falador), Marlo (Varrock), Ellie (East Ardougne) and the 9
            // homeowners Larry, Norman, Tau, Jess, Noella, Ross, Bob, Jeff, Sarah (OSRS Wiki infobox ids). Hosidius (Angelo, Barbara,
            // Leela, Mariah) is Kourend = parked.
            // DIARIES-OSRS D3: the taskmasters (OSRS Wiki infobox ids) - Lesser Fanatic 5514, the 'Wedge' 5517, Elder gnome child 5518.
            "diaries" to listOf(5514, 5517, 5518),
            // DIARIES-OSRS D5 (27-11): Toby, the Varrock taskmaster (OSRS Wiki infobox id 5525, Varrock 3225,3415).
            "diaries-2" to listOf(5525),
            // DIARIES-OSRS D5 (27-11): Two-pints, the Ardougne taskmaster (OSRS Wiki infobox id 5519, Flying Horse Inn 2574,3323).
            "diaries-3" to listOf(5519),
            // DIARIES-OSRS D5 (27-11): Sir Rebral, the Falador taskmaster (OSRS Wiki infobox id 5524, 2978,3347).
            "diaries-4" to listOf(5524),
            // DIARIES-OSRS D5 (27-11): Hatius Cosaintus, the Lumbridge & Draynor taskmaster (OSRS Wiki infobox id 5523 historic).
            "diaries-5" to listOf(5523),
            // DIARIES-OSRS D5 (27-11): Thorodin, the Fremennik taskmaster (OSRS Wiki infobox id 5526).
            "diaries-6" to listOf(5526),
            // DIARIES-OSRS D5 (27-11): Le-sabrè (Morytania, west of Canifis 3465,3478) and Jarr (Desert, Shantay Pass 3302,3122) - OSRS Wiki ids.
            "diaries-7" to listOf(5521, 5520),
            "mahogany-homes" to listOf(6439, 10408, 10410, 7417, 10409, 10411, 1614, 10418, 3266, 10417, 10421, 10419, 10420, 10414, 10415, 10416),
            // N522 bundle 1 (owner 2026-11-01 "alle osrs wilderness bosses"): OSRS Wiki infobox ids Chaos Fanatic 6619 and Crazy
            // archaeologist 6618 and the scenery "Miniature chaotic clouds" 6620 that wander round the fanatic (classic frames: OsrsNpcProbeTool).
            "wildy-bosses-1" to listOf(6619, 6618, 6620),
            // N522 bundle 2: OSRS Wiki infobox ids Scorpia 6615, Scorpia's offspring (monster) 6616, Scorpia's guardian 6617.
            "wildy-bosses-2" to listOf(6615, 6616, 6617),
            // N522 bundle 3b: the OSRS Revenant Caves revenants (OSRS Wiki infobox ids): imp 7881, goblin 7931, pyrefiend 7932,
            // hobgoblin 7933, cyclops 7934, hellhound 7935, demon 7936, ork 7937, dark beast 7938, knight 7939, dragon 7940.
            "rev-caves" to listOf(7881, 7931, 7932, 7933, 7934, 7935, 7936, 7937, 7938, 7939, 7940),
            // N522 bundle 3c: the Revenant maledictus (OSRS Wiki infobox id 11246, classic frames: OsrsNpcProbeTool).
            "rev-maledictus" to listOf(11246),
            // N522 bundle 4a: Venenatis 6610, her spiderling 12000 (RuneLite gameval NpcID VENENATIS_SPIDERLING) and the Escape Caves'
            // grizzly bear 11989 / poison spider 11990 (OSRS Wiki infobox ids).
            "venenatis" to listOf(6610, 12000, 11989, 11990),
            // N522 bundle 4b: Spindel 11998 (RuneLite gameval NpcID VENENATIS_SINGLES) and her spiderling 12001 (SPINDEL_SPIDERLING).
            "spindel" to listOf(11998, 12001),
            // N522 bundle 5 (owner 2026-11-01 20:2x: the OLD pre-2023 Callisto and Vet'ion): run with RSPS_OSRS_SOURCE_CACHE =
            // import-source/openrs2-1151/cache (build 209) - Callisto 6609, Vet'ion 6611, Vet'ion Reborn 6612, Skeleton Hellhound 6613,
            // Greater Skeleton Hellhound 6614 (classic models there; the 2023 rework made them skeletal).
            "wildy-old" to listOf(6609, 6611, 6612, 6613, 6614),
            // N541: Krystilia, the Wilderness Slayer master in the Edgeville jail (OSRS Wiki infobox id 7663; Talk-to / Assignment /
            // Trade / Rewards). 667 id 7663 is Fistandantilus, so she gets a new local id (Krystilia.npcId resolves her by name).
            "krystilia" to listOf(7663),
            // N522 nachtrun deel 1 (owner 2026-11-02 15:4x "Chaos Elemental VOLLEDIG OSRS"): the OSRS Chaos Elemental (OSRS Wiki infobox id
            // 2054, models 11216 + 57329; RuneLite gameval NpcID CHAOSELEMENTAL). The 667 npc 3200 is the later HD remodel (model 38137).
            "chaos-elemental" to listOf(2054),
            // N522 nachtrun deel 2: Calvar'ion's Skeleton Hellhound 12107 (level 115) and Greater Skeleton Hellhound 12108 (level 139)
            // (OSRS Wiki infobox ids; classic DOG_UPDATE_WOLF_READY 6580 / SKELETON_HELLHOUND_WALK 6577).
            "calvarion-hounds" to listOf(12107, 12108),
            // DONOR-2312-KOUREND-MONSTERS: Karuulm (wyrm dark/light, drake + death form, hydra, sulphur lizard, superiors, the three
            // hunters, Kaal guards), HYDRABOSS stages 8615..8622; Catacombs KOUREND_* 7241..7283, CATA_BOSS 7286 / altar 7288 / ankou 7296,
            // reanimated demon 7036; HOSDUN_SPIDER 8703, HOSDUN_DRUID 2145, SARACHNIS 8713..8715; ZEAH_LIZARD* 6766..6768, 6914..6919.
            "kourend-karuulm" to listOf(8609, 8610, 8611, 8612, 8613, 8614, 10398, 10399, 10400, 10401, 10402, 8602, 8603, 8604, 8605, 8606, 8607, 8608),
            "kourend-hydraboss" to (8615..8622).toList(),
            "kourend-catacombs" to (7241..7249).toList() + (7251..7283).toList() + listOf(7286, 7288, 7296, 7036),
            "kourend-forthos" to listOf(8703, 2145, 8713, 8714, 8715),
            "kourend-lizardmen" to listOf(6766, 6767, 6768, 7744, 7745, 8565, 6914, 6915, 6916, 6917, 6918, 6919),
            // LIJST 24-12 punt 1 (owner 24-12 'ik wil dat je alles van kourend en de geimporteerde osrs gebieden doet'): every named npc
            // above ground in Great Kourend, the Kebos Lowlands and the imported north of Varlamore that the 667 cache does not have with
            // the same look (soldiers, guards, citizens, shopkeepers, sandy rocks + Sand Crab 5935/7206, boars, lynxes, swamp frogs);
            // OpenRune map/npcs spawns, all classic frames (OsrsNpcProbeTool osrs, 24-12). Not in here: the lizardmen (kourend-lizardmen),
            // fishing spots, rock crabs and animals (rev-667 npcs, kourend-surface-spawns.json), the Strangled (Desert Treasure II) and
            // the nameless multinpc wrappers.
            "kourend-surface" to
                listOf(
                    305, 396, 397, 398, 399, 400, 518, 1401, 1402, 1403, 1404, 1405, 1406, 1407, 1408, 2057, 2058, 3097, 3101,
                    3103, 3114, 3207, 3208, 3211, 3901, 4116, 5453, 5455, 5456, 5730, 5731, 5894, 5935, 5936, 6769, 6775, 6776,
                    6814, 6823, 6826, 6828, 6830, 6832, 6834, 6836, 6838, 6840, 6842, 6844, 6846, 6848, 6850, 6852, 6854, 6856,
                    6858, 6865, 6866, 6867, 6868, 6869, 6870, 6871, 6872, 6873, 6874, 6875, 6876, 6877, 6881, 6882, 6883, 6884,
                    6885, 6886, 6887, 6888, 6889, 6890, 6891, 6892, 6893, 6894, 6895, 6920, 6921, 6922, 6926, 6927, 6928, 6929,
                    6930, 6931, 6932, 6933, 6934, 6935, 6936, 6937, 6938, 6943, 6944, 6945, 6947, 6948, 6949, 6950, 6951, 6952,
                    6953, 6954, 6955, 6956, 6957, 6962, 6963, 6964, 6965, 6966, 6967, 6968, 6973, 6974, 6975, 6976, 6977, 6978,
                    6979, 6980, 6981, 6982, 6983, 6984, 6985, 6986, 6987, 6988, 6989, 6990, 6991, 6992, 6993, 6994, 6995, 6996,
                    6997, 6998, 6999, 7000, 7001, 7002, 7003, 7004, 7005, 7006, 7007, 7008, 7009, 7010, 7011, 7012, 7013, 7014,
                    7040, 7041, 7042, 7043, 7044, 7045, 7046, 7047, 7048, 7049, 7050, 7051, 7052, 7053, 7054, 7055, 7056, 7061,
                    7062, 7063, 7064, 7065, 7066, 7067, 7068, 7069, 7071, 7072, 7073, 7075, 7076, 7088, 7089, 7090, 7091, 7092,
                    7093, 7094, 7201, 7202, 7203, 7204, 7206, 7207, 7227, 7228, 7229, 7230, 7231, 7235, 7236, 7237, 7238, 7240,
                    7305, 7321, 7371, 7374, 7376, 7377, 7378, 7379, 7381, 7415, 7471, 7472, 7474, 7475, 7476, 7478, 7480, 7482,
                    7483, 7484, 7521, 7522, 7523, 7524, 7595, 7601, 7614, 7619, 7900, 7901, 7902, 7905, 7907, 7923, 8180, 8181,
                    8189, 8496, 8500, 8507, 8508, 8509, 8510, 8511, 8515, 8521, 8530, 8531, 8533, 8534, 8535, 8536, 8537, 8538,
                    8542, 8543, 8548, 8549, 8550, 8551, 8552, 8553, 8554, 8555, 8556, 8557, 8558, 8559, 8560, 8561, 8566, 8567,
                    8568, 8569, 8570, 8571, 8572, 8573, 8574, 8575, 8576, 8577, 8578, 8581, 8582, 8588, 8595, 8599, 8600, 8601,
                    8623, 8629, 8697, 9195, 10422, 10423, 10424, 10500, 10505, 10725, 10728, 10896, 10984, 10985, 10986, 10987,
                    10988, 11037, 11040, 11041, 11042, 11043, 11044, 11045, 11046, 11047, 11048, 11049, 11050, 11051, 11052,
                    11053, 11054, 11055, 11056, 11057, 11058, 11059, 11060, 11061, 11062, 11063, 11064, 11065, 11066, 11067,
                    11068, 11069, 11070, 11071, 11072, 11073, 11074, 11075, 11076, 11077, 11078, 11079, 11080, 11081, 11082,
                    11083, 11084, 11085, 11086, 11087, 11088, 11089, 11092, 11093, 11094, 11095, 11096, 11097, 11098, 11100,
                    11101, 11102, 11103, 11104, 11105, 11106, 11107, 11109, 11110, 11111, 11940, 11941, 12255, 12702, 12703,
                    12704, 12705, 12706, 12707, 13003, 13793, 15368, 15369,
                ) +
                // LIJST 24-12 punt 3: The Warrens under Port Piscarilius (thug, Conrad King, Queen of Thieves, Lady Shauna, Sophia Hughes,
                // bartender, fish monger, shop keeper, thieves, pirates, citizens) and Forthos Dungeon (Shaeded Beast 8710, Eodan 8711).
                (7906..7922).toList() + listOf(8710, 8711),
            // HUNTER-GATEN 29-11 (nachtrun plan v2 blok 6): the Wilderness black chinchompa (RuneLite gameval HUNTING_CHINCHOMPA_BLACK
            // 2912; spawns OpenRune map/npcs/wilderness.toml, 12 tiles around 3146,3774).
            "hunter-black-chin" to listOf(2912),
            // N522 nachtrun deel 5 (owner 2026-11-04 22:2x 'Ja': import the OSRS Wilderness npcs without a 667 version; ids GPT-A
            // team/dossiers/N522-NPCS-ONDERZOEK.txt / RuneLite gameval NpcID): Dark warrior 6606, Scorpion 3024, King Scorpion 3027,
            // Zombie pirates 13489-13493, Rogue 526 / 6603, Lava dragon 6593, Ent 6594 + Ent trunk 9474, Mammoth 6604,
            // Elder Chaos druid 6607, Runite Golem 6600 + Runite rocks 6601.
            "wildy-npcs" to listOf(6606, 3024, 3027, 13489, 13490, 13491, 13492, 13493, 526, 6603, 6593, 6594, 9474, 6604, 6607, 6600, 6601),
            // N462 ToA (owner 2026-11-06 18:0x 'importeer de toa bosses'): every ToA npc with CLASSIC models/frames (GPT-A
            // N462-notities\toa\50-skeletal-consumenten.tsv; the skeletal ones: OsrsPetImportTool skeletal-npc toa-bosses). Osmumten 11689-11693
            // + Spirit 11691, Helpful Spirit 11694, Ghost 11695, Amascut 11696, obelisks 11698/11699, Palms of Resourcefulness 11700-11704,
            // crocodiles 11705/11740/11741, Het's Seal 11706/11707, Orb of Darkness 11708, eggs 11728/11729, jugs 11735/11736, boulders 11737/
            // 11782/11783, waves 11738/11739, blood clouds 11742/11743, helper npcs 11744/11745/11769/11773/11788/11805, Wardens obelisks
            // 11750-11752/12132, Energy Siphon 11772, rubble 11784-11787, Akkha orbs 11800-11804, Bank Camel 11806, Maisa 11807/11808.
            "toa-classic" to
                listOf(
                    11689, 11690, 11691, 11692, 11693, 11694, 11695, 11696, 11698, 11699, 11700, 11701, 11702, 11703, 11704, 11705, 11706,
                    11707, 11708, 11728, 11729, 11735, 11736, 11737, 11738, 11739, 11740, 11741, 11742, 11743, 11744, 11745, 11750, 11751,
                    11752, 11769, 11772, 11773, 11782, 11783, 11784, 11785, 11786, 11787, 11788, 11800, 11801, 11802, 11803, 11804, 11805,
                    11806, 11807, 11808, 12132,
                ),
            // N462 Beneath Cursed Sands (short quest): the Head Menaphite Guard 11529 (OSRS Wiki: combat 174, the quest's fight).
            "bcs" to listOf(11529),
            // N462 Necropolis G6 (ChatGPT-B2 07-11): OSRS Crocodile 4184 (== 11581 == 11582 byte-identical) x12 and Desert Lizard 459/460/461
            // (459 == 12003) x4 - the local 667 Crocodile 6779 / Lizard 2803 are other meshes.
            "necropolis" to listOf(4184, 459, 460, 461),
            // CoX (owner 2026-11-15 14:3x; dossier COX.txt FASE 4, RuneLite gameval NpcID, all CLASSIC per OsrsNpcProbeTool 15-11 17:3x):
            // corridor boulder 7489, party group holders 7490/7491, Vanguards 7525-7529, Vespula 7530-7532 + portal 7533 + lux grubs
            // 7534-7537 + vespine soldiers 7538/7539, Tekton 7540-7545, scavenger beasts 7548/7549, Great Olm head/claws 7550-7557 + fire
            // 7558, Deathly ranger/mage 7559/7560, Muttadiles 7561-7563 + meat tree 7564, Vasa 7565-7568, Guardians 7569-7572, Lizardman
            // shamans 7573/7574 + spawn 7575, Jewelled crabs 7576-7579 + energy focus 7580-7583, Ice demon 7584/7585, Icefiend 7586, bats
            // 7587-7593, cave snake 7594, Captain Rimor 7595, Mountain Guides 7599/7600, Swamp Priest 7601, Corrupted scavengers
            // 7602/7603, Skeletal Mystics 7604-7606. (Normal mode only - Challenge Mode later, owner besluit 2a.)
            "cox-npcs" to (listOf(7489, 7490, 7491) + (7525..7545) + listOf(7548, 7549) + (7550..7595) + listOf(7599, 7600, 7601) + (7602..7606)),
            // OSRS-ONTBREKEND-2012/13 (owner 20-12, punt 13): the superior slayer monsters whose inferior lives on this server
            // (RuneLite gameval NpcID SUPERIOR_*; OSRS Wiki "Superior slayer monster"): Crushing hand, Chasm Crawler, Screaming banshee,
            // Giant rockslug, Cockathrice, Flaming pyrelord, Monstrous basilisk, Malevolent Mage, Insatiable (mutated) Bloodveld,
            // Vitreous Jelly, Cave abomination, Abhorrent spectre, Choke devil, King kurask, Nuclear smoke devil, Marble gargoyle,
            // Night beast, Greater abyssal demon, Nechryarch, Spiked Turoth.
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): Zulrah 2042-2044 + snakelings 2045-2047, the Zul-Andra people 1616 2033-2041; Vorkath
            // 8058/8059/8061 + zombified spawn 8063, Torfinn 10405/10406; Cerberus 5862/5863/5866 + souls 5867-5869; Kraken 494 + whirlpool 496,
            // tentacles 5534/5535, cave kraken 492/493, Lieve McCracken 7412, Key Master 12599.
            "bosses-1" to listOf(1616) + (2033..2047) + listOf(8058, 8059, 8061, 8063, 10405, 10406, 5862, 5863, 5866, 5867, 5868, 5869, 494, 496, 5534, 5535,
                492, 493, 7412, 12599),
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): Abyssal Sire 5886-5891 5908, its tentacles 5909-5913, lungs 5914/5915, spawns and
            // scions 5916-5918 6177, the chamber eyes 6479/6480; Dusk and Dawn 7849-7855 7882-7889; smoke devil 498 and Breive 7654; demonic
            // gorillas 7144-7149 and tortured gorillas 7150/7151.
            "bosses-2" to (5886..5891) + (5908..5918) + listOf(6177, 6479, 6480) + (7849..7855) + (7882..7889) + listOf(498, 7654) + (7144..7151),
            // The Thermonuclear smoke devil as its own npc: local 14460 is the Breach version with Breach stats.
            "bosses-2b" to listOf(499),
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): Obor 7416 (HILLGIANT_BOSS), Growthling 8194 and Bryophyta 8195 (GB_*).
            "bosses-3" to listOf(7416, 8194, 8195),
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): Adamant dragon 8030, Rune dragon 8031 and its lightning RUNE_DRAGON_ELECTOVORTEX 8032.
            "bosses-4" to listOf(8030, 8031, 8032),
            // The demonic gorillas again, now with their prayer head icon (opcode 102).
            "bosses-2c" to (7144..7149).toList(),
            "slayer-superiors" to listOf(7388, 7389, 7390, 7392, 7393, 7394, 7395, 7396, 7397, 7398, 7399, 7401, 7402, 7404, 7405, 7406, 7407,
                7409, 7410, 7411, 10397),
        )
    }

    /**
     * Npcs that never move and have no movement sequences in OSRS: they keep their model's rest pose (no humanoid default).
     * The OSRS graves 9856/9857 are gravestone models, not a humanoid rig; the POH combat dummies 10507/8598/10508-10512 are posts.
     */
    val STATIC_NPCS =
        // DONOR-2312-BAZEN-KLEIN: a Sire's lung, the chamber eyes, Dusk and Dawn as statues and as they fall (spawn and death sequences only).
        setOf(5914, 6479, 6480, 7849, 7850, 7885, 7889) +
        setOf(9856, 9857, 10507, 8598, 10508, 10509, 10510, 10511, 10512, 6601,
            7514) + // N415: OSRS2686 Energy ball has no movement sequences; never give it the humanoid fallback.
            // N462 ToA: no movement sequences in OSRS (GPT-A 50-skeletal-consumenten.tsv directSeqRefs {}): obelisks, palms, Het's Seal,
            // eggs, jug 11735, boulder 11737, helper npcs and rubble.
            setOf(11698, 11699, 11700, 11701, 11702, 11703, 11704, 11706, 11707, 11728, 11729, 11735, 11737, 11744, 11745, 11784, 11785,
                11786, 11787, 11788, 11805) +
            // CoX: no movement sequences in OSRS (OsrsNpcProbeTool 15-11: MOVEMENT {} / stand null) - group holders, Abyssal portal,
            // the Great Olm's head and claws (animated through spawn/attack seqs), meat tree, glowing crystal.
            setOf(7490, 7491, 7533, 7550, 7551, 7552, 7553, 7554, 7555, 7556, 7557, 7564, 7568)

    /**
     * Batches whose entries are renamed clones of an OSRS npc: the same models, BAS and options, only the cache name changed.
     * skully-family (owner 2026-09-17): Skully 10382 (already imported as 14382) cloned as Skully Jr / Sr / Max / Bob.
     * Each clone is keyed `npc:<osrsId>#<name>` in the asset map so it is never confused with the original import.
     */
    val CLONE_BATCHES: Map<String, List<Pair<Int, String>>> =
        mapOf(
            "skully-family" to listOf(10382 to "Skully Jr", 10382 to "Skully Sr", 10382 to "Skully Max", 10382 to "Skully Bob"),
            // Owner 2026-09-19 (78 Store NPCs at the Grand Exchange): OSRS "Sigmund The Merchant" 3894 (Talk-to/Trade) as the
            // Donator Store and OSRS "Emblem Trader" 308 (Talk-to/Rewards/Skull, the OSRS PvP rewards trader) as the Deadman Store.
            "store-npcs" to listOf(3894 to "Donator Store", 308 to "Deadman Store"),
            // Owner 2026-09-23 (Breach Points shop, own npc): the OSRS Emblem Trader 308 ran the Annihilation points shop.
            "breach-trader" to listOf(308 to "Breach Trader"),
        )

    /**
     * Sequences a batch needs that no npc definition references (attacks, death), imported with the same conversion as the movement sets.
     * mimic: RuneLite gameval AnimationID MIMIC_MELEE 8308, MIMIC_CHARGE_RANGED 8309 (candy attack), MIMIC_DEATH 8310.
     */
    val EXTRA_SEQS: Map<String, List<Int>> =
        mapOf(
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): every sequence on each rig's own frame base (OsrsNpcProbeTool skeleton 23-12).
            "bosses-1" to (5068..5073) + listOf(5804, 5806, 5807, 5808, 1721, 1741, 1742, 2405, 2406, 2407, 2408, 2413, 2414) + (7946..7960) +
                (7887..7891) + (4484..4495) + listOf(4501) + (8526..8531) + (3989..3993) + listOf(7135, 3617, 3618, 3619, 3620, 3860),
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): the giants' rig (frame base 1081): GIANT_UPDATE_BASIC_* 4649-4653, _MOSS_* 4654-4659,
            // _FIRE_ATTACK 4666 (Obor's pummel), GIANT_BASIC_SPELL 7173, _STAMP 7183; the growthling = TANGLEFOOT_* 3259-3263.
            "bosses-3" to (4649..4659) + listOf(4666, 7173, 7183) + (3259..3263),
            // The OSRS dragon rig (frame base 1080): DRAGON_ATTACK 80, _FIREBREATH_ALL/LEFT/RIGHT/MIDDLE_ATTACK 81-84, _BLOCK 89,
            // _HEAD_ATTACK 91, _DEATH 92 (walk 79 and ready 90 come with the npcs).
            "bosses-4" to listOf(80, 81, 82, 83, 84, 89, 91, 92),
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): the second four; their rigs' own frame bases again.
            "bosses-2" to (4527..4534) + (5366..5369) + listOf(5751, 5755) + (7095..7100) + (7106..7114) + listOf(7102, 7103) + (4521..4523) +
                listOf(7123, 7126, 7127, 7128, 7129) + (7766..7777) + listOf(2851) + (7778..7803) + listOf(7809, 8758) + (7224..7229),
            // N415: RuneLite AnimationID ZAMORAK_DEMON_BOSS_*, ENT_BOSS_*, WILD_ZEALOT_*.
            // Combat/special/spawn/death sequences do not all appear in the NPC movement definition.
            "mage-arena" to listOf(7838, 7840, 7841, 7842, 7843, 7844, 7846, 7848, 7849, 7850,
                7853, 7854, 7962, 7963, 7964, 7965, 7966,
                // MA1 OSRS Kolodion forms (KOLHUMAN..KOLDEMON 1605-1609): each rig's casting / block / death (gameval names):
                // GIANT_CASTING 132, GIANT_BLOCK 129, GIANT_DEATH 131 (ogre form on the giant rig); SPIDER_UPDATE_CASTING_LARGE 5322,
                // _DEFEND_LARGE 5320, _DEATH_LARGE 5321; HUMAN_TRANS_CASTING 812, HUMAN_TRANSDEATH 843, HUMAN_UNARMEDBLOCK 424 (ethereal);
                // DEMON_ATTACK 64, DEMON_BLOCK 65, DEMON_DEATH 67; HUMAN_CASTING 811 and HUMAN_DEATH 836 (human form).
                132, 129, 131, 5322, 5320, 5321, 812, 843, 424, 64, 65, 67, 811, 836),
            "mimic" to listOf(8308, 8309, 8310),
            // PROJECT48 O03 Moss Guardian: RuneLite gameval AnimationID GIANT_UPDATE_MOSS_DEFEND 4657, _ATTACK 4658, _DEATH 4659.
            "p48-fairy" to listOf(4657, 4658, 4659),
            // PROJECT48 Q41: RuneLite gameval AnimationID M_ASSASSIN_ATTACK 1413 (the assassin's bow-sword).
            "sotn" to listOf(1413),
            // PROJECT48 X1-X6 (RuneLite gameval AnimationID, next to each npc's own stand/walk set from the import plan):
            // BASILISK_ATTACK 1546 / DEATH 1548 (younglings, Monstrous Basilisk); Typhor stands on the Basilisk Knight rig:
            // BASILISK_KNIGHT_MELEE 8499 / MAGIC 8500 / DEATH 8501; JORMUNGAND_MELEE 8510 / MAGIC 8511 / DEATH_PART_1 8516;
            // MYQ4_ABOMINATION_MELEE 8025 / RANGE 8026 / DEATH 8024; NPC_ARAXYTE01_ATTACK 9140 / DEATH 9141; HESPORI_ATTACK_RANGED 8224 /
            // DEATH 8225; Mother and Don't Know What stand on the My Arm troll rig: MY2ARM_TROLL_ATTACK_MELEE 8158 / RANGED 8159 / DEATH 8160.
            "p48x" to listOf(1546, 1548, 8499, 8500, 8501, 8510, 8511, 8516, 8025, 8026, 8024, 9140, 9141, 8224, 8225, 8158, 8159, 8160, 8033, 8034, 8039),
            // OSRS-ONTBREKEND-2012/13 superiors: attack / defend / death of each superior's rig (RuneLite gameval AnimationID, the rig
            // read from the superior's own stand/walk set): CRAWLINGHAND 1592/1591/1590, CRAWLER 227/1504/228, SCREAMING_BANSHEE
            // 7547/7546/7548, ROCKSLUG 1567/1565/1568, COCKATRICE 1562/1560/1563, PYREFIEND 1582/1581/1580, BASILISK 1546/1547/1548,
            // HUMAN_CASTSTRIKE_STAFF 1162 + HUMAN_UNARMEDBLOCK 424 + HUMAN_DEATH 836 (Malevolent Mage), BLOODVELD 1552/1550/1553,
            // JELLY 1586/1585/1587, HARMLESS_ISLAND_JUNGLE_HORROR 4234/4232/4233 (Cave abomination and King kurask stand on the horror
            // rig), ABHORRENT_SPECTRE_ATTACK 7550 + GIANT_BASIC_SPELL 7173 + GIANT_UPDATE_BASIC 4652/4651/4653 (Abhorrent spectre and
            // Nechryarch stand on GIANT_CHAMPION), DUSTDEVIL 1557/1555/1558, LORE_DUST_DEVIL 3847/3848/3849, GARGOYLE_MARBLE
            // 7811/7815/7814/7812, DARK_BEAST_UPDATE 2731/2732/2733, ABYSSAL 1537/2309/1538, TUROTH 1595/1596/1597.
            "slayer-superiors" to listOf(1592, 1591, 1590, 227, 1504, 228, 7547, 7546, 7548, 1567, 1565, 1568, 1562, 1560, 1563, 1582, 1581,
                1580, 1546, 1547, 1548, 1162, 424, 836, 1552, 1550, 1553, 1586, 1585, 1587, 4234, 4232, 4233, 7550, 7173, 4652, 4651, 4653,
                1557, 1555, 1558, 3847, 3848, 3849, 7811, 7815, 7814, 7812, 2731, 2732, 2733, 1537, 2309, 1538, 1595, 1596, 1597),
            // deadman-guard: the gnome guards' combat on the OSRS gnome skeleton (base of GNOME_READY 2331): GNOME_ATTACKBOW 12043,
            // GNOME_ATTACKSWORD 12045, GNOME_BLOCK 12046, GNOME_DEATH 12048 (RuneLite gameval AnimationID, 2026-09-24).
            // The Sophanem / Rellekka guards stand with the imported HUMAN_STAFFREADY 813 (OSRS human skeleton), so their combat uses
            // the OSRS HUMAN_SWORD_SLASH 390, HUMAN_SHIELD_DEFENCE 1156, HUMAN_DEATH 836, HUMAN_BOW 426, HUMAN_UNARMEDBLOCK 424 on it too.
            "deadman-guard" to listOf(12043, 12045, 12046, 12048, 390, 1156, 836, 426, 424),
            // deaths-office: the animated scenery of Death's Office (OSRS map square 12633 loc definitions: 39551 -> 6853,
            // Muncher 39571 -> 8749, the portals 39548/39549 -> 8750, 39582 -> 8751, Death's desk 39570 -> 8752) and the swirl
            // behind the item on Death's Coffer screen (OSRS interface 670:7 -> 7301).
            "deaths-office" to listOf(6853, 8749, 8750, 8751, 8752, 7301),
            // wildy-bosses-1: their stand sequences are imported OSRS human ones, so combat plays the OSRS human sequences too.
            // Kronos-184 data/npcs/combat Chaos_Fanatic / Crazy_archaeologist + bosses/CrazyArchaeologist.java (melee 423):
            // ZAROS_VERTICAL_CASTING 1979, HUMAN_UNARMED_DEF 425, MACRO_SANDWICH_LADY_KNOCKOUT 2304 (death), BOOK_CHUCK 3353,
            // HUMAN_UNARMEDKICK 423 (RuneLite gameval AnimationID names).
            "wildy-bosses-1" to listOf(1979, 425, 2304, 3353, 423),
            // wildy-bosses-2: Kronos-184 data/npcs/combat Scorpia.json (6254/6255/6256, also used for the guardian) and RuneLite gameval
            // AnimationID SMALL_SCORPION_UPDATE_DEFEND 6259 / _DEATH 6260 / _ATTACK 6261 (offspring); SCORPION_UPDATE_ATTACK_TAIL 6254.
            "wildy-bosses-2" to listOf(6254, 6255, 6256, 6259, 6260, 6261),
            // rev-caves: attack / defend / death of each revenant - Kronos-184 data/npcs/combat (Imp 169/170/172, Goblin 6184/6183/6182,
            // Revanant_Pyrefiend 1582/1581/1580, _Cyclops 4652/4651/4653, _Hellhound 6562/6566/6576, _Demon 64/65/67, _Ork 4320/4322/4321,
            // _Dark_Beast 2731/2732/2733, _Knight 386/424/836, _Dragon 80/89/92); hobgoblin (not in Kronos): RuneLite gameval AnimationID
            // HOBGOBLIN_ATTACK 163 / _BLOCK 165 / _DEATH 167.
            // rev-maledictus: RuneLite gameval AnimationID NPC_REVENANT_SUPERIOR_ATTACK_MELEE 9277 / _ATTACK_STUN 9278 / _ATTACK_HEAL 9279
            // / _DEATH 9280 / _SPAWN 9281 / _ATTACK_DOT 9282 (WALK 9275 / IDLE 9276 come with the npc definition).
            "rev-maledictus" to listOf(9277, 9278, 9279, 9280, 9281, 9282),
            // venenatis: RuneLite gameval AnimationID NPC_VENENATIS_RANGED_01 9989 / _MAGIC_01 9990 / _MELEE_01 9991 / _DEATH_01 9992 /
            // _SPAWN_01 9993; spiderling SMALL_SPIDER_UPDATE_ATTACK 6249 / _DEFEND 6250 / _DEATH 6251; grizzly BEAR_REWORK_ATTACK 4925 /
            // _DEFEND 4927 / _DEATH 4929; poison spider SPIDER_UPDATE_ATTACK 5327 / _DEFEND 5328 / _DEATH 5329 (the stand sets of their defs).
            // wildy-old: Kronos-184 data/npcs/combat Callisto 4925/4927/4929 (BEAR_REWORK_*), Vet'ion 5499/5508/5503 + earthquake 5507
            // (SKELETON_UPDATE_GIANT_*), Skeleton Hellhound 6559/6557/6558.
            "wildy-old" to listOf(4925, 4927, 4929, 5499, 5508, 5503, 5507, 6559, 6557, 6558),
            // chaos-elemental: RuneLite gameval AnimationID CHAOSELEMENTAL_ATTACK 3146 / CHAOSELEMENTAL_DEATH 3147 (READY 3144 / WALK 3145
            // come with the npc definition; the Chaos Elemental has no defend sequence in OSRS).
            "chaos-elemental" to listOf(3146, 3147),
            // calvarion-hounds: RuneLite gameval AnimationID DOG_UPDATE_SKELETON_HELLHOUND_ATTACK 6579 / _DEFEND 6578, DOG_UPDATE_WOLF_DEATH
            // 6558 (the old skeleton hellhounds' Kronos death on the same wolf rig).
            "calvarion-hounds" to listOf(6579, 6578, 6558),
            // DONOR-2312: gameval seq names - HYDRA_LESSER_* 8261..8264, WYRM_* 8268..8272, DRAKE_* 8275..8278, SULPHUR_LIZARD_* 8283/8284,
            // SUPERIOR_HYDRA_* 7008/7010/8759/8760, SUPERIOR_WYRM_TRANSITION_UP 8761, SUPERIOR_DRAKE_MELEE_SPECIAL 8762.
            "kourend-karuulm" to (8261..8264).toList() + (8268..8272).toList() + (8275..8278).toList() + listOf(8283, 8284, 7008, 7010, 8759, 8760, 8761, 8762),
            "kourend-hydraboss" to (8232..8258).toList() + (9111..9114).toList(),
            // Combat sequences per npc: open-osrs-npc-animations (observed in OSRS).
            "kourend-catacombs" to listOf(2309, 1537, 1535, 1538, 64, 65, 67, 68, 69, 4676, 4680, 1555, 1557, 1558, 4665, 4667, 4668, 81, 89, 91, 92, 80,
                6722, 6562, 6566, 6576, 1283, 1286, 1287, 1340, 1341, 1342, 4651, 4652, 4653, 4657, 4658, 4659, 5532, 5533, 5534, 5485, 5489, 5491,
                185, 186, 188, 1523, 1524, 1525, 1550, 1552, 1553, 1585, 1586, 1587, 1528, 1529, 1530, 1531, 1507, 1508, 1509, 422, 425, 836),
            "kourend-forthos" to listOf(5327, 5328, 5329, 5571, 5578, 5579, 5580, 4410, 8147, 8318),
            "kourend-lizardmen" to listOf(7192, 7193, 7194, 7196, 7152, 6946, 7157, 7158, 7159, 7160),
            // kourend-surface (RuneLite gameval AnimationID): HORROR_CRAB_READY..REVEAL 1310-1316 (the Sand Crab is the rock crab rig),
            // GIANT_FROG_ATTACK/BLOCK/DEATH 1793-1795 (Swamp frog), NPC_LYNX_COMBAT_MELEE/DEATH/SPAWN 9092-9094,
            // NPC_BOAR_COMBAT_MELEE/DEATH/SPAWN 9097-9099. The human ones fight with the 667 human sequences (shared 808 rig).
            // The people need no sequences of their own: an imported human keeps the rev-667 movement ids (SHARED_MOVEMENT_SEQS), so it
            // also plays the rev-667 fight sequences, which have the OSRS ids (422 punch, 424/425 block, 386-390 sword, 836 death ...).
            "kourend-surface" to (1310..1316) + listOf(1793, 1794, 1795, 9092, 9093, 9094, 9097, 9098, 9099),
            // wildy-npcs (GPT-A N522-NPCS-ONDERZOEK.txt, all classic, same frame base as each npc's stand): SCORPION_UPDATE_ATTACK_TAIL
            // 6254 / _DEFEND 6255 / _DEATH 6256; ZOMBIE_UPDATE_DEFEND_NORMAL 5567 / _ATTACK_NORMAL 5568 / _DEATH_NORMAL 5569; DRAGON_ATTACK 80,
            // DRAGON_FIREBREATH_ALL_ATTACK 81, DRAGON_BLOCK 89, DRAGON_DEATH 92; NPC_ENT_DEFEND_01 12504 / _02 12505, _ATTACK_01 12506 /
            // _02 12507, _DEATH_01 12508; MAMMOTH_ATTACK 304 / _BLOCK 305 / _DEATH 307; GOLEM_ATTACK 153 / _BLOCK 154 / _DEATH 156.
            // The human ones (Dark warrior, Rogues, Elder Chaos druid) stand on the shared 808 rig and fight with the 667 human sequences.
            "wildy-npcs" to listOf(6254, 6255, 6256, 5567, 5568, 5569, 80, 81, 89, 92, 12504, 12505, 12506, 12507, 12508, 304, 305, 307, 153, 154, 156),
            // toa-classic (N462, RuneLite gameval AnimationID; classic frames per GPT-A 50-skeletal-sequences.tsv): crocodiles CROC_PARRY 2035 /
            // CROC_DEATH 2038 / CROC_ATTACK 2039 / CROC_ATTACK_MERGE 9804; Wardens P1/P2 obelisk FX_OBELISK_WARDENS01_* 9720-9726 and
            // FX_OBELISK_WARDENS02_* 9727-9734; energy siphon FX_WARDENS_ENERGY_DEATH01 9735 / _GROUNDED01 9736; TOA_BOULDER_ROLLING 9518.
            "toa-classic" to listOf(2035, 2038, 2039, 9804) + (9720..9736).toList() + listOf(9518),
            // necropolis: CROC_PARRY 2035 / CROC_DEATH 2038 / CROC_ATTACK 2039; SLAYER_LIZARD_ATTACK 2776 / _DEFEND 2777 / _DEATH 2778.
            "necropolis" to listOf(2035, 2038, 2039, 2776, 2777, 2778),
            // cox-npcs: every sequence on each CoX rig's own frame base (OsrsNpcProbeTool skeleton 15-11 17:3x, COX.txt): Vasa 7407-7416 +
            // 7985, Muttadiles 7417-7426 + 7982 (not 12205 HIPPO_IDLE on the same base), Vanguards 7427-7447 + 7984, Vespula 7448-7462 + 7986 + 8639, lux grubs
            // 7463-7466, Tekton 7473-7495 + 7983 + 8637, scavengers 254-258 + 5356 + 7496-7498, shamans 6946 7152 7157-7160 7191-7196
            // 8198-8200, crabs 1310-1316 + 2368, energy focus 502 8196, icefiend 1578-1582 7820, bats 29-36, cave snake 4037-4042 7333,
            // fire 6646 6853 8187 12093; the Great Olm OLM_HEAD_* / OLM_HAND_* 7334-7383 + 7469-7472 + OLM_GENERIC_RANGE_PROJ 7504 +
            // OLM_BURNWITHME_TRAVEL 7505 + RAIDS_CRYSTAL_SMASHING 7506; shared rigs by gameval name: Ice demon DEMON_WALK 63 / ATTACK 64 /
            // BLOCK 65 / READY 66 / DEATH 67 / CASTING 69, Skeletal Mystic SKELETON_UPDATE_WALK 5479 / READY 5483 / ATTACK_WEAPON 5485 /
            // DEFEND 5489 / DEATH 5491 / MAGE_CASTING 5523; Guardians stand HUMAN_STAFFREADY_STATUE 7526.
            "cox-npcs" to ((7407..7495).toList() + listOf(7982, 7983, 7984, 7985, 7986, 8637, 8639) + listOf(254, 255, 256, 257, 258, 5356) +
                listOf(6946, 7152, 7157, 7158, 7159, 7160, 7191, 7192, 7193, 7194, 7195, 7196, 8198, 8199, 8200) + (1310..1316) + listOf(2368, 502, 8196) +
                (1578..1582) + listOf(7820) + (29..36) + (4037..4042) + listOf(7333, 6646, 6853, 8187, 12093) + (7334..7383) + listOf(7504, 7505, 7506) +
                listOf(63, 64, 65, 66, 67, 69, 5479, 5483, 5485, 5489, 5491, 5523, 7526) + (7496..7498)).distinct(),
            "venenatis" to listOf(9989, 9990, 9991, 9992, 9993, 6249, 6250, 6251, 4925, 4927, 4929, 5327, 5328, 5329),
            "rev-caves" to listOf(169, 170, 172, 6184, 6183, 6182, 1582, 1581, 1580, 163, 165, 167, 4652, 4651, 4653, 6562, 6566, 6576, 64, 65, 67, 4320, 4322, 4321, 2731, 2732, 2733, 386, 424, 836, 80, 89, 92),
            // deadman-breach: attack / defend / death sequences, chosen by RuneLite gameval AnimationID name among the OSRS sequences
            // that animate the same frame base as each npc's stand sequence (OsrsNpcProbeTool "skeleton", 2026-09-19).
            "deadman-breach" to
                listOf(
                    2852, 2853, 2854, 2855, 2856, // DAGANNOTH_MEGANOTH_DEFEND / ATTACK_MELEE / ATTACK_MAGE / ATTACK_RANGE / DEATH
                    81, 91, 92, 4638, // DRAGON_FIREBREATH_ALL_ATTACK, DRAGON_HEAD_ATTACK, DRAGON_DEATH, DRAGON_BLOCK_KBD
                    7018, 7019, 7020, 7021, // GODWARS_BANDOS_ATTACK / DEFEND / DEATH / RANGED
                    6967, 6968, 6969, 6970, // GODWARS_SARADOMIN_ATTACK / DEATH / DEFEND / MAGIC_ATTACK
                    6947, 6948, 6949, 6950, // GODWARS_ZAMORAK_DEFEND / ATTACK / DEATH / MAGIC_ATTACK
                    7838, 7840, 7841, 7843, // ZAMORAK_DEMON_BOSS_DEFEND / ATTACK_MELEE / ATTACK_MAGIC / DEATH (Porazdir)
                    7853, 7854, 7962, 7965, // WILD_ZEALOT_SLASH / DEATH / MAGIC / DEFEND (Justiciar Zachariah)
                    7846, 7848, 7849, 7850, // ENT_BOSS_DEFEND / ATTACK_MELEE / ATTACK_MAGIC / ATTACK_DEATH (Derwen)
                    1537, 1538, 2309, // ABYSSAL_ATTACK / DEATH / ABYSSAL_DEMON_TELEPORT
                    6182, 6183, 6184, // SLICE_SURFACE_GOBLIN_DEATH / DEFEND / SQUAT_UNARMED_ATTACK (Giant goblin)
                    1580, 1581, 1582, // PYREFIEND_DEATH / DEFEND / ATTACK
                    4232, 4233, 4234, // HARMLESS_ISLAND_JUNGLE_HORROR_BLOCK / DEATH / ATTACK (Cave abomination)
                    7597, 7598, 7599, // JALIMKOT_ATTACK / DEFEND / DEATH
                    1585, 1586, 1587, // JELLY_DEFEND / ATTACK / DEATH
                    8283, 8284, // SULPHUR_LIZARD_MELEE / DEATH
                    2731, 2732, 2733, // DARK_BEAST_UPDATE_ATTACK / DEFEND / DEATH (Night beast)
                    4489, 4491, 4495, // CERBERUS_DEFEND / BITE / DEATH
                    10821, 10823, 10824, // NPC_COLOSSEUM_BEES_SPAWN_01 / ATTACK_01 / DESPAWN_01
                    3847, 3848, 3849, // LORE_DUST_DEVIL_ATTACK / DEFEND / DEATH (Thermonuclear smoke devil)
                    10847, 10848, 10849, // NPC_JAGUAR_RANGER_CLAWS_ATTACK / NPC_JAGUAR_HUMAN_UNARMED_DEF / NPC_JAGUAR_HUMAN_DEATH
                    2652, 2653, 2654, 2655, 2656, // LORDMAGMUS_SMASH / DEFEND / DEATH / ATTACK / FIRE (TzTok-Jad)
                    10123, 10125, 10127, 11412, // MAHJARRAT_ATTACK_MAGIC_05 / ATTACK_SUMMON05 / TELEPORT_DISAPPEAR05 / DEFEND_05 (Zemouregal)
                    2300, 2301, 2302, // ROOSTERPARRY / ROOSTERDEATH / ROOSTERMAGIC (Big Evil Chicken)
                    3888, 3890, 3891, // SPLATTER_DEATH / DEFEND / ATTACK
                    8085, // TOB_BLOAT_DEATH
                    5549, 5550, 5555, // MUMMY_UPDATE_CIVILLIAN_ATTACK / CIVILLIAN_DEFEND / DEATH (summon 15558)
                    1283, 1286, 1287, // SHADE_ATTACK / BLOCK / SINK (summon 15559)
                    5571, 5574, 5575, // ZOMBIE_UPDATE_ATTACK_WEAPON / DEFEND_WEAPON / DEATH_WEAPON (summon 15560)
                    5567, 5568, 5569, // ZOMBIE_UPDATE_DEFEND_NORMAL / ATTACK_NORMAL / DEATH_NORMAL (summon 15561)
                    9897, 9900, // MAHJARRAT_ATTACK_MELEE_SLASH01 / TELEPORT_DISAPPEAR04 (summon 15563, Khazard)
                    // Humanoids whose stand sequence is an imported OSRS one (Dharok 2065, Malevolent Mage 813, Fremennik summon 6113)
                    // animate the imported OSRS human skeleton, not the rev-667 one: BARROW_DHAROK_SLASH, HUMAN_CASTSTRIKE_STAFF,
                    // HUMAN_SWORD_SLASH, HUMAN_UNARMEDBLOCK, HUMAN_DEATH (DeadmanBreachTests skeleton check).
                    2066, 1162, 390, 424, 836,
                ),
        )

    private fun ByteArrayOutputStream.u8(v: Int) = write(v and 0xFF)

    private fun ByteArrayOutputStream.u16(v: Int) {
        write(v ushr 8 and 0xFF)
        write(v and 0xFF)
    }

    private fun ByteArrayOutputStream.i32(v: Int) {
        u16(v ushr 16)
        u16(v)
    }

    private fun ByteArrayOutputStream.str(v: String) {
        write(v.toByteArray(Charsets.ISO_8859_1))
        write(0)
    }

    /** 667 BASType opcodes for an OSRS npc's movement, sequence ids already local. */
    fun encode667Bas(
        n: OsrsNpcProbeTool.OsrsNpc,
        local: (Int) -> Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        fun seq(v: Int) = if (v < 0) 65535 else local(v)
        fun opt(code: Int, v: Int) {
            if (v >= 0) {
                out.u8(code)
                out.u16(local(v))
            }
        }
        out.u8(1)
        out.u16(seq(n.stand))
        out.u16(seq(n.walk))
        opt(2, n.crawl)
        opt(3, n.crawl180)
        opt(4, n.crawlLeft)
        opt(5, n.crawlRight)
        opt(6, n.run)
        opt(7, n.run180)
        opt(8, n.runLeft)
        opt(9, n.runRight)
        opt(40, n.walk180)
        opt(41, n.walkLeft)
        opt(42, n.walkRight)
        // Breach audit 2026-09-27 (C4): the OSRS idle rotations (npc opcodes 15/16) were imported but never written, so an npc
        // turning on the spot slid round in its stand pose. 667 BASType 38 = readyTurnCcw (left), 39 = readyTurnCw (right).
        opt(38, n.idleTurnLeft)
        opt(39, n.idleTurnRight)
        out.u8(0)
        return out.toByteArray()
    }

    /** 667 NPCType stream for [n]; model ids and the BAS id already local. */
    fun encode667Npc(
        n: OsrsNpcProbeTool.OsrsNpc,
        models: IntArray,
        chatheads: IntArray,
        basId: Int,
        dropped: MutableList<String>,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        // N462: a model above 0xFFFF (archive 37) makes the list the 78 client's wide opcode 241 / 242 (int ids).
        val wideModels = models.any { ModelArchive.isWide(it) }
        out.u8(if (wideModels) ModelArchive.NPC_WIDE_MODELS else 1)
        out.u8(models.size)
        models.forEach {
            check(it in 0..MODEL_ID_LIMIT) { "model $it above the model id limit" }
            if (wideModels) out.i32(it) else out.u16(it)
        }
        out.u8(2)
        out.str(n.name)
        if (n.size != 1) {
            out.u8(12)
            out.u8(n.size)
        }
        n.ops.forEachIndexed { i, op ->
            // OSRS names a scripted, never-shown op "hidden" (Death 9855 op5); the 667 client would print it in the menu.
            if (op != null && op.equals("hidden", ignoreCase = true)) {
                dropped += "npc ${n.id}: op${i + 1} \"$op\" (OSRS hidden op)"
            } else if (op != null && op == "Detach" && n.id in BATCHES.getValue("poh-dummy-2")) {
                // The house dummies always have their sandbag on.
                dropped += "npc ${n.id}: op${i + 1} \"$op\""
            } else if (op != null) {
                out.u8(30 + i)
                out.str(op)
            }
        }
        if (n.recolorFind.isNotEmpty()) {
            out.u8(40)
            out.u8(n.recolorFind.size)
            for (i in n.recolorFind.indices) {
                out.u16(n.recolorFind[i])
                out.u16(n.recolorReplace[i])
            }
        }
        if (chatheads.isNotEmpty()) {
            chatheads.forEach { check(it in 0..MODEL_ID_LIMIT) { "chathead model $it above the model id limit" } }
            val wideHeads = chatheads.any { ModelArchive.isWide(it) }
            out.u8(if (wideHeads) ModelArchive.NPC_WIDE_HEADS else 60)
            out.u8(chatheads.size)
            chatheads.forEach { if (wideHeads) out.i32(it) else out.u16(it) }
        }
        if (!n.minimap) out.u8(93)
        if (n.combat > 0) {
            out.u8(95)
            out.u16(n.combat)
        }
        if (n.widthScale != 128) {
            out.u8(97)
            out.u16(n.widthScale)
        }
        if (n.heightScale != 128) {
            out.u8(98)
            out.u16(n.heightScale)
        }
        when (n.renderPriority) {
            1 -> out.u8(99)
            2 -> dropped += "npc ${n.id}: render priority 2 (no 667 equivalent)"
        }
        val ambient = OsrsItemImportTool.rev667Ambient(n.ambient, n.contrast, OsrsItemImportTool.NPC_CONTRAST_BASE)
        if (ambient != n.ambient) dropped += "npc ${n.id}: ambient ${n.ambient} -> $ambient (OSRS additive -> 667 multiplicative lighting)"
        if (ambient != 0) {
            out.u8(100)
            out.u8(ambient)
        }
        if (n.contrast != 0) {
            out.u8(101)
            out.u8(OsrsItemImportTool.rev667Contrast(n.contrast))
        }
        // The protection prayer over a demonic gorilla's head: the 667 opcode 102 is one head icon number.
        if (n.headIcon >= 0) {
            out.u8(102)
            out.u16(n.headIcon)
        }
        if (n.rotationSpeed != 32) {
            out.u8(103)
            out.u16(n.rotationSpeed)
        }
        if (!n.interactable) out.u8(107)
        out.u8(127)
        out.u16(basId)
        out.u8(0)
        if (n.retextures > 0) dropped += "npc ${n.id}: ${n.retextures} retextures (textures flattened into model colours)"
        if (n.multiNpc) dropped += "npc ${n.id}: varbit/varp transforms (OSRS config ids)"
        if (!n.rotationFlag) dropped += "npc ${n.id}: rotation flag (opcode 109 meaning differs in 667)"
        if (n.follower) dropped += "npc ${n.id}: follower flag"
        if (n.height >= 0 || n.footprint >= 0) dropped += "npc ${n.id}: height/footprint"
        n.dropped.forEach { dropped += "npc ${n.id}: $it" }
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val batchName = args.firstOrNull { !it.startsWith("--") } ?: error("Usage: <batch> [--apply]")
        val entries: List<Pair<Int, String?>> =
            BATCHES[batchName]?.map { it to null }
                ?: CLONE_BATCHES[batchName]?.map { (id, name) -> id to name }
                ?: error("Unknown batch '$batchName' (known: ${BATCHES.keys + CLONE_BATCHES.keys})")
        val apply = "--apply" in args
        val assetMap = File(OsrsItemImportTool.ASSET_MAP)
        val reader = ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE))
        val library = CacheLibrary(TARGETS[0])
        val mutations = mutableListOf<CacheMutation>()
        val records = mutableListOf<String>()
        val dropped = mutableListOf<String>()
        val plans = mutableListOf<String>()
        try {
            fun next(index: Int): Int = (library.index(index).archiveIds().maxOrNull() ?: -1) + 1
            fun nextPaged(index: Int, shift: Int): Int {
                val group = library.index(index).archiveIds().maxOrNull() ?: return 0
                val maxFile = library.index(index).archive(group)?.fileIds()?.maxOrNull() ?: -1
                return (group shl shift) + maxFile + 1
            }
            var nextNpc = nextPaged(INDEX_NPC, 7)
            var nextBas = (library.index(INDEX_CONFIG).archive(GROUP_BAS)?.fileIds()?.maxOrNull() ?: -1) + 1
            var nextSeq = nextPaged(OsrsFxImportTool.INDEX_SEQ, 7)
            var nextFrameset = next(OsrsFxImportTool.INDEX_FRAMES)
            var nextBase = next(OsrsFxImportTool.INDEX_BASES)
            var nextSynth = next(OsrsFxImportTool.INDEX_SYNTH)

            val census = ModelNamespaceCensusTool.census(TARGETS[0], TARGETS[1], assetMap)
            check(census.physicalDivergentIds.isEmpty() && census.referencedDivergentIds.isEmpty()) { "target caches diverge" }
            check(census.untracedReferenceTypes.isEmpty()) { "untraced model reference types: ${census.untracedReferenceTypes}" }
            val modelCandidates = OsrsItemImportTool.meshModelCandidates(census)
            println("CENSUS npc_model_candidates=${modelCandidates.size} next npc=$nextNpc bas=$nextBas seq=$nextSeq frameset=$nextFrameset base=$nextBase synth=$nextSynth")

            val localIds = OsrsFxImportTool.existingFx(assetMap).toMutableMap()
            val npcOwned = OsrsFxImportTool.npcOwnedFx(assetMap).toMutableSet()
            // N522 bundle 5: RSPS_OSRS_SOURCE_TAG (e.g. r1151) keys every asset of a run against another OSRS cache apart
            // (r1151model:18886 ...), so an older revision never shares or REPLACES what was imported from the pinned cache (the 1151
            // run would have rewritten base 1491 under the revenant hellhound and model 18886 under the grizzly bear).
            val sourceTag = System.getenv("RSPS_OSRS_SOURCE_TAG")?.takeIf { it.isNotBlank() } ?: ""
            fun local(kindIn: String, upstream: Int, allocate: () -> Int): Int {
                val kind = sourceTag + kindIn
                if ("$kind:$upstream" !in localIds) npcOwned += "$kind:$upstream"
                // Breach audit 2026-09-27 (C5): OsrsFxImportTool converts OSRS frames onto the merged PLAYER rig. Reusing one of its
                // framesets / bases / sequences here would re-put those frames converted for an npc skeleton over the player's
                // (e.g. HUMAN_SWORD_SLASH 390), breaking player animations. Anything the fx tool owns gets an npc-only copy.
                val shared = kind in setOf("frameset", "base", "seq") && "$kind:$upstream" in localIds && "$kind:$upstream" !in npcOwned
                val key = if (shared) "npc$kind" else kind
                return localIds.getOrPut("$key:$upstream") { allocate().also { records += "$key|$upstream|$it" } }
            }

            fun put(index: Int, group: Int, file: Int, bytes: ByteArray, label: String) {
                val current = library.data(index, group, file)?.let { CacheItemProbeTool.sha1(it) }
                if (current != null && current != CacheItemProbeTool.sha1(bytes)) println("WOULD_REPLACE index=$index group=$group file=$file $label")
                mutations += CacheMutation(index, group, file, bytes, label, expectedCurrentSha1 = current?.takeIf { it != CacheItemProbeTool.sha1(bytes) })
            }

            fun importSeq(
                seqId: Int,
                ownMovement: Boolean = false,
            ): Int {
                if (seqId in SHARED_MOVEMENT_SEQS && !ownMovement) return seqId
                localIds["${sourceTag}seq:$seqId"]?.let { return it }
                val seqBytes = reader.file(ModernCacheReader.INDEX_CONFIG, ModernCacheReader.CONFIG_GROUP_SEQUENCE, seqId) ?: error("OSRS sequence $seqId missing")
                val seq = OsrsFxImportTool.decodeOsrsSeq(seqBytes)
                dropped += seq.dropped.map { "seq $seqId: $it" }
                val framesets = (seq.frames.map { it ushr 16 } + (seq.secondaryFrames?.map { it ushr 16 } ?: emptyList())).distinct()
                val framesetMap = framesets.associateWith { fs -> local("frameset", fs) { nextFrameset++ } }
                framesets.forEach { fs ->
                    reader.files(OsrsFxImportTool.INDEX_FRAMES, fs).forEach { (file, frameBytes) ->
                        val osrsBase = ((frameBytes[0].toInt() and 0xFF) shl 8) or (frameBytes[1].toInt() and 0xFF)
                        val baseBytes = reader.file(OsrsFxImportTool.INDEX_BASES, osrsBase, 0) ?: error("OSRS base $osrsBase missing")
                        val localBase = local("base", osrsBase) { nextBase++ }
                        val converted = OsrsFxImportTool.convertFrame(frameBytes, OsrsFxImportTool.baseTypes(baseBytes), localBase)
                        val base667 = OsrsFxImportTool.convertBase(baseBytes)
                        OsrsFxImportTool.check667Frame(converted, base667)
                        put(OsrsFxImportTool.INDEX_BASES, localBase, 0, base667, "osrs base $osrsBase")
                        put(OsrsFxImportTool.INDEX_FRAMES, framesetMap.getValue(fs), file, converted, "osrs frame $fs:$file")
                    }
                }
                seq.frames = IntArray(seq.frames.size) { (framesetMap.getValue(seq.frames[it] ushr 16) shl 16) or (seq.frames[it] and 0xFFFF) }
                seq.secondaryFrames = seq.secondaryFrames?.let { s -> IntArray(s.size) { (framesetMap.getValue(s[it] ushr 16) shl 16) or (s[it] and 0xFFFF) } }
                val soundMap =
                    seq.sounds.values.map { it.first }.distinct().associateWith { id ->
                        val synth = reader.file(OsrsFxImportTool.INDEX_SYNTH, id, 0) ?: error("OSRS synth $id missing")
                        local("synth", id) { nextSynth++ }.also { localId -> put(OsrsFxImportTool.INDEX_SYNTH, localId, 0, synth, "osrs synth $id") }
                    }
                seq.sounds.replaceAll { _, sound -> soundMap.getValue(sound.first) to sound.second }
                val localSeq = local("seq", seqId) { nextSeq++ }
                val seq667 = OsrsFxImportTool.encode667Seq(seq)
                OsrsFxImportTool.decode667SeqFrames(seq667)
                put(OsrsFxImportTool.INDEX_SEQ, localSeq ushr 7, localSeq and 0x7F, seq667, "osrs seq $seqId")
                return localSeq
            }

            val npcFiles = reader.files(ModernCacheReader.INDEX_CONFIG, OsrsNpcProbeTool.CONFIG_GROUP_NPC)
            val basBySet = mutableMapOf<String, Int>()
            for ((npcId, nameOverride) in entries) {
                val n = OsrsNpcProbeTool.decodeOsrs(npcId, npcFiles[npcId] ?: error("OSRS npc $npcId missing"))
                if (nameOverride != null) n.name = nameOverride
                val rigDonor = RIG_DONORS[npcId]?.let { OsrsNpcProbeTool.decodeOsrs(it, npcFiles[it] ?: error("OSRS rig donor $it missing")) }
                if (OsrsNpcProbeTool.movementSeqs(n).isEmpty() && rigDonor != null) {
                    n.stand = rigDonor.stand
                    n.walk = rigDonor.walk
                    n.walk180 = rigDonor.walk180
                    n.walkLeft = rigDonor.walkLeft
                    n.walkRight = rigDonor.walkRight
                    n.idleTurnLeft = rigDonor.idleTurnLeft
                    n.idleTurnRight = rigDonor.idleTurnRight
                    dropped += "npc $npcId: no OSRS movement sequences; movement of same-body OSRS npc ${RIG_DONORS[npcId]} '${rigDonor.name}' applied"
                } else if (OsrsNpcProbeTool.movementSeqs(n).isEmpty() && npcId in STATIC_NPCS) {
                    dropped += "npc $npcId: no OSRS movement sequences; static npc, rest pose kept (BAS without sequences)"
                } else if (OsrsNpcProbeTool.movementSeqs(n).isEmpty() && n.size == 1) {
                    // The OSRS definition carries no stand/walk sequences at all (e.g. the Deadman guards 6582/11203):
                    // the client then shows the model in its rest pose. 667 needs a BAS, so the humanoid default set
                    // proven by the Man pair (667 BAS 4 = OSRS Man 3106: 808/819/820/821/822) is applied - the same
                    // ids the OSRS Wizguard 14792 declares explicitly.
                    n.stand = 808
                    n.walk = 819
                    n.walk180 = 820
                    n.walkLeft = 821
                    n.walkRight = 822
                    dropped += "npc $npcId: no OSRS movement sequences; humanoid default set 808/819/820/821/822 applied"
                }
                val localModels = n.models.map { m -> local("npc_model", m) { modelCandidates.removeAt(0) }.also { put(ModelConvertTool.MODEL_INDEX, it, 0, OsrsModelConversion.convert(reader, m, dropped), "osrs npc model $m") } }
                val localHeads = n.chatheads.map { m -> local("npc_model", m) { modelCandidates.removeAt(0) }.also { put(ModelConvertTool.MODEL_INDEX, it, 0, OsrsModelConversion.convert(reader, m, dropped), "osrs npc model $m") } }
                val ownMovement = npcId in OWN_OSRS_MOVEMENT_NPCS
                val seqMap = OsrsNpcProbeTool.movementSeqs(n).values.distinct().associateWith { importSeq(it, ownMovement) }
                val movementKey = OsrsNpcProbeTool.movementSeqs(n).toString() + if (ownMovement) "#own$npcId" else ""
                val basBytes = encode667Bas(n) { seqMap.getValue(it) }
                val basId =
                    basBySet.getOrPut(movementKey) {
                        local("bas", npcId) { nextBas++ }.also { put(INDEX_CONFIG, GROUP_BAS, it, basBytes, "bas for osrs npc $npcId") }
                    }
                val localNpc =
                    if (nameOverride == null) {
                        local("npc", npcId) { nextNpc++ }
                    } else {
                        localIds.getOrPut("npc:$npcId#$nameOverride") { (nextNpc++).also { records += "npc_clone|$npcId#$nameOverride|$it" } }
                    }
                val npcBytes = encode667Npc(n, localModels.toIntArray(), localHeads.toIntArray(), basId, dropped)
                put(INDEX_NPC, localNpc ushr 7, localNpc and 0x7F, npcBytes, "osrs npc $npcId ${n.name}")
                plans += "PLAN npc $npcId '${n.name}' -> $localNpc bas=$basId models=${n.models.toList()}->$localModels heads=${n.chatheads.toList()}->$localHeads seqs=$seqMap ops=${n.ops.toList()}"
            }
            EXTRA_SEQS[batchName]?.forEach { seqId -> plans += "PLAN seq $seqId -> ${importSeq(seqId)}" }
        } finally {
            library.close()
            reader.close()
        }
        plans.forEach { println(it) }
        dropped.distinct().forEach { println("DROPPED $it") }
        val unique = mutations.distinctBy { it.describeLocation() }
        val transaction = CacheTransaction(targets = TARGETS, mutations = unique)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${unique.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        plan.filter { it.outcome == MutationOutcome.REPLACE }.forEach { println("  REPLACES ${it.mutation.describeLocation()} (${it.mutation.label}) in ${it.target}") }
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY_RUN records=${records.size}")
            return
        }
        val result = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("APPLIED transaction=${result.transactionId} writes=${result.applied} skipped=${result.skipped}")
        if (records.isNotEmpty()) {
            val block = StringBuilder()
            records.forEach { r ->
                val (kind, upstream, localId) = r.split('|')
                if (kind == "npc_clone") {
                    // A renamed clone: keep the numeric upstream id (existingFx needs an int) and record the name separately.
                    val (osrsId, name) = upstream.split('#', limit = 2)
                    block.append("  - fx_kind: npc_clone\n    upstream_fx_id: $osrsId\n    clone_name: \"$name\"\n    local_fx_id: $localId\n    status: IMPORTED_BY_OSRS_NPC_TOOL\n    transaction: ${transaction.id}\n")
                } else {
                    block.append("  - fx_kind: $kind\n    upstream_fx_id: $upstream\n    local_fx_id: $localId\n    status: IMPORTED_BY_OSRS_NPC_TOOL\n    transaction: ${transaction.id}\n")
                }
            }
            val text = assetMap.readText()
            assetMap.writeText(if (text.endsWith("\n")) text + block else "$text\n$block")
            println("ASSET_MAP appended ${records.size} npc import entries")
        }
    }
}
