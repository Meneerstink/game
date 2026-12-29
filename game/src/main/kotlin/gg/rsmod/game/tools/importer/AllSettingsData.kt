package gg.rsmod.game.tools.importer

/**
 * SETTINGS-OSRS-ALLSETTINGS (owner 11-12: "a en b ... bouw je ze exact na"): the rows of the OSRS All Settings window (OSRS interface
 * 134 `settings`), shared by [AllSettingsInterfaceImportTool] (builds 667 interface [INTERFACE_ID]) and the server plugin (AllSettings).
 *
 * Source: the OSRS cache structs (Joshua-F/osrs-dumps config, openrs2 2686): enum 422 = the categories (struct param 744 name, param
 * 745 = enum of rows), a row struct = param 1086 name, 1096 description, 1078 type, 1077 the setting id, 1091 the dropdown enum (its
 * default = the widest text, [Row.wide]), 1093/1100 a button's column/height, 1230 a colour's default, 1102 a slider's notches,
 * 1111-1113 an input's unit/empty text. Only the rows the owner chose (group A = works here, group B = handy for Deadman, shown locked
 * until built; screens/SETTINGS-OSRS/ALLSETTINGS-VOORSTEL.txt) are listed, in OSRS order, with the OSRS section headers around them.
 * Generated from the cache by the scratch script gen.py (11-12); edit by hand from here on.
 */
object AllSettingsData {
    const val INTERFACE_ID = 1288

    val CATEGORIES = listOf("Activities", "Audio", "Chat", "Controls", "Display", "Gameplay", "Interfaces", "Warnings")

    // OSRS row types (struct param 1078)
    const val TOGGLE = 0
    const val SLIDER = 1
    const val DROPDOWN = 2
    const val KEYBIND = 3
    const val INPUT = 4
    const val HEADER = 5
    const val BUTTON = 6
    const val TEXT = 8
    const val COLOUR = 9

    /**
     * CHATKLEUREN-2912 (owner 29-12, plate CHATKLEUREN-NIEUW-2912): rows OSRS has not got, the colours of the messages about combat pets; an example in the
     * chosen colour stands under each. The rows for chat this game has not got (Auto chat, Clan chat, 'Did you know?') are out.
     */
    const val PET_OWN = 9001
    const val PET_ENEMY = 9002
    const val PET_READY = 9003
    const val PET_RESET = 9004

    class Row(
        val category: Int,
        val type: Int,
        val name: String,
        val description: String,
        val options: List<String>,
        /** OSRS setting id (struct param 1077) - the key the plugin maps to a setting here. */
        val osrs: Int,
        /** Dropdown: the widest text (the enum default); input: "empty text|unit|units". */
        val wide: String,
        /** Button: column * 1000 + row height; colour: the default colour; slider: the notches. */
        val extra: Int,
    )

