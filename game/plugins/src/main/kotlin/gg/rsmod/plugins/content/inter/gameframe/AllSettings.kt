package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.message.handler.CtrlClickRun
import gg.rsmod.game.tools.importer.AllSettingsData
import gg.rsmod.game.tools.importer.AllSettingsData.Slot
import gg.rsmod.game.tools.importer.AllSettingsInterfaceImportTool
import gg.rsmod.game.tools.importer.AllSettingsKeywords
import gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.drops.DropNotifications
import gg.rsmod.plugins.content.mechanics.exchange.GrandExchangeInterface
import gg.rsmod.plugins.content.mechanics.exchange.ItemExaminePrice
import gg.rsmod.plugins.content.inter.report.ReportAbuseOsrs
import gg.rsmod.plugins.content.quests.tab.CollectionLog
import gg.rsmod.plugins.content.quests.tab.CollectionLogNotification
import gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig
import gg.rsmod.plugins.content.quests.tab.N108Ui
import gg.rsmod.plugins.content.quests.tab.QuestListSettings
import gg.rsmod.plugins.content.quests.tab.QuestTab

/**
 * SETTINGS-OSRS-ALLSETTINGS (owner 11-12 "precies OSRS" + "Het OSRS-venster" + "a en b ... bouw je ze exact na"): the OSRS All Settings
 * window (interface [AllSettingsData.INTERFACE_ID], built by AllSettingsInterfaceImportTool), opened by the All Settings button of the
 * Settings tab. Categories on the left (OSRS %settings_category, kept with the account), the rows of the chosen one on the right.
 * Group A rows ([AllSettingsData.WORKING]) are wired to the settings this server already has - the side panel (ControlsSettings),
 * ClientHudConfig (attack options, chat, Esc), Accept Aid, the drop warning and the client (volumes, brightness, zoom, scroll wheel,
 * layout: clientscripts, nothing on the server). Group B rows are drawn locked (OSRS grey) and say so when clicked.
 * "Hide locked" hides the locked rows (OSRS option_settings_declutter) and the client stacks the rest again (LAYOUT_SCRIPT).
 */
object AllSettings {
    private val D = AllSettingsData
    private const val IFACE = AllSettingsData.INTERFACE_ID
    private const val OP1 = 0x2

    /** Clientscript 1189 (component 0, hidden 1): only IF_SETHIDE. */
    const val HIDE_SCRIPT = 1189

    /** OSRS %settings_category: the category shown when the window opens (kept with the account). */
    private val CATEGORY = AttributeKey<Int>(persistenceKey = "allsettings_category")

    /** OSRS option_settings_declutter ("Hide locked"). */
    private val HIDE_LOCKED = AttributeKey<Boolean>(persistenceKey = "allsettings_hide_locked")
    private val LESS_INFO = AttributeKey<Boolean>(persistenceKey = "allsettings_less_info")

    /** The search term while the search page is shown (OSRS settings_search), else absent. */
    private val SEARCH = AttributeKey<String>()

    /** The row holders the client hides now (Hide locked + the search), so only the changes are sent. */
    private val HIDDEN_ROWS = AttributeKey<Set<Int>>()

    /** The OSRS setting id whose colour the colour picker shows, and the colour chosen in it. */
    private val PICKER_ROW = AttributeKey<Int>()
    private val PICKER_COLOUR = AttributeKey<Int>()

    /** OSRS settings_op_sound: a setting clicks (synth interface_select1), a locked one answers pillory_wrong with its message. */
    const val SOUND_CLICK = 2266
    const val SOUND_LOCKED = 2277

    /** Split private chat: 0 = in the chatbox, else the colour 1..18 it is drawn in (Chat Setup 982, settings_tab.plugin.kts). */
    private const val SPLIT_PRIVATE_VARP = 287

    /** OSRS Quest List toggles / dropdowns / colours -> the [QuestListSettings] value. */
    val QUEST_TOGGLES: Map<Int, Int> =
        mapOf(
            217 to QuestListSettings.HIDE_UNSTARTED,
            220 to QuestListSettings.HIDE_MINI,
            221 to QuestListSettings.HIDE_QUESTS,
            239 to QuestListSettings.HIDE_HEADERS,
            223 to QuestListSettings.NO_SHADOWS,
        )
    val QUEST_COLOURS: Map<Int, Int> =
        mapOf(
            224 to QuestListSettings.COLOUR_UNSTARTED,
            225 to QuestListSettings.COLOUR_IN_PROGRESS,
            226 to QuestListSettings.COLOUR_COMPLETED,
            227 to QuestListSettings.COLOUR_UNAVAILABLE,
        )

    /**
     * CHATKLEUREN-2912 (owner 29-12: "moet bij de zelfde plek zijn als waar je nu de chatkleuren kunt instellen"): the chat colours -> the client setting that
     * draws them (RspsChatColours). A click used to open the old Chat Setup window (982), which has eighteen colours for Friends Chat only.
     */
    val CHAT_COLOURS: Map<Int, String> =
        linkedMapOf(
            87 to "chatbox.opaquePublic",
            89 to "chatbox.opaquePrivate",
            97 to "chatbox.opaqueFriends",
            94 to "chatbox.opaqueBroadcast",
            101 to "chatbox.opaqueTrade",
            103 to "chatbox.opaqueChallenge",
            88 to "chatbox.transparentPublic",
            90 to "chatbox.transparentPrivate",
            98 to "chatbox.transparentFriends",
            95 to "chatbox.transparentBroadcast",
            102 to "chatbox.transparentTrade",
            104 to "chatbox.transparentChallenge",
            D.PET_OWN to "chatbox.petOwn",
            D.PET_ENEMY to "chatbox.petEnemy",
            D.PET_READY to "chatbox.petReady",
        )

    /** The chosen colour of a [D.COLOUR] row, of the quest list or of the chat. */
    fun colour(player: Player, osrs: Int): Int =
        QUEST_COLOURS[osrs]?.let { QuestListSettings.get(player, it) } ?: ClientHudConfig.get(player, CHAT_COLOURS.getValue(osrs)).toInt(16)

    private fun setColour(player: Player, osrs: Int, colour: Int) {
        QUEST_COLOURS[osrs]?.let { return setQuestList(player, it, colour) }
        ClientHudConfig.set(player, CHAT_COLOURS.getValue(osrs), QuestListSettings.hex(colour))
        ClientHudConfig.push(player)
    }

    private fun resetChatColours(player: Player, part: String) {
        CHAT_COLOURS.filterValues { it.startsWith("chatbox.$part") }.keys.forEach { ClientHudConfig.set(player, CHAT_COLOURS.getValue(it), QuestListSettings.hex(D.row(it).extra)) }
        ClientHudConfig.push(player)
        render(player)
    }

    private fun setQuestList(player: Player, setting: Int, value: Int) {
        QuestListSettings.set(player, setting, value)
        QuestTab.refresh(player)
    }

