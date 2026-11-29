package gg.rsmod.plugins.content.activity.toa.ui

/**
 * N462: the 44 standard ToA invocations in enum 4664 order (OSRS cache 2686 enum 4664 -> structs; param 1160 name, 1161 category,
 * 1162 raid level, 1159 bit; ChatGPT-A N462-notities/toa/10-invocations.tsv). Category 15 (Blazing Tombs, Event/Leagues) is left out
 * like a normal OSRS world (CS2 6609/6749). Exclusive groups (only one at a time): Attempts 3, Time Limit 4, Helpful Spirit 5, Path
 * Level 6 (10-invocations.txt "SELECTIE"); requirements: Arterial Spray / Blood Thinners -> Not Just a Head, Overclocked 2 ->
 * Overclocked, Insanity -> Overclocked 2.
 */
object ToaInvocationTable {
    class Entry(val order: Int, val name: String, val category: Int, val raidLevel: Int, val bit: Int, val requires: String?)

    val ENTRIES: List<Entry> =
        listOf(
            Entry(0, "Try Again", 3, 5, 1, null), Entry(1, "Persistence", 3, 10, 2, null),
            Entry(2, "Softcore Run", 3, 15, 3, null), Entry(3, "Hardcore Run", 3, 25, 4, null),
            Entry(4, "Walk for It", 4, 10, 5, null), Entry(5, "Jog for It", 4, 15, 6, null),
            Entry(6, "Run for It", 4, 20, 7, null), Entry(7, "Sprint for It", 4, 25, 8, null),
            Entry(8, "Need Some Help?", 5, 15, 9, null), Entry(9, "Need Less Help?", 5, 25, 10, null),
            Entry(10, "No Help Needed", 5, 40, 11, null), Entry(11, "Walk the Path", 9, 50, 12, null),
            Entry(12, "Pathseeker", 6, 15, 13, null), Entry(13, "Pathfinder", 6, 40, 14, null),
            Entry(14, "Pathmaster", 6, 50, 15, null), Entry(15, "Quiet Prayers", 7, 20, 16, null),
            Entry(16, "Deadly Prayers", 7, 20, 17, null), Entry(17, "On a Diet", 8, 15, 18, null),
            Entry(18, "Dehydration", 8, 30, 19, null), Entry(19, "Overly Draining", 8, 15, 20, null),
            Entry(20, "Lively Larvae", 11, 5, 21, null), Entry(21, "More Overlords", 11, 15, 22, null),
            Entry(22, "Blowing Mud", 11, 10, 23, null), Entry(23, "Medic!", 11, 15, 24, null),
            Entry(24, "Aerial Assault", 11, 10, 25, null), Entry(25, "Not Just a Head", 12, 15, 26, null),
            Entry(26, "Arterial Spray", 12, 10, 27, "Not Just a Head"), Entry(27, "Blood Thinners", 12, 5, 28, "Not Just a Head"),
            Entry(28, "Upset Stomach", 12, 15, 29, null), Entry(29, "Double Trouble", 10, 20, 30, null),
            Entry(30, "Keep Back", 10, 10, 31, null), Entry(31, "Stay Vigilant", 10, 15, 32, null),
            Entry(32, "Feeling Special?", 10, 20, 33, null), Entry(33, "Mind the Gap!", 13, 10, 34, null),
            Entry(34, "Gotta Have Faith", 13, 10, 35, null), Entry(35, "Jungle Japes", 13, 5, 36, null),
            Entry(36, "Shaking Things Up", 13, 10, 37, null), Entry(37, "Boulderdash", 13, 10, 38, null),
            Entry(38, "Ancient Haste", 14, 10, 39, null), Entry(39, "Acceleration", 14, 10, 40, null),
            Entry(40, "Penetration", 14, 10, 41, null), Entry(41, "Overclocked", 14, 10, 42, null),
            Entry(42, "Overclocked 2", 14, 10, 43, "Overclocked"), Entry(43, "Insanity", 14, 50, 44, "Overclocked 2"),
        )

    private val EXCLUSIVE = setOf(3, 4, 5, 6)
    fun byName(name: String): Entry? = ENTRIES.firstOrNull { it.name == name }

    /** The OSRS toggle: activating drops the other one of an exclusive group; deactivating drops everything that required it. */
    fun toggle(selected: Set<String>, name: String): Set<String> {
        val e = byName(name) ?: return selected
        val out = selected.toMutableSet()
        if (name in out) {
            out -= name
            var changed = true
            while (changed) changed = out.removeAll(out.filter { n -> byName(n)?.requires?.let { it !in out } == true }.toSet())
        } else {
            if (e.requires != null && e.requires !in out) return selected
            if (e.category in EXCLUSIVE) out.removeAll(ENTRIES.filter { it.category == e.category }.map { it.name }.toSet())
            out += name
        }
        return out
    }

    fun raidLevel(selected: Set<String>): Int = selected.sumOf { byName(it)?.raidLevel ?: 0 }

