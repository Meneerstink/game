package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.message.impl.IfCloseSubMessage
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.game.tools.importer.N108InterfaceImportTool
import gg.rsmod.game.tools.importer.N108InterfaceImportTool.DP
import gg.rsmod.game.tools.importer.N108InterfaceImportTool.I
import gg.rsmod.game.tools.importer.N108InterfaceImportTool.Q
import gg.rsmod.game.tools.importer.N108InterfaceImportTool.QP
import gg.rsmod.game.tools.importer.N108InterfaceImportTool.SUM
import gg.rsmod.game.tools.importer.N108InterfaceImportTool.TP
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets
import gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestWorld
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.quests.foundation.ChoiceGroup
import gg.rsmod.plugins.content.quests.foundation.QuestBrackets
import gg.rsmod.plugins.content.quests.foundation.QuestChoices
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.quests.foundation.QuestGuideUi
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.tab.QuestTabInfo.Subject

/**
 * The quest tab with four tabs (owner design 2026-10-24 GOEDGEKEURD 05, spec section C): 1 Quests (N103: only the Magic / Prayer /
 * Gear groups with their quests and requirements - every other quest is out of the list), 2 Deadman (N109: bracket, protection,
 * skull, kill grace, the three point balances, emblem, breach, chest), 3 Deadman Tasks (N104), 4 Drops & Collection Log. Every value
 * is read live from the game; while a panel shows, [refresh] runs every tick and sends only what changed (timers count down).
 */
object QuestTab {
    const val CONTAINER = N108InterfaceImportTool.CONTAINER
    const val QUEST_LIST_INTERFACE = 190

    /**
     * DIARIES-OSRS D2 (owner 27-11, ontwerp v4): left to right Deadman, Drops & Collection Log, Quests, Achievement Diaries (the green
     * gem). Deadman Tasks moved to the gameframe Tasks tab ([TASKS_TAB], pane 1056). The new tab is called DIARY because the saved name
     * "DIARIES" of before 2026-10-24 still means the Quests tab.
     */
    enum class Tab(val panel: Int) {
        DEADMAN(N108InterfaceImportTool.DEADMAN),
        DROPS(N108InterfaceImportTool.DROPS_LOG),
        QUESTS(N108InterfaceImportTool.QUESTS),
        DIARY(gg.rsmod.plugins.content.diaries.DiaryUi.INTERFACE),
        ;

        val index get() = ordinal
    }

    val SELECTED = AttributeKey<String>(persistenceKey = "quest_tab_selected")
    val DEFAULT = Tab.DEADMAN

    /** The classic quest list (190) is showing in the Quests tab instead of the groups. */
    private val CLASSIC = AttributeKey<Boolean>()
    private val QUEST_ROWS = AttributeKey<List<QuestRow>>()
    private val QUEST_EVENTS = AttributeKey<List<Pair<Boolean, Boolean>>>()

    val REFRESH_TIMER = TimerKey()

    private const val EVENTS_OP1 = 0x2

    /** Old names (GROUPS, QUEST_LIST, DIARIES before 2026-10-24) open the Quests tab. */
    fun selected(player: Player): Tab =
        when (val name = player.attr[SELECTED]) {
            null -> DEFAULT
            "GROUPS", "QUEST_LIST", "DIARIES" -> Tab.QUESTS
            "TASKS" -> Tab.DEADMAN // DIARIES-OSRS D2: Deadman Tasks has its own gameframe tab now
            else -> Tab.values().firstOrNull { it.name == name } ?: DEFAULT
        }

    fun isMounted(player: Player): Boolean = player.interfaces.isVisible(CONTAINER)

    fun select(player: Player, tab: Tab) {
        // A second click on Quests while the classic list shows goes back to the groups.
        if (tab == Tab.QUESTS && selected(player) == Tab.QUESTS) player.attr.remove(CLASSIC)
        player.attr[SELECTED] = tab.name
        player.attr.remove(POINTS_VIEW)
        if (isMounted(player)) mount(player)
    }

    fun mount(player: Player) {
        player.attr.remove(QUEST_EVENTS)
        val tab = selected(player)
        N108Ui.reset(player, CONTAINER)
        Tab.values().forEach { t ->
            val base = Q.tab(t.index)
            player.setInterfaceEvents(CONTAINER, base, -1..-1, EVENTS_OP1)
            N108Ui.hidden(player, CONTAINER, base + 1, t == tab)
            N108Ui.hidden(player, CONTAINER, base + 2, t != tab)
        }
        closeSlot(player, Q.BOX)
        Tab.values().forEach { N108Ui.reset(player, it.panel) }
        if (tab == Tab.QUESTS && player.attr[CLASSIC] == true) {
            player.openInterface(CONTAINER, Q.BOX, QUEST_LIST_INTERFACE, type = 1)
            player.setEvents(interfaceId = QUEST_LIST_INTERFACE, component = 18, to = 399, setting = 30)
        } else {
            player.openInterface(CONTAINER, Q.BOX, tab.panel, type = 1)
            when (tab) {
                Tab.QUESTS -> {
                    for (r in 0 until QP.ROWS) player.setInterfaceEvents(tab.panel, QP.row(r) + 1, -1..-1, EVENTS_OP1)
                    player.setInterfaceEvents(tab.panel, QP.FILTER, -1..-1, EVENTS_OP1)
                }
                Tab.DEADMAN -> listOf(DP.POINTS_HIT, DP.BRACKET_HIT, DP.BACK_HIT, DP.SIGILS_HIT).forEach { player.setInterfaceEvents(tab.panel, it, -1..-1, EVENTS_OP1) }
                Tab.DIARY -> for (r in 0 until gg.rsmod.plugins.content.diaries.DiaryUi.DY.ROWS) player.setInterfaceEvents(tab.panel, gg.rsmod.plugins.content.diaries.DiaryUi.DY.row(r) + gg.rsmod.plugins.content.diaries.DiaryUi.DY.HIT, -1..-1, EVENTS_OP1)
                Tab.DROPS -> SUMMARY_BUTTONS.forEach { player.setInterfaceEvents(tab.panel, SUM.id(it, SUM.K_HIT), -1..-1, EVENTS_OP1) }
            }
        }
        refresh(player)
        player.timers[REFRESH_TIMER] = 1
    }