    private fun questDropdown(setting: Int, options: Int) =
        Dropdown(List(options) { true }, { p -> QuestListSettings.get(p, setting) }) { p, i -> setQuestList(p, setting, i) }

    /** "Show quests in progress / completed quests": always first (last) / use sorting setting / hide, stored as PINNED / 0 / HIDE. */
    private fun questStateDropdown(setting: Int) =
        Dropdown(List(3) { true }, { p -> QuestListSettings.STATE_OPTIONS.indexOf(QuestListSettings.get(p, setting)).coerceAtLeast(0) }) { p, i ->
            setQuestList(p, setting, QuestListSettings.STATE_OPTIONS[i])
        }

    /** The OSRS setting id of the dropdown that is open. */
    private val OPEN_DROPDOWN = AttributeKey<Int>()

    /** Drop item warning (OSRS Warnings > Items, ids 42 / 43): on by default, 30,000 coins (DropWarning.VALUE_THRESHOLD). */
    val DROP_WARNING = AttributeKey<Boolean>(persistenceKey = "warn_drop_item")
    val DROP_WARNING_VALUE = AttributeKey<Int>(persistenceKey = "warn_drop_value")

    fun dropWarning(player: Player): Boolean = player.attr[DROP_WARNING] ?: true

    fun dropWarningValue(player: Player): Long = (player.attr[DROP_WARNING_VALUE] ?: 30_000).toLong()

    /** OSRS 380 "Automatically smash empty vials" (off by default): the last dose leaves no vial (Potions.drinkAt; donor logic Zenyte-NR
     *  Drinkable, read only). SETTINGS-OSRS-ALLSETTINGS/16. */
    val SMASH_VIALS = AttributeKey<Boolean>(persistenceKey = "smash_vials")

    fun smashVials(player: Player): Boolean = player.attr[SMASH_VIALS] == true

    /** OSRS 296 "Deep Wilderness lever default option" (off by default): with the easy Wilderness Diary the Deserted Keep lever
     *  takes you to Edgeville instead of East Ardougne (OSRS Wiki, Lever (Deserted Keep); levers.plugin.kts). SETTINGS-OSRS-ALLSETTINGS/16. */
    val DEEP_LEVER_EDGEVILLE = AttributeKey<Boolean>(persistenceKey = "deep_lever_edgeville")

    fun deepLeverEdgeville(player: Player): Boolean = player.attr[DEEP_LEVER_EDGEVILLE] == true

    /** OSRS 312 "Player Trade options" (varbit tradeoption_disabled, on = shown, the default). Donor TSPS docs/settings.md:593-597: the
     *  server sends the "Trade with" player op at login and sends/removes it on the click. Others can still trade you. */
    val TRADE_OPTION_HIDDEN = AttributeKey<Boolean>(persistenceKey = "trade_option_hidden")
    const val TRADE_OPTION = "Trade with"
    const val TRADE_OPTION_SLOT = 4

    fun tradeOptionShown(player: Player): Boolean = player.attr[TRADE_OPTION_HIDDEN] != true

    private fun setTradeOption(player: Player, shown: Boolean) {
        player.attr[TRADE_OPTION_HIDDEN] = !shown
        if (shown) player.sendOption(TRADE_OPTION, TRADE_OPTION_SLOT) else player.removeOption(TRADE_OPTION_SLOT)
    }

    /**
     * SETTINGS-OSRS-ALLSETTINGS/16 (bouwer1 18-12): OSRS rows whose feature this client already has as a RuneLite-style plugin
     * (RspsHudTimers / RspsBuffTimers / RspsAntiDrag / HitmarkType) switch that plugin's ClientHudConfig key, the way 57 (Esc) does.
     * OSRS ids: 115 Anti Drag, 279 Max hit hitsplats, 124 Display buff bar (the Timers plugin as a whole), 125 Home teleport cooldown,
     * 129 Teleport block, 133 Imbued heart, 134 Vengeance cooldown, 135 Vengeance active, 136 Stamina, 141 Freeze, 144 Antifire,
     * 145 Anti-venom/poison, 5 Hitsplat tinting, 6 Special attack tooltip, 128 Tooltips for buffs, 82 Precise timing, 385 Deadman blighted overload (the Overload timer).
     */
    val HUD_TOGGLES: Map<Int, String> =
        mapOf(
            115 to "antidrag.enabled",
            279 to "opponent.showMaxHitHitsplats",
            5 to "opponent.hitsplatTinting",
            6 to "opponent.specialAttackTooltip",
            128 to "timers.showTooltips",
            82 to "timers.preciseTiming",
            124 to "timers.enabled",
            125 to "timers.showHomeMinigameTeleports",
            129 to "timers.showTeleblock",
            133 to "timers.showImbuedHeart",
            134 to "timers.showVengeance",
            135 to "timers.showVengeanceActive",
            136 to "timers.showStamina",
            141 to "timers.showFreezes",
            144 to "timers.showAntiFire",
            145 to "timers.showAntipoison",
            385 to "timers.showOverload",
            // ALLSETTINGS-BUGS-2212/05: carried out by the client (RspsOsrsSettings, RspsRegenMeter)
            50 to "controls.petOptionsLower",
            8 to "controls.dataOrbs",
            4 to "controls.prayerTooltips",
            3 to "controls.remainingXp",
            116 to "regenmeter.enabled",
            // Owner 28-12 "de chatbox en inventory moet transparant kunnen" (SPELER-20261228-6)
            2 to "chatbox.transparentSidePanel",
            11 to "chatbox.transparent",
        )

    /** OSRS Anti Drag works without a key held: switching it on also clears the plugin's "On shift only" (RuneLite default on). */
    fun hudToggleOn(player: Player, osrs: Int): Boolean =
        ClientHudConfig.bool(player, HUD_TOGGLES.getValue(osrs)) && (osrs != 115 || !ClientHudConfig.bool(player, "antidrag.onShiftOnly")) ||
            osrs in TRANSPARENT && !ClientHudConfig.bool(player, "chatbox.enabled")

    /** The sidebar's Chatbox entry switched off = both transparent (the plain 667 look). */
    private val TRANSPARENT = setOf(2, 11)

    fun setHudToggle(player: Player, osrs: Int, on: Boolean) {
        ClientHudConfig.set(player, HUD_TOGGLES.getValue(osrs), on.toString())
        if (osrs == 115 && on) ClientHudConfig.set(player, "antidrag.onShiftOnly", "false")
        if (osrs in TRANSPARENT && !on && !ClientHudConfig.bool(player, "chatbox.enabled")) {
            // the other of the two was drawn transparent as well: keep it that way
            ClientHudConfig.set(player, HUD_TOGGLES.getValue(13 - osrs), "true")
            ClientHudConfig.set(player, "chatbox.enabled", "true")
        }
        ClientHudConfig.push(player)
    }

    /** OSRS 236 "Anti Drag - Delay" in ms, "rounded to the nearest 20ms (max 5000)"; the plugin counts 20 ms client ticks. */
    fun antiDragDelayMs(player: Player): Int = (ClientHudConfig.get(player, "antidrag.dragDelay").toIntOrNull() ?: 30) * 20

