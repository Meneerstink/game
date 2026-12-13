package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig
import gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool as Ui

/**
 * CONTROLS-SETTINGS (owner 2026-11-28, design v3 approved 2026-11-29): the OSRS Controls Settings side panel ([Ui], interface
 * 1258) is the Settings tab. The three settings are account settings of [ClientHudConfig] (saved with the account and pushed to
 * the client, which builds its right-click menus from the two attack options - RspsAttackOptions in the client):
 *  - [SKULL_PREVENTION]: OSRS Wiki "Settings" - PK Skull Prevention stops every attack that would skull you (Combat.canEngage);
 *  - [PLAYER_ATTACK] / [NPC_ATTACK]: Depends on combat levels / Always right-click / Left-click where available / Hidden.
 * The bottom button opens Chat Setup (982); since 10-12 there is no "All Settings" (old 667 tab 261) any more (TANDWIEL-MENU-OPSCHONEN).
 */
object ControlsSettings {
    const val SKULL_PREVENTION = "controls.skullPrevention"
    const val PLAYER_ATTACK = "controls.playerAttack"
    const val NPC_ATTACK = "controls.npcAttack"

    /** The stored values, in the order of [Ui.OPTIONS]. */
    val ATTACK_VALUES = listOf("DEPENDS", "RIGHT", "LEFT", "HIDDEN")

    /** Accept Aid (667 varp 427, the old tab's toggle). */
    const val ACCEPT_AID_VARP = 427

    private const val OP1 = 0x2
    private val OPEN_LIST = AttributeKey<Int>()
    private val SHOWN_ENERGY = AttributeKey<Int>()

    fun skullPrevention(player: Player): Boolean = ClientHudConfig.bool(player, SKULL_PREVENTION)

    /** Opens the panel in the Settings tab (also the way back from All Settings and House Options). */
    fun open(player: Player) {
        player.openInterface(Ui.INTERFACE_ID, InterfaceDestination.SETTINGS_TAB)
        afterMount(player)
    }

    /** Events + state after the panel is mounted (login, every reopen). */
    fun afterMount(player: Player) {
        // SETTINGS-OSRS-ALLSETTINGS: the Audio mute icons and the Display mouse icon need their op for the menu text (OSRS 'Mute' /
        // 'Disable'); what they do runs client-side (onClick clientscripts), the server ignores the click.
        val clickable =
            (0 until 3).map { Ui.tab(it) } + listOf(Ui.SKULL, Ui.PLAYER_ROW + Ui.ROW_BOX, Ui.NPC_ROW + Ui.ROW_BOX, Ui.ALL_SETTINGS) +
                (0 until 4).map { Ui.button(it) } +
                Ui.OPTIONS.indices.flatMap { listOf(Ui.option(Ui.PLAYER_LIST, it), Ui.option(Ui.NPC_LIST, it)) } +
                Ui.AUDIO_ROWS.indices.map { Ui.audioRow(it) + Ui.SLIDER_ICON } + listOf(Ui.ZOOM + Ui.SLIDER_ICON, Ui.LAYOUT_ROW + Ui.ROW_BOX) +
                Ui.LAYOUT_OPTIONS.indices.map { Ui.layoutOption(it) }
        clickable.forEach { player.setInterfaceEvents(Ui.INTERFACE_ID, it, -1..-1, OP1) }
        closeList(player)
        player.setComponentPosition(Ui.INTERFACE_ID, Ui.PLAYER_LIST, Ui.ROW_X, Ui.listY(Ui.PLAYER_Y))
        player.setComponentPosition(Ui.INTERFACE_ID, Ui.NPC_LIST, Ui.ROW_X, Ui.listY(Ui.NPC_Y))
        showTab(player, player.attr[SHOWN_TAB] ?: 0)
        render(player)
    }

    /** Third tab: not a panel page but the 667 graphics window (owner 11-12). */
    const val DISPLAY_TAB = 2
    const val GRAPHICS_WINDOW = 742

    /** The tab shown in the panel (0 Controls, 1 Audio); OSRS %settings_side_panel_tab, kept while logged in. */
    private val SHOWN_TAB = AttributeKey<Int>()