    private fun closeSlot(player: Player, component: Int) {
        val hash = (CONTAINER shl 16) or component
        if (player.interfaces.isOccupied(CONTAINER, component)) {
            player.interfaces.close(CONTAINER, component)
            player.write(IfCloseSubMessage(hash))
        }
    }

    /** Sends what changed on the panel that is showing. False when the quest tab is not mounted. */
    fun refresh(player: Player): Boolean {
        if (!isMounted(player)) return false
        val tab = selected(player)
        if (player.interfaces.isVisible(INFO)) drawInfo(player)
        if (!player.interfaces.isVisible(tab.panel)) return true
        when (tab) {
            Tab.QUESTS -> drawQuests(player)
            Tab.DEADMAN -> drawDeadman(player)
            Tab.DIARY -> gg.rsmod.plugins.content.diaries.DiaryUi.draw(player)
            Tab.DROPS -> drawSummary(player)
        }
        return true
    }

    /** DIARIES-OSRS D2: the Deadman Tasks panel in the gameframe Tasks tab (pane 1056 slot, [gg.rsmod.plugins.api.InterfaceDestination.ACHIEVEMENTS_TAB]). */
    const val TASKS_TAB = N108InterfaceImportTool.TASKS

    /** Mount hook of the Tasks tab: the tier buttons' click events and the first draw. */
    fun mountTasksTab(player: Player) {
        N108Ui.reset(player, TASKS_TAB)
        for (t in 0 until 4) player.setInterfaceEvents(TASKS_TAB, TP.tier(t) + 7, -1..-1, EVENTS_OP1)
        refreshTasksTab(player)
    }

    /** Draws the Tasks tab when it is open (task progress, a finished task, the minute timer). */
    fun refreshTasksTab(player: Player) {
        if (player.interfaces.isVisible(TASKS_TAB)) drawTasks(player)
    }

    fun refreshDropsPanel(player: Player) {
        if (isMounted(player) && selected(player) == Tab.DROPS && player.interfaces.isVisible(Tab.DROPS.panel)) drawSummary(player)
    }

    // ================================================================== 1 Quests

    /**
     * The quests each choice quest asks for in OSRS / RS (wiki "Requirements"), shown under it when it is folded open - information
     * only (owner design): they turn green once the quest itself is done.
     */
    val REQUIREMENTS: Map<String, List<String>> =
        mapOf(
            "Desert Treasure" to listOf("The Dig Site", "Temple of Ikov", "The Tourist Trap", "Troll Stronghold", "Priest in Peril", "Waterfall Quest"),
            "Lunar Diplomacy" to listOf("The Fremennik Trials", "Lost City", "Rune Mysteries", "Shilo Village"),
            "Desert Treasure II" to listOf("Desert Treasure", "Secrets of the North", "Enakhra's Lament", "Temple of the Eye", "The Garden of Death", "Below Ice Mountain"),
            "Temple at Senntisten" to listOf("The Curse of Arrav", "Devious Minds", "Desert Treasure"),
            "King's Ransom" to listOf("Black Knights' Fortress", "Holy Grail", "Murder Mystery", "One Small Favour"),
            "Dragon Slayer II" to listOf("Legends' Quest", "Dream Mentor", "A Tail of Two Cats", "Animal Magnetism", "Ghosts Ahoy", "Bone Voyage", "Client of Kourend"),
            "Song of the Elves" to listOf("Mourning's End Part II", "Making History"),
            "Monkey Madness II" to listOf("Monkey Madness I", "Enlightened Journey", "The Eyes of Glouphrie", "Recipe for Disaster", "Troll Stronghold", "Watchtower"),
        )

    /**
     * DMM-TAB D3 (owner design 2026-11-20): one Quest List row. [kind] says what a click opens: a bracket header or storyline row
     * the Combat Brackets window on that bracket, a quest its overview; gaps and the "Other Quests" header do nothing.
     */
    class QuestRow(val kind: Int, val key: String, val text: String, val bracket: Int = -1)

    const val ROW_GAP = 0
    const val ROW_HEAD = 1
    const val ROW_QUEST = 2
    const val ROW_STORY = 3
    const val ROW_OTHER_HEAD = 4