    fun antiDragTicks(ms: Int): Int = (ms.coerceIn(0, 5000) + 10) / 20

    /** OSRS 66 "Minimum item value needed for Alchemy spells warning"; default 50,000 = owner 2026-09-18 (alchemy.plugin.kts). */
    val ALCH_WARNING_VALUE = AttributeKey<Int>(persistenceKey = "warn_alch_value")

    fun alchWarningValue(player: Player): Long = (player.attr[ALCH_WARNING_VALUE] ?: 50_000).toLong()

    /** OSRS 315 "Level-up pop-up notifications": 0 Disabled / 1 Show level only / 2 Show level & unlocks. Our window shows the
     *  level only (no unlock list), so 2 is not offered and the default here is 1 (the window as it always was). */
    val LEVEL_UP_POPUP = AttributeKey<Int>(persistenceKey = "level_up_popup")

    fun levelUpPopupDisabled(player: Player): Boolean = player.attr[LEVEL_UP_POPUP] == 0

    /** OSRS 61-64 "Show warning when casting: Dareeyak / Carrallanger / Annakarl / Ghorrock Teleport" (on by default;
     *  enum CARRALLANGAR). Stored as "off" so a missing value means on. */
    val WILD_SPELL_WARN_OFF: Map<Int, AttributeKey<Boolean>> = mapOf(
        61 to AttributeKey(persistenceKey = "warn_off_spell_dareeyak"),
        62 to AttributeKey(persistenceKey = "warn_off_spell_carrallangar"),
        63 to AttributeKey(persistenceKey = "warn_off_spell_annakarl"),
        64 to AttributeKey(persistenceKey = "warn_off_spell_ghorrock"),
    )

    private val WILD_SPELL_ROW = mapOf("DAREEYAK" to 61, "CARRALLANGAR" to 62, "ANNAKARL" to 63, "GHORROCK" to 64)

    /** OSRS 67-73 "Show warning when using tablet: ..." = the same switch as the tablet's own right-click Configure
     *  (teleport_tab.plugin.kts, attribute teletab_wild_warn_off_<item>, 1 = off; AttributeKey equality is by persistence key). */
    val TABLET_WARN_ITEM: Map<Int, Int> = mapOf(
        70 to gg.rsmod.plugins.api.cfg.Items.DAREEYAK_TELEPORT_TABLET,
        71 to gg.rsmod.plugins.api.cfg.Items.CARRALLANGER_TELEPORT_TABLET,
        72 to gg.rsmod.plugins.api.cfg.Items.ANNAKARL_TELEPORT_TABLET,
        73 to gg.rsmod.plugins.api.cfg.Items.GHORROCK_TELEPORT_TABLET,
        68 to gg.rsmod.plugins.api.cfg.Items.CEMETERY_TELEPORT_TABLET,
        69 to gg.rsmod.plugins.api.cfg.Items.WILDERNESS_CRABS_TELEPORT,
        67 to gg.rsmod.plugins.api.cfg.Items.ICE_PLATEAU_TELEPORT_TABLET,
    )

    fun tabletWarnKey(item: Int) = AttributeKey<Int>(persistenceKey = "teletab_wild_warn_off_$item")

    private fun tabletWarnOn(player: Player, osrs: Int) = (player.attr[tabletWarnKey(TABLET_WARN_ITEM.getValue(osrs))] ?: 0) == 0

    private fun setTabletWarn(player: Player, osrs: Int, on: Boolean) {
        player.attr[tabletWarnKey(TABLET_WARN_ITEM.getValue(osrs))] = if (on) 0 else 1
    }

    /** True when casting this teleport spell (enum name) must ask first. */
    fun wildSpellWarning(player: Player, spellName: String): Boolean {
        val row = WILD_SPELL_ROW[spellName] ?: return false
        return player.attr[WILD_SPELL_WARN_OFF.getValue(row)] != true
    }

    private fun packed(component: Int) = (IFACE shl 16) or component

    fun slot(osrs: Int): Slot = D.SLOTS.first { it.row.osrs == osrs && it.row.type != D.HEADER && it.row.type != D.TEXT }

    // ---- what the window can click ----
    fun clickable(): List<Int> =
        listOf(gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.CLOSE, D.LESS_INFO, D.HIDE_LOCKED, D.SEARCH_BAR, D.DROPDOWN_CLOSE) +
            D.CATEGORIES.indices.map { D.tab(it) + D.TAB_CLICK } +
            listOf(D.PICKER_CLOSE, D.PICKER_CANCEL, D.PICKER_SAVE) + (0 until D.PICKER_FIELDS).map { D.pickerField(it) + D.PICKER_FIELD_CLICK } +
            (0 until D.PICKER_SQUARES).map { D.pickerSquare(it) } +
            (0 until D.DROPDOWN_OPTIONS).map { D.dropdownOption(it) + 2 } +
            D.SLOTS.mapNotNull { click(it) }

    /** The component of a row that carries its op (null for headers, texts and sliders). */
    fun click(slot: Slot): Int? =
        when (slot.row.type) {
            D.TOGGLE -> slot.holder
            D.DROPDOWN -> slot.holder + D.DROPDOWN_CLICK
            D.INPUT -> slot.holder + D.INPUT_CLICK
            D.COLOUR -> slot.holder + D.COLOUR_CLICK
            D.BUTTON -> slot.first
            D.KEYBIND -> slot.first + D.KB_CLICK
            else -> null
        }

    fun isOpen(player: Player) = player.interfaces.isVisible(IFACE)

    /** Opens the window on the kept category, or on the search page for [search] (the quest list's gear: "quest list", as OSRS). */
    fun open(player: Player, search: String? = null) {
        ControlsSettings.closeList(player)
        player.openInterface(IFACE, InterfaceDestination.MAIN_SCREEN)
        clickable().forEach { player.setInterfaceEvents(IFACE, it, -1..-1, OP1) }
        listOf(OPEN_DROPDOWN, SEARCH, HIDDEN_ROWS, PICKER_ROW, PICKER_COLOUR).forEach { player.attr.remove(it) }
        N108Ui.reset(player, IFACE)
        val category = player.attr[CATEGORY] ?: 0
        if (category != 0) {
            drawTab(player, 0, false)
            drawTab(player, category, true)
        }
        D.CATEGORIES.indices.forEach { hideNow(player, D.categoryLayer(it), it != category) }
        render(player)
        if (player.attr[LESS_INFO] == true) applyInfoMode(player)
        if (player.attr[HIDE_LOCKED] == true) hideLockedText(player)
        if (search != null) startSearch(player, search) else layout(player)
        // client-side values: layout text, scroll-wheel box (sliders draw themselves on load)
        windowMode(player, 0)
        wheelBox(player, false)
    }