    val ROWS: List<Row> =
        listOf(
            Row(0, 5, "Combat", "", emptyList(), -1, "", 0),
            Row(0, 0, "Data orbs - Regeneration indicators", "When enabled, adds a regeneration timer around your HP and special attack orbs on your minimap.", emptyList(), 116, "", 0),
            Row(0, 0, "Hitsplat tinting", "When enabled, hitsplats caused by damage that you did not deal are tinted.", emptyList(), 5, "", 0),
            Row(0, 0, "Max hit hitsplats", "When enabled, your max hit hitsplats will look different from non max hits. (Excludes fixed damage, damage from effects such as recoil, retribution, vengeance, corruption, poison and venom, as well as damage from thralls.)", emptyList(), 279, "", 0),
            Row(0, 4, "Max hit hitsplats threshold", "Max hits below this threshold will not show max hit hitsplats.", emptyList(), 280, "Input value||", 0),
            Row(1, 5, "Volume", "", emptyList(), -1, "", 0),
            Row(1, 1, "Master volume", "", emptyList(), 319, "", 0),
            Row(1, 1, "Music volume", "", emptyList(), 30, "", 0),
            Row(1, 1, "Sound effects volume", "", emptyList(), 31, "", 0),
            Row(1, 1, "Area sounds volume", "", emptyList(), 32, "", 0),
            Row(1, 6, "Reset volume sliders to default", "", emptyList(), 468, "", 2044),
            Row(1, 5, "Music Settings", "", emptyList(), -1, "", 0),
            Row(1, 0, "Music unlock message", "When enabled, a message will be shown in the chatbox when you unlock a new music track.", emptyList(), 33, "", 0),
            Row(2, 5, "Game Chat", "", emptyList(), -1, "", 0),
            Row(2, 2, "Friend Login/Logout messages", "When timeout is selected, the message you receive when a friend logs in will be removed after an amount of time.", listOf("Timeout", "On", "Off"), 44, "Timeout", 0),
            Row(2, 0, "Split friends private chat", "When enabled, shows your private messages above your chat box.", emptyList(), 35, "", 0),
            Row(2, 2, "Chat timestamps", "When enabled, timestamps will be shown alongside messages that appear in your chat box. These can be displayed in either server time (as the game sees it) or local time (as your device sees it).", listOf("Off", "On (Server time)", "On (Local time)"), 119, "On (Server time)", 0),
            Row(2, 0, "Enable precise timing", "When enabled, shows your timers to the nearest tenth of a second.", emptyList(), 82, "", 0),
            Row(2, 0, "Examine price info - Grand Exchange", "When enabled, shows Grand Exchange price when examining items.", emptyList(), 234, "", 0),
            Row(2, 0, "Examine price info - Alchemy", "When enabled, shows alchemy price when examining items.", emptyList(), 235, "", 0),
            Row(2, 0, "Collection log - New addition notification", "Sends a chat notification whenever a new item is added to your Collection log.", emptyList(), 85, "", 0),
            Row(2, 0, "Loot drop notifications", "Shows a message in the chat that lets you know a valuable item has dropped. This is based on the threshold you set.", emptyList(), 38, "", 0),
            Row(2, 4, "Minimum item value needed for loot notification", "If an item drops that is worth more than this value, a message will be shown in chat to let you know.", emptyList(), 39, "Input value|coin|coins", 0),
            Row(2, 0, "Untradeable loot notifications", "When enabled, shows a message in chat when you receive an untradeable item as a drop.", emptyList(), 40, "", 0),
            Row(2, 0, "Filter out boss kill-count with spam-filter", "When enabled, boss kill-count will no longer appear in chat when you kill a boss.", emptyList(), 41, "", 0),
            Row(2, 5, "Chat Colour - Opaque", "", emptyList(), -1, "", 0),
            Row(2, 8, "The following options control which colour to display chat messages in an opaque chatbox.", "", emptyList(), -1, "", 0),
            Row(2, 9, "Public chat", "", emptyList(), 87, "", 0x0000FF),
            Row(2, 9, "Private chat", "", emptyList(), 89, "", 0x7F0000),
            Row(2, 9, "Friend chat", "", emptyList(), 97, "", 0x7F0000),
            Row(2, 9, "Broadcast", "", emptyList(), 94, "", 0xA53FFF),
            Row(2, 9, "Incoming trade request", "", emptyList(), 101, "", 0x7F007F),
            Row(2, 9, "Incoming challenge request", "", emptyList(), 103, "", 0x7E3200),
            Row(2, 6, "Reset opaque chat colours", "", emptyList(), 107, "", 2044),
            Row(2, 5, "Chat Colour - Transparent", "", emptyList(), -1, "", 0),
            Row(2, 8, "The following options control which colour to display chat messages in a transparent chatbox.", "", emptyList(), -1, "", 0),
            Row(2, 9, "Public chat", "", emptyList(), 88, "", 0x9090FF),
            Row(2, 9, "Private chat", "", emptyList(), 90, "", 0xBF2020),
            Row(2, 9, "Friend chat", "", emptyList(), 98, "", 0xEF5050),
            Row(2, 9, "Broadcast", "", emptyList(), 95, "", 0xA53FFF),
            Row(2, 9, "Incoming trade request", "", emptyList(), 102, "", 0xDF20FF),
            Row(2, 9, "Incoming challenge request", "", emptyList(), 104, "", 0xFF20DF),
            Row(2, 6, "Reset transparent chat colours", "", emptyList(), 108, "", 2044),
            Row(2, 5, "Chat Colour - Combat pets", "", emptyList(), -1, "", 0),
            Row(2, 9, "Your combat pet", "What your own pet does.<br><col=a55aff>Durial321 has FROZEN Iron Mike!</col>", emptyList(), PET_OWN, "", 0xA55AFF),
            Row(2, 9, "Enemy combat pet", "What a pet does to you, or your pet is defeated.<br><col=ff5a4a>Zezima's pet Durial321 ATTACKS you!</col>", emptyList(), PET_ENEMY, "", 0xFF5A4A),
            Row(2, 9, "Combat pet ready", "Your pet is ready, or you defeated one.<br><col=5ae650>Durial321 is READY to fight again!</col>", emptyList(), PET_READY, "", 0x5AE650),
            Row(2, 6, "Reset combat pet colours", "", emptyList(), PET_RESET, "", 2044),
            Row(3, 5, "Control Options", "", emptyList(), -1, "", 0),
            Row(3, 0, "Player Trade options", "Select whether Trade options are shown on other players, if available.", emptyList(), 312, "", 0),
            Row(3, 0, "Player Report options", "Select whether Report options are shown on other players, if available.", emptyList(), 372, "", 0),
            Row(3, 2, "Player Attack options", "Select what the default left click option on another player will be.", listOf("Depends on combat levels", "Always right-click", "Left-click where available", "Hidden", "Right-click for clanmates"), 55, "Left-click where available", 0),
            Row(3, 2, "NPC Attack options", "Select what the default left click option on an NPC will be.", listOf("Depends on combat levels", "Always right-click", "Left-click where available", "Hidden"), 56, "Left-click where available", 0),
            Row(3, 0, "PK Skull Prevention", "When enabled, you will be prevented from attacking players in any way that would cause you to become skulled.", emptyList(), 206, "", 0),
            Row(3, 0, "Anti Drag", "When enabled, disables dragging items in your inventory based on your Anti Drag settings.", emptyList(), 115, "", 0),
            Row(3, 4, "Anti Drag - Delay", "Delay, in milliseconds, between dragging an item in the inventory and when it will actually start being dragged. Useful for preventing accidental drags. Value will be rounded to the nearest 20ms (max 5000).", emptyList(), 236, "Input value|ms|ms", 0),
            Row(3, 0, "Move follower options lower down", "Moves the pet options lower down in the options menu, this stops your left click on the pet being Talk-to.", emptyList(), 50, "", 0),
            Row(3, 2, "Ctrl+click to invert run mode", "Set whether holding Ctrl when clicking to walk or interact will temporarily invert your selected run mode.", listOf("Never", "Walk -> Run Only", "Run -> Walk Only", "Always"), 207, "Run -> Walk Only", 0),
            Row(3, 5, "Keybinds", "", emptyList(), -1, "", 0),
            Row(3, 3, "combat", "", emptyList(), 16, "None", 0),
            Row(3, 3, "prayer", "", emptyList(), 17, "None", 0),
            Row(3, 3, "settings", "", emptyList(), 18, "None", 0),
            Row(3, 3, "skills", "", emptyList(), 19, "None", 0),
            Row(3, 3, "magic", "", emptyList(), 20, "None", 0),
            Row(3, 3, "emotes", "", emptyList(), 21, "None", 0),
            Row(3, 3, "quests", "", emptyList(), 22, "None", 0),
            Row(3, 3, "friends", "", emptyList(), 23, "None", 0),
            Row(3, 3, "friendschat", "", emptyList(), 24, "None", 0),
            Row(3, 3, "inventory", "", emptyList(), 25, "None", 0),
            Row(3, 3, "clanchat", "", emptyList(), 26, "None", 0),
            Row(3, 3, "music", "", emptyList(), 27, "None", 0),
            Row(3, 3, "equipment", "", emptyList(), 28, "None", 0),
            Row(3, 3, "logout", "", emptyList(), 29, "None", 0),
            Row(3, 6, "Restore default keybinds", "", emptyList(), 58, "", 44),
            Row(3, 0, "Esc closes the current interface", "When enabled, the escape key will close your active interface.", emptyList(), 57, "", 0),
            Row(4, 5, "Graphics", "", emptyList(), -1, "", 0),
            Row(4, 1, "Screen Brightness", "Change the level of brightness to make the world look lighter or darker.", emptyList(), 15, "", 5),
            Row(4, 1, "Camera zoom distance", "Use the slider to change the camera zoom level.", emptyList(), 14, "", 0),
            Row(4, 0, "Scroll wheel can change zoom distance", "When enabled, the scroll wheel can change the camera zoom.", emptyList(), 13, "", 0),
            Row(4, 0, "Full screen", "When enabled, the client will be displayed in full screen mode.", emptyList(), 241, "", 0),
            Row(4, 0, "Transparent side panel", "When enabled, your side panel will be transparent.", emptyList(), 2, "", 0),
            Row(4, 0, "Transparent chatbox", "When enabled, in resizable mode make the chatbox background transparent.", emptyList(), 11, "", 0),
            Row(5, 5, "Options", "", emptyList(), -1, "", 0),
            Row(5, 0, "Accept aid", "When enabled, helpful spells that target other players can be cast on you.", emptyList(), 59, "", 0),
            Row(5, 0, "Deep Wilderness lever default option", "When enabled, the deep Wilderness teleport lever will take you to Edgeville by default instead of Ardougne.", emptyList(), 296, "", 0),
            Row(5, 0, "Automatically smash empty vials", "When enabled, you will automatically destroy empty vials when you drink the last dose of a potion.", emptyList(), 380, "", 0),
            Row(5, 4, "Energy threshold to re-enable running", "After your run energy has naturally depleted, you will automatically start running again once you have this much energy. Set to 0 to stop auto-enabling.", emptyList(), 389, "Do not enable||", 0),
            Row(5, 2, "AFK logout timer", "Determines how long you can remain idle before being logged out.", listOf("5 minutes", "10 minutes", "15 minutes", "20 minutes", "25 minutes", "30 minutes"), 438, "5 minutes", 0),
            Row(6, 5, "General", "", emptyList(), -1, "", 0),
            Row(6, 2, "Game client layout", "Select which client mode you would like to play the game in.<br>Fixed mode is the classic client layout.<br>Resizable will let you make the client as large as your screen.", listOf("Fixed - Classic layout", "Resizable - Classic layout", "Fullscreen"), 12, "Resizable - Classic layout", 0),
            Row(6, 0, "Show attack style", "When enabled, your active attack style will be displayed on the top-level interface.", emptyList(), 123, "", 0),
            Row(6, 0, "Show data orbs", "When enabled, data orbs are shown around the world map.", emptyList(), 8, "", 0),
            Row(6, 0, "Collection log - New addition popup", "Opens a popup whenever a new item is added to your Collection log.", emptyList(), 171, "", 0),
            Row(6, 0, "Accept trade delay", "When enabled, you will have to wait 3 seconds after a change is made before you can click the accept button when trading another player.", emptyList(), 205, "", 0),
            Row(6, 0, "Precise combat level", "When enabled, the combat interface will show your combat level to two decimal places rather than as a whole number.", emptyList(), 311, "", 0),
            Row(6, 2, "Level-up pop-up notifications", "A pop-up may open in the chatbox to congratulate you as you level-up a skill. It may optionally be followed by a pop-up list of some features unlocked at that level.", listOf("Disabled", "Show level only", "Show level & unlocks"), 315, "Show level & unlocks", 0),
            // OSRS Quest List (struct 2255 and the settings under it), the settings of QuestListSettings (ALLSETTINGS-BUGS-2212/06)
            Row(6, 5, "Quest List", "", emptyList(), -1, "", 0),
            Row(6, 2, "Quest list sorting", "Determines how your quest list is sorted.", listOf("Classic", "Alphabetically", "Status", "Difficulty", "Length", "Storyline"), 214, "Alphabetically", 0),
            Row(6, 2, "Show quests you lack the requirements for", "Determines how quests that you lack the requirements for are shown in the quest list.", listOf("Show as normal", "Show as unavailable", "Hide"), 215, "Show as unavailable", 0),
            Row(6, 2, "Show quests you lack the recommended stats for", "Determines how quests that you lack the recommended stats for are shown in the quest list.", listOf("Show as normal", "Show as unavailable", "Hide"), 216, "Show as unavailable", 0),
            Row(6, 0, "Hide unstarted quests", "Hides unstarted quests in the quest list.", emptyList(), 217, "", 0),
            Row(6, 2, "Show quests in progress", "Determines how quests in progress are shown in the quest list.", listOf("Always show first", "Use sorting setting", "Hide"), 218, "Use sorting setting", 0),
            Row(6, 2, "Show completed quests", "Determines how completed quests are shown in the quest list.", listOf("Always show last", "Use sorting setting", "Hide"), 219, "Use sorting setting", 0),
            Row(6, 0, "Hide miniquests", "Hides miniquests in the quest list.", emptyList(), 220, "", 0),
            Row(6, 0, "Hide quests", "Hides quests in the quest list.", emptyList(), 221, "", 0),
            Row(6, 2, "Quest list text size", "Determines the size of the text in your quest list.", listOf("Small", "Large"), 222, "Small", 0),
            Row(6, 0, "Hide quest list headers", "Hides category headers in the quest list.", emptyList(), 239, "", 0),
            Row(6, 0, "Disable quest list text shadows", "Removes shadows from the text in your quest list.", emptyList(), 223, "", 0),
            Row(6, 9, "Unstarted quest text colour", "Determines the text colour for unstarted quests in your quest list.", emptyList(), 224, "", 0xFF0000),
            Row(6, 9, "In progress quest text colour", "Determines the text colour for quests in progress in your quest list.", emptyList(), 225, "", 0xFFFF00),
            Row(6, 9, "Completed quest text colour", "Determines the text colour for completed quests in your quest list.", emptyList(), 226, "", 0x0DC10D),
            Row(6, 9, "Unavailable quest text colour", "Determines the text colour for unavailable quests in your quest list.", emptyList(), 227, "", 0x9F9F9F),
            Row(6, 6, "Reset quest list text colours", "", emptyList(), 228, "", 2044),
            Row(6, 5, "Tooltips", "", emptyList(), -1, "", 0),
            Row(6, 0, "Show the remaining XP for a level in the stats panel", "When enabled, displays the XP needed to reach the next level when viewing the amount of XP you have in a skill.", emptyList(), 3, "", 0),
            Row(6, 0, "Show prayer tooltips", "When enabled, hovering over a prayer shows the prayers effect.", emptyList(), 4, "", 0),
            Row(6, 0, "Show special attack tooltip", "When enabled, hovering over the special attack bar will show its effect.", emptyList(), 6, "", 0),
            Row(6, 5, "Buff Bar", "", emptyList(), -1, "", 0),
            Row(6, 0, "Display buff bar", "When enabled, shows the buff bar to the player with any enabled buffs.", emptyList(), 124, "", 0),
            Row(6, 0, "Tooltips for buffs", "When enabled, shows a tooltip when you hover over a buff with the mouse.", emptyList(), 128, "", 0),
            Row(6, 0, "Home teleport cooldown", "When enabled, shows the home teleport cooldown.", emptyList(), 125, "", 0),
            Row(6, 0, "Teleport block duration", "When enabled, shows how long you are teleport blocked for.", emptyList(), 129, "", 0),
            Row(6, 0, "Imbued heart cooldown", "When enabled, shows how long until you can use the Imbued or Saturated heart buff again.", emptyList(), 133, "", 0),
            Row(6, 0, "Vengeance cooldown", "When enabled, shows how long until you can cast Vengeance again.", emptyList(), 134, "", 0),
            Row(6, 0, "Vengeance active", "When enabled, shows if you currently have Vengeance cast on you.", emptyList(), 135, "", 0),
            Row(6, 0, "Stamina duration", "When enabled, shows how long the Stamina effect will last.", emptyList(), 136, "", 0),
            Row(6, 0, "Freeze/Entangled duration", "When enabled, shows how long you are frozen/entangled for.", emptyList(), 141, "", 0),
            Row(6, 0, "Antifire potion durations", "When enabled, shows how long Antifire potions will last.", emptyList(), 144, "", 0),
            Row(6, 0, "Anti-venom and poison potion durations", "When enabled, shows how long Anti-venom and poison potions will last.", emptyList(), 145, "", 0),
            Row(6, 0, "Deadman blighted overload", "When enabled, shows how long blighted Overload potions will last.", emptyList(), 385, "", 0),
            Row(7, 5, "Teleports", "", emptyList(), -1, "", 0),
            Row(7, 8, "The following options control the warning messages for <col=ffffff>teleport spells</col> that take you to the wilderness. When enabled, you will be shown a warning message when you cast a teleport spell to the wilderness.", "", emptyList(), -1, "", 0),
            // OSRS 60 "Show warning when casting: Teleport to Target" weg: Bounty Hunter-spreuk, bestaat hier niet (SETTINGS-OSRS-ALLSETTINGS/19).
            Row(7, 0, "Show warning when casting: Dareeyak Teleport", "When enabled, shows a warning before using this teleport.", emptyList(), 61, "", 0),
            Row(7, 0, "Show warning when casting: Carrallanger Teleport", "When enabled, shows a warning before using this teleport.", emptyList(), 62, "", 0),
            Row(7, 0, "Show warning when casting: Annakarl Teleport", "When enabled, shows a warning before using this teleport.", emptyList(), 63, "", 0),
            Row(7, 0, "Show warning when casting: Ghorrock Teleport", "When enabled, shows a warning before using this teleport.", emptyList(), 64, "", 0),
            Row(7, 0, "Show warning on Wilderness teleport levers", "When enabled, shows a warning before using this teleport.", emptyList(), 253, "", 0),
            Row(7, 6, "Enable Wilderness teleport warnings", "", emptyList(), 77, "", 44),
            Row(7, 6, "Disable Wilderness teleport warnings", "", emptyList(), 76, "", 2044),
            Row(7, 5, "Tablets", "", emptyList(), -1, "", 0),
            Row(7, 8, "The following options control the warning messages for <col=ffffff>teleport tablets</col> that take you to the wilderness. When enabled, you will be shown a warning message when using a teleport tablet to the wilderness.", "", emptyList(), -1, "", 0),
            Row(7, 0, "Show warning when using tablet: Dareeyak", "When enabled, shows a warning before using this tablet.", emptyList(), 70, "", 0),
            Row(7, 0, "Show warning when using tablet: Carrallanger", "When enabled, shows a warning before using this tablet.", emptyList(), 71, "", 0),
            Row(7, 0, "Show warning when using tablet: Annakarl", "When enabled, shows a warning before using this tablet.", emptyList(), 72, "", 0),
            Row(7, 0, "Show warning when using tablet: Ghorrock", "When enabled, shows a warning before using this tablet.", emptyList(), 73, "", 0),
            Row(7, 0, "Show warning when using tablet: Cemetery", "When enabled, shows a warning before using this tablet.", emptyList(), 68, "", 0),
            Row(7, 0, "Show warning when using tablet: Wilderness Crabs", "When enabled, shows a warning before using this tablet.", emptyList(), 69, "", 0),
            Row(7, 0, "Show warning when using tablet: Ice Plateau", "When enabled, shows a warning before using this tablet.", emptyList(), 67, "", 0),
            Row(7, 6, "Enable tablet warnings", "", emptyList(), 75, "", 44),
            Row(7, 6, "Disable tablet warnings", "", emptyList(), 74, "", 2044),
            Row(7, 5, "Items", "", emptyList(), -1, "", 0),
            Row(7, 0, "Drop item warning", "When enabled, if you go to drop an item that has a higher value than the threshold you set, a warning will appear.", emptyList(), 42, "", 0),
            Row(7, 4, "Minimum item value needed for drop item warning", "If you go to drop an item that is worth more than this value, a warning will appear.", emptyList(), 43, "Input value|coin|coins", 0),
            Row(7, 4, "Minimum item value needed for Alchemy spells warning", "When casting Alchemy spells, if the item is worth more than this value, a warning will be shown.", emptyList(), 66, "0 coins|coin|coins", 0),
            Row(7, 5, "Other notifications", "", emptyList(), -1, "", 0),
            Row(7, 0, "Logout notifier", "When enabled, a notification will be sent 30 seconds before you logout.", emptyList(), 185, "", 0),
            Row(7, 0, "Show warning on exiting Ferox Enclave", "When enabled, shows a warning before exiting Ferox Enclave.", emptyList(), 255, "", 0),
            Row(7, 0, "Show warning when a buy offer price is too high in the Grand Exchange", "When enabled, shows a warning when placing a buy offer that is more than 10 times of the guide price.", emptyList(), 297, "", 0),
            Row(7, 0, "Show warning when a sell offer price is too low in the Grand Exchange", "When enabled, shows a warning when placing a sell offer that is lower than 10% of the guide price.", emptyList(), 298, "", 0),
        )

