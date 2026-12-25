package gg.rsmod.plugins.content.inter.hiscores

import com.fasterxml.jackson.databind.ObjectMapper
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.skill.SkillSet
import gg.rsmod.game.service.serializer.json.JsonPlayerSerializer
import gg.rsmod.plugins.api.Skills
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.floor

/**
 * DMM-OSRS-GELIJK 03 (10-12): the data behind the in-game hiscores (OSRS 894, [HiscoresUi]). OSRS asks the Jagex hiscores web service
 * (request_hiscores); here it is the same public set as the website (site-publish/scripts/export-highscores.mjs): every save in
 * data/saves without an extension, privilege 0 only, xp per skill - with the live xp of the players online now on top of their save.
 * Ranks: by xp (OSRS), equal xp = the name order (OSRS: who got there first, which no save records). Overall = total xp, then total
 * level. Levels come from the xp ([proc,hiscores_xp_to_level]); combat = the formula this server shows above players (PlayerExt).
 * The set is read at most once per [TTL_MS] (one read of all saves, never on every click).
 */
object HiscoresData {
    /** Our skills in a fixed order (Dungeoneering is removed from the game, as on the website). */
    val SKILLS: List<Int> = (0 until SkillSet.DEFAULT_SKILL_COUNT).filter { it != SkillSet.DUNGEONEERING }

    const val TTL_MS = 60_000L

    /**
     * DMM-OSRS-GELIJK 46: besides the xp, the counters the Activities and Bosses sections read: npc kills per npc id ("npc_kill_counts",
     * NpcDeathAction), [COUNTERS] (saved int attributes) and [LOGGED] (unique Collection Log items). [HiscoresScores.fill] turns
     * them into [activities] / [bosses] (OSRS enum_5625 / enum_5626 order) once per snapshot.
     */
    class Profile(val name: String, val xp: IntArray, val npcKills: Map<Int, Int> = emptyMap(), val counters: Map<String, Int> = emptyMap()) {
        fun level(skill: Int): Int = levelForXp(xp[skill])
        val totalXp: Long get() = SKILLS.sumOf { xp[it].toLong() }
        val totalLevel: Int get() = SKILLS.sumOf { level(it) }
        val combat: Int get() = combatLevel { level(it) }
        fun counter(key: String): Int = counters[key] ?: 0
        var activities = IntArray(gg.rsmod.game.tools.importer.OsrsUiWindowsPort.HISC_ACTIVITIES_ORDER.size)
        var bosses = IntArray(gg.rsmod.game.tools.importer.OsrsUiWindowsPort.HISC_BOSSES_ORDER.size)
    }

    /** Saved int attributes the hiscores read (persistence keys of Barrows.CHEST_COUNT, CoxRewards/ToaChest.COMPLETIONS, ClueCompletions). */
    val CLUE_KEYS: List<String> = gg.rsmod.plugins.content.scrolls.ClueScrollTier.values().map { "clue_completions_${it.name.lowercase()}" }
    /** Chests of Obor and Bryophyta ("obor_chest_opened", ...). */
    private val CHEST_KEYS by lazy { gg.rsmod.plugins.content.bosses.giants.GiantLairs.ALL.map { "${it.key}_chest_opened" to it.opened } }
    val COUNTERS: List<String> = listOf("barrows_chest_count", "cox_completions", "toa_completions", "tempoross_kills") + CHEST_KEYS.map { it.first } + CLUE_KEYS
    /** Unique Collection Log items (CollectionLog.ATTR "collection_log", entries with a count). */
    const val LOGGED = "collection_log"

    class Snapshot(val profiles: List<Profile>) {
        private val byName = profiles.associateBy { key(it.name) }

        fun find(name: String): Profile? = byName[key(name)]

        /** OSRS rank by a score (activities, bosses, clue tiers): 0 = unranked (-1); equal score = the name order. */
        fun rankBy(p: Profile, score: (Profile) -> Int): Int {
            val mine = score(p)
            if (mine <= 0) return -1
            return 1 + profiles.count { o -> val s = score(o); s > mine || (s == mine && key(o.name) < key(p.name)) }
        }

        /** OSRS rank (1 = best) of [p] in [skill]; 0 xp = unranked (-1), as OSRS lists nobody without xp. */
        fun rank(p: Profile, skill: Int): Int {
            val mine = p.xp[skill]
            if (mine <= 0) return -1
            return 1 + profiles.count { o -> o.xp[skill] > mine || (o.xp[skill] == mine && key(o.name) < key(p.name)) }
        }

        fun overallRank(p: Profile): Int {
            val xp = p.totalXp
            val level = p.totalLevel
            return 1 + profiles.count { o ->
                o.totalXp > xp || (o.totalXp == xp && (o.totalLevel > level || (o.totalLevel == level && key(o.name) < key(p.name))))
            }
        }
    }

    @Volatile private var cached: Snapshot? = null
    @Volatile private var cachedAt = 0L
    private val mapper = ObjectMapper()

    fun key(name: String): String = name.trim().lowercase().replace('_', ' ')

    fun levelForXp(xp: Int): Int = SkillSet.getLevelForXp(xp.toDouble()).coerceIn(1, SkillSet.MAX_LVL)