    /** Game client layout (mode 1 fixed, 2 resizable, 3 full screen; 0 = only draw) and the Full screen box: the client's own setting. */
    private fun windowMode(player: Player, mode: Int, toggleFullscreen: Boolean = false) {
        fun text(mode: Int) =
            player.runClientScript(ControlsSettingsInterfaceImportTool.LAYOUT_SCRIPT, mode, packed(slot(12).holder + D.DROPDOWN_VALUE))
        if (!toggleFullscreen) text(mode)
        player.runClientScript(
            D.FULLSCREEN_BOX_SCRIPT, if (toggleFullscreen) 1 else 0, packed(slot(241).holder + D.TOGGLE_BOX), D.toggleSprite(false, false), D.toggleSprite(true, false),
        )
        if (toggleFullscreen) text(0)
    }

    private fun wheelBox(player: Player, toggle: Boolean) {
        player.runClientScript(
            D.WHEEL_BOX_SCRIPT, if (toggle) 1 else 0, packed(slot(13).holder + D.TOGGLE_BOX), D.toggleSprite(false, false), D.toggleSprite(true, false),
        )
    }

    /**
     * Hides / shows a component before the next clientscript runs. The client queues IF_SETHIDE until the end of its cycle but runs a
     * clientscript at once, so a script that measures (LAYOUT_SCRIPT) would still see the old state after setComponentHidden.
     */
    private fun hideNow(player: Player, component: Int, hidden: Boolean) {
        player.runClientScript(HIDE_SCRIPT, packed(component), if (hidden) 1 else 0)
    }

    /**
     * Shows the rows of the chosen category - or, on the search page, every row that matches the term under its category's headers -
     * and stacks them again (OSRS re-populate), scrolled to the top.
     */
    private fun layout(player: Player) {
        if (player.attr[LESS_INFO] == true) player.setComponentHidden(IFACE, D.INFO_POPUP, true)
        val term = player.attr[SEARCH]
        val hidden = hiddenRows(player.attr[HIDE_LOCKED] == true, term)
        val before = player.attr[HIDDEN_ROWS] ?: emptySet()
        (hidden - before).forEach { hideNow(player, it, true) }
        (before - hidden).forEach { hideNow(player, it, false) }
        player.attr[HIDDEN_ROWS] = hidden
        val shown = if (term == null) listOf(player.attr[CATEGORY] ?: 0) else foundCategories(hidden)
        D.CATEGORIES.indices.forEach { hideNow(player, D.categoryLayer(it), it !in shown) }
        val note = if (term == null) null else if (term.isBlank()) SEARCH_HELP else if (shown.isEmpty()) SEARCH_NOTHING else null
        player.setComponentHidden(IFACE, D.SEARCH_NOTE, note == null)
        if (note != null) player.setComponentText(IFACE, D.SEARCH_NOTE, note)
        shown.forEach { category ->
            val range = D.categoryRange(category)
            player.runClientScript(D.LAYOUT_SCRIPT, packed(D.categoryLayer(category)), packed(range.first), packed(range.last), 1, -1, -1)
        }
        player.runClientScript(
            D.STACK_SCRIPT, packed(D.categoryLayer(0)), packed(D.categoryLayer(D.CATEGORIES.lastIndex)), packed(D.SETTINGS), packed(D.SCROLLBAR),
        )
    }

    // ---- search (OSRS settings_search, texts of settings_populate_settings) ----
    const val SEARCH_HELP =
        "<br><br>To search for a setting, type what setting you are looking for.<br>The menu will update based on what you have typed into " +
            "the search bar.<br><br>You can press the DEL key to clear your current search text.<br><br>To cancel the search, select one of the settings tabs."
    const val SEARCH_NOTHING = "<br><br>Could not find any settings that match what you are looking for.<br><br>Try searching for something else."

    /** True when [term] (lower case) is in the row's OSRS search words, name, description, section header or category. */
    fun matches(row: AllSettingsData.Row, section: String, term: String): Boolean =
        listOf(AllSettingsKeywords.WORDS[row.osrs] ?: "", row.name.lowercase(), row.description.lowercase(), section.lowercase(), D.CATEGORIES[row.category].lowercase())
            .any { term in it }

    /** The row holders to hide for [hideLocked] and the search [term] (null = no search page): a section without rows goes as a whole. */
    fun hiddenRows(hideLocked: Boolean, term: String?): Set<Int> {
        if (!hideLocked && term == null) return emptySet()
        val word = term?.trim()?.lowercase()
        val hidden = mutableSetOf<Int>()
        val section = mutableListOf<Slot>()
        val rows = mutableListOf<Slot>()
        fun flush() {
            val title = section.firstOrNull { it.row.type == D.HEADER }?.row?.name ?: ""
            val byHolder = rows.groupBy { it.holder }
            val gone =
                byHolder.filterValues { slots ->
                    (hideLocked && slots.all { D.locked(it.row) }) || (word != null && (word.isEmpty() || slots.none { matches(it.row, title, word) }))
                }.keys
            hidden += gone
            if (word?.isEmpty() == true || (byHolder.isNotEmpty() && gone.size == byHolder.size)) section.forEach { hidden += it.holder }
            section.clear()
            rows.clear()
        }
        for (slot in D.SLOTS) {
            when (slot.row.type) {
                D.HEADER -> {
                    flush()
                    section += slot
                }
                D.TEXT -> section += slot
                else -> rows += slot
            }
        }
        flush()
        return hidden
    }

    private fun foundCategories(hidden: Set<Int>): List<Int> =
        D.CATEGORIES.indices.filter { c -> D.SLOTS.any { it.row.category == c && it.holder !in hidden } }

    /** A click on the search bar: every tab goes dark and all typing goes to the bar (client RspsUi `field`, `::uisearch`). */
    fun startSearch(player: Player, term: String = "") {
        if (pickerOpen(player)) return
        closeDropdown(player)
        if (player.attr[SEARCH] == null) drawTab(player, player.attr[CATEGORY] ?: 0, false)
        player.attr[SEARCH] = term
        typing(player, true)
        layout(player)
    }

    /** `::uisearch`: what is in the bar now; false when this window is not searching. */
    fun search(player: Player, term: String): Boolean {
        if (!isOpen(player) || player.attr[SEARCH] == null) return false
        if (player.attr[SEARCH] == term) return true
        closeDropdown(player)
        player.attr[SEARCH] = term
        layout(player)
        return true
    }

    private fun typing(player: Player, on: Boolean) {
        val term = player.attr[SEARCH] ?: ""
        if (on) {
            N108Ui.field(player, IFACE, D.SEARCH_TEXT, D.SEARCH_BAR, -1, -1, "", term, typing = true)
        } else {
            N108Ui.fieldOff(player)
            player.setComponentText(IFACE, D.SEARCH_TEXT, term)
        }
    }

    // ---- categories ----
    private fun drawTab(player: Player, category: Int, shown: Boolean) {
        val t = D.tab(category)
        (0 until 9).forEach {
            player.setComponentHidden(IFACE, t + it, !shown)
            player.setComponentHidden(IFACE, t + D.TAB_OTHER + it, shown)
        }
        player.setComponentHidden(IFACE, t + D.TAB_CLICK, shown)
        player.runClientScript(D.SET_COLOUR_SCRIPT, packed(t + D.TAB_TEXT), AllSettingsInterfaceImportTool.ORANGE)
    }

