package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.content.mechanics.pvp.AreaState

/**
 * The Quest Helper's side panel in the 78 Plugins sidebar (owner 2026-10-07 night run: "full RuneLite-style panel", the
 * RuneLite Quest Helper's QuestHelperPanel / QuestOverviewPanel / QuestStepPanel). The client only draws: every line comes
 * from the quest definitions here (FoundationQuests - one source, no quest text in the client), pushed on the HUD side
 * channel (ClientHud, at most [ClientHud.MAX_PAYLOAD] characters a message):
 *
 *  - `qhq|<slot>|<state>|<tracked>|<name>|<type>|<difficulty>|<points>|<meets>|<skills>|<optimal>|<ironman>|<release>` one row of
 *    the quest list per playable quest (state 0 not started, 1 in progress, 2 completed; type and difficulty = the ordinals of
 *    [QuestInfo]; meets 1 when every requirement is met; skills = the skill ids it asks for or rewards, comma separated; then its place in
 *    the three quest orders), then `qhqe` (the list is complete)
 *  - `qhb|<slot>|<state>|<stage>|<tracked>|<steps>|<travel>|<name>` an overview begins (stage 0 = not started; travel 1 when
 *    the panel may offer the quest travel), then `qhs|<kind>|<index>|<text>` lines and `qhe` (draw it). Kinds with a colour
 *    ([MET], [MISSING], [PLAIN]) as index: `req`, `rec` (recommended), `item`, `recitem`; without: `enemy`, `note`, `reward`,
 *    `wiki` (the page name); per step (index = step number, 0 = starting the quest): `section` (a new section begins at this
 *    step), `bring1` / `bring2` (an item, had / missing), `option` (recommended item), `step` (a long step is sent in several
 *    parts that the client joins), `danger`, `tip`
 *  - `qhn` no overview (the list is shown)
 *
 * The client asks with the command `questpanel list | view <slot> | track <slot> | stop | travel <slot>`.
 */
object QuestHelperPanel {
    /** The quest the panel shows when it is not the tracked one (never saved). */
    val VIEW = AttributeKey<Int>()
    private val SIGNATURE = AttributeKey<String>()
    private val LIST_SIGNATURE = AttributeKey<String>()

    private const val PART = 150

    /**
     * The row's state is the quest tab's state (SPELER-20261211-6/04): donor Zoinkwiz quest-helper QuestHelperQuest.java:868 asks the
     * quest list's status too. Its own stage alone missed what the quest list knows besides it - Recipe for Disaster is in progress
     * from the 51-70 bracket (its subquests) while its own steps are still 0.
     */
    fun state(player: Player, quest: ShortQuest): Int =
        when (gg.rsmod.plugins.content.quests.QuestStatus.state(player, quest.slot)) {
            gg.rsmod.plugins.content.quests.QuestStatus.State.COMPLETED -> 2
            gg.rsmod.plugins.content.quests.QuestStatus.State.IN_PROGRESS -> 1
            gg.rsmod.plugins.content.quests.QuestStatus.State.NOT_STARTED -> 0
        }

    /** The quest the overview shows: the one the player opened, else the tracked one, else none (the list). */
    fun shown(player: Player): ShortQuest? {
        val view = player.attr[VIEW]?.let { slot -> FoundationQuests.HELPERS.firstOrNull { it.slot == slot } }
        return view ?: QuestHelper.tracked(player)
    }

    /**
     * The panel's quest travel follows one rule: the hall's quest givers (some on the lounge's
     * balconies, e.g. the Archaeologist at 3156,3492,1) send players on from home - the Grand Exchange, any floor (its
     * Guarded enclosure, GuardedZones' GE edges z 3462..3518, x 3138..3190) - never as a free teleport out of anywhere else.
     */
    fun inHall(player: Player): Boolean {
        val t = player.tile
        return t.x in GE_MIN_X..GE_MAX_X && t.z in GE_MIN_Z..GE_MAX_Z
    }

    private const val GE_MIN_X = 3138
    private const val GE_MAX_X = 3190
    private const val GE_MIN_Z = 3462
    private const val GE_MAX_Z = 3518

