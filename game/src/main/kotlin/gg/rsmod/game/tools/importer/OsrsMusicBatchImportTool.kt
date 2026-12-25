package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * Owner 24-12-2026 (ZULRAH-GEEN-MUZIEK-2412): "veel gebieden hebben geen sounds alle osrs geimporteerde gebieden moeten gecontroleerd
 * worden op muziek". Of the 212 map squares imported from OSRS (OSRS_IMPORT_MASTER.yml "OSRS region import") 154 had no track at all:
 * the OSRS track of the square was never imported, so the previous song ran out and the tab showed "Playing:" with nothing.
 *
 * This adds the [TRACKS] in one [CacheTransaction] on both caches, the same way [OsrsMusicImportTool] adds one: the song bytes as-is
 * in index 6 (group [songGroup]) and the enums 1345 (name) / 1351 (song group) extended with [musicIndex]. Which track belongs to
 * which square: donor xrsps-typescript server/src/audio/music-data.json (from the OSRS Wiki music map), plus Alchemical Attack! (the
 * Hydra's room) and Coil (Zulrah's shrine) from the OSRS Wiki; the squares themselves are in data/cfg/music/music_by_region.yaml.
 * Every track was checked with the client's own MidiSong.computePrograms: all its instruments exist in the 667 cache (index 15) -
 * the client never starts a song with a missing instrument.
 *
 * Usage: `OsrsMusicBatchImportTool [--apply]`; a second run finds everything in place and changes nothing.
 */
object OsrsMusicBatchImportTool {
    class Track(val upstream: Int, val name: String)

    /** The first free song group (index 6) and music index (enums 1345 / 1351) after Box of Delights (1033 / 1032). */
    const val FIRST_SONG_GROUP = 1034
    const val FIRST_MUSIC_INDEX = 1033

    val TRACKS =
        listOf(
            Track(607, "Stuck in the Mire"),
            Track(597, "Newbie Farming"),
            Track(617, "Getting Down to Business"),
            Track(467, "Monkey Business"),
            Track(439, "Maws Jaws & Claws"),
            Track(609, "A Farmer's Grind"),
            Track(629, "Burning Desire"),
            Track(596, "Creeping Vines"),
            Track(635, "Ful to the Brim"),
            Track(440, "That Sullen Hall"),
            Track(445, "Rugged Terrain"),
            Track(488, "March of the Shayzien"),
            Track(628, "Servants of Strife"),
            Track(605, "On the Frontline"),
            Track(624, "The Forsaken Tower"),
            Track(706, "The Forests of Shayzien"),
            Track(446, "Dwarven Domain"),
            Track(704, "Out at the Mines"),
            Track(518, "Tempest"),
            Track(636, "A Walk in the Woods"),
            Track(449, "The Militia"),
            Track(695, "Military Life"),
            Track(477, "The Doors of Dinh"),
            Track(455, "Arcane"),
            Track(451, "Kourend the Magnificent"),
            Track(705, "Not a Moment of Relief"),
            Track(483, "Ice and Fire"),
            Track(694, "Beneath the Kingdom"),
            Track(456, "Country Jig"),
            Track(452, "The Forlorn Homestead"),
            Track(450, "Down by the Docks"),
            Track(472, "Darkly Altared"),
            Track(444, "Soul Fall"),
            Track(641, "Sarachnis"),
            Track(639, "A Forgotten Religion"),
            Track(433, "Thrall of the Serpent"),
            Track(421, "Troubled Waters"),
            Track(424, "Devils May Care"),
            Track(566, "It's not over 'til..."),
            Track(564, "Last King of the Yarasa"),
            Track(570, "The Maiden's Sorrow"),
            Track(580, "Dance of the Nylocas"),
            Track(584, "The Dark Beast Sotetseg"),
            Track(578, "Welcome to my Nightmare"),
            Track(598, "Alchemical Attack!"),
            Track(432, "Coil"),
            // LIJST 24-12 punt 8: Lithkren (square 6223) and the Abyssal Nexus (the Sire's squares) - same donor music-data.json.
            Track(527, "The Forsaken"),
            Track(441, "Invader"),
            // KOUREND-RESTEN-2512: the Karuulm Slayer Dungeon shuffles three tracks (OSRS Wiki), and the tracks of the dungeons of batch
            // 'kourend-dungeons': Chasm of Fire, Crabclaw Caves, Shayzien Crypts.
            Track(595, "Way of the Wyrm"),
            Track(608, "Kanon of Kahlith"),
            Track(499, "Darkness in the Depths"),
            Track(517, "Subterranea"),
            Track(551, "The Walking Dead"),
        )