    fun selectCategory(player: Player, category: Int) {
        if (category !in D.CATEGORIES.indices || pickerOpen(player)) return
        closeDropdown(player)
        val old = player.attr[CATEGORY] ?: 0
        val searching = player.attr[SEARCH] != null
        if (old == category && !searching) return
        player.attr[CATEGORY] = category
        if (searching) {
            player.attr.remove(SEARCH)
            typing(player, false)
        } else {
            drawTab(player, old, false)
        }
        drawTab(player, category, true)
        layout(player)
    }

    // ---- values ----
    private fun toggleOn(player: Player, osrs: Int): Boolean =
        when (osrs) {
            206 -> ControlsSettings.skullPrevention(player)
            57 -> ClientHudConfig.bool(player, "keybinding.escCloses")
            59 -> player.getVarp(ControlsSettings.ACCEPT_AID_VARP) != 0
            42 -> dropWarning(player)
            171 -> player.attr[CollectionLog.POPUP] == true
            185 -> player.attr[gg.rsmod.plugins.content.mechanics.afk.AfkLogout.NOTIFIER] == true
            311 -> player.attr[PRECISE_COMBAT_LEVEL] == true
            372 -> player.attr[ReportAbuseOsrs.PLAYER_REPORT_OPTIONS] != false
            33 -> player.attr[MUSIC_UNLOCK_MESSAGE] != false
            35 -> player.getVarp(SPLIT_PRIVATE_VARP) > 0
            38 -> DropNotifications.lootOn(player)
            40 -> DropNotifications.untradeableOn(player)
            85 -> player.attr[gg.rsmod.plugins.content.quests.tab.CollectionLog.NOTIFY] != false
            41 -> player.attr[gg.rsmod.plugins.content.quests.tab.KillCounts.FILTER_BOSS_KC] == true
            205 -> player.attr[gg.rsmod.plugins.content.mechanics.trading.ACCEPT_TRADE_DELAY] == true
            234 -> player.attr[ItemExaminePrice.SHOW_GE] == true
            235 -> player.attr[ItemExaminePrice.SHOW_ALCHEMY] == true
            297 -> player.attr[GrandExchangeInterface.WARN_HIGH_BUY_PRICE] == true
            298 -> player.attr[GrandExchangeInterface.WARN_LOW_SELL_PRICE] == true
            61, 62, 63, 64 -> player.attr[WILD_SPELL_WARN_OFF.getValue(osrs)] != true
            67, 68, 69, 70, 71, 72, 73 -> tabletWarnOn(player, osrs)
            253 -> !player.attr.has(gg.rsmod.game.model.attr.DISABLE_LEVER_WARNING)
            380 -> smashVials(player)
            296 -> deepLeverEdgeville(player)
            312 -> tradeOptionShown(player)
            255 -> player.attr[gg.rsmod.plugins.content.areas.home.FeroxExitWarning.NO_WARNING] != true
            115, 279, 124, 125, 129, 133, 134, 135, 136, 141, 144, 145, 385, 5, 6, 128, 82, 50, 8, 4, 3, 116, 2, 11 -> hudToggleOn(player, osrs)
            217, 220, 221, 239, 223 -> QuestListSettings.on(player, QUEST_TOGGLES.getValue(osrs))
            else -> false
        }

    /** A dropdown here: its OSRS options, which of them this server has, the chosen one and what a choice does. */
    private class Dropdown(val available: List<Boolean>, val current: (Player) -> Int, val choose: (Player, Int) -> Unit)

    private val ATTACK = ControlsSettings.ATTACK_VALUES

    private val DROPDOWNS: Map<Int, Dropdown> =
        mapOf(
            // Friend Login/Logout messages: Timeout / On / Off (no timeout here)
            44 to Dropdown(listOf(false, true, true), { p -> if (ClientHudConfig.bool(p, "chatbox.friendLogin")) 1 else 2 }) { p, i ->
                ClientHudConfig.set(p, "chatbox.friendLogin", (i == 1).toString())
            },
            // Chat timestamps: Off / On (Server time) / On (Local time) - the client's timestamps are local time
            119 to Dropdown(listOf(true, false, true), { p -> if (ClientHudConfig.bool(p, "chatbox.timestamps")) 2 else 0 }) { p, i ->
                ClientHudConfig.set(p, "chatbox.timestamps", (i == 2).toString())
            },
            // AFK logout timer: 5..30 minutes, all here (eigenaar 11-12 19:4x)
            438 to Dropdown(List(gg.rsmod.plugins.content.mechanics.afk.AfkLogout.OPTIONS.size) { true }, { p ->
                gg.rsmod.plugins.content.mechanics.afk.AfkLogout.optionIndex(p)
            }) { p, i -> gg.rsmod.plugins.content.mechanics.afk.AfkLogout.choose(p, i) },
            // Level-up pop-up notifications: Disabled / Show level only / (Show level & unlocks - no unlock list here)
            315 to Dropdown(listOf(true, true, false), { p -> if (levelUpPopupDisabled(p)) 0 else 1 }) { p, i ->
                if (i <= 1) p.attr[LEVEL_UP_POPUP] = i
            },
            55 to attackDropdown(ControlsSettings.PLAYER_ATTACK, 5),
            56 to attackDropdown(ControlsSettings.NPC_ATTACK, 4),
            // Game client layout: the client switches (LAYOUT_SCRIPT); full screen stands where OSRS has the modern layout (owner 22-12)
            12 to Dropdown(listOf(true, true, true), { -1 }) { p, i -> windowMode(p, i + 1) },
            207 to Dropdown(List(4) { true }, { p -> p.attr[CtrlClickRun.MODE] ?: CtrlClickRun.ALWAYS }) { p, i -> p.attr[CtrlClickRun.MODE] = i },
            214 to questDropdown(QuestListSettings.SORT, 6),
            215 to questDropdown(QuestListSettings.LACK_REQS, 3),
            216 to questDropdown(QuestListSettings.LACK_STATS, 3),
            218 to questStateDropdown(QuestListSettings.HIDE_IN_PROGRESS),
            219 to questStateDropdown(QuestListSettings.HIDE_COMPLETED),
            222 to questDropdown(QuestListSettings.TEXT_SIZE, 2),
        )

    /** Keybind entries (OSRS 16..29): the fourteen keys of ClientHudConfig.KEYBIND_KEYS for the tab's "keybinding.<tab>". */
    private fun keybindDropdown(tab: String) =
        Dropdown(List(D.KEYBIND_OPTIONS.size) { true }, { p -> keybindIndex(p, tab) }) { p, i ->
            ClientHudConfig.set(p, "keybinding.$tab", ClientHudConfig.KEYBIND_KEYS[i])
        }

    private fun keybindIndex(player: Player, tab: String): Int =
        ClientHudConfig.KEYBIND_KEYS.indexOf(ClientHudConfig.get(player, "keybinding.$tab")).coerceAtLeast(0)