    /** Where the quest's next travel goes (place, tile, npc to land beside), or null when it starts in the hall itself. */
    fun travelTarget(player: Player, quest: ShortQuest): Triple<String, Tile, Int?>? {
        if (quest.isFinished(player)) return null
        val stage = quest.stage(player)
        if (stage <= 0) {
            val tile = quest.startLocation ?: return null
            if (quest.startPlace == "the Grand Exchange hall") return null
            return Triple(quest.startPlace, tile, quest.startNpc)
        }
        val step = quest.helperStep(player, stage) ?: return null
        val place = step.place ?: return null
        val tile = step.location ?: return null
        if (place == "the Grand Exchange hall") return null
        return Triple(place, tile, step.npc.takeIf { step.fight == null })
    }

    internal fun clean(text: String): String = text.replace(Regex("<[^>]+>"), "").replace('|', '/').trim()

    /** Colours of a requirement line: green, red, or gray for what the server cannot check. */
    private const val PLAIN = 0
    private const val MET = 1
    private const val MISSING = 2

    private fun colour(met: Boolean) = if (met) MET else MISSING

    /**
     * Sends the overview again when anything it shows changed (or always with [force]), and the list when a row changed (always with
     * [list]: a login, the client starts empty). Both are compared as they are sent, so nothing they show can go stale.
     */
    fun push(player: Player, force: Boolean = false, list: Boolean = false) {
        if (!QuestHelper.enabled(player)) return
        val rows = rows(player)
        val rowKey = rows.joinToString("\n")
        if (list || player.attr[LIST_SIGNATURE] != rowKey) {
            player.attr[LIST_SIGNATURE] = rowKey
            rows.forEach { ClientHud.send(player, it) }
        }
        val shown = shown(player)
        val overview = if (shown == null) listOf("qhn") else overview(player, shown, shown == QuestHelper.tracked(player))
        val key = overview.joinToString("\n")
        if (!force && player.attr[SIGNATURE] == key) return
        player.attr[SIGNATURE] = key
        overview.forEach { ClientHud.send(player, it) }
    }

    /** Every playable quest, as RuneLite lists them (its filters are in the client). */
    private fun rows(player: Player): List<String> {
        val tracked = QuestHelper.tracked(player)
        return FoundationQuests.HELPERS.map { q ->
            val info = QuestHelperInfo.QUESTS[q.name]
            val skills = (q.needs.skills.map { it.first } + q.reward.xp.map { it.first }).distinct().joinToString(",")
            "qhq|${q.slot}|${state(player, q)}|${if (q == tracked) 1 else 0}|${clean(q.name)}|${info?.type?.ordinal ?: 1}|" +
                "${info?.difficulty?.ordinal ?: 0}|${points(q)}|${if (q.needs.met(player)) 1 else 0}|$skills|" +
                "${info?.optimal ?: LAST}|${info?.ironman ?: LAST}|${info?.release ?: LAST}"
        } + "qhqe"
    }

    private const val LAST = 999

    fun points(quest: ShortQuest): Int = gg.rsmod.plugins.content.quests.QuestList.ENTRIES.firstOrNull { it.slot == quest.slot }?.points ?: 0

    /** [text] in pieces of at most [size]: none starts or ends with a space, which the client would lose when it joins them. */
    internal fun parts(text: String, size: Int): List<String> {
        val out = mutableListOf<String>()
        var rest = text
        while (rest.isNotEmpty()) {
            var cut = minOf(size, rest.length)
            while (cut in 2 until rest.length && (rest[cut - 1] == ' ' || rest[cut] == ' ')) cut--
            out += rest.take(cut)
            rest = rest.drop(cut)
        }
        return out
    }

    private fun MutableList<String>.line(kind: String, index: Int, text: String) {
        parts(clean(text), PART).forEach { add("qhs|$kind|$index|$it") }
    }

    /** The open step as the player needs it now (O29: a route step can depend on what he carries), else the step as listed. */
    private fun step(player: Player, quest: ShortQuest, n: Int, stage: Int): QuestStep = (if (n == stage) quest.helperStep(player, quest.stage(player)) else null) ?: quest.steps[n - 1]