    /**
     * OSRS settings_side_switch_tab / settings_side_update_tabs: the shown tab gets the tabs_tall 8/9 pieces and no backing, the
     * others 10/11 with the backing (which holds the hover light); the dark line runs beside the shown tab; one content layer
     * (Controls / Audio / Display) and its header.
     */
    fun showTab(
        player: Player,
        tab: Int,
    ) {
        val shown = tab.coerceIn(0, DISPLAY_TAB - 1)
        player.attr[SHOWN_TAB] = shown
        closeList(player)
        (0 until 3).forEach { i ->
            val t = Ui.tab(i)
            val on = i == shown
            player.setComponentHidden(Ui.INTERFACE_ID, t + Ui.TAB_BACKING, on)
            player.setComponentHidden(Ui.INTERFACE_ID, t + Ui.TAB_HOVER, true)
            Ui.tabShownSprites(on).forEachIndexed { p, sprite -> player.setComponentSprite(Ui.INTERFACE_ID, t + Ui.TAB_PIECES + p, sprite) }
            player.setComponentHidden(Ui.INTERFACE_ID, t + Ui.TAB_LINE_LEFT, !on)
            player.setComponentHidden(Ui.INTERFACE_ID, t + Ui.TAB_LINE_RIGHT, !on)
        }
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.MAIN, shown != 0)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.AUDIO, shown != 1)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.DISPLAY, shown != 2)
        player.setComponentText(Ui.INTERFACE_ID, Ui.HEADER, Ui.TAB_HEADERS[shown])
    }

    /** A tab click: OSRS removes the shown tab's op, so a click on it does nothing (the menu here still lists it). */
    fun clickTab(
        player: Player,
        tab: Int,
    ) {
        if (tab == DISPLAY_TAB) {
            // eigenaar 11-12 19:1x 'bedoeling was alleen de control tab en audio tab. niet de graphics tab' + 'dus de graphic tab terug
            // van 667': the third tab opens the 667 graphics window again (as before d36c24c35); the panel keeps its shown tab.
            closeList(player)
            player.openInterface(GRAPHICS_WINDOW, InterfaceDestination.MAIN_SCREEN)
            return
        }
        if ((player.attr[SHOWN_TAB] ?: 0) == tab) {
            closeList(player)
            return
        }
        showTab(player, tab)
    }

    /** Game client layout (OSRS 116 display_dynamic_setting_1): the client switches (SETWINDOWMODE 1 fixed / 2 resizable). */
    fun chooseLayout(
        player: Player,
        option: Int,
    ) {
        closeList(player)
        player.runClientScript(Ui.LAYOUT_SCRIPT, option + 1, (Ui.INTERFACE_ID shl 16) or (Ui.LAYOUT_ROW + Ui.ROW_VALUE))
    }

    fun render(player: Player) {
        player.setComponentSprite(Ui.INTERFACE_ID, Ui.SKULL_CHECK, if (skullPrevention(player)) Ui.CHECK_ON else Ui.CHECK_OFF)
        player.setComponentText(Ui.INTERFACE_ID, Ui.PLAYER_ROW + Ui.ROW_VALUE, label(player, PLAYER_ATTACK))
        player.setComponentText(Ui.INTERFACE_ID, Ui.NPC_ROW + Ui.ROW_VALUE, label(player, NPC_ATTACK))
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.ACCEPT_AID + Ui.BUTTON_ON, player.getVarp(ACCEPT_AID_VARP) == 0)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.HOUSE + Ui.BUTTON_ON, true)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.KEYS + Ui.BUTTON_ON, true)
        renderRun(player)
    }

    /** Run button: red while running, the energy under the icon (OSRS 116:30). */
    fun renderRun(player: Player) {
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.RUN + Ui.BUTTON_ON, player.getVarp(Varps.RUN_STATE) != 1)
        player.setComponentText(Ui.INTERFACE_ID, Ui.RUN + Ui.BUTTON_TEXT, "${player.runEnergy.toInt()}%")
        player.attr[SHOWN_ENERGY] = player.runEnergy.toInt() * 2 + if (player.getVarp(Varps.RUN_STATE) == 1) 1 else 0
    }

    /** Called with every run-energy update (each tick while it changes): a packet only when the shown percent or state changed. */
    fun energyChanged(player: Player) {
        if (player.attr[SHOWN_ENERGY] != player.runEnergy.toInt() * 2 + if (player.getVarp(Varps.RUN_STATE) == 1) 1 else 0) renderRun(player)
    }

    private fun label(
        player: Player,
        key: String,
    ): String = Ui.OPTIONS[ATTACK_VALUES.indexOf(ClientHudConfig.get(player, key)).coerceAtLeast(0)]

    fun toggleSkullPrevention(player: Player) {
        ClientHudConfig.set(player, SKULL_PREVENTION, (!skullPrevention(player)).toString())
        ClientHudConfig.push(player)
        render(player)
    }

    /** A click on a dropdown box: its list opens (the other closes); a second click closes it. */
    fun toggleList(
        player: Player,
        list: Int,
    ) {
        val open = player.attr[OPEN_LIST]
        closeList(player)
        if (open == list) return
        player.attr[OPEN_LIST] = list
        player.setComponentHidden(Ui.INTERFACE_ID, list, false)
    }

    fun closeList(player: Player) {
        player.attr.remove(OPEN_LIST)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.PLAYER_LIST, true)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.NPC_LIST, true)
        player.setComponentHidden(Ui.INTERFACE_ID, Ui.LAYOUT_LIST, true)
    }

    fun choose(
        player: Player,
        list: Int,
        option: Int,
    ) {
        val value = ATTACK_VALUES.getOrNull(option) ?: return
        ClientHudConfig.set(player, if (list == Ui.PLAYER_LIST) PLAYER_ATTACK else NPC_ATTACK, value)
        ClientHudConfig.push(player)
        closeList(player)
        render(player)
    }

    /**
     * 10-12 TANDWIEL-MENU-OPSCHONEN (eigenaar): the profanity filter, chat effects and mouse-buttons switches of the old tab 261 are gone
     * and fixed for everybody - profanity filter OFF ('Vast UIT'), chat effects ON, two mouse buttons (OSRS standard). Values as the
     * 667 clientscripts draw them (decoded 10-12): CS2 4143 'filter is currently off' when varbit 8780 = 1; CS2 1265 'Chat effects
     * (currently off)' when varp 171 = 1, so 0 = on; CS2 1264 'Mouse buttons (currently 2)' when varp 170 != 1, so 0 = two buttons.
     * Set at every login, so an old save with another value is corrected too.
     */
    const val PROFANITY_OFF_VARBIT = 8780
    const val CHAT_EFFECTS_VARP = 171
    const val MOUSE_BUTTONS_VARP = 170

    fun applyFixedSettings(player: Player) {
        if (player.getVarbit(PROFANITY_OFF_VARBIT) != 1) player.setVarbit(PROFANITY_OFF_VARBIT, 1)
        if (player.getVarp(CHAT_EFFECTS_VARP) != 0) player.setVarp(CHAT_EFFECTS_VARP, 0)
        if (player.getVarp(MOUSE_BUTTONS_VARP) != 0) player.setVarp(MOUSE_BUTTONS_VARP, 0)
    }

    /**
     * Chat Setup (982) in the Settings tab, from the panel's bottom button. 982 now has two tabs, Friend and Private (CLAN-OF-FC-WEG:
     * no clan chat, guest chat belongs to it); CS2 83 opens the tab in varc 91 (CS2 2670: 0 Private, 1 Clan, 2 Friend, 3 Guest), so it
     * is set to Private first - a client that last showed Clan or Guest would otherwise open a tab that no longer has a button.
     */
    const val CHAT_SETUP_INTERFACE = 982
    const val CHAT_SETUP_TAB_VARC = 91
    const val CHAT_SETUP_PRIVATE = 0

    /** SETTINGS-OSRS-ALLSETTINGS: the All Settings button opens the OSRS All Settings window ([AllSettings], interface 1288). */
    fun openAllSettings(player: Player) {
        AllSettings.open(player)
    }

    fun openChatSetup(player: Player) {
        closeList(player)
        player.setVarc(CHAT_SETUP_TAB_VARC, CHAT_SETUP_PRIVATE)
        player.openInterface(CHAT_SETUP_INTERFACE, InterfaceDestination.SETTINGS_TAB)
    }

    fun toggleAcceptAid(player: Player) {
        player.setVarp(ACCEPT_AID_VARP, if (player.getVarp(ACCEPT_AID_VARP) == 0) 1 else 0)
        render(player)
    }
}