    private fun dropdown(osrs: Int): Dropdown? = DROPDOWNS[osrs] ?: D.KEYBIND_TAB[osrs]?.let { keybindDropdown(it) }

    /** The option texts of a row's dropdown (a keybind entry: enum 3506). */
    private fun options(row: AllSettingsData.Row): List<String> = if (row.type == D.KEYBIND) D.KEYBIND_OPTIONS else row.options

    /** The arrow of a row's dropdown box (scrollbar_v2,1; scrollbar_v2,0 while its list is open, as OSRS). */
    private fun arrow(slot: Slot): Int = if (slot.row.type == D.KEYBIND) slot.first + D.KB_ARROW else slot.holder + D.DROPDOWN_ARROW

    private fun attackDropdown(key: String, options: Int) =
        Dropdown(List(options) { it < ATTACK.size }, { p -> ATTACK.indexOf(ClientHudConfig.get(p, key)).coerceAtLeast(0) }) { p, i ->
            ClientHudConfig.set(p, key, ATTACK[i])
        }

    fun render(player: Player) {
        for (slot in D.SLOTS) {
            val row = slot.row
            if (D.locked(row)) continue
            when (row.type) {
                D.TOGGLE -> if (row.osrs != 13 && row.osrs != 241) player.setComponentSprite(IFACE, slot.holder + D.TOGGLE_BOX, D.toggleSprite(toggleOn(player, row.osrs), false))
                D.DROPDOWN -> {
                    val current = DROPDOWNS[row.osrs]?.current?.invoke(player) ?: -1
                    if (current >= 0) player.setComponentText(IFACE, slot.holder + D.DROPDOWN_VALUE, row.options[current])
                }
                D.INPUT ->
                    when (row.osrs) {
                        43 -> player.setComponentText(IFACE, slot.holder + D.INPUT_VALUE, coins(dropWarningValue(player)))
                        39 -> player.setComponentText(IFACE, slot.holder + D.INPUT_VALUE, coins(DropNotifications.lootValue(player)))
                        66 -> player.setComponentText(IFACE, slot.holder + D.INPUT_VALUE, coins(alchWarningValue(player)))
                        280 -> player.setComponentText(IFACE, slot.holder + D.INPUT_VALUE, ClientHudConfig.get(player, "opponent.maxHitThreshold"))
                        236 -> player.setComponentText(IFACE, slot.holder + D.INPUT_VALUE, "%,d ms".format(antiDragDelayMs(player)))
                        389 -> {
                            val at = gg.rsmod.plugins.content.mechanics.run.RunEnergy.reenableAt(player)
                            player.setComponentText(IFACE, slot.holder + D.INPUT_VALUE, if (at == 0) row.wide.substringBefore('|') else "$at")
                        }
                    }
                D.COLOUR -> {
                    val colour = colour(player, row.osrs)
                    N108Ui.colour(player, IFACE, slot.holder + D.COLOUR_SWATCH, colour)
                    // The example under a combat pet row, in the chosen colour.
                    if ("<col=" in row.description) {
                        val example = row.description.replace(Regex("<col=[0-9a-f]{6}>"), "<col=${QuestListSettings.hex(colour)}>")
                        player.setComponentText(IFACE, slot.holder + D.ROW_DESC, example)
                    }
                }
                D.KEYBIND ->
                    player.setComponentText(IFACE, slot.first + D.KB_TEXT, D.KEYBIND_OPTIONS[keybindIndex(player, D.KEYBIND_TAB.getValue(row.osrs))])
            }
        }
        // the locked rows show OSRS's defaults
        for (slot in D.SLOTS.filter { D.locked(it.row) }) {
            val row = slot.row
            when (row.type) {
                D.DROPDOWN -> player.setComponentText(IFACE, slot.holder + D.DROPDOWN_VALUE, row.wide)
                D.INPUT -> player.setComponentText(IFACE, slot.holder + D.INPUT_VALUE, row.wide.substringBefore('|'))
            }
        }
    }

    /** OSRS input value text: "1 coin", "30,000 coins", the empty text at 0. */
    private fun coins(value: Long): String = if (value == 1L) "1 coin" else "%,d coins".format(value)

    // ---- clicks ----
    fun clickRow(player: Player, slot: Slot) {
        val row = slot.row
        if (pickerOpen(player)) return
        if (D.locked(row)) {
            closeDropdown(player)
            player.playSound(SOUND_LOCKED)
            player.message("This setting is not available yet.")
            return
        }
        player.playSound(SOUND_CLICK)
        when (row.type) {
            D.TOGGLE -> {
                closeDropdown(player)
                toggle(player, row.osrs)
            }
            D.DROPDOWN, D.KEYBIND -> openDropdown(player, slot)
            D.INPUT -> {
                closeDropdown(player)
                if (row.osrs == 43) {
                    ask(player, "Enter the minimum item value for the drop warning:") { player.attr[DROP_WARNING_VALUE] = it }
                }
                if (row.osrs == 39) {
                    ask(player, "Enter the minimum item value for loot notifications:") { player.attr[DropNotifications.LOOT_VALUE] = it }
                }
                if (row.osrs == 66) {
                    ask(player, "Enter the minimum item value for the Alchemy spells warning:") { player.attr[ALCH_WARNING_VALUE] = it }
                }
                if (row.osrs == 236) {
                    ask(player, "Enter the Anti Drag delay in milliseconds (0-5000, rounded to 20 ms):") {
                        ClientHudConfig.set(player, "antidrag.dragDelay", antiDragTicks(it).toString())
                        ClientHudConfig.push(player)
                    }
                }
                if (row.osrs == 280) {
                    ask(player, "Enter the lowest max hit that gets a max hit hitsplat (2-500):") {
                        ClientHudConfig.set(player, "opponent.maxHitThreshold", it.coerceIn(2, 500).toString())
                        ClientHudConfig.push(player)
                    }
                }
                if (row.osrs == 389) {
                    ask(player, "Enter the run energy at which running re-enables (0-100, 0 = do not enable):") {
                        player.attr[gg.rsmod.plugins.content.mechanics.run.RunEnergy.REENABLE_AT] = it.coerceIn(0, 100)
                    }
                }
            }
            D.COLOUR -> {
                closeDropdown(player)
                openPicker(player, row.osrs)
            }
            D.BUTTON -> {
                closeDropdown(player)
                button(player, row.osrs)
            }
        }
    }

    /**
     * ALLSETTINGS-BUGS-2212/02 + 04: asks for a number while the window stays open. A STANDARD queue waits until every main-screen
     * window is closed (PawnQueueTaskSet.isPaused), so the answer was only read after closing All Settings; WEAK is what the bank's
     * Withdraw-X uses. Escape / clicking away answers -1: then the old value stays (it used to become 0).
     */
    private fun ask(player: Player, prompt: String, store: (Int) -> Unit) {
        player.queue(TaskPriority.WEAK) {
            // the search bar takes every key while it types: it waits for the answer
            val searching = player.attr[SEARCH] != null
            if (searching) typing(player, false)
            val value = inputInt(prompt)
            if (value >= 0) store(value)
            if (!isOpen(player)) return@queue
            if (searching && player.attr[SEARCH] != null) typing(player, true)
            if (value >= 0) render(player)
        }
    }