    /** OSRS sprite (param 1297 on / 1298 off) - one icon per category, except the three category-8 restrictions (10-invocations.tsv). */
    fun icon(e: Entry, on: Boolean): Int {
        val pair = when (e.name) {
            "On a Diet" -> 4603 to 4627
            "Dehydration" -> 4597 to 4621
            "Overly Draining" -> 4604 to 4628
            else -> when (e.category) {
                3 -> 4592 to 4616; 4 -> 4593 to 4617; 5 -> 4594 to 4618; 6 -> 4595 to 4619; 7 -> 4596 to 4620; 9 -> 4598 to 4622
                10 -> 4588 to 4612; 11 -> 4587 to 4611; 12 -> 4590 to 4614; 13 -> 4589 to 4613; else -> 4591 to 4615
            }
        }
        return if (on) pair.first else pair.second
    }

    /** OSRS param 1299: attempts, time limit (ticks), helpful-spirit %, initial path levels, protection-prayer reduction %. */
    private val VALUE = mapOf(
        "Try Again" to 10, "Persistence" to 5, "Softcore Run" to 3, "Hardcore Run" to 1,
        "Walk for It" to 4000, "Jog for It" to 3500, "Run for It" to 3000, "Sprint for It" to 2500,
        "Need Some Help?" to 66, "Need Less Help?" to 33, "No Help Needed" to 10,
        "Pathseeker" to 1, "Pathfinder" to 2, "Pathmaster" to 3, "Quiet Prayers" to 10,
    )

    fun value(name: String): Int? = VALUE[name]

    /** TOA-INVOCATIONS Time Limit (Wiki Tombs of Amascut, invocation table): the chosen limit in ticks (param 1299) and the raid level
     *  lost when the party is too slow - Walk/Jog/Run/Sprint for It = -20/-30/-40/-50 (twice the invocation's own raid level). */
    class TimeLimit(val name: String, val ticks: Int, val penalty: Int) { val minutes: Int get() = ticks / 100 }
    fun timeLimit(selected: Set<String>): TimeLimit? = selected.firstNotNullOfOrNull { n ->
        byName(n)?.takeIf { it.category == 4 }?.let { TimeLimit(it.name, VALUE.getValue(it.name), it.raidLevel * 2) }
    }

    /** The two columns of [proc,toa_summary_string] (6757) for the Summary tab. */
    fun summary(selected: Set<String>): Pair<String, String> {
        var attempts = -1; var time = -1; var supplies = -1; var paths = -1; var prayer = 0
        var walk = "Disabled"; var food = "Enabled"; var healing = "Enabled"; var special = "Normal Cost"
        val rooms = IntArray(5)
        ENTRIES.filter { it.name in selected }.forEach { e ->
            val v = VALUE[e.name] ?: 0
            when (e.category) {
                3 -> attempts = maxOf(attempts, v); 4 -> time = maxOf(time, v); 5 -> supplies = maxOf(supplies, v); 6 -> paths = maxOf(paths, v)
                9 -> walk = "Enabled"; 7 -> prayer += v
                8 -> when (e.name) { "On a Diet" -> food = "Disabled"; "Dehydration" -> healing = "Disabled"; else -> special = "Use 100% of your energy." }
                in 10..14 -> rooms[e.category - 10]++
            }
        }
        val level = raidLevel(selected)
        val stat = minOf(level * 4 / 10, 500)
        val damage = minOf(level * 4 / 10, 150)
        fun pct(n: Int) = if (n > 0) "+$n%" else "Default"
        fun mods(n: Int) = if (n == 1) "1 Modifier" else "$n Modifiers"
        val seconds = time * 6 / 10
        val raid = "<col=ffffff>Raid Modifiers:</col><br><br>" +
            "Attempts Allowed: ${if (attempts > 0) attempts.toString() else "Unlimited"}<br>" +
            "Time Limit: ${if (time > 0) "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}" else "None"}<br>" +
            "Mid-Raid Supplies: ${when { supplies > 0 -> "$supplies% Available"; supplies == 0 -> "Not Available"; else -> "Fully Available" }}<br>" +
            "Initial Path Level Ups: ${when { paths > 1 -> "$paths Paths"; paths == 1 -> "1 Path"; else -> "No Paths" }}<br>" +
            "Mid-Raid Path Level Ups: $walk"
        val roomText = "<col=ffffff>Room Modifiers:</col><br><br>Akkha: ${mods(rooms[0])}<br>Kephri: ${mods(rooms[1])}<br>" +
            "Zebak: ${mods(rooms[2])}<br>Ba-Ba: ${mods(rooms[3])}<br>The Wardens: ${mods(rooms[4])}"
        val statText = "<col=ffffff>Stat Modifiers:</col><br><br>Enemy Hitpoints: ${pct(stat)}<br>Enemy Defence: ${pct(stat)}<br>" +
            "Enemy Accuracy: ${pct(stat)}<br>Enemy Damage: ${pct(damage)}<br>Prayer Effectiveness: ${100 - prayer}%"
        val combat = "<col=ffffff>Combat Restrictions:</col><br><br>Food: $food<br>Healing Potions: $healing<br>Special Attacks: $special"
        return "$raid<br><br>$roomText<br><br>" to "$statText<br><br>$combat"
    }

    /** Entry 0-149, Normal 150-299, Expert 300+ (10-invocations.txt MODES; CS2 toa_partydetails_sliding_action strings). */
    fun mode(level: Int): String = when { level < 150 -> "Entry"; level < 300 -> "Normal"; else -> "Expert" }
}