    /** QUEST-FILTER-1812: a line of the 'no quests match' note (OSRS [proc,questlist_draw]: orange p12, nothing to click). */
    const val ROW_NOTE = 5

    /** OSRS questlist_draw: "There are no quests available that match your current filters.", in lines that fit the tab. */
    val NO_MATCH_LINES = listOf("There are no quests", "available that match", "your current filters.")

    private const val C_GREEN = "0dc10d"
    private const val C_YELLOW = "ffff00"
    private const val C_RED = "ff0000"
    private const val C_LATER = "968c78"
    private const val C_ORANGE = "ff981f"

    /** The old Filter toggle (hide completed quests, before 06-12); read once by [QuestListSettings.values]. */
    internal val HIDE_DONE = AttributeKey<Boolean>(persistenceKey = "quest_list_hide_done")

    /** The photo's names ("Monkey Madness I", "Dragon Slayer I") for the list entries named without the numeral. */
    fun display(name: String) =
        when (name) {
            "Monkey Madness" -> "Monkey Madness I"
            "Dragon Slayer" -> "Dragon Slayer I"
            else -> name
        }

    fun questRows(player: Player): List<QuestRow> {
        val legacy = !QuestBrackets.applies(player)
        val v = QuestListSettings.values(player)
        val headers = v[QuestListSettings.HIDE_HEADERS] == 0
        val sort = v[QuestListSettings.SORT]
        val out = ArrayList<QuestRow>()
        val inBrackets = HashSet<String>()
        fun state(name: String) =
            gg.rsmod.plugins.content.quests.QuestList.ENTRIES.firstOrNull { it.name == name }?.let { QuestStatus.state(player, it.slot) }
        // QUEST-FILTER-KNOP: 'lack the requirements' = the bracket is not reached yet, or a required quest is not done
        fun lacking(name: String, open: Boolean) = !open || REQUIREMENTS[name].orEmpty().any { state(it) != QuestStatus.State.COMPLETED }
        DeadmanBrackets.Bracket.values().forEach { bracket ->
            val step = QuestBrackets.step(bracket)
            val open = legacy || CombatBracketsUi.reached(player, bracket)
            // QUEST-FILTER-1812: OSRS [proc,questlist_draw] adds a header only before its first quest that is not hidden
            val group = ArrayList<QuestRow>()
            val quests = CombatBracketsUi.bracketQuests(bracket)
            inBrackets += quests
            // an RFD subquest (or a name without a quest entry) counts as done once its bracket is reached (it was always drawn green then)
            fun qState(q: String) =
                state(q).takeUnless { q.startsWith("RFD: ") } ?: (if (open) QuestStatus.State.COMPLETED else QuestStatus.State.NOT_STARTED)
            QuestListSettings.pin(v, QuestListSettings.sort(sort, quests, { it }, ::qState), ::qState).forEach { q ->
                val st = qState(q)
                val lack = st == QuestStatus.State.NOT_STARTED && lacking(q, open)
                val lackStats = st == QuestStatus.State.NOT_STARTED && QuestListSettings.lacksStats(player, q)
                if (QuestListSettings.hidden(v, q, st, lack, lackStats)) return@forEach
                group += QuestRow(ROW_QUEST, q, "<col=${QuestListSettings.hex(QuestListSettings.rowColour(v, st, lack, lackStats))}>${display(q)}</col>", bracket.ordinal)
            }
            val chosen = QuestBrackets.chosenOption(player, bracket)
            step.options.forEachIndexed { k, story ->
                inBrackets += story.quests
                val col =
                    when {
                        legacy -> C_GREEN
                        !open -> C_LATER
                        QuestBrackets.hasStoryline(player, bracket, k + 1) -> C_GREEN
                        chosen == null -> C_YELLOW
                        else -> C_RED
                    }
                group += QuestRow(ROW_STORY, story.label, "<col=$col>Story: ${story.label.substringBefore(" storyline")}</col>", bracket.ordinal)
            }
            if (group.isEmpty()) return@forEach
            if (headers) {
                if (out.isNotEmpty()) out += QuestRow(ROW_GAP, "", "")
                out += QuestRow(ROW_HEAD, bracket.name, "<col=$C_ORANGE>Combat ${bracket.levels.first} - ${bracket.levels.last}</col>", bracket.ordinal)
            }
            out += group
        }
        val otherRows = ArrayList<QuestRow>()
        val others = gg.rsmod.plugins.content.quests.QuestList.ENTRIES.filter { it.name !in inBrackets }.sortedBy { it.name.removePrefix("The ") }
        QuestListSettings.pin(v, QuestListSettings.sort(sort, others, { it.name }, { QuestStatus.state(player, it.slot) }), { QuestStatus.state(player, it.slot) }).forEach { e ->
            val st = QuestStatus.state(player, e.slot)
            val lack = st == QuestStatus.State.NOT_STARTED && lacking(e.name, true)
            val lackStats = st == QuestStatus.State.NOT_STARTED && QuestListSettings.lacksStats(player, e.name)
            if (QuestListSettings.hidden(v, e.name, st, lack, lackStats)) return@forEach
            otherRows += QuestRow(ROW_QUEST, e.name, "<col=${QuestListSettings.hex(QuestListSettings.rowColour(v, st, lack, lackStats))}>${e.name}</col>")
        }
        if (otherRows.isNotEmpty()) {
            if (headers) {
                if (out.isNotEmpty()) out += QuestRow(ROW_GAP, "", "")
                out += QuestRow(ROW_OTHER_HEAD, "", "<col=$C_ORANGE>Other Quests</col>")
            }
            out += otherRows
        }
        // OSRS questlist_draw: no quest left after the filters = only the orange note (the list itself is hidden there)
        if (out.none { it.kind == ROW_QUEST }) return NO_MATCH_LINES.map { QuestRow(ROW_NOTE, "", "<col=$C_ORANGE>$it</col>") }
        return out.take(QP.ROWS)
    }