    /**
     * Group A: the rows that work here (OSRS setting ids). Every other row (group B) is drawn locked - grey text, the grey toggle box -
     * as OSRS draws a setting whose requirement is not met, until it is built.
     */
    // Removed rows (owner 11-12 'instellingen die niet ok zijn in onze server mogen eruit'): 65 Alchemy on untradeables (alchemy here
    // refuses every untradeable, alchemy.plugin.kts) and 143 Divine potion durations (the owner removed the divine potions, RemovedPotions).
    val WORKING =
        setOf(
            319, 30, 31, 32, 468, // volumes + reset
            44, 119, // chat: friend login, timestamps
            87, 89, 97, 94, 101, 103, 107, 88, 90, 98, 95, 102, 104, 108, PET_OWN, PET_ENEMY, PET_READY, PET_RESET, // the chat colours (AllSettings.CHAT_COLOURS)
            55, 56, 206, 58, 57, // controls: attack options, skull prevention, restore keybinds, esc
            16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, // controls: the fourteen side-panel keybinds
            15, 14, 13, // display: brightness, zoom, scroll-wheel zoom
            241, // display: full screen (FULLSCREEN_BOX_SCRIPT, ALLSETTINGS-BUGS-2212/01)
            2, 11, // display: transparent side panel / chatbox (owner 28-12, client RspsSidePanel / RspsChatbox)
            214, 215, 216, 217, 218, 219, 220, 221, 222, 223, 224, 225, 226, 227, 228, 239, // Quest List (QuestListSettings, ALLSETTINGS-BUGS-2212/06)
            59, // accept aid
            12, // game client layout
            42, 43, // drop item warning + its minimum value
            438, // AFK logout timer (eigenaar 11-12 19:4x, AfkLogout)
            33, // Music unlock message (PlayerExt.unlockSong)
            38, 39, 40, // Loot drop notifications + its value, Untradeable loot notifications (DropNotifications)
            85, // Collection log - New addition notification (CollectionLog.NOTIFY, SETTINGS-OSRS-ALLSETTINGS/20)
            41, // Filter out boss kill-count (KillCounts.FILTER_BOSS_KC)
            296, // Deep Wilderness lever default option (AllSettings.DEEP_LEVER_EDGEVILLE, levers.plugin.kts; default off)
            380, // Automatically smash empty vials (AllSettings.SMASH_VIALS, Potions.drinkAt; default off)
            66, // Minimum item value for the Alchemy spells warning (alchemy.plugin.kts, default 50,000)
            389, // Energy threshold to re-enable running (RunEnergy.REENABLE_AT, default 0 = do not enable)
            205, // Accept trade delay (trading ACCEPT_TRADE_DELAY, 3 s after a change, default off)
            311, // Precise combat level
            171, // Collection log pop-up
            372, // Player Report options (ReportAbuseOsrs.PLAYER_REPORT_OPTIONS: the "Report" op on other players, default on)
            185, // Logout notifier (AfkLogout.NOTIFIER: a message 30 seconds before the AFK logout, default off)
            315, // Level-up pop-up notifications (AllSettings.LEVEL_UP_POPUP: Disabled / Show level only)
            61, 62, 63, 64, // Show warning when casting Dareeyak / Carrallanger / Annakarl / Ghorrock Teleport (AllSettings.WILD_SPELL_WARN_OFF)
            253, // Show warning on Wilderness teleport levers (DISABLE_LEVER_WARNING, levers.plugin.kts)
            67, 68, 69, 70, 71, 72, 73, 74, 75, // tablet warnings = the tablet's Configure switch (AllSettings.TABLET_WARN_ITEM) + Disable/Enable all
            50, 8, 4, 3, 116, 280, // carried out by the client: follower options, data orbs, prayer tooltips, remaining XP, regeneration rings, max hit threshold
            76, 77, // Disable / Enable Wilderness teleport warnings (the spell rows 61-64)
            297, 298, // Grand Exchange price warnings (opt-in, owner 13-12)
            234, 235, // Examine price info - Grand Exchange and Alchemy
            312, // Player Trade options (AllSettings.TRADE_OPTION_HIDDEN; donor TSPS docs/settings.md: the server sends/removes "Trade with" on the click)
            255, // Show warning on exiting Ferox Enclave (FeroxExitWarning.NO_WARNING = the barrier's "Yes, and don't ask again.", TSPS Barriers.FeroxEnclave.js)
            // bouwer1 18-12: rows the client's RuneLite-style plugins already do (AllSettings.HUD_TOGGLES + the Anti Drag delay)
            207, // Ctrl+click to invert run mode (CtrlClickRun.MODE)
            35, // Split friends private chat (varp 287)
            5, 6, 128, 82, // Hitsplat tinting, Special attack tooltip, Tooltips for buffs, Precise timing (client)
            115, 236, 279, 124, 125, 129, 133, 134, 135, 136, 141, 144, 145, 385,
        )