    /** RuneLite's items of [step] (of the whole quest with null): the line and whether the player has it - a passed step is done with it. */
    fun items(player: Player, quest: ShortQuest, step: Int?, stage: Int): List<Pair<String, Boolean>> {
        val needs = QuestHelperInfo.ITEMS[quest.name].orEmpty().filter { step == null || it.step == step }
        return needs.groupBy { it.text(player) }.map { (text, same) -> text to same.all { (it.step in 1 until stage) || stage > quest.steps.size || it.met(player) } }
    }

    internal fun overview(
        player: Player,
        quest: ShortQuest,
        tracked: Boolean,
    ): List<String> {
        val out = mutableListOf<String>()
        val stage = if (quest.isFinished(player)) quest.steps.size + 1 else quest.stepNumber(quest.stage(player))
        val travel = travelTarget(player, quest) != null && inHall(player)
        out += "qhb|${quest.slot}|${state(player, quest)}|$stage|${if (tracked) 1 else 0}|${quest.steps.size}|${if (travel) 1 else 0}|${clean(quest.name)}"
        val names = quest.needs.quests.toSet()
        quest.needs.lines(player).forEach { need ->
            val text =
                when {
                    !need.blocking -> need.text
                    need.text in names -> "Finished ${need.text}"
                    else -> need.text.removePrefix("level ").replace("Quest points", "Quest Points")
                }
            out.line("req", if (need.blocking) colour(need.met) else PLAIN, text)
        }
        // Owner 2026-10-10: the wiki's recommended level - advice, not a requirement.
        quest.recommendation?.let { out.line("rec", colour(it.met(player)), it.text.replaceFirstChar { c -> c.uppercase() }) }
        items(player, quest, null, stage).forEach { (text, met) -> out.line("item", colour(met), text) }
        quest.steps.flatMap { QuestHelperInfo.recommended(it) }.distinct().forEach { out.line("recitem", PLAIN, it) }
        quest.steps.forEachIndexed { i, step ->
            val fight = step.fight ?: return@forEachIndexed
            out.line("enemy", i + 1, "${fight.name.replaceFirstChar { it.uppercase() }} (level ${fight.level})")
            fight.chain.forEach { (id, _) -> player.world.definitions.getNullable(NpcDef::class.java, id)?.let { out.line("enemy", i + 1, it.name + if (it.combatLevel > 0) " (level ${it.combatLevel})" else "") } }
        }
        val rewards = QuestHelperInfo.OLD_REWARDS[quest.name] ?: quest.reward.lines
        val points = points(quest)
        if (points > 0 && rewards.none { "Quest Point" in it }) out.line("reward", 0, "$points Quest Point${if (points == 1) "" else "s"}")
        rewards.forEach { out.line("reward", 0, it) }
        out.line("section", 0, "Starting off")
        out.line("step", 0, startText(quest))
        var section: String? = null
        val dangerous = linkedSetOf<String>()
        for (n in 1..quest.steps.size) {
            val step = step(player, quest, n, stage)
            // The header follows the step as listed: an open route step elsewhere must not break its section in two.
            val place = quest.steps[n - 1].place?.replaceFirstChar { it.uppercase() } ?: section ?: quest.name
            if (place != section) out.line("section", n, place)
            section = place
            items(player, quest, n, stage).forEach { (text, met) -> out.line(if (met) "bring1" else "bring2", n, text) }
            QuestHelperInfo.recommended(step).forEach { out.line("option", n, it) }
            out.line("step", n, step.journal.joinToString(" "))
            val where = step.fight?.tile ?: step.location
            if (where != null && AreaState.isDangerous(where)) {
                out.line("danger", n, DANGER)
                dangerous += step.place ?: place
            }
            step.tip?.let { out.line("tip", n, it) }
        }
        dangerous.forEach { out.line("note", 0, "Other players can attack you at ${it.replace(Regex("^The "), "the ")}.") }
        out.line("wiki", 0, quest.name)
        out += "qhe"
        return out
    }

    const val DANGER = "Dangerous area: other players can attack you here."

    fun startText(quest: ShortQuest) = "Speak to ${quest.startNpcName} at ${quest.startPlace}."
}