    /** Bottom lines (owner design): what a DMM player wants to see first. */
    fun questSummary(player: Player): List<String> {
        val (have, total, stories, storyTotal) = questCounts(player)
        return listOf(
            "Your bracket: <col=ffffff>${bracketLabel(player)}</col>",
            "Unlocked: <col=ffffff>$have/$total</col>",
            "Storylines: <col=ffffff>$stories/$storyTotal</col>",
        )
    }

    /** Unlocked quests, all bracket quests, chosen storylines, all storylines (the Quest List's bottom lines, the Summary tab). */
    fun questCounts(player: Player): List<Int> {
        val legacy = !QuestBrackets.applies(player)
        var have = 0
        var total = 0
        var stories = 0
        var storyTotal = 0
        DeadmanBrackets.Bracket.values().forEach { b ->
            val n = CombatBracketsUi.bracketQuests(b).size
            total += n
            if (legacy || CombatBracketsUi.reached(player, b)) have += n
            if (QuestBrackets.step(b).options.isNotEmpty()) {
                storyTotal++
                if (legacy || QuestBrackets.chosenOption(player, b) != null) stories++
            }
        }
        return listOf(have, total, stories, storyTotal)
    }

    private fun drawQuests(player: Player) {
        val p = Tab.QUESTS.panel
        val rows = questRows(player)
        player.attr[QUEST_ROWS] = rows
        val world = player.world
        val fonts = ArrayList<Pair<Int, String>>()
        val large = QuestListSettings.get(player, QuestListSettings.TEXT_SIZE) == 1
        val shadow = !QuestListSettings.on(player, QuestListSettings.NO_SHADOWS)
        N108Ui.shadows(player, p, (0 until QP.ROWS).map { QP.row(it) to shadow })
        for (r in 0 until QP.ROWS) {
            val base = QP.row(r)
            val row = rows.getOrNull(r)
            val text = row?.text.orEmpty()
            N108Ui.hidden(player, p, base, text.isEmpty())
            if (row != null && text.isNotEmpty()) {
                val head = row.kind == ROW_HEAD || row.kind == ROW_OTHER_HEAD
                val font = if (head || large) "b12_full" else "p12_full"
                fonts += base to font
                N108Ui.text(player, p, base, N108Ui.fit(world, font, text, 150))
            }
            N108Ui.hidden(player, p, base + 1, row == null || row.kind == ROW_GAP || row.kind == ROW_OTHER_HEAD || row.kind == ROW_NOTE)
        }
        N108Ui.fonts(player, p, fonts)
        questSummary(player).forEachIndexed { k, line -> N108Ui.text(player, p, QP.BOTTOM_FIRST + k, line) }
        N108Ui.scroll(player, p, QP.LIST, QP.SCROLLBAR, maxOf(8 + rows.size * QP.ROW_H, QP.LIST_H))
    }

    fun questClick(player: Player, row: Int) {
        if (selected(player) != Tab.QUESTS || !player.interfaces.isVisible(Tab.QUESTS.panel)) return
        val clicked = player.attr[QUEST_ROWS]?.getOrNull(row) ?: return
        when (clicked.kind) {
            // SPELER-20261227-5: a header leads to the brackets page of the Info window, a storyline to its own choice.
            ROW_HEAD -> openInfo(player, Subject.BRACKETS)
            ROW_STORY -> {
                val bracket = DeadmanBrackets.Bracket.values()[clicked.bracket]
                val index = QuestBrackets.step(bracket).options.indexOfFirst { it.label == clicked.key }
                player.queue(gg.rsmod.game.model.queue.TaskPriority.STRONG) { gg.rsmod.plugins.content.quests.foundation.StorylineLamps.fromQuestList(this, bracket, index) }
            }
            ROW_QUEST -> QuestTabDetails.open(player, clicked.key)
        }
    }

    /** QUEST-FILTER-KNOP: the Filter button opens All Settings searching for the Quest List settings (OSRS script 5968 settings_search_override). */
    fun questFilter(player: Player) {
        if (selected(player) != Tab.QUESTS || !player.interfaces.isVisible(Tab.QUESTS.panel)) return
        gg.rsmod.plugins.content.inter.gameframe.AllSettings.open(player, search = "quest list")
    }

    // ================================================================== 2 Deadman