    fun songGroup(i: Int) = FIRST_SONG_GROUP + i

    fun musicIndex(i: Int) = FIRST_MUSIC_INDEX + i

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.all { it == "--apply" }) { "Usage: OsrsMusicBatchImportTool [--apply]" }
        val tool = OsrsMusicImportTool
        val sha = { b: ByteArray -> CacheItemProbeTool.sha1(b) }
        val songs = ModernCacheReader(File(tool.SOURCE_CACHE)).use { reader ->
            TRACKS.map { reader.file(tool.MUSIC_INDEX_ID, it.upstream, 0) ?: error("OSRS song ${it.upstream} '${it.name}' missing") }
        }
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
        try {
            TRACKS.forEachIndexed { i, track ->
                val group = songGroup(i)
                val now = if (library.index(tool.MUSIC_INDEX_ID).archive(group) == null) null else library.data(tool.MUSIC_INDEX_ID, group, 0)
                if (now != null && now.contentEquals(songs[i])) return@forEachIndexed
                check(now == null) { "index 6 group $group holds a different song - pick new groups" }
                mutations += CacheMutation(tool.MUSIC_INDEX_ID, group, 0, songs[i], "osrs song ${track.upstream} '${track.name}' -> group $group", expectedCurrentSha1 = null)
            }
            val names = library.data(tool.ENUM_INDEX_ID, tool.NAMES_ENUM ushr 8, tool.NAMES_ENUM and 0xFF)!!
            val groups = library.data(tool.ENUM_INDEX_ID, tool.GROUPS_ENUM ushr 8, tool.GROUPS_ENUM and 0xFF)!!
            var newNames = names
            var newGroups = groups
            // withEntry keeps an identical entry and refuses a different one: a taken music index stops the run here.
            TRACKS.forEachIndexed { i, track ->
                newNames = tool.withEntry(newNames, musicIndex(i), tool.stringValue(track.name))
                newGroups = tool.withEntry(newGroups, musicIndex(i), tool.intValue(songGroup(i)))
            }
            if (!newNames.contentEquals(names)) {
                mutations += CacheMutation(tool.ENUM_INDEX_ID, tool.NAMES_ENUM ushr 8, tool.NAMES_ENUM and 0xFF, newNames, "enum ${tool.NAMES_ENUM} + ${TRACKS.size} track names", sha(names))
            }
            if (!newGroups.contentEquals(groups)) {
                mutations += CacheMutation(tool.ENUM_INDEX_ID, tool.GROUPS_ENUM ushr 8, tool.GROUPS_ENUM and 0xFF, newGroups, "enum ${tool.GROUPS_ENUM} + ${TRACKS.size} song groups", sha(groups))
            }
        } finally {
            library.close()
        }
        mutations.forEach { println("PLAN ${it.label}") }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the ${TRACKS.size} OSRS tracks are already in place")
            return
        }
        val transaction = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if ("--apply" !in args) {
            println("DRY RUN: pass --apply to write ${mutations.size} changes")
            return
        }
        val result = transaction.apply(plan)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        println("VERIFY_OK transaction=${result.transactionId} applied=${result.applied} journal=${result.journalDir}")
        val ledger = StringBuilder()
        TRACKS.forEachIndexed { i, track ->
            ledger.append("  - name: OSRS music track ${track.name}\n")
            ledger.append("    transaction: ${result.transactionId}\n")
            ledger.append("    source: OpenRS2 cache 2686 index 6 group ${track.upstream} (sha1 ${sha(songs[i])})\n")
            ledger.append("    music: { upstream_song_group: ${track.upstream}, local_song_group: ${songGroup(i)}, music_index: ${musicIndex(i)}, name: ${track.name} }\n")
            ledger.append("    enums: [${tool.NAMES_ENUM}, ${tool.GROUPS_ENUM}]\n")
        }
        val assetMap = File(FeroxImportTool.ASSET_MAP)
        val text = if (assetMap.exists()) assetMap.readText() else ""
        assetMap.writeText(if (text.isEmpty() || text.endsWith("\n")) text + ledger else "$text\n$ledger")
        println("ASSET_MAP appended ${TRACKS.size} music entries")
    }
}