    fun locked(row: Row) = row.type != HEADER && row.type != TEXT && row.osrs !in WORKING

    /** OSRS setting id -> row. */
    fun row(osrs: Int): Row = ROWS.first { it.osrs == osrs && it.type != HEADER && it.type != TEXT }

    // ---- sprites this window imports itself (667 id = [SPRITE_FIRST] + index; first free after the side panel's 9924..9949) ----
    const val SPRITE_FIRST = 9950
    val OSRS_SPRITES =
        intArrayOf(
            1004, 1005, 1006, 1007, 1008, 1009, 1010, 1011, // 0-7 settings_tabs,0-7 (the shown category)
            1012, 1013, 1014, 2834, 2835, 2836, 2837, 2838, 2839, // 8-16 settings_tabs,8-16 (the other categories)
            2847, 2848, 2849, 2850, // 17-20 toggle_box,0-3 (off, on, locked off, locked on)
            788, // 21 scrollbar_v2,1 (the dropdown arrow)
            2855, 2856, 2858, 2859, 2863, // 22-26 settings_slider,3/4/6/7/11 (track middle, right end, bobbles, notch)
            1123, 1124, 1125, // 27-29 ge_textbackdrop,0-2 (search bar)
            773, // 30 scrollbar_v2,0 (the arrow of an open dropdown)
        )