    // ---- the colour picker (OSRS interface 288; AllSettingsInterfaceImportTool.picker) ----
    fun pickerOpen(player: Player) = player.attr[PICKER_ROW] != null

    private fun openPicker(player: Player, osrs: Int) {
        if (player.attr[SEARCH] != null) typing(player, false)
        val colour = colour(player, osrs)
        player.attr[PICKER_ROW] = osrs
        player.setComponentText(IFACE, D.PICKER_TITLE, "Colour picker - ${D.row(osrs).name}")
        N108Ui.colour(player, IFACE, D.PICKER_CURRENT + 1, colour)
        player.setComponentText(IFACE, D.PICKER_CURRENT + 3, QuestListSettings.hex(colour))
        N108Ui.colour(player, IFACE, D.pickerSquare(D.PICKER_COLOURS.size), D.row(osrs).extra)
        pick(player, colour)
        player.setComponentHidden(IFACE, D.PICKER, false)
    }

    /** The new colour: its square, hex and red / green / blue. */
    private fun pick(player: Player, colour: Int) {
        player.attr[PICKER_COLOUR] = colour
        N108Ui.colour(player, IFACE, D.PICKER_NEW + 1, colour)
        val hex = QuestListSettings.hex(colour)
        player.setComponentText(IFACE, D.PICKER_NEW + 3, hex)
        listOf(hex, "${colour shr 16 and 0xFF}", "${colour shr 8 and 0xFF}", "${colour and 0xFF}").forEachIndexed { i, text ->
            player.setComponentText(IFACE, D.pickerField(i) + D.PICKER_FIELD_VALUE, text)
        }
    }

    /** A square of the palette; the last one is the default colour. */
    fun pickSquare(player: Player, square: Int) {
        val osrs = player.attr[PICKER_ROW] ?: return
        player.playSound(SOUND_CLICK)
        pick(player, D.PICKER_COLOURS.getOrElse(square) { D.row(osrs).extra })
    }

    /** [colour] with the typed field changed (0 hexadecimal, 1..3 red / green / blue 0-255), or null when it is no colour. */
    fun typedColour(colour: Int, field: Int, typed: String): Int? {
        val text = typed.trim().removePrefix("#")
        if (field == 0) return text.takeIf { it.length == 6 }?.toIntOrNull(16)?.takeIf { it >= 0 }
        val value = text.toIntOrNull()?.takeIf { it in 0..255 } ?: return null
        val shift = (3 - field) * 8
        return (colour and (0xFF shl shift).inv()) or (value shl shift)
    }

    fun typeColour(player: Player, field: Int) {
        if (!pickerOpen(player)) return
        player.queue(TaskPriority.WEAK) {
            val typed = inputString(if (field == 0) "Enter the colour as six hexadecimal digits:" else "Enter the amount of ${listOf("red", "green", "blue")[field - 1]} (0-255):")
            if (typed.isBlank() || !isOpen(player) || !pickerOpen(player)) return@queue
            val colour = typedColour(player.attr[PICKER_COLOUR] ?: 0, field, typed)
            if (colour == null) player.message("The colour input was invalid.") else pick(player, colour)
        }
    }

    fun closePicker(player: Player, save: Boolean) {
        val osrs = player.attr[PICKER_ROW] ?: return
        val colour = player.attr[PICKER_COLOUR]
        player.attr.remove(PICKER_ROW)
        player.attr.remove(PICKER_COLOUR)
        player.setComponentHidden(IFACE, D.PICKER, true)
        player.playSound(SOUND_CLICK)
        if (save && colour != null) {
            setColour(player, osrs, colour)
            render(player)
        }
        if (player.attr[SEARCH] != null) typing(player, true)
    }

    private fun toggle(player: Player, osrs: Int) {
        when (osrs) {
            206 -> ControlsSettings.toggleSkullPrevention(player)
            57 -> {
                ClientHudConfig.set(player, "keybinding.escCloses", (!ClientHudConfig.bool(player, "keybinding.escCloses")).toString())
                ClientHudConfig.push(player)
            }
            59 -> ControlsSettings.toggleAcceptAid(player)
            42 -> player.attr[DROP_WARNING] = !dropWarning(player)
            185 -> player.attr[gg.rsmod.plugins.content.mechanics.afk.AfkLogout.NOTIFIER] = !toggleOn(player, osrs)
            171 -> {
                val enabled = !toggleOn(player, osrs)
                player.attr[CollectionLog.POPUP] = enabled
                if (!enabled) CollectionLogNotification.clear(player)
            }
            311 -> {
                player.attr[PRECISE_COMBAT_LEVEL] = !toggleOn(player, osrs)
                player.refreshCombatLevelDisplay()
            }
            372 -> {
                player.attr[ReportAbuseOsrs.PLAYER_REPORT_OPTIONS] = !toggleOn(player, osrs)
                ReportAbuseOsrs.applyReportOption(player)
            }
            33 -> player.attr[MUSIC_UNLOCK_MESSAGE] = player.attr[MUSIC_UNLOCK_MESSAGE] == false
            38 -> player.attr[DropNotifications.LOOT_ON] = !DropNotifications.lootOn(player)
            40 -> player.attr[DropNotifications.UNTRADEABLE_ON] = !DropNotifications.untradeableOn(player)
            85 -> {
                val key = gg.rsmod.plugins.content.quests.tab.CollectionLog.NOTIFY
                player.attr[key] = player.attr[key] == false
            }
            41 -> {
                val key = gg.rsmod.plugins.content.quests.tab.KillCounts.FILTER_BOSS_KC
                player.attr[key] = player.attr[key] != true
            }
            205 -> {
                val key = gg.rsmod.plugins.content.mechanics.trading.ACCEPT_TRADE_DELAY
                player.attr[key] = player.attr[key] != true
            }
            61, 62, 63, 64 -> {
                val key = WILD_SPELL_WARN_OFF.getValue(osrs)
                player.attr[key] = player.attr[key] != true
            }
            234 -> player.attr[ItemExaminePrice.SHOW_GE] = !toggleOn(player, osrs)
            235 -> player.attr[ItemExaminePrice.SHOW_ALCHEMY] = !toggleOn(player, osrs)
            297 -> player.attr[GrandExchangeInterface.WARN_HIGH_BUY_PRICE] = !toggleOn(player, osrs)
            298 -> player.attr[GrandExchangeInterface.WARN_LOW_SELL_PRICE] = !toggleOn(player, osrs)
            67, 68, 69, 70, 71, 72, 73 -> setTabletWarn(player, osrs, !tabletWarnOn(player, osrs))
            380 -> player.attr[SMASH_VIALS] = !smashVials(player)
            296 -> player.attr[DEEP_LEVER_EDGEVILLE] = !deepLeverEdgeville(player)
            312 -> setTradeOption(player, !tradeOptionShown(player))
            115, 279, 124, 125, 129, 133, 134, 135, 136, 141, 144, 145, 385, 5, 6, 128, 82, 50, 8, 4, 3, 116, 2, 11 -> setHudToggle(player, osrs, !hudToggleOn(player, osrs))
            // "Yes, and don't ask again." of the Ferox barrier sets NO_WARNING; the row turns the warning back on (or off).
            255 -> {
                val key = gg.rsmod.plugins.content.areas.home.FeroxExitWarning.NO_WARNING
                player.attr[key] = player.attr[key] != true
            }
            // The lever plugin tests attr.has (not the value): on = the attribute absent.
            253 -> {
                val key = gg.rsmod.game.model.attr.DISABLE_LEVER_WARNING
                if (player.attr.has(key)) player.attr.remove(key) else player.attr[key] = true
            }
            13 -> {
                wheelBox(player, true)
                return
            }
            241 -> {
                windowMode(player, 0, toggleFullscreen = true)
                return
            }
            35 -> player.setVarp(SPLIT_PRIVATE_VARP, if (toggleOn(player, osrs)) 0 else 1)
            217, 220, 221, 239, 223 -> setQuestList(player, QUEST_TOGGLES.getValue(osrs), if (toggleOn(player, osrs)) 0 else 1)
        }
        render(player)
    }

