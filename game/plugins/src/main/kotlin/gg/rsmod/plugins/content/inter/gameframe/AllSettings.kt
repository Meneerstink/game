package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.AllSettingsData
import gg.rsmod.game.tools.importer.AllSettingsData.Slot
import gg.rsmod.game.tools.importer.AllSettingsInterfaceImportTool
import gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.drops.DropNotifications
import gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig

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

    /** OSRS %settings_category: the category shown when the window opens (kept with the account). */
    private val CATEGORY = AttributeKey<Int>(persistenceKey = "allsettings_category")

    /** OSRS option_settings_declutter ("Hide locked"). */
    private val HIDE_LOCKED = AttributeKey<Boolean>(persistenceKey = "allsettings_hide_locked")

    /** The OSRS setting id of the dropdown that is open. */
    private val OPEN_DROPDOWN = AttributeKey<Int>()

    /** Drop item warning (OSRS Warnings > Items, ids 42 / 43): on by default, 30,000 coins (DropWarning.VALUE_THRESHOLD). */
    val DROP_WARNING = AttributeKey<Boolean>(persistenceKey = "warn_drop_item")
    val DROP_WARNING_VALUE = AttributeKey<Int>(persistenceKey = "warn_drop_value")

    fun dropWarning(player: Player): Boolean = player.attr[DROP_WARNING] ?: true

    fun dropWarningValue(player: Player): Long = (player.attr[DROP_WARNING_VALUE] ?: 30_000).toLong()

    private fun packed(component: Int) = (IFACE shl 16) or component

    fun slot(osrs: Int): Slot = D.SLOTS.first { it.row.osrs == osrs && it.row.type != D.HEADER && it.row.type != D.TEXT }

    // ---- what the window can click ----
    fun clickable(): List<Int> =
        listOf(gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.CLOSE, D.LESS_INFO, D.HIDE_LOCKED, D.SEARCH_BAR, D.DROPDOWN_CLOSE) +
            D.CATEGORIES.indices.map { D.tab(it) + D.TAB_CLICK } +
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

    fun open(player: Player) {
        ControlsSettings.closeList(player)
        player.openInterface(IFACE, InterfaceDestination.MAIN_SCREEN)
        clickable().forEach { player.setInterfaceEvents(IFACE, it, -1..-1, OP1) }
        player.attr.remove(OPEN_DROPDOWN)
        val category = player.attr[CATEGORY] ?: 0
        if (category != 0) {
            drawTab(player, 0, false)
            drawTab(player, category, true)
        }
        D.CATEGORIES.indices.forEach { player.setComponentHidden(IFACE, D.categoryLayer(it), it != category) }
        render(player)
        if (player.attr[HIDE_LOCKED] == true) applyHideLocked(player)
        layout(player, category)
        // client-side values: layout text, scroll-wheel box (sliders draw themselves on load)
        player.runClientScript(ControlsSettingsInterfaceImportTool.LAYOUT_SCRIPT, 0, packed(slot(12).holder + D.DROPDOWN_VALUE))
        wheelBox(player, false)
    }

    private fun wheelBox(player: Player, toggle: Boolean) {
        player.runClientScript(
            D.WHEEL_BOX_SCRIPT, if (toggle) 1 else 0, packed(slot(13).holder + D.TOGGLE_BOX), D.toggleSprite(false, false), D.toggleSprite(true, false),
        )
    }

    /** Stacks the shown rows of [category] (OSRS re-populate) and resets the scrollbar. */
    private fun layout(player: Player, category: Int) {
        val range = D.categoryRange(category)
        player.runClientScript(D.LAYOUT_SCRIPT, packed(D.categoryLayer(category)), packed(range.first), packed(range.last), 1, packed(D.SETTINGS), packed(D.SCROLLBAR))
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
        if (category !in D.CATEGORIES.indices) return
        closeDropdown(player)
        val old = player.attr[CATEGORY] ?: 0
        if (old == category) return
        player.attr[CATEGORY] = category
        drawTab(player, old, false)
        drawTab(player, category, true)
        player.setComponentHidden(IFACE, D.categoryLayer(old), true)
        player.setComponentHidden(IFACE, D.categoryLayer(category), false)
        layout(player, category)
    }

    // ---- values ----
    private fun toggleOn(player: Player, osrs: Int): Boolean =
        when (osrs) {
            206 -> ControlsSettings.skullPrevention(player)
            57 -> ClientHudConfig.bool(player, "keybinding.escCloses")
            59 -> player.getVarp(ControlsSettings.ACCEPT_AID_VARP) != 0
            42 -> dropWarning(player)
            33 -> player.attr[MUSIC_UNLOCK_MESSAGE] != false
            38 -> DropNotifications.lootOn(player)
            40 -> DropNotifications.untradeableOn(player)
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
            55 to attackDropdown(ControlsSettings.PLAYER_ATTACK, 5),
            56 to attackDropdown(ControlsSettings.NPC_ATTACK, 4),
            // Game client layout: the client switches (side panel LAYOUT_SCRIPT); no modern layout here
            12 to Dropdown(listOf(true, true, false), { -1 }) { p, i ->
                p.runClientScript(ControlsSettingsInterfaceImportTool.LAYOUT_SCRIPT, i + 1, packed(slot(12).holder + D.DROPDOWN_VALUE))
            },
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
                D.TOGGLE -> if (row.osrs != 13) player.setComponentSprite(IFACE, slot.holder + D.TOGGLE_BOX, D.toggleSprite(toggleOn(player, row.osrs), false))
                D.DROPDOWN -> {
                    val current = DROPDOWNS[row.osrs]?.current?.invoke(player) ?: -1
                    if (current >= 0) player.setComponentText(IFACE, slot.holder + D.DROPDOWN_VALUE, row.options[current])
                }
                D.INPUT ->
                    when (row.osrs) {
                        43 -> player.setComponentText(IFACE, slot.holder + D.INPUT_VALUE, coins(dropWarningValue(player)))
                        39 -> player.setComponentText(IFACE, slot.holder + D.INPUT_VALUE, coins(DropNotifications.lootValue(player)))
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
        if (D.locked(row)) {
            closeDropdown(player)
            player.message("This setting is not available yet.")
            return
        }
        when (row.type) {
            D.TOGGLE -> {
                closeDropdown(player)
                toggle(player, row.osrs)
            }
            D.DROPDOWN, D.KEYBIND -> openDropdown(player, slot)
            D.INPUT -> {
                closeDropdown(player)
                if (row.osrs == 43) {
                    player.queue {
                        val value = inputInt("Enter the minimum item value for the drop warning:")
                        player.attr[DROP_WARNING_VALUE] = value.coerceAtLeast(0)
                        render(player)
                    }
                }
                if (row.osrs == 39) {
                    player.queue {
                        val value = inputInt("Enter the minimum item value for loot notifications:")
                        player.attr[DropNotifications.LOOT_VALUE] = value.coerceAtLeast(0)
                        render(player)
                    }
                }
            }
            D.COLOUR -> {
                closeDropdown(player)
                ControlsSettings.openChatSetup(player)
            }
            D.BUTTON -> {
                closeDropdown(player)
                button(player, row.osrs)
            }
        }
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
            33 -> player.attr[MUSIC_UNLOCK_MESSAGE] = player.attr[MUSIC_UNLOCK_MESSAGE] == false
            38 -> player.attr[DropNotifications.LOOT_ON] = !DropNotifications.lootOn(player)
            40 -> player.attr[DropNotifications.UNTRADEABLE_ON] = !DropNotifications.untradeableOn(player)
            13 -> {
                wheelBox(player, true)
                return
            }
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
            412 -> KeybindingUi.open(player)
            107 -> ControlsSettings.openChatSetup(player)
        }
    }

    // ---- the dropdown ----
    private fun openDropdown(player: Player, slot: Slot) {
        val osrs = slot.row.osrs
        val open = player.attr[OPEN_DROPDOWN]
        closeDropdown(player)
        if (open == osrs) return
        val dropdown = dropdown(osrs) ?: return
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
        dropdown.choose(player, option)
        if (osrs != 12) {
            ClientHudConfig.push(player)
            ControlsSettings.render(player)
            render(player)
        }
    }

    // ---- title bar ----
    fun toggleHideLocked(player: Player) {
        closeDropdown(player)
        player.attr[HIDE_LOCKED] = player.attr[HIDE_LOCKED] != true
        applyHideLocked(player)
        layout(player, player.attr[CATEGORY] ?: 0)
    }

    /** Hides (or shows) the locked rows, and a header / intro text whose section has nothing left. */
    private fun applyHideLocked(player: Player) {
        val hide = player.attr[HIDE_LOCKED] == true
        player.setComponentText(
            IFACE, D.HIDE_LOCKED + D.V2_TEXT, if (hide) "<col=ffffff>Show<col=ff981f> locked" else "<col=ffffff>Hide<col=ff981f> locked",
        )
        val hidden = mutableSetOf<Int>()
        D.SLOTS.groupBy { it.holder }.forEach { (holder, slots) ->
            if (hide && slots.all { D.locked(it.row) } && slots.first().row.type != D.HEADER && slots.first().row.type != D.TEXT) hidden += holder
        }
        // sections: a header (and its intro text) goes when every row under it is hidden
        var section = mutableListOf<Int>()
        var rows = mutableListOf<Int>()
        fun flush() {
            if (hide && rows.isNotEmpty() && rows.all { it in hidden }) hidden += section
            section = mutableListOf()
            rows = mutableListOf()
        }
        for (slot in D.SLOTS.distinctBy { it.holder }) {
            when (slot.row.type) {
                D.HEADER -> {
                    flush()
                    section += slot.holder
                }
                D.TEXT -> section += slot.holder
                else -> rows += slot.holder
            }
        }
        flush()
        D.SLOTS.distinctBy { it.holder }.forEach { player.setComponentHidden(IFACE, it.holder, it.holder in hidden) }
    }

    fun clickNotYet(player: Player) {
        closeDropdown(player)
        player.message("This is not available yet.")
    }
}
