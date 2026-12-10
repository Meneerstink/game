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

    class Profile(val name: String, val xp: IntArray) {
        fun level(skill: Int): Int = levelForXp(xp[skill])
        val totalXp: Long get() = SKILLS.sumOf { xp[it].toLong() }
        val totalLevel: Int get() = SKILLS.sumOf { level(it) }
        val combat: Int get() = combatLevel { level(it) }
    }

    class Snapshot(val profiles: List<Profile>) {
        private val byName = profiles.associateBy { key(it.name) }

        fun find(name: String): Profile? = byName[key(name)]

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
        val base = 0.25 * (level(Skills.DEFENCE) + level(Skills.CONSTITUTION) + floor(level(Skills.PRAYER) * 0.50) +
            floor(level(Skills.SUMMONING) * 0.50))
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
        return build(readSaves(dir), online).also { cached = it; cachedAt = now }
    }

    /** Forget the cached set (tests, and after a name change). */
    fun invalidate() { cached = null }

    fun live(p: Player): Profile = Profile(p.username, IntArray(SkillSet.DEFAULT_SKILL_COUNT) {
        p.skills.getCurrentXp(it).toInt()
    })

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
        return Profile(name.take(24), xp)
    }
}