    private fun button(player: Player, osrs: Int) {
        when (osrs) {
            // Reset volume sliders to default: the client's defaults (master 100, music 255, sound effects / area 127)
            468 ->
                listOf(319 to 100, 30 to 255, 31 to 127, 32 to 127).forEachIndexed { kind, (id, max) ->
                    val s = slot(id)
                    player.runClientScript(D.SLIDER_SCRIPT, kind, max, -1, max, packed(s.holder + D.sliderContainer(s.row) + 1), packed(s.holder + 3))
                }
            58 -> {
                ClientHudConfig.reset(player, "keybinding")
                ClientHudConfig.push(player)
                render(player)
            }
            // OSRS 74/75 "Disable / Enable tablet warnings" and 76/77 "Disable / Enable Wilderness teleport warnings" (the spell rows).
            74, 75 -> {
                TABLET_WARN_ITEM.keys.forEach { setTabletWarn(player, it, osrs == 75) }
                render(player)
            }
            76, 77 -> {
                WILD_SPELL_WARN_OFF.values.forEach { player.attr[it] = osrs == 76 }
                render(player)
            }
            412 -> KeybindingUi.open(player)
            107 -> resetChatColours(player, "opaque")
            108 -> resetChatColours(player, "transparent")
            D.PET_RESET -> resetChatColours(player, "pet")
            228 -> {
                QUEST_COLOURS.forEach { (id, setting) -> QuestListSettings.set(player, setting, D.row(id).extra) }
                QuestTab.refresh(player)
                render(player)
            }
        }
    }

    // ---- the dropdown ----
    private fun openDropdown(player: Player, slot: Slot) {
        val osrs = slot.row.osrs
        val open = player.attr[OPEN_DROPDOWN]
        closeDropdown(player)
        if (open == osrs) return
        val dropdown = dropdown(osrs) ?: return
        if (player.attr[LESS_INFO] == true) player.setComponentHidden(IFACE, D.INFO_POPUP, true)
        val options = options(slot.row).take(D.DROPDOWN_OPTIONS)
        options.forEachIndexed { i, text ->
            val o = D.dropdownOption(i)
            listOf(o, o + 1, o + 2).forEach { player.setComponentHidden(IFACE, it, false) }
            player.setComponentText(IFACE, o + 1, text)
            player.runClientScript(D.SET_COLOUR_SCRIPT, packed(o + 1), if (dropdown.available[i]) AllSettingsInterfaceImportTool.ORANGE else AllSettingsInterfaceImportTool.GREY)
        }
        (options.size until D.DROPDOWN_OPTIONS).forEach { i ->
            val o = D.dropdownOption(i)
            listOf(o, o + 1, o + 2).forEach { player.setComponentHidden(IFACE, it, true) }
        }
        player.attr[OPEN_DROPDOWN] = osrs
        player.setComponentSprite(IFACE, arrow(slot), D.sprite(773))
        val keybind = slot.row.type == D.KEYBIND
        player.runClientScript(
            D.DROPDOWN_SCRIPT, packed(slot.holder), if (keybind) packed(slot.first) else -1,
            packed(if (keybind) slot.first + D.KB_CLICK else slot.holder + D.DROPDOWN_CLICK), packed(D.DROPDOWN_PANEL), packed(D.DROPDOWN_CLOSE),
            packed(D.SETTINGS), packed(D.DROPDOWN_LIST), packed(D.DROPDOWN_SCROLLBAR), options.size,
        )
    }

    fun closeDropdown(player: Player) {
        val open = player.attr[OPEN_DROPDOWN] ?: return
        player.attr.remove(OPEN_DROPDOWN)
        player.setComponentSprite(IFACE, arrow(slot(open)), D.sprite(788))
        player.setComponentHidden(IFACE, D.DROPDOWN_PANEL, true)
        player.setComponentHidden(IFACE, D.DROPDOWN_CLOSE, true)
    }

    fun chooseOption(player: Player, option: Int) {
        val osrs = player.attr[OPEN_DROPDOWN] ?: return
        val dropdown = dropdown(osrs) ?: return
        if (option !in dropdown.available.indices) return
        if (!dropdown.available[option]) {
            player.message("That option is not available.")
            return
        }
        closeDropdown(player)
        player.playSound(SOUND_CLICK)
        dropdown.choose(player, option)
        if (osrs != 12) {
            ClientHudConfig.push(player)
            ControlsSettings.render(player)
            render(player)
        }
    }

    // ---- title bar ----
    fun toggleInfoMode(player: Player) {
        closeDropdown(player)
        player.attr[LESS_INFO] = player.attr[LESS_INFO] != true
        applyInfoMode(player)
        layout(player)
    }

    private fun applyInfoMode(player: Player) {
        val compact = player.attr[LESS_INFO] == true
        player.runClientScript(D.INFO_MODE_SCRIPT, if (compact) 1 else 0)
        val action = if (compact) "More" else "Less"
        player.setComponentText(IFACE, D.LESS_INFO + D.V2_TEXT, "<col=ffffff>$action <col=ff981f>info")
    }

    fun toggleHideLocked(player: Player) {
        closeDropdown(player)
        player.attr[HIDE_LOCKED] = player.attr[HIDE_LOCKED] != true
        hideLockedText(player)
        layout(player)
    }

    private fun hideLockedText(player: Player) {
        val action = if (player.attr[HIDE_LOCKED] == true) "Show" else "Hide"
        player.setComponentText(IFACE, D.HIDE_LOCKED + D.V2_TEXT, "<col=ffffff>$action<col=ff981f> locked")
    }
}
