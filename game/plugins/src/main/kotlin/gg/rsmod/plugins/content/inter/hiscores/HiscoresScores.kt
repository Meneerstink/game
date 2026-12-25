package gg.rsmod.plugins.content.inter.hiscores

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.World
import gg.rsmod.game.tools.importer.OsrsUiWindowsPort as W
import gg.rsmod.plugins.content.quests.tab.KillCounts

/**
 * DMM-OSRS-GELIJK 46 (10-12): the scores of the OSRS hiscores sections Activities (enum_5625) and Bosses (enum_5626) from what
 * this server records - nothing invented:
 *  - a boss = the kills of every npc with that name (OSRS bossname; 'The ' ignored, case ignored), counted per fight as KillCounts
 *    does (Vet'ion/Calvar'ion second form, Kalphite Queen) - the same numbers the Collection Log and the kill-count message show;
 *  - Barrows Chests = barrows_chest_count, Chambers of Xeric = cox_completions, Tombs of Amascut = toa_completions, Tempoross = tempoross_kills,
 *    the chests of Obor and Bryophyta = the chests opened;
 *  - Clues = all clue tiers together (clue_completions_*), Collections Logged = unique Collection Log items.
 * What this server has no record of (Lunar Chests, challenge/expert modes, LMS, Soul Wars, ...) stays 0
 * = 'Rank: Unranked', as an OSRS account that never did it.
 */
object HiscoresScores {
    const val CLUES = 0
    const val COLLECTIONS_LOGGED = 2
    private val COUNTER_BOSSES = mapOf(
        "Barrows Chests" to "barrows_chest_count",
        "Chambers of Xeric" to "cox_completions",
        "Tombs of Amascut" to "toa_completions",
        "Tempoross" to "tempoross_kills",
        "Obor chests opened" to "obor_chest_opened",
        "Bryophyta chests opened" to "bryophyta_chest_opened",
    )
    /** OSRS rows whose kill is counted under another npc name here (the Grotesque Guardians' kill is Dusk's). */
    private val KILLED_AS = mapOf("Grotesque Guardians" to "Dusk")
    /** OSRS rows that are not npc kills (a chest, a delve level, a mode we do not have): no npc name match. */
    private val NOT_KILLS = setOf(
        "Lunar Chests", "Doom of Mokhaiotl: Deep delves", "The Fractured Archive",
        "Chambers of Xeric: Challenge Mode", "Theatre of Blood", "Theatre of Blood: Hard Mode", "Tombs of Amascut: Expert Mode",
        "The Gauntlet", "The Corrupted Gauntlet",
    )

    fun norm(name: String): String = name.trim().lowercase().removePrefix("the ")

    @Volatile private var bossIds: Array<IntArray>? = null
    @Volatile private var bossWorld: World? = null

    /** Per OSRS boss row: the npc ids of that name in our cache (empty = not in this game, or not counted by kills). */
    fun bossIds(world: World): Array<IntArray> {
        val known = bossIds
        if (known != null && bossWorld === world) return known
        val wanted = W.HISC_BOSSES_ORDER.withIndex()
            .filter { (_, row) -> row.first !in COUNTER_BOSSES && row.first !in NOT_KILLS }
            .associate { (k, row) -> norm(KILLED_AS[row.first] ?: row.first) to k }
        val found = Array(W.HISC_BOSSES_ORDER.size) { ArrayList<Int>() }
        for (id in world.definitions.getAllKeys(NpcDef::class.java)) {
            val name = world.definitions.getNullable(NpcDef::class.java, id)?.name ?: continue
            wanted[norm(name)]?.let { found[it] += id }
        }
        return Array(found.size) { found[it].toIntArray() }.also { bossIds = it; bossWorld = world }
    }

    fun fill(world: World, profiles: List<HiscoresData.Profile>) {
        val ids = runCatching { bossIds(world) }.getOrNull() ?: return
        profiles.forEach { fill(it, ids) }
    }

    fun fill(p: HiscoresData.Profile, ids: Array<IntArray>) {
        p.activities[CLUES] = HiscoresData.CLUE_KEYS.sumOf { p.counter(it).toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        p.activities[COLLECTIONS_LOGGED] = p.counter(HiscoresData.LOGGED)
        for ((k, row) in W.HISC_BOSSES_ORDER.withIndex()) {
            val counter = COUNTER_BOSSES[row.first]
            p.bosses[k] = if (counter != null) p.counter(counter) else kills(p, ids.getOrNull(k) ?: IntArray(0))
        }
    }

    /** KillCounts.ofNpcs on saved data: one count per fight (second forms), each npc id once. */
    fun kills(p: HiscoresData.Profile, ids: IntArray): Int =
        ids.map(KillCounts::completedForm).distinct().sumOf { (p.npcKills[it] ?: 0).toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}