    /** m:ss of [ticks] game cycles (0.6 s). */
    fun clock(ticks: Int): String {
        val seconds = (ticks.coerceAtLeast(0) * 6L + 9) / 10
        val h = seconds / 3600
        val m = seconds % 3600 / 60
        val s = seconds % 60
        return if (h > 0) "$h:${"%02d".format(m)}:${"%02d".format(s)}" else "$m:${"%02d".format(s)}"
    }

    /**
     * The Deadman tab, design A3 (N288): the bracket box (combat XP and rare drops, no Fights line), protection / skull / kill grace
     * (the skull time exactly the DMM HUD's, N286), the three balances as rows with the whole number (N287) - no store opens from
     * here (N280) -, the Archaic Emblem row (a click = Info on the emblem), breach and chest.
     */
    /** DMM-TAB: the Deadman panel shows Points Info instead of the main state (owner design 2026-11-20). */
    private val POINTS_VIEW = AttributeKey<Boolean>()

    /** Points Info rows (owner design 2026-11-20): the balance, its name ("Donator Points" reads "78 Tokens") and how you earn it. */
    val POINTS_INFO =
        listOf(
            Triple(StoreCatalogue.Currency.DEADMAN, "Deadman Points", "PvP, bosses and tasks"),
            Triple(StoreCatalogue.Currency.DONATOR, "78 Tokens", "From the 78legacy.com store"),
            Triple(StoreCatalogue.Currency.LOYALTY, "Loyalty Points", "Daily login and objectives"),
        )

    /** "Next bracket: 84 / 91" and the bar's fill (0..[DP.FILL_W]); the last bracket reads "Max bracket", full. */
    fun nextBracket(player: Player): Pair<String, Int> {
        val bracket = DeadmanBrackets.of(player)
        val next = DeadmanBrackets.Bracket.values().getOrNull(bracket.ordinal + 1) ?: return "Max bracket" to DP.FILL_W
        val lo = bracket.levels.first
        val hi = next.levels.first
        val level = player.combatLevel.coerceIn(lo, hi)
        return "Next bracket: $level / $hi" to DP.FILL_W * (level - lo) / (hi - lo)
    }

    fun bracketLabel(player: Player): String = DeadmanBrackets.of(player).levels.let { "${it.first} - ${it.last}" }

    private fun drawDeadman(player: Player) {
        val p = Tab.DEADMAN.panel
        val info = player.attr[POINTS_VIEW] == true
        N108Ui.sprite(player, p, DP.BG, if (info) "zz_dm_points" else "zz_dm_main")
        N108Ui.text(player, p, DP.TITLE, if (info) "Points Info" else "78 Deadman")
        DP.MAIN.forEach { N108Ui.hidden(player, p, it, info) }
        DP.INFO.forEach { N108Ui.hidden(player, p, it, !info) }
        if (info) {
            POINTS_INFO.forEachIndexed { i, (currency, name, how) ->
                N108Ui.text(player, p, DP.info(i), name)
                N108Ui.text(player, p, DP.info(i) + 1, DeadmanTabValues.number(DeadmanTabValues.balance(player, currency)))
                N108Ui.text(player, p, DP.info(i) + 2, how)
            }
            return
        }
        N108Ui.text(player, p, DP.DP_VALUE, DeadmanTabValues.number(DeadmanTabValues.balance(player, StoreCatalogue.Currency.DEADMAN)))
        N108Ui.text(player, p, DP.BRK_VALUE, bracketLabel(player))
        val (bar, fill) = nextBracket(player)
        N108Ui.text(player, p, DP.BAR_TEXT, bar)
        N108Ui.pos(player, p, DP.FILL, fill - DP.FILL_W, 0)
    }

    /** The Points Info button / Back (owner: every button links through). */
    fun pointsInfo(player: Player, show: Boolean) {
        if (selected(player) != Tab.DEADMAN || !player.interfaces.isVisible(Tab.DEADMAN.panel)) return
        if (show) player.attr[POINTS_VIEW] = true else player.attr.remove(POINTS_VIEW)
        drawDeadman(player)
    }

    /** The Bracket Info button: the brackets page of the Info window. */
    fun bracketInfo(player: Player) {
        if (selected(player) != Tab.DEADMAN || !player.interfaces.isVisible(Tab.DEADMAN.panel)) return
        openInfo(player, Subject.BRACKETS)
    }

    /** The Sigils Info button: the Attuned Sigils window (SIGIL-INFO-UI, owner design 21-11). */
    fun sigilsInfo(player: Player) {
        if (selected(player) != Tab.DEADMAN || !player.interfaces.isVisible(Tab.DEADMAN.panel)) return
        gg.rsmod.plugins.content.mechanics.deadman.sigils.AttunedSigilsUi.open(player)
    }

    /** The point rows' currencies, top to bottom (design A3). */
    val POINT_CURRENCIES = listOf(StoreCatalogue.Currency.LOYALTY, StoreCatalogue.Currency.DONATOR, StoreCatalogue.Currency.DEADMAN)

    /** N286: the skull time exactly as the DMM HUD shows it ([DeadmanHud.skullText]), null without a skull timer. */
    fun skullTime(player: Player): String? = gg.rsmod.plugins.content.mechanics.pvp.DeadmanHud.skullText(player)