    /**
     * The keybind entries (OSRS settings_create_keybind_entry, type 3, setting ids 16..29 in the OSRS order): the ClientHudConfig
     * key ("keybinding.<tab>", KeybindingUi) of each. The icon is the tab's (KeybindingInterfaceImportTool.ROWS), the box lists
     * OSRS enum 3506 (None, F1..F12, ESC) = ClientHudConfig.KEYBIND_KEYS.
     */
    val KEYBIND_TAB: Map<Int, String> =
        linkedMapOf(
            16 to "combat",
            17 to "prayer",
            18 to "settings",
            19 to "skills",
            20 to "magic",
            21 to "emotes",
            22 to "quests",
            23 to "friends",
            24 to "friendschat",
            25 to "inventory",
            26 to "clanchat",
            27 to "music",
            28 to "equipment",
            29 to "logout",
        )

    val KEYBIND_OPTIONS = listOf("None", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12", "ESC")

    fun sprite(osrs: Int): Int {
        val index = OSRS_SPRITES.indexOf(osrs)
        require(index >= 0) { "OSRS sprite $osrs is not part of the All Settings import" }
        return SPRITE_FIRST + index
    }

    /** toggle_box,0..3 (OSRS settings_create_toggle): off, on, locked off, locked on. */
    fun toggleSprite(on: Boolean, locked: Boolean): Int = sprite(intArrayOf(2847, 2848, 2849, 2850)[(if (locked) 2 else 0) + (if (on) 1 else 0)])

    // ---- clientscripts (first free after the side panel's 5451..5455) ----
    /** LAYOUT_SCRIPT(layer, first, last, alternate, scroll, scrollbar): stacks the shown children of a layer (see the tool). */
    const val LAYOUT_SCRIPT = 5456
    /** HOVER_TRANS_SCRIPT(target, marker, over): trans 240 under the mouse, else the marker's trans (the row's stripe). */
    const val HOVER_TRANS_SCRIPT = 5457
    /** SET_TRANS_SCRIPT(target, trans). */
    const val SET_TRANS_SCRIPT = 5458
    /** SET_COLOUR_SCRIPT(target, colour). */
    const val SET_COLOUR_SCRIPT = 5459
    /** SLIDER_SCRIPT(kind, max, mousex, value, bobble): the 304 px OSRS slider (side panel kinds, ControlsSettingsInterfaceImportTool). */
    const val SLIDER_SCRIPT = 5460
    /** WHEEL_BOX_SCRIPT(toggle, box): the scroll-wheel zoom toggle box (client setting 7954/7955). */
    const val WHEEL_BOX_SCRIPT = 5461
    /** DROPDOWN_SCRIPT(panel, close, settings, x, y, width, height): sizes and places the dropdown panel under (or above) its box. */
    const val DROPDOWN_SCRIPT = 5462
    const val INFO_MODE_SCRIPT = 5463
    const val ROW_INFO_SCRIPT = 5464
    /** STACK_SCRIPT(first layer, last layer, settings, scrollbar): the shown category layers under each other, scroll size, scrollbar. */
    const val STACK_SCRIPT = 5465
    /** FULLSCREEN_BOX_SCRIPT(toggle, box, offSprite, onSprite): the Full screen toggle box (client window mode 3). */
    const val FULLSCREEN_BOX_SCRIPT = 5466

    // ---- fixed component ids ----
    /** v2 stone buttons in the title bar: +0 layer (op), +1..9 out pieces, +10 'in' layer (mouse-over), +11..19 in pieces, +20 text. */
    const val LESS_INFO = 14
    const val HIDE_LOCKED = 35
    const val V2_COUNT = 21
    const val V2_IN = 10
    const val V2_TEXT = 20
    const val CONTENT = 56
    const val SEARCH = 57
    const val SEARCH_TITLE = 58
    const val SEARCH_BAR = 59
    const val SEARCH_TEXT = 63
    const val CATEGORY_FRAME = 64
    const val SETTINGS_FRAME = 67
    const val CATEGORY_LIST = 70
    const val SETTINGS = 71
    const val SCROLLBAR = 72
    const val TAB_FIRST = 73

    /** Per category tab: +0..8 shown pieces, +9..17 other pieces, +18 text, +19 click layer. */
    const val TAB_STRIDE = 20
    const val TAB_OTHER = 9
    const val TAB_TEXT = 18
    const val TAB_CLICK = 19

    fun tab(category: Int) = TAB_FIRST + category * TAB_STRIDE

    val CATEGORY_LAYER_FIRST = TAB_FIRST + CATEGORIES.size * TAB_STRIDE

    fun categoryLayer(category: Int) = CATEGORY_LAYER_FIRST + category

    val ROWS_FIRST = CATEGORY_LAYER_FIRST + CATEGORIES.size

    // Per row: +0 holder layer, +1 stripe rect, +2 marker rect (hidden, keeps the stripe's trans for the mouse-over), then per type:
    const val ROW_STRIPE = 1
    const val ROW_MARKER = 2
    const val ROW_TEXT = 3 // name (toggle/dropdown/input/colour/slider) or the text (header/text)
    const val ROW_DESC = 4 // description (toggle: +5)
    const val TOGGLE_BOX = 4
    const val TOGGLE_DESC = 5
    const val BOX_BACK = 5 // dropdown/input: +5 tradebacking, +6 outer, +7 inner
    const val DROPDOWN_ARROW = 8
    const val DROPDOWN_VALUE = 9
    const val DROPDOWN_CLICK = 10
    const val INPUT_VALUE = 8
    const val INPUT_CLICK = 9
    const val COLOUR_SWATCH = 5
    const val COLOUR_OUTLINE = 6
    const val COLOUR_CLICK = 7
    const val SLIDER_TRACK = 5 // 19 pieces, then the notches, the container and the bobble

    /** Brightness: the client has 4 levels (1..4) -> 2 notches between the ends; the other sliders are continuous. */
    fun sliderNotches(row: Row): Int = if (row.osrs == 15) 2 else 0

    fun sliderContainer(row: Row): Int = SLIDER_TRACK + 19 + sliderNotches(row)

    /** Button: +0 layer (op Select), +1..9 out pieces (tradebacking + v2_stone_button), +10 in layer, +11..19 in pieces, +20 text. */
    const val BUTTON_COUNT = 21

    /**
     * Keybind entry (122x44): +0 layer, +1 stripe, +2 stone (pre_eoc_stones,0), +3 tab icon, +4 tradebacking, +5 outer, +6 inner,
     * +7 arrow, +8 key text, +9 click rect (op Select).
     */
    const val KEYBIND_COUNT = 10
    const val KB_STRIPE = 1
    const val KB_ARROW = 7
    const val KB_TEXT = 8
    const val KB_CLICK = 9

    /** Buttons and keybind entries sit up to three side by side in one group (OSRS column logic). */
    fun grouped(row: Row) = row.type == BUTTON || row.type == KEYBIND

    fun size(row: Row): Int =
        when (row.type) {
            BUTTON -> BUTTON_COUNT
            KEYBIND -> KEYBIND_COUNT
            else -> count(row)
        }

    fun count(row: Row): Int =
        when (row.type) {
            HEADER, TEXT -> 4
            TOGGLE -> 6
            DROPDOWN -> 11
            INPUT -> 10
            COLOUR -> 8
            SLIDER -> sliderContainer(row) + 2
            else -> error("type ${row.type}")
        }

    /**
     * A row's components. A button group (OSRS settings_create_button: up to three buttons side by side, column 0 / 1 / 2, param 1093
     * forces a minimum column, the group ends at column 2) shares the [holder] of its first button; [first] = the button's own layer.
     */
    class Slot(val row: Row, val holder: Int, val first: Int, val column: Int = 0)

    val SLOTS: List<Slot> =
        run {
            val out = mutableListOf<Slot>()
            var next = ROWS_FIRST
            var column = -1
            for (row in ROWS) {
                if (grouped(row)) {
                    val c = maxOf(if (column == -1) 0 else if (column == 0) 1 else 2, row.extra / 1000)
                    val holder = if (column == -1) next.also { next += 3 } else out.last().holder
                    out += Slot(row, holder, next, c)
                    next += size(row)
                    column = if (c == 2) -1 else c
                } else {
                    column = -1
                    out += Slot(row, next, next)
                    next += count(row)
                }
            }
            out
        }

    val ROWS_END = SLOTS.last().first + size(SLOTS.last().row)

    /** First and last component of a category's rows (the LAYOUT_SCRIPT range). */
    fun categoryRange(category: Int): IntRange {
        val slots = SLOTS.filter { it.row.category == category }
        val last = slots.last()
        return slots.first().holder until last.first + size(last.row)
    }

    // ---- the dropdown (OSRS dropdown_container / setting_show_dropdown): one panel, moved to the row that opened it ----
    val DROPDOWN_CLOSE = ROWS_END
    val DROPDOWN_PANEL = ROWS_END + 1

    /**
     * Inside the panel (OSRS dropdown_panel 134:27-30): +1 tradebacking_light, +2 the option list (dropdown_buttons: x 2, width minus
     * 20, height minus 4, scrolls past 120 px), +3 its scrollbar (dropdown_scrollbar, 16 wide at the right), then per option (in the
     * list, 20 high, trans 220 / 200 alternating, 240 under the mouse) rect / text / click layer, then the panel's thinbox.
     */
    const val DROPDOWN_OPTIONS = 14
    val DROPDOWN_LIST get() = DROPDOWN_PANEL + 2
    val DROPDOWN_SCROLLBAR get() = DROPDOWN_PANEL + 3

    fun dropdownOption(i: Int) = DROPDOWN_PANEL + 4 + i * 3

    fun dropdownTrans(i: Int) = if (i % 2 == 0) 220 else 200

    val INFO_POPUP = DROPDOWN_PANEL + 4 + DROPDOWN_OPTIONS * 3 + 2
    val INFO_TEXT = INFO_POPUP + 3

    /** The text of the search page: how to search, or that nothing was found (settings_populate_settings). */
    val SEARCH_NOTE = INFO_TEXT + 1

    /**
     * The colour picker (OSRS interface 288 colour_pallet, scripts 4185-4190 / 4499-4509; ALLSETTINGS-BUGS-2212/08), a modal layer over
     * the window: +0 layer, +1 fader, +2 the 400x260 steelborder window ([PICKER_FRAME]: its frame pieces), then the parts below.
     */
    val PICKER = SEARCH_NOTE + 1
    val PICKER_WINDOW = PICKER + 2
    val PICKER_FRAME = PICKER_WINDOW + 1 // 12 pieces: background, title, 9 borders, close
    val PICKER_TITLE = PICKER_FRAME + 1
    val PICKER_CLOSE = PICKER_FRAME + 11
    val PICKER_BODY = PICKER_FRAME + 12 // layer, thinbox 2
    val PICKER_CURRENT = PICKER_BODY + 3 // label, swatch, outline, hex
    val PICKER_NEW = PICKER_CURRENT + 4 // label, swatch, outline, hex
    val PICKER_INPUT = PICKER_NEW + 4 // the "Custom input" label, then per field: label, back, thinbox 2, value, click
    const val PICKER_FIELDS = 4
    const val PICKER_FIELD_COUNT = 6
    const val PICKER_FIELD_VALUE = 4
    const val PICKER_FIELD_CLICK = 5

    fun pickerField(i: Int) = PICKER_INPUT + 1 + i * PICKER_FIELD_COUNT

    val PICKER_SWATCHES = PICKER_INPUT + 1 + PICKER_FIELDS * PICKER_FIELD_COUNT

    /** OSRS enum 3760, the palette; the last square is the setting's default colour. */
    val PICKER_COLOURS =
        intArrayOf(
            0, 16777215, 5263440, 8421504, 12303291, 5253120, 8404992, 10506240, 8388608, 16711680, 16724530, 12740352, 16750623,
            16758113, 13158400, 16776960, 16777088, 32768, 65280, 8454016, 32851, 54923, 4063163, 32896, 54998, 4063231,
            128, 255, 5263615, 4194432, 8388863, 10502399, 8388735, 16711935, 16742399, 16737380, 16744576, 16752800,
        )
    val PICKER_SQUARES = PICKER_COLOURS.size + 1

    /** Square [i]: +0 fill (op Select), +1 outline. */
    fun pickerSquare(i: Int) = PICKER_SWATCHES + i * 2

    val PICKER_CANCEL = PICKER_SWATCHES + PICKER_SQUARES * 2
    val PICKER_SAVE = PICKER_CANCEL + V2_COUNT
    val COUNT = PICKER_SAVE + V2_COUNT
}
