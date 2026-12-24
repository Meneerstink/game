package gg.rsmod.plugins.api

import gg.rsmod.game.model.interf.DisplayMode

enum class InterfaceDestination(
    val interfaceId: Int,
    val fixedChildId: Int,
    val resizeChildId: Int,
    val clickThrough: Boolean = true,
) {
    CHATBOX_TABS(interfaceId = 751, fixedChildId = 68, resizeChildId = 19),
    CHAT_BOX_PANE(interfaceId = 752, fixedChildId = 192, resizeChildId = 73),

    ATTACK_TAB(interfaceId = 884, fixedChildId = 204, resizeChildId = 90),
    // DIARIES-OSRS D2 (owner 27-11): the 667 Tasks tab shows the Deadman Tasks panel (N108 1174) instead of the 667 task list 1056.
    // Owner 24-12 ('de 667 task tab helemaal weg en op die plek de combat styles'): nothing is mounted in the Tasks pane any more
    // (-1 = login and the window-mode switch skip it); the cache hides its button and draws Combat Styles there (TaskTabRemovedTool).
    ACHIEVEMENTS_TAB(interfaceId = -1, fixedChildId = 205, resizeChildId = 91),
    SKILLS_TAB(interfaceId = 320, fixedChildId = 206, resizeChildId = 92),
    // The quest tab container (owner 2026-09-26: tab row + Deadman / Groups / Quest List / Diaries); the 667 quest list 190
    // opens inside it (content/quests/tab/QuestTab).
    QUEST_TAB(interfaceId = gg.rsmod.game.tools.importer.QuestTabInterfaceImportTool.CONTAINER, fixedChildId = 207, resizeChildId = 93),
    INVENTORY_TAB(interfaceId = 679, fixedChildId = 208, resizeChildId = 94),
    EQUIPMENT_TAB(interfaceId = 387, fixedChildId = 209, resizeChildId = 95),
    PRAYER_TAB(interfaceId = 271, fixedChildId = 210, resizeChildId = 96),
    MAGIC_TAB(interfaceId = 192, fixedChildId = 211, resizeChildId = 97),

    /*
     * The Summoning "Follower Details" panel (interface 662) is NOT one of the sixteen numbered
     * sidebar tabs. It is gameframe *slot 95*, a panel with no tab button of its own. This server
     * keeps the sub-interface mounted so its owner-requested spare-tab entry can focus it even
     * when the panel is empty; the cache's own orb entry still requires the mount. Decoded from
     * this cache on 2026-09-06:
     *
     *  - `disasm 8` (slot -> gameframe pane) maps slot 95 to 548:221 (fixed) / 746:107 (resizable).
     *    Slots 0..15 are the numbered tabs (548:204..219), 99 is Logout (548:222).
     *  - `disasm 2457`, the real `onOp` of 747:9 / 747:18 ("Follower Details"), returns
     *    immediately unless `IF_HASSUB(GOSUB(8, 95))` - i.e. unless a sub-interface is mounted
     *    here. Nothing else on the orb can open the panel.
     *  - `disasm 1364` (the gameframe rebuild) shows the orb's whole familiar-option layer
     *    747:8 only when that same `IF_HASSUB(GOSUB(8, 95))` holds *and* varbit 4280 is set.
     *
     * Slot 8 (548:212 / 746:98), where this used to be mounted, is the spare minigame tab:
     * its button 548:99 / 746:47 carries no baked op1 and its icon 548:107 is baked hidden,
     * and `disasm 1766` relabels it "Production" / "Microtutorial" for Stealing Creation and the
     * tutorial. Mounting 662 there produced a dead, iconless slot and left the orb's right-click
     * menu empty - the live symptom the owner reported.
     */
    SUMMONING_TAB(interfaceId = 662, fixedChildId = 221, resizeChildId = 107),
    FRIENDS_TAB(interfaceId = 550, fixedChildId = 213, resizeChildId = 99),
    FRIEND_CHAT_TAB(interfaceId = 1109, fixedChildId = 214, resizeChildId = 100),
    /*
     * TAB-SUMMONING-CLANCHAT (owner 2026-12-10, design ONTWERP_v4 'akkoord'): bottom row Summoning, Friends List, Clan Chat (the
     * renamed Friends Chat 1109), Account Management, Logout, Settings, Emotes, Music; the Notes tab is gone. A tab button belongs
     * to its pane for good (client scripts 8 / 121 / 1364 / 1387 switch by slot), so the panes keep their buttons and the content
     * moves: the old Clan Chat pane (CLAN-OF-FC-WEG: 1110 no longer opened) holds Account Management, the old Options pane the
     * Logout panel, and Settings / Emotes / Music sit one pane to the right. Icons and tooltips: BottomTabRowTool (cache).
     */
    ACCOUNT_TAB(interfaceId = gg.rsmod.game.tools.importer.AccountLogoutInterfaces.ACCOUNT, fixedChildId = 215, resizeChildId = 101),
    LOGOUT_PANEL_TAB(interfaceId = gg.rsmod.game.tools.importer.AccountLogoutInterfaces.LOGOUT, fixedChildId = 216, resizeChildId = 102),
    // CONTROLS-SETTINGS (owner 2026-11-29, design v3): the OSRS Controls Settings panel; the old 667 tab 261 is its "All Settings".
    SETTINGS_TAB(interfaceId = gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool.INTERFACE_ID, fixedChildId = 217, resizeChildId = 103),
    EMOTES_TAB(interfaceId = 464, fixedChildId = 218, resizeChildId = 104),
    MUSIC_TAB(interfaceId = 187, fixedChildId = 219, resizeChildId = 105),
    LOGOUT_TAB(interfaceId = 182, fixedChildId = 222, resizeChildId = 108),

    HP_ORB(interfaceId = 748, fixedChildId = 183, resizeChildId = 177),
    PRAYER_ORB(interfaceId = 749, fixedChildId = 185, resizeChildId = 178),
    ENERGY_ORB(interfaceId = 750, fixedChildId = 186, resizeChildId = 179),
    SUMMONING_ORB(interfaceId = 747, fixedChildId = 188, resizeChildId = 180),
    SPLIT_PM(interfaceId = 754, fixedChildId = 17, resizeChildId = 72),

    // N361 (owner 2026-10-24: "in onze dmm hud hebben we al multi combat icoon, nu hebben we er 2"): the 667 crossed-swords
    // interface 745 is no longer opened - the Deadman HUD shows multicombat (DeadmanSkullHud). Varc 616 is still sent.
    MULTI_ICON(interfaceId = -1, fixedChildId = 15, resizeChildId = 15),

    MAIN_SCREEN(
        interfaceId = -1,
        fixedChildId = 9,
        resizeChildId = 12,
        clickThrough = false,
    ),

    COLLECTION_NOTIFICATION(
        interfaceId = -1,
        fixedChildId = gg.rsmod.game.tools.importer.AllSettingsInterfaceImportTool.COLLECTION_FIXED_CHILD,
        resizeChildId = gg.rsmod.game.tools.importer.AllSettingsInterfaceImportTool.COLLECTION_RESIZE_CHILD,
    ),

    MAIN_SCREEN_OVERLAY(
        interfaceId = -1,
        fixedChildId = 8,
        resizeChildId = 9,
        clickThrough = true,
    ),

    // Note: this is used for interfaces such as the skill menu where it has a
    // background that should fill the entire game screen.
    MAIN_SCREEN_FULL(
        interfaceId = -1,
        fixedChildId = 9,
        resizeChildId = 11,
        clickThrough = false,
    ),

    TAB_AREA(interfaceId = -1, fixedChildId = 199, resizeChildId = 87),

    PVP_OVERLAY(interfaceId = -1, fixedChildId = 19, resizeChildId = 10, clickThrough = true),

    ;

    companion object {
        val values = enumValues<InterfaceDestination>()
    }
}

fun getDisplayComponentId(displayMode: DisplayMode) =
    when (displayMode) {
        DisplayMode.FIXED -> 548
        DisplayMode.RESIZABLE_NORMAL -> 746
        else -> throw RuntimeException("Unhandled display mode.")
    }

fun getChildId(
    pane: InterfaceDestination,
    displayMode: DisplayMode,
): Int =
    when (displayMode) {
        DisplayMode.FIXED -> pane.fixedChildId
        DisplayMode.RESIZABLE_NORMAL -> pane.resizeChildId
        else -> throw RuntimeException("Unhandled display mode.")
    }