    private val DIRECTIONS = mapOf("north" to "N", "south" to "S", "east" to "E", "west" to "W", "north-east" to "NE", "north-west" to "NW", "south-east" to "SE", "south-west" to "SW")
    private val DIRECTION_PLACE = Regex("(?i)^(north-east|north-west|south-east|south-west|north|south|east|west) of (the )?(.+)$")
    private val OUTSIDE_PLACE = Regex("(?i)^outside (the )?(.+)$")

    /**
     * [place] as it fits [room] px of p11: as it is; else its short form ("East of the Rimmington mine" -> "Rimmington mine (E)",
     * "Outside the Al Kharid bank" -> "Al Kharid bank"); else cut with "...".
     */
    fun placeLabel(world: gg.rsmod.game.model.World, place: String, room: Int): String {
        if (N108Ui.p11(world, place) <= room) return place
        val short =
            DIRECTION_PLACE.find(place)?.let { m -> "${m.groupValues[3].replaceFirstChar { it.titlecase() }} (${DIRECTIONS.getValue(m.groupValues[1].lowercase())})" }
                ?: OUTSIDE_PLACE.find(place)?.let { m -> m.groupValues[2].replaceFirstChar { it.titlecase() } }
                ?: place
        return N108Ui.fitP11(world, short, room)
    }

    /** The Deadman Emblem row (design A3; named like the item since the owner chose A 2026-10-24 - it read "Archaic Emblem"): the Info window on the emblem - tier, value and more. */
    fun emblemClick(player: Player) = openInfo(player, Subject.EMBLEM)

    /** The Info subjects of the point rows, top to bottom ([POINT_CURRENCIES]). */
    val POINT_SUBJECTS = listOf(Subject.LOYALTY, Subject.DONATOR, Subject.DEADMAN)

    /** A point row (owner 2026-10-24: "ja"): the Info window on those points - what they are for and how you earn them. */
    fun pointClick(player: Player, row: Int) {
        openInfo(player, POINT_SUBJECTS.getOrNull(row) ?: return)
    }

    fun eventMap(player: Player, event: Int) {
        val tile =
            if (event == 0) {
                DeadmanBreach.active?.sites?.firstOrNull()?.spawners?.firstOrNull()
            } else {
                DeadmanChestWorld.activeTimed()?.tile
            } ?: return
        WorldMapPoint.open(player, tile)
    }

    // ================================================================== 3 Deadman Tasks

    private fun drawTasks(player: Player) {
        val p = TASKS_TAB
        // DMM-TASKS-OVERLAP: levels and emblem tiers reached since the last task event complete before the tab is drawn
        // (they showed as 1000/1000 under 'Closest to done' without points).
        runCatching { DeadmanTasks.check(player) }.onFailure { gg.rsmod.game.model.Trace.crash("deadman tasks draw", it) }
        val world = player.world
        val earned = DeadmanTasks.earned(player)
        val right = "${N108Ui.number(earned)} DP"
        N108Ui.text(player, p, N108InterfaceImportTool.P_RIGHT, right)
        N108Ui.pos(player, p, TP.SKULL, 179 - N108Ui.p11(world, right) - 3 - N108Ui.width("dm_redskull13"), 4)
        DeadmanTasks.Tier.values().forEachIndexed { i, tier ->
            val base = TP.tier(i)
            val total = DeadmanTasks.tierTasks(tier).size
            val done = DeadmanTasks.tierDone(player, tier)
            N108Ui.text(player, p, base + 5, "$done/$total")
            val fill = if (total == 0) 0 else N108InterfaceImportTool.TIER_FILL * done / total
            N108Ui.pos(player, p, base + 4, fill - N108InterfaceImportTool.TIER_FILL, 0)
        }
        val closest = DeadmanTasks.closest(player)
        for (k in 0 until 4) {
            val base = TP.card(k)
            val task = closest.getOrNull(k)
            for (c in 0 until TP.CARD_STRIDE) if (c != 7) N108Ui.hidden(player, p, base + c, task == null)
            if (task == null) continue
            N108Ui.sprite(player, p, base, "tk_card_${task.tier.name.lowercase()}")
            N108Ui.item(player, p, base + 2, task.icon)
            N108Ui.text(player, p, base + 3, task.name)
            N108Ui.text(player, p, base + 4, "+${task.dp} <col=8fc78a>DP</col>")
            val have = DeadmanTasks.progress(player, task)
            N108Ui.text(player, p, base + 8, "$have/${task.target}")
            N108Ui.pos(player, p, base + 7, 108 * have / task.target - 108, 0)
        }
        N108Ui.hidden(player, p, TP.EMPTY, closest.isNotEmpty())
        if (closest.isEmpty()) N108Ui.text(player, p, TP.EMPTY, "Every Deadman Task is done!")
    }

    // ================================================================== 4 Character Summary (was Drops & Collection Log)

    /** The Summary boxes that are buttons: Quest List, Drop Viewer, Deadman Tasks, Collection Log. */
    val SUMMARY_BUTTONS = listOf(SUM.QUESTS, SUM.DROPS, SUM.TASKS, SUM.LOG)