    /** PlayerExt.calculateCombatLevel on base levels (melee / ranged / magic, the highest). */
    fun combatLevel(level: (Int) -> Int): Int {
        val base = 0.25 * (level(Skills.DEFENCE) + level(Skills.CONSTITUTION) + floor(level(Skills.PRAYER) * 0.50))
        val melee = floor(base + 0.325 * (level(Skills.ATTACK) + level(Skills.STRENGTH)))
        val ranged = floor(base + 0.325 * (floor(level(Skills.RANGED) * 0.50) + level(Skills.RANGED)))
        val magic = floor(base + 0.325 * (floor(level(Skills.MAGIC) * 0.50) + level(Skills.MAGIC)))
        return maxOf(melee, ranged, magic).toInt()
    }

    fun snapshot(world: World, now: Long = System.currentTimeMillis()): Snapshot {
        val c = cached
        if (c != null && now - cachedAt < TTL_MS) return c
        val dir = world.getService(JsonPlayerSerializer::class.java, searchSubclasses = true)?.savesDir
        val online = world.players.entries.filterNotNull().filter { it.privilege.id == 0 }.map { live(it) }
        return build(readSaves(dir), online).also { HiscoresScores.fill(world, it.profiles); cached = it; cachedAt = now }
    }

    /** Forget the cached set (tests, and after a name change). */
    fun invalidate() { cached = null }

    fun live(p: Player): Profile {
        val kills = HashMap<Int, Int>()
        runCatching { p.getNpcKillCounts() }.getOrNull()?.forEach { (id, n) -> id.toIntOrNull()?.let { kills[it] = n } }
        val counters = HashMap<String, Int>()
        counters["barrows_chest_count"] = p.attr[gg.rsmod.plugins.content.npcs.definitions.barrows.Barrows.CHEST_COUNT] ?: 0
        counters["cox_completions"] = p.attr[gg.rsmod.plugins.content.activity.cox.CoxRewards.COMPLETIONS] ?: 0
        counters["toa_completions"] = p.attr[gg.rsmod.plugins.content.activity.toa.ToaChest.COMPLETIONS] ?: 0
        counters["tempoross_kills"] = gg.rsmod.plugins.content.activity.tempoross.Tempoross.kills(p)
        CHEST_KEYS.forEach { (key, attr) -> counters[key] = p.attr[attr] ?: 0 }
        gg.rsmod.plugins.content.scrolls.ClueScrollTier.values().forEach {
            counters["clue_completions_${it.name.lowercase()}"] = gg.rsmod.plugins.content.scrolls.ClueCompletions.get(p, it)
        }
        counters[LOGGED] = logged(p.attr[gg.rsmod.plugins.content.quests.tab.CollectionLog.ATTR])
        return Profile(p.username, IntArray(SkillSet.DEFAULT_SKILL_COUNT) { p.skills.getCurrentXp(it).toInt() }, kills, counters)
    }

    /** Unique items in a Collection Log attribute ("item:count:kc;..."). */
    fun logged(text: String?): Int = gg.rsmod.plugins.content.quests.tab.CollectionLog.parse(text).count { it.value.count > 0 }

    /** Saves first, an online player replaces his own save (same name). */
    fun build(saves: List<Profile>, online: List<Profile>): Snapshot {
        val all = LinkedHashMap<String, Profile>()
        saves.forEach { all[key(it.name)] = it }
        online.forEach { all[key(it.name)] = it }
        return Snapshot(all.values.toList())
    }

    fun readSaves(dir: Path?): List<Profile> {
        if (dir == null || !Files.isDirectory(dir)) return emptyList()
        val out = ArrayList<Profile>()
        Files.list(dir).use { files ->
            files.filter { Files.isRegularFile(it) && !it.fileName.toString().contains('.') }.forEach { f ->
                parse(runCatching { Files.readAllBytes(f) }.getOrNull() ?: return@forEach)?.let(out::add)
            }
        }
        return out
    }

    /** One save -> a profile, or null for staff (privilege != 0) and broken / half-written saves (as the website). */
    fun parse(bytes: ByteArray): Profile? {
        val root = runCatching { mapper.readTree(bytes) }.getOrNull() ?: return null
        if (root.path("privilege").asInt(-1) != 0) return null
        val name = root.path("displayName").takeIf { it.isTextual }?.asText()?.takeIf { it.isNotBlank() } ?: return null
        val skills = root.path("skills").takeIf { it.isArray } ?: return null
        val xp = IntArray(SkillSet.DEFAULT_SKILL_COUNT)
        skills.forEach { s ->
            val id = s.path("skill").asInt(-1)
            if (id in xp.indices) xp[id] = s.path("xp").asDouble(0.0).toLong().coerceIn(0, SkillSet.MAX_XP.toLong()).toInt()
        }
        val attrs = root.path("attributes")
        val kills = HashMap<Int, Int>()
        attrs.path("npc_kill_counts").takeIf { it.isObject }?.fields()?.forEach { (id, n) ->
            val i = id.toIntOrNull()
            if (i != null && n.isNumber) kills[i] = n.asInt(0).coerceAtLeast(0)
        }
        val counters = HashMap<String, Int>()
        COUNTERS.forEach { k -> attrs.path(k).takeIf { it.isNumber }?.let { counters[k] = it.asInt(0).coerceAtLeast(0) } }
        counters[LOGGED] = runCatching { logged(attrs.path(LOGGED).takeIf { it.isTextual }?.asText()) }.getOrDefault(0)
        return Profile(name.take(24), xp, kills, counters)
    }
}