    /** OSRS 'Time Played' of the Character Summary tab: "59 days, 8 hours", under a day "8 hours, 12 mins". */
    fun timePlayed(ticks: Int): String {
        val minutes = ticks.toLong() * 600 / 60_000
        val days = minutes / 1440
        val hours = minutes % 1440 / 60
        val mins = minutes % 60
        fun n(v: Long, unit: String) = "$v $unit${if (v == 1L) "" else "s"}"
        return if (days > 0) "${n(days, "day")}, ${n(hours, "hour")}" else "${n(hours, "hour")}, ${n(mins, "min")}"
    }

    /** The values of the Summary boxes in box order (null = no value): what [drawSummary] shows. */
    fun summaryValues(player: Player): List<String?> {
        val skills = player.skills
        val total = (0 until skills.maxSkills).sumOf { skills.getMaxLevel(it) }
        val quests = questCounts(player)
        var tasksDone = 0
        var tasksTotal = 0
        runCatching {
            DeadmanTasks.Tier.values().forEach { tier ->
                tasksTotal += DeadmanTasks.tierTasks(tier).size
                tasksDone += DeadmanTasks.tierDone(player, tier)
            }
        }
        val logTotal = runCatching { CollectionLogPages.allItems(player).size }.getOrDefault(0)
        val logGot = runCatching { CollectionLog.totalObtained(player) }.getOrDefault(0)
        val online = if (player.timers.exists(gg.rsmod.game.model.timer.TIME_ONLINE)) player.timers[gg.rsmod.game.model.timer.TIME_ONLINE] else 0
        return listOf(
            player.combatLevel.toString(),
            total.toString(),
            String.format(java.util.Locale.US, "%,d", skills.calculateTotalXp.toLong()),
            "${quests[0]}/${quests[1]}",
            null,
            "$tasksDone/$tasksTotal",
            "$logGot/$logTotal",
            timePlayed(online),
        )
    }

    /** The 667 gameframe's Stats tab icon (548:140): sprite and size. */
    const val STATS_TAB_ICON = 1818
    const val STATS_TAB_ICON_SIZE = 22

    private fun drawSummary(player: Player) {
        val p = Tab.DROPS.panel
        val world = player.world
        val values = summaryValues(player)
        N108Ui.text(player, p, SUM.NAME, player.username)
        for (box in 0 until SUM.BOXES) {
            val value = values[box] ?: continue
            val title = SUM.id(box, SUM.K_TITLE)
            val icon = SUM.id(box, SUM.K_ICON)
            when (box) {
                SUM.XP -> {
                    // OSRS create_thin with an icon: icon + 4 px + 'Total XP: value' centred as one group.
                    val x = SUM.thinIconX(N108Ui.p11(world, "Total XP: $value"))
                    N108Ui.pos(player, p, icon, x, SUM.thinIconY(box))
                    N108Ui.pos(player, p, title, x + 22, SUM.Y[box] + 2)
                    N108Ui.text(player, p, title, "Total XP: <col=0dc10d>$value</col>")
                }
                SUM.TIME -> N108Ui.text(player, p, title, "Time Played: <col=0dc10d>$value</col>")
                else -> {
                    // OSRS create_thick: the icon and the value centred as one group under the title.
                    val x = SUM.iconX(box, N108Ui.p11(world, value))
                    // SPELER-20261225-13 (owner 25-12 "moet de 667 icoon zijn ipv osrs"): Total Level shows the Stats tab's own icon, 22 px.
                    val big = box == SUM.TOTAL
                    if (big) N108Ui.graphic(player, p, icon, STATS_TAB_ICON, STATS_TAB_ICON_SIZE)
                    N108Ui.pos(player, p, icon, if (big) x - 2 else x, if (big) SUM.iconY(box) - 2 else SUM.iconY(box))
                    N108Ui.pos(player, p, SUM.id(box, SUM.K_VALUE), if (big) x + 24 else x + 22, SUM.valueY(box))
                    N108Ui.text(player, p, SUM.id(box, SUM.K_VALUE), value)
                }
            }
        }
    }

    // ------------------------------------------------------------------ Deadman Info window (N274, 1175)

    const val INFO = N108InterfaceImportTool.INFO

    private val INFO_SUBJECT = AttributeKey<Subject>()

    fun subjectLabel(subject: Subject, selected: Subject): String =
        if (subject == selected) "<col=ffffff>${QuestTabInfo.title(subject)}</col>" else QuestTabInfo.title(subject)

    /** The tabs with a way into the Info window: Deadman, and the bracket headers of the quest list. */
    private val INFO_FROM = setOf(Tab.QUESTS, Tab.DEADMAN)

    fun openInfo(player: Player, subject: Subject = Subject.LOYALTY) {
        if (selected(player).let { it !in INFO_FROM || !player.interfaces.isVisible(it.panel) }) return
        player.openInterface(INFO, InterfaceDestination.MAIN_SCREEN)
        N108Ui.reset(player, INFO)
        player.setInterfaceEvents(INFO, I.CLOSE, -1..-1, EVENTS_OP1)
        player.setInterfaceEvents(INFO, I.MAP, -1..-1, EVENTS_OP1)
        Subject.values().forEachIndexed { i, _ -> player.setInterfaceEvents(INFO, I.subject(i) + 3, -1..-1, EVENTS_OP1) }
        showSubject(player, subject)
    }

    fun showSubject(player: Player, subject: Subject) {
        if (!player.interfaces.isVisible(INFO)) return
        player.attr[INFO_SUBJECT] = subject
        drawInfo(player)
    }

    /** The open Info window: the list with the chosen subject lit, and its page (redrawn every tick: only changes are sent). */
    fun drawInfo(player: Player) {
        val subject = player.attr[INFO_SUBJECT] ?: Subject.LOYALTY
        val i = INFO
        Subject.values().forEachIndexed { k, s ->
            N108Ui.hidden(player, i, I.subject(k), s != subject)
            N108Ui.text(player, i, I.subject(k) + 2, subjectLabel(s, subject))
        }
        val page = QuestTabInfo.page(player, subject)
        N108Ui.sprite(player, i, I.BIG, "zi_big_${N108InterfaceImportTool.INFO_ICONS[subject.ordinal]}")
        N108Ui.text(player, i, I.NAME, subject.title)
        N108Ui.text(player, i, I.TAG, page.tag)
        // Fact rows (label left, value right) or the table (four columns, the player's own row lit); stripes on every other row.
        val table = page.table
        val rows = table?.size ?: page.facts.size
        for (r in 0 until I.ROWS) {
            val base = I.row(r)
            val y = I.ROW_Y + r * I.ROW_H
            if (r >= rows) {
                for (c in 0 until I.ROW_STRIDE) N108Ui.hidden(player, i, base + c, true)
                continue
            }
            val stripe = when {
                table != null && r == 0 -> "zi_th"
                table != null && r == page.highlight -> "zi_me"
                r % 2 == 0 -> "zi_stripe"
                else -> null
            }
            N108Ui.hidden(player, i, base, stripe == null)
            if (stripe != null) N108Ui.sprite(player, i, base, stripe)
            if (table != null) {
                val cells = table[r]
                val colour = when {
                    r == 0 -> "ff981f"
                    r == page.highlight -> "ffcf4a"
                    else -> "ffffff"
                }
                for (c in 0 until 4) {
                    val x = I.ROW_X + 6 + TABLE_COLUMNS[c]
                    N108Ui.pos(player, i, base + 1 + c, x, y)
                    N108Ui.size(player, i, base + 1 + c, (if (c < 3) TABLE_COLUMNS[c + 1] else I.ROW_W - 6) - TABLE_COLUMNS[c], I.ROW_H)
                    N108Ui.text(player, i, base + 1 + c, "<col=$colour>${cells.getOrElse(c) { "" }}</col>")
                    N108Ui.hidden(player, i, base + 1 + c, false)
                }
                N108Ui.hidden(player, i, base + I.R_VALUE, true)
            } else {
                val fact = page.facts[r]
                N108Ui.pos(player, i, base + 1, I.ROW_X + 6, y)
                N108Ui.size(player, i, base + 1, 200, I.ROW_H)
                N108Ui.text(player, i, base + 1, fact.label)
                N108Ui.hidden(player, i, base + 1, false)
                N108Ui.hidden(player, i, base + 2, true)
                N108Ui.hidden(player, i, base + 3, true)
                N108Ui.hidden(player, i, base + 4, true)
                N108Ui.text(player, i, base + I.R_VALUE, fact.value)
                N108Ui.hidden(player, i, base + I.R_VALUE, false)
            }
        }
        // The text under the rows, one empty row apart: in p12 when it fits the room left (N285, readability), else p11.
        val textY = I.ROW_Y + rows * I.ROW_H + 6
        N108Ui.pos(player, i, I.TEXT, I.TEXT_X, textY)
        N108Ui.size(player, i, I.TEXT, I.TEXT_W, I.TEXT_BOTTOM - textY)
        N108Ui.text(player, i, I.TEXT, page.text)
        N108Ui.fonts(player, i, listOf(I.TEXT to infoTextFont(player.world, page.text, I.TEXT_BOTTOM - textY)))
        // The live line and its map button.
        N108Ui.text(player, i, I.BAR_TEXT, page.bar)
        N108Ui.size(player, i, I.BAR_TEXT, if (page.map != null) I.MAP_X - I.BAR_X - 12 else I.ROW_W - 16, 26)
        N108Ui.hidden(player, i, I.MAP, page.map == null)
        N108Ui.hidden(player, i, I.MAP_TEXT, page.map == null)
    }

    /** The Info text's font: p12 when its lines (15 px each) fit [room], else p11. */
    fun infoTextFont(world: gg.rsmod.game.model.World, text: String, room: Int): String =
        if (N108Ui.lines(world, "p12_full", text, I.TEXT_W) * 15 <= room) "p12_full" else "p11_full"

    /** Column x (from the row's text start) of the Brackets table: Level, Combat XP, Skills XP, Drops. */
    private val TABLE_COLUMNS = intArrayOf(0, 112, 196, 270)

    /** "Show on map" in the Info window: the live place of the subject shown. */
    fun infoMap(player: Player) {
        if (!player.interfaces.isVisible(INFO)) return
        val subject = player.attr[INFO_SUBJECT] ?: return
        val tile = QuestTabInfo.page(player, subject).map ?: return
        WorldMapPoint.open(player, tile)
    }

    @Suppress("unused")
    private fun unused(g: ChoiceGroup, q: ShortQuest) = Unit
}
