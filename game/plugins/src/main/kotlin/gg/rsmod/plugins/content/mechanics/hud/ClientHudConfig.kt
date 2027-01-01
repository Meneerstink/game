package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.Trace
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud

/**
 * The information overlays' settings of one account, saved with the account and pushed to the client (its RuneLite-style
 * sidebar shows and edits them). Owner 2026-09-29: "de instellingen voor de plugins moeten zelfde instellingen als
 * runelite kunnen doen" - the keys, types, options and (unless noted) defaults are RuneLite's own config items of the
 * Boosts Information, Opponent Information, Ground Items and Timers & Buffs plugins (runelite-client, master, 2026-09-29).
 *
 * Deliberate differences, each for a reason:
 *  - Not offered: Opponent "Lookup players on interaction" (a hiscore lookup - excluded by the owner's specification) and
 *    the Ground Items "group" part of the ownership filter (this server has no groups).
 *  - Defaults kept from the owner's specification where it asked for them: the Boosts panel (not infoboxes), the next
 *    debuff change, despawn timers in seconds, the price as GE value, and empty item lists (RuneLite hides coins and
 *    bones by default - on a Deadman server coin stacks matter).
 */
object ClientHudConfig {
    enum class Type { BOOL, INT, ENUM, COLOR, DECIMAL }

    class Setting(
        val key: String,
        val type: Type,
        val default: String,
        val options: List<String> = emptyList(),
        val min: Int = 0,
        val max: Int = Int.MAX_VALUE,
    ) {
        fun valid(value: String): Boolean =
            when (type) {
                Type.BOOL -> value == "true" || value == "false"
                Type.INT -> value.toIntOrNull()?.let { it in min..max } == true
                Type.ENUM -> value in options
                // N610: rrggbb, or aarrggbb for RuneLite @Alpha colours (ToA Extended dangerFillColor 14ff0000).
                Type.COLOR -> (value.length == 6 || value.length == 8) && value.toLongOrNull(16) != null
                // RuneLite's double config items (e.g. CameraConfig.cameraSpeed): any finite number.
                Type.DECIMAL -> value.toDoubleOrNull()?.isFinite() == true
            }
    }

    private fun bool(key: String, default: Boolean) = Setting(key, Type.BOOL, default.toString())

    private fun int(key: String, default: Int, min: Int = 0, max: Int = Int.MAX_VALUE) = Setting(key, Type.INT, default.toString(), min = min, max = max)

    private fun choice(key: String, default: String, vararg options: String) = Setting(key, Type.ENUM, default, options.toList())

    private fun color(key: String, default: String) = Setting(key, Type.COLOR, default)

    private fun decimal(key: String, default: Double) = Setting(key, Type.DECIMAL, default.toString())

    private val TIERS = arrayOf("OFF", "LOW", "MEDIUM", "HIGH", "INSANE")

    /** RUNELITE-PLUGINS-12/27 + SPELER-20261212-5: Loot Beams Deluxe's BeamStyle / FanfareStyle (client RspsLootBeams). */
    private val LOOT_BEAM_STYLES =
        arrayOf(
            "LIGHT", "MODERN", "FIRE", "ELECTRIC", "CLOUD", "SMOKE", "MIASMA", "MOKHAIOTL",
            "LEVEL_UP_FIREWORKS", "SHADES", "QUEST_CAPE_UFO", "KREE_TORNADO", "SUN_KERIS", "YAMA_SHADOW", "ELEMENTAL_FRAGMENT",
        )
    private val LOOT_BEAM_FANFARES =
        arrayOf(
            "LIGHTNING", "RISING_COLUMN", "TROPHY_TELEPORT", "DRAKAN_INCINERATE", "REVENANT_HEAL", "YAMA_METEOR", "YAMA_FLAME", "YAMA_SHADOW_STOMP", "BLOOD_TORVA",
        )

    /** LootBeamsDeluxeConfig tier 1-8: value, beam colour, secondary colour, style, fanfare. */
    private fun lootBeamTiers(): List<Setting> {
        val values = intArrayOf(20_000, 100_000, 500_000, 1_000_000, 5_000_000, 10_000_000, 50_000_000, 100_000_000)
        val beam = arrayOf("ff66b2ff", "ff99ff99", "ff00e5d0", "ffffb000", "ffff6040", "ffff66e0", "ffb266ff", "fff5f5f5")
        val secondary = arrayOf("ff99ccff", "ffccffcc", "ff66fff0", "ffffd066", "ffff9980", "ffff99ec", "ffd1a6ff", "fffff0b0")
        return (1..8).flatMap { t ->
            listOf(
                int("lootbeamsdeluxe.tier${t}Value", values[t - 1]),
                color("lootbeamsdeluxe.tier${t}BeamColor", beam[t - 1]),
                color("lootbeamsdeluxe.tier${t}SecondaryColor", secondary[t - 1]),
                choice("lootbeamsdeluxe.tier${t}Style", "DEFAULT", "DEFAULT", *LOOT_BEAM_STYLES),
                choice("lootbeamsdeluxe.tier${t}Fanfare", "OFF", "OFF", "DEFAULT", *LOOT_BEAM_FANFARES),
            )
        }
    }

    /** RuneLite XpPanelLabel / XpProgressBarLabel. */
    private val XP_PANEL_LABELS = arrayOf("TIME_TO_LEVEL", "XP_GAINED", "XP_HOUR", "XP_LEFT", "ACTIONS_LEFT", "ACTIONS_HOUR", "ACTIONS_DONE")
    private val XP_BAR_LABELS = arrayOf("PERCENTAGE", "TIME_TO_LEVEL", "HOURS_TO_LEVEL")

    /** RuneLite MenuEntrySwapperConfig enums. */
    private val MES_FAIRY_RING = arrayOf("ZANARIS", "LAST_DESTINATION", "CONFIGURE", "OFF")
    private val MES_HOUSE = arrayOf("ENTER", "HOME", "BUILD_MODE", "FRIENDS_HOUSE")
    private val MES_GE_COLLECT = arrayOf("DEFAULT", "ITEMS", "NOTES", "BANK")
    private val MES_BUY = arrayOf("OFF", "BUY_1", "BUY_5", "BUY_10", "BUY_50")
    private val MES_SELL = arrayOf("OFF", "SELL_1", "SELL_5", "SELL_10", "SELL_50")
    private val MES_STAIRS = arrayOf("CLIMB", "CLIMB_UP", "CLIMB_DOWN")
    private val MES_ARDOUGNE = arrayOf("WEAR", "MONASTERY", "FARM")
    private val MES_KARAMJA = arrayOf("WEAR", "GEM_MINE", "SLAYER_MASTER")
    private val MES_MORYTANIA = arrayOf("WEAR", "ECTOFUNTUS", "BURGH_DE_ROTT")
    private val MES_RADAS = arrayOf("EQUIP", "KOUREND_WOODLAND", "MOUNT_KARUULM")
    private val MES_DESERT = arrayOf("WEAR", "NARDAH", "KALPHITE_CAVE")

    /** RuneLite StatusBarsConfig.BarMode. */
    private val STATUS_BAR_MODES = arrayOf("DISABLED", "HITPOINTS", "PRAYER", "RUN_ENERGY", "SPECIAL_ATTACK", "WARMTH")

    /** The keys a tab can be bound to (OSRS Keybinding: None, F1-F12, Esc). */
    val KEYBIND_KEYS = arrayOf("NONE", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12", "ESC")

    /**
     * The fourteen tabs of the OSRS Keybinding window (interface 121, KeybindingInterfaceImportTool.ROWS) in its order, with the
     * OSRS defaults (OSRS Wiki "Shortcut keys"). 667 has no Account Management tab: its row (OSRS F9) is the 667 Friends Chat
     * tab; the OSRS chat-channel row is the 667 Clan Chat tab. The client maps each tab to its gameframe slot.
     * CLAN-OF-FC-WEG/08 (owner 2026-12-10, clan tab gone = empty slot): F7 (OSRS chat-channel, whose tab holds the Friends Chat)
     * opens the Friends Chat; the Clan Chat row is unbound and F9 (Account Management in OSRS) is free.
     * TAB-SUMMONING-CLANCHAT (owner 2026-12-10): the rows are OSRS again - "clanchat" = the Account Management tab (row 9, F9),
     * "friendschat" = the Clan Chat (the renamed Friends Chat, chat-channel row 13, F7); the client (RspsFunctionKeys) maps the
     * keys to the moved slots.
     */
    val KEYBIND_TABS: List<Pair<String, String>> =
        listOf(
            "combat" to "F1", "skills" to "F2", "quests" to "F3", "inventory" to "ESC", "equipment" to "F4",
            "prayer" to "F5", "magic" to "F6", "friends" to "F8", "clanchat" to "F9", "logout" to "NONE",
            "settings" to "F10", "emotes" to "F11", "friendschat" to "F7", "music" to "F12",
        )

    val SETTINGS: List<Setting> =
        listOf(
            // The four plugins' own switches (RuneLite's plugin list).
            bool("boosts.enabled", true),
            bool("opponent.enabled", true),
            bool("grounditems.enabled", true),
            bool("timers.enabled", true),
            bool("poison.enabled", true),
            // Owner 2026-09-30: RuneLite Camera (config group "zoom"), Minimap (its zoom) and Loot Tracker.
            bool("zoom.enabled", false), // RuneLite CameraPlugin enabledByDefault = false
            bool("minimap.enabled", true),
            bool("loottracker.enabled", true),
            // Owner 2026-10-01: the resizable/fullscreen chatbox background (client RspsChatbox); 667 default transparent.
            bool("chatbox.enabled", true),
            bool("chatbox.transparent", true),
            bool("chatbox.transparentSidePanel", true),
            // A33 (owner 2026-10-11): friend login/logout lines (667 client behaviour = on), chat timestamps and RuneLite's notifyOnPM.
            bool("chatbox.friendLogin", true),
            bool("chatbox.timestamps", false), // RuneLite Timestamp plugin: off by default
            bool("chatbox.notifyOnPM", false),
            // CHATKLEUREN-2912: All Settings > Chat > Chat Colour (AllSettings.CHAT_COLOURS); drawn by the client's RspsChatColours, the same defaults.
            color("chatbox.opaquePublic", "0000ff"), color("chatbox.transparentPublic", "9090ff"),
            color("chatbox.opaquePrivate", "7f0000"), color("chatbox.transparentPrivate", "bf2020"),
            color("chatbox.opaqueFriends", "7f0000"), color("chatbox.transparentFriends", "ef5050"),
            color("chatbox.opaqueBroadcast", "a53fff"), color("chatbox.transparentBroadcast", "a53fff"),
            color("chatbox.opaqueTrade", "7f007f"), color("chatbox.transparentTrade", "df20ff"),
            color("chatbox.opaqueChallenge", "7e3200"), color("chatbox.transparentChallenge", "ff20df"),
            color("chatbox.petOwn", "a55aff"), color("chatbox.petEnemy", "ff5a4a"), color("chatbox.petReady", "5ae650"),
            // RUNELITE-GELIJK-1212/14: RuneLite Chat Filter, Chat History and Chat Notifications (1.13.10; the word lists are client text).
            bool("chatfilter.enabled", false),
            choice("chatfilter.filterType", "CENSOR_WORDS", "CENSOR_WORDS", "CENSOR_MESSAGE", "REMOVE_MESSAGE"),
            bool("chatfilter.filterFriends", false),
            bool("chatfilter.filterClan", false),
            bool("chatfilter.filterClanChat", false),
            bool("chatfilter.filterGameChat", false),
            bool("chatfilter.collapseGameChat", false),
            bool("chatfilter.collapsePlayerChat", false),
            int("chatfilter.maxRepeatedPublicChats", 0, 0, 1000),
            bool("chatfilter.stripAccents", false),
            bool("chathistory.enabled", true),
            bool("chathistory.retainChatHistory", true),
            bool("chathistory.pmTargetCycling", true),
            bool("chathistory.copyToClipboard", true),
            bool("chathistory.clearHistory", true),
            bool("chatnotification.enabled", false),
            bool("chatnotification.highlightOwnName", true),
            bool("chatnotification.notifyOnOwnName", false),
            bool("chatnotification.notifyOnHighlight", false),
            bool("chatnotification.notifyOnTrade", false),
            bool("chatnotification.notifyOnDuel", false),
            bool("chatnotification.notifyOnBroadcast", false),
            bool("chatnotification.notifyOnPM", false),
            // Owner 2026-10-07 ("questhelper needs a plugin just like the others"): the Quest Helper (quests/foundation/QuestHelper)
            // as a plugin. Keys and names from the RuneLite Quest Helper plugin's QuestHelperConfig (autoStartQuests,
            // showOverlayPanel, showMiniMapArrow); showStepMessages is this server's chat line of the helper.
            bool("questhelper.enabled", true),
            bool("questhelper.autoStartQuests", true),
            bool("questhelper.showOverlayPanel", true),
            bool("questhelper.showMiniMapArrow", true),
            bool("questhelper.showStepMessages", true),
            // Boosts Information (BoostsConfig).
            choice("boosts.displayBoosts", "COMBAT", "NONE", "COMBAT", "NON_COMBAT", "BOTH"),
            bool("boosts.relativeBoost", false),
            bool("boosts.displayInfoboxes", false),
            bool("boosts.displayPanel", true),
            bool("boosts.compactDisplay", false),
            choice("boosts.displayNextBuffChange", "BOOSTED", "ALWAYS", "BOOSTED", "NEVER"),
            choice("boosts.displayNextDebuffChange", "BOOSTED", "ALWAYS", "BOOSTED", "NEVER"),
            int("boosts.boostThreshold", 0, 0, 99),
            bool("boosts.notifyOnBoost", false),
            // Opponent Information (OpponentInfoConfig).
            choice("opponent.hitpointsDisplayStyle", "HITPOINTS", "HITPOINTS", "PERCENTAGE", "BOTH"),
            bool("opponent.showOpponentsInMenu", false),
            bool("opponent.showOpponentHealthOverlay", true),
            bool("opponent.showMaxHitHitsplats", true),
            int("opponent.maxHitThreshold", 2, 2, 500), // OSRS setting 280 (Wiki Settings: "from 2 to 500")
            bool("opponent.hitsplatTinting", true), // OSRS setting 5 (varbit 10236): hits you did not deal are drawn darker
            bool("opponent.specialAttackTooltip", true), // OSRS setting 6 Show special attack tooltip
            // Ground Items (GroundItemsConfig).
            bool("grounditems.showHighlightedOnly", false),
            bool("grounditems.dontHideUntradeables", true),
            bool("grounditems.showMenuItemQuantities", true),
            bool("grounditems.recolorMenuHiddenItems", false),
            bool("grounditems.deprioritizeHiddenItems", false),
            bool("grounditems.highlightTiles", false),
            bool("grounditems.notifyHighlightedDrops", false),
            choice("grounditems.notifyTier", "OFF", *TIERS),
            choice("grounditems.priceDisplayMode", "GE", "HA", "GE", "BOTH", "OFF"),
            choice("grounditems.itemHighlightMode", "BOTH", "NONE", "OVERLAY", "MENU", "BOTH"),
            choice("grounditems.menuHighlightMode", "NAME", "OPTION", "NAME", "BOTH"),
            choice("grounditems.highlightValueCalculation", "HIGHEST", "HA", "GE", "HIGHEST"),
            int("grounditems.hideUnderValue", 0),
            color("grounditems.defaultColor", "ffffff"),
            color("grounditems.highlightedColor", "aa00ff"),
            color("grounditems.hiddenColor", "808080"),
            color("grounditems.lowValueColor", "66b2ff"),
            int("grounditems.lowValuePrice", 20_000),
            color("grounditems.mediumValueColor", "99ff99"),
            int("grounditems.mediumValuePrice", 100_000),
            color("grounditems.highValueColor", "ff9600"),
            int("grounditems.highValuePrice", 1_000_000),
            color("grounditems.insaneValueColor", "ff66b2"),
            int("grounditems.insaneValuePrice", 10_000_000),
            choice("grounditems.ownershipFilterMode", "ALL", "ALL", "TAKEABLE", "DROPS"),
            int("grounditems.doubleTapDelay", 250, 0, 1000),
            bool("grounditems.collapseEntries", false),
            choice("grounditems.groundItemTimers", "SECONDS", "OFF", "PIE", "TICKS", "SECONDS"),
            bool("grounditems.textOutline", false),
            bool("grounditems.showLootbeamForHighlighted", false),
            choice("grounditems.showLootbeamTier", "HIGH", *TIERS),
            choice("grounditems.lootbeamStyle", "MODERN", "LIGHT", "MODERN"),
            choice("grounditems.hotkey", "ALT", "ALT", "SHIFT", "CTRL"),
            // Timers & Buffs (TimersAndBuffsConfig, 1.13.10): the ones this server has (BuffTimers names the rest).
            bool("timers.showTzhaarTimers", true),
            bool("timers.showGodWarsAltar", true),
            bool("timers.showAntiFire", true),
            bool("timers.showAntipoison", true),
            bool("timers.showBlessedCrystalScarab", true),
            bool("timers.showGoading", true),
            bool("timers.showImbuedHeart", true),
            bool("timers.showLiquidAdrenaline", true),
            bool("timers.showMenaphiteRemedy", true),
            bool("timers.showOverload", true),
            bool("timers.showPrayerEnhance", true),
            bool("timers.showPrayerRegeneration", true),
            bool("timers.showSilkDressing", true),
            bool("timers.showStamina", true),
            bool("timers.showSurgePotion", true),
            bool("timers.showCharge", true),
            bool("timers.showMagicImbue", true),
            bool("timers.showSpellbookSwap", true),
            bool("timers.showVengeance", true),
            bool("timers.showVengeanceActive", true),
            bool("timers.showTeleblock", true),
            bool("timers.showFreezes", true),
            bool("timers.showBurnDamageAccumulated", true),
            bool("timers.showCannon", true),
            bool("timers.showDfsSpecial", true),
            bool("timers.showPickpocketStun", true),
            bool("timers.showStaffOfTheDead", true),
            bool("timers.showHomeMinigameTeleports", true),
            // RuneLite: false. On here: the owner asked for the next burn hit with its countdown (2026-10-09).
            bool("timers.showBurnDamageNextHit", true),
            // The separate RuneLite Poison plugin's infobox (next poison / venom hit), from the tmr payload's damage-over-time block.
            bool("poison.showInfoboxes", true),
            bool("timers.showTooltips", true), // OSRS setting 128 Tooltips for buffs
            bool("timers.preciseTiming", false), // OSRS setting 82 Enable precise timing
            // Camera (RuneLite CameraConfig, group "zoom"): the zoom items. OSRS zoom units (bigger = closer, 512 = default,
            // limits 128..896; inner limit 1400; outer limit adjust -400..400; wheel step 25, script 39 ScrollWheelZoomHandler).
            bool("zoom.inner", false),
            int("zoom.outerLimit", 0, -400, 340), // ZOOM-OUTER 29-11: max 340 = client OUTER_LIMIT_MAX
            choice("zoom.controlFunction", "NONE", "NONE", "CONTROL_TO_ZOOM", "CONTROL_TO_RESET"),
            int("zoom.ctrlZoomValue", 512, -400, 1004), // ZOOM-PLUGIN 29-11: RuneLite INNER_ZOOM_LIMIT (client CameraZoomController)
            int("zoom.zoomIncrement", 25),
            // Owner 2026-10-11 ("whole RuneLite plugin"): the rest of RuneLite CameraConfig, same keys and defaults.
            bool("zoom.relaxCameraPitch", false),
            decimal("zoom.cameraSpeed", 1.0),
            bool("zoom.disableCameraShake", false),
            bool("zoom.rightClickMovesCamera", false),
            bool("zoom.rightClickObjects", true),
            bool("zoom.rightClickExamine", false),
            bool("zoom.rightClickMenuBlocksCamera", true),
            bool("zoom.middleClickMenu", false),
            bool("zoom.invertYaw", false),
            bool("zoom.invertPitch", false),
            // Minimap (RuneLite MinimapConfig): "Zoom" - mouse wheel over the minimap; right-click resets.
            bool("minimap.zoom", true),
            // RUNELITE-GELIJK-1212/03: "Hide minimap" and the dot colours; RuneLite's Color items have no default, alpha 00 = not picked.
            bool("minimap.hideMinimap", false),
            color("minimap.item", "00000000"),
            color("minimap.npc", "00000000"),
            color("minimap.player", "00000000"),
            color("minimap.friend", "00000000"),
            color("minimap.team", "00000000"),
            color("minimap.clan", "00000000"),
            color("minimap.clanchat", "00000000"),
            // Loot Tracker (RuneLite LootTrackerConfig).
            choice("loottracker.priceType", "GRAND_EXCHANGE", "GRAND_EXCHANGE", "HIGH_ALCHEMY"),
            bool("loottracker.showPriceType", false),
            bool("loottracker.syncPanel", true),
            bool("loottracker.npcKillChatMessage", false),
            bool("loottracker.pvpKillChatMessage", false),
            bool("loottracker.showRaidsLootValue", true),
            // Owner 2026-10-11 (bug 012046 "we need the runelite stretched plugin"): RuneLite StretchedModeConfig, group "stretchedmode";
            // the plugin is off by default in RuneLite (enabledByDefault = false), Resizable Scaling 50%.
            bool("stretchedmode.enabled", false),
            bool("stretchedmode.keepAspectRatio", false),
            bool("stretchedmode.increasedPerformance", false),
            bool("stretchedmode.integerScaling", false),
            // No @Range in RuneLite (0 .. Int.MAX_VALUE); the old 100 cap blocked 200 %.
            int("stretchedmode.scalingFactor", 50),
            // Keybinding (owner 2026-10-11: "f keys customize like osrs", then "in de client ipv sidebar"): saved here, edited in the
            // in-game OSRS Keybinding window (content/inter/gameframe/Keybinding), not in the 78 Plugins sidebar. No donor has it.
            bool("keybinding.enabled", true),
            // OSRS "Esc closes the current interface" (default off there); on here because Esc always closed windows on this server.
            bool("keybinding.escCloses", true),
            // CONTROLS-SETTINGS (owner 2026-11-28/29, design v3): the OSRS Controls Settings panel (inter/gameframe/ControlsSettings).
            // Skull prevention off by default (OSRS turns it on only for new accounts since 2025; owner question in the BUGLIJST);
            // both attack options default to OSRS "Depends on combat levels" (= the menus as they were).
            bool("controls.skullPrevention", false),
            choice("controls.playerAttack", "DEPENDS", "DEPENDS", "RIGHT", "LEFT", "HIDDEN"),
            choice("controls.npcAttack", "DEPENDS", "DEPENDS", "RIGHT", "LEFT", "HIDDEN"),
            // ALLSETTINGS-BUGS-2212/05: All Settings rows only the client can carry out (RspsOsrsSettings); the defaults = what it did before.
            bool("controls.petOptionsLower", false), // OSRS setting 50 Move follower options lower down
            bool("controls.dataOrbs", true), // 8 Show data orbs
            bool("controls.prayerTooltips", true), // 4 Show prayer tooltips
            bool("controls.remainingXp", true), // 3 Show the remaining XP for a level in the stats panel
            // 116 Data orbs - Regeneration indicators = RuneLite's Regeneration Meter (RegenMeterConfig); off by default, as OSRS 116.
            bool("regenmeter.enabled", false),
            bool("regenmeter.showHitpoints", true),
            bool("regenmeter.showSpecial", true),
            bool("regenmeter.showWhenNoChange", false),
            int("regenmeter.notifyBeforeHpRegenDuration", 0, 0, 60),
            // N610 (owner 13-11 'toa extended plugin van runelite volledig geen namaak maar exact'): RuneLite ToA Extended
            // (ca.plugins.toaextended.ToaExtendedConfig), enabledByDefault = false; the 114 ConfigItems with their keyName/default/@Range,
            // generated by work/claude-scripts/toaext_settings_gen.py.
            bool("toaextended.enabled", false),
            bool("toaextended.zebakPrayerIndicator", false),
            bool("toaextended.zebakHealthCounter", false),
            choice("toaextended.zebakBloodCloudTile", "OFF", "TILE", "TRUE_TILE", "OFF"),
            choice("toaextended.zebakWaveTile", "OFF", "TILE", "TRUE_TILE", "OFF"),
            bool("toaextended.zebakProjectileTiles", false),
            bool("toaextended.zebakBloodMagicOutline", false),
            bool("toaextended.zebakJugOutline", false),
            bool("toaextended.zebakBoulderOutline", false),
            bool("toaextended.zebakHideWaves", false),
            choice("toaextended.kephriAttackCounter", "OFF", "MEDIC", "DEFAULT", "OFF"),
            choice("toaextended.kephriFireballTiles", "OFF", "AERIAL", "DEFAULT", "OFF"),
            bool("toaextended.kephriEggTiles", false),
            bool("toaextended.kephriDungOutline", false),
            bool("toaextended.kephriOverlordOutline", false),
            bool("toaextended.kephriScarabSwarmOutline", false),
            bool("toaextended.kephriHideFireballProjectile", false),
            bool("toaextended.kephriHideBomberScarabProjectile", false),
            bool("toaextended.kephriHideUnattackableScarabSwarm", false),
            bool("toaextended.kephriHideAgileScarabNpc", false),
            bool("toaextended.kephriHideAgileScarabProjectile", false),
            bool("toaextended.babaHealthCounter", false),
            choice("toaextended.babaTile", "OFF", "TILE", "TRUE_TILE", "OFF"),
            bool("toaextended.babaShockwaveTiles", false),
            bool("toaextended.babaNonWeakenedRollingBoulderTiles", false),
            bool("toaextended.babaFallingBoulderTiles", false),
            bool("toaextended.babaSarcophagusTiles", false),
            bool("toaextended.babaRubbleTiles", false),
            bool("toaextended.babaBananaPeelTiles", false),
            bool("toaextended.babaBabaSpecOutline", false),
            bool("toaextended.babaBaboonOutline", false),
            bool("toaextended.babaHideNonWeakenedRollingBoulders", false),
            bool("toaextended.babaHideRollingBoulderProjectiles", false),
            bool("toaextended.babaHideFallingBoulders", false),
            bool("toaextended.babaHideBaboonProjectiles", false),
            bool("toaextended.akkhaPrayerIndicator", false),
            bool("toaextended.akkhaHealthCounter", false),
            choice("toaextended.akkhaTile", "OFF", "TILE", "TRUE_TILE", "OFF"),
            bool("toaextended.akkhaSpecialAttackOutline", false),
            bool("toaextended.akkhaAttackTickCounter", false),
            bool("toaextended.akkhaMemoryBlastTracker", false),
            bool("toaextended.akkhaUnstableOrbRadius", false),
            int("toaextended.akkhaRadiusDistance", 3, max = 7),
            choice("toaextended.akkhaUnstableOrbTiles", "OFF", "TILE", "TRUE_TILE", "OFF"),
            bool("toaextended.akkhaHideUnstableOrbs", false),
            bool("toaextended.wardenP2PrayerIndicator", false),
            bool("toaextended.wardenP2HealthCounter", false),
            bool("toaextended.wardenCoreTickTimer", false),
            bool("toaextended.wardenTile", false),
            bool("toaextended.wardenCoreTile", false),
            bool("toaextended.wardenBlackSkullProjectileTile", false),
            bool("toaextended.wardenLightningProjectileTile", false),
            bool("toaextended.wardenHideLightningTiles", false),
            bool("toaextended.wardenHideLightningProjectiles", false),
            bool("toaextended.wardenP3PrayerIndicator", false),
            bool("toaextended.wardenP3HealthCounter", false),
            bool("toaextended.wardenSlamIndicator", false),
            bool("toaextended.wardenEnergySiphonTickTimer", false),
            bool("toaextended.wardenEnergySiphonProjectileTile", false),
            bool("toaextended.wardenBabaFallingBoulderTile", false),
            choice("toaextended.wardenKephriFireballTile", "OFF", "AERIAL", "DEFAULT", "OFF"),
            bool("toaextended.wardenRedLightningTiles", false),
            bool("toaextended.wardenHideTileDebrisProjectile", false),
            bool("toaextended.wardenHideEnergySiphonProjectile", false),
            bool("toaextended.wardenHideEnergySiphonChargeProjectiles", false),
            bool("toaextended.wardenHideDeadEnergySiphon", false),
            bool("toaextended.wardenHideBabaFallingBoulders", false),
            bool("toaextended.wardenHideKephriFireballProjectile", false),
            bool("toaextended.wardenHideZebakProjectile", false),
            bool("toaextended.wardenHideRedLightning", false),
            bool("toaextended.scabarasAdditionPuzzle", false),
            bool("toaextended.scabarasLightPuzzle", false),
            bool("toaextended.scabarasSequencePuzzle", false),
            bool("toaextended.scabarasObeliskPuzzle", false),
            bool("toaextended.scabarasObeliskFallingRocksHighlight", false),
            bool("toaextended.scabarasMatchingPuzzle", false),
            bool("toaextended.scabarasHighlightEntrance", false),
            bool("toaextended.apmekenBaboonOutline", false),
            bool("toaextended.apmekenVolatileBaboonTiles", false),
            bool("toaextended.apmekenRoofVentOutline", false),
            bool("toaextended.apmekenRepairMenuEntry", false),
            bool("toaextended.hetDepositPickaxe", false),
            bool("toaextended.hetCasterStatueBeamTimer", false),
            bool("toaextended.hetMirrorOutline", false),
            bool("toaextended.hetOrbOfDarknessTiles", false),
            bool("toaextended.hetHideOrbsOfDarkness", false),
            choice("toaextended.prayerMode", "OFF", "WIDGET", "INFO_BOX", "ALL", "OFF"),
            bool("toaextended.prayerDescendingBoxes", false),
            bool("toaextended.prayerNonPriority", false),
            color("toaextended.prayerBoxColor", "ffc800"),
            color("toaextended.prayerBoxWarnColor", "ff0000"),
            bool("toaextended.sarcophagusRecolorWhite", false),
            color("toaextended.sarcophagusWhiteRecolor", "edb117"),
            bool("toaextended.sarcophagusRecolorMyPurple", false),
            color("toaextended.sarcophagusMyPurpleRecolor", "c0147c"),
            bool("toaextended.sarcophagusRecolorOtherPurple", false),
            color("toaextended.sarcophagusOtherPurpleRecolor", "115898"),
            bool("toaextended.sarcophagusRecolorLoot", false),
            color("toaextended.sarcophagusLightbearerColor", "ffff00"),
            color("toaextended.sarcophagusElidinisWardColor", "ffff00"),
            color("toaextended.sarcophagusOsmumtensFangColor", "ff8700"),
            color("toaextended.sarcophagusMasoriMaskColor", "ff8700"),
            color("toaextended.sarcophagusMasoriChapsColor", "ff0000"),
            color("toaextended.sarcophagusMasoriBodyColor", "ff0000"),
            color("toaextended.sarcophagusTumekensShadowColor", "ff0000"),
            bool("toaextended.sarcophagusHideLoot", false),
            bool("toaextended.hideFadeTransition", false),
            bool("toaextended.hideHpOrbs", false),
            choice("toaextended.quickProceedSwaps", "OFF", "ON", "SPEEDRUN", "OFF"),
            choice("toaextended.fontStyle", "BOLD", "BOLD", "ITALIC", "PLAIN"),
            int("toaextended.fontSize", 12, min = 12),
            color("toaextended.dangerOutlineColor", "ff0000"),
            color("toaextended.dangerFillColor", "14ff0000"),
            color("toaextended.tileOutlineColor", "000000"),
            color("toaextended.tileFillColor", "0a000000"),
            // RUNELITE-PLUGINS-12/05 (owner 2026-12-04): RuneLite AntiDragConfig, AntiDragPlugin enabledByDefault = false.
            bool("antidrag.enabled", false),
            int("antidrag.dragDelay", 30, 0, 600),
            bool("antidrag.onShiftOnly", true),
            bool("antidrag.disableOnCtrl", false),
            // RUNELITE-PLUGINS-12/01: RuneLite TileIndicatorsConfig, TileIndicatorsPlugin enabledByDefault = false.
            bool("tileindicators.enabled", false),
            bool("tileindicators.highlightDestinationTile", true),
            color("tileindicators.highlightDestinationColor", "ff808080"),
            color("tileindicators.destinationTileFillColor", "32000000"),
            decimal("tileindicators.destinationTileBorderWidth", 2.0),
            bool("tileindicators.highlightHoveredTile", false),
            color("tileindicators.highlightHoveredColor", "00000000"),
            color("tileindicators.hoveredTileFillColor", "32000000"),
            decimal("tileindicators.hoveredTileBorderWidth", 2.0),
            bool("tileindicators.highlightCurrentTile", false),
            color("tileindicators.highlightCurrentColor", "ff00ffff"),
            color("tileindicators.currentTileFillColor", "32000000"),
            decimal("tileindicators.currentTileBorderWidth", 2.0),
            // RUNELITE-PLUGINS-12/02: RuneLite GroundMarkerConfig, GroundMarkerPlugin enabled by default.
            bool("groundmarkers.enabled", true),
            color("groundmarkers.markerColor", "ffffff00"),
            bool("groundmarkers.drawOnMinimap", false),
            bool("groundmarkers.showImportExport", true),
            decimal("groundmarkers.borderWidth", 2.0),
            int("groundmarkers.fillOpacity", 50, 0, 255),
            // RUNELITE-PLUGINS-12/04: RuneLite XpTrackerConfig, XpTrackerPlugin enabled by default.
            bool("xptracker.enabled", true),
            bool("xptracker.hideMaxed", false),
            int("xptracker.pauseSkillAfter", 0),
            int("xptracker.resetSkillRateAfter", 0),
            choice("xptracker.xpPanelLabel1", "XP_GAINED", *XP_PANEL_LABELS),
            choice("xptracker.xpPanelLabel2", "XP_LEFT", *XP_PANEL_LABELS),
            choice("xptracker.xpPanelLabel3", "XP_HOUR", *XP_PANEL_LABELS),
            choice("xptracker.xpPanelLabel4", "ACTIONS_LEFT", *XP_PANEL_LABELS),
            choice("xptracker.progressBarLabel", "PERCENTAGE", *XP_BAR_LABELS),
            choice("xptracker.progressBarTooltipLabel", "TIME_TO_LEVEL", *XP_BAR_LABELS),
            bool("xptracker.prioritizeRecentXpSkills", false),
            // 06-12 nachtrun (blok 4 'sidebar exercise' -> "hud: 'xptracker.onScreenDisplayModeBottom' cannot be 'TIME_TO_LEVEL'"): the
            // client had these three (12/15 saveState, 12/21 on-screen overlay lines) but the server refused and never saved them.
            choice("xptracker.onScreenDisplayMode", "XP_GAINED", *XP_PANEL_LABELS),
            choice("xptracker.onScreenDisplayModeBottom", "XP_HOUR", *XP_PANEL_LABELS),
            bool("xptracker.saveState", true),
            bool("xptracker.logoutPausing", true),
            bool("xptracker.skillTabOverlayMenuOptions", true),
            // RUNELITE-PLUGINS-12/03: RuneLite MenuEntrySwapperConfig, MenuEntrySwapperPlugin enabledByDefault = false.
            bool("menuentryswapper.enabled", false),
            // RUNELITE-PLUGINS-12/14: Shift-click Walk here (objects / NPCs / ground items), off as in the donor.
            choice("menuentryswapper.bankWithdrawShiftClick", "OFF", "OFF", "WITHDRAW_1", "WITHDRAW_5", "WITHDRAW_10", "WITHDRAW_X", "WITHDRAW_ALL", "WITHDRAW_ALL_BUT_1", "WITHDRAW_PLACEHOLDER"),
            choice("menuentryswapper.bankDepositShiftClick", "OFF", "OFF", "DEPOSIT_1", "DEPOSIT_5", "DEPOSIT_10", "DEPOSIT_X", "DEPOSIT_ALL", "EXTRA_OP"),
            bool("menuentryswapper.leftClickCustomization", true),
            bool("menuentryswapper.shiftClickCustomization", true),
            bool("menuentryswapper.objectLeftClickCustomization", true),
            bool("menuentryswapper.npcLeftClickCustomization", true),
            bool("menuentryswapper.objectShiftClickWalkHere", false),
            bool("menuentryswapper.npcShiftClickWalkHere", false),
            bool("menuentryswapper.groundItemShiftClickWalkHere", false),
            bool("menuentryswapper.swapAdmire", true),
            bool("menuentryswapper.swapAssignment", true),
            bool("menuentryswapper.swapBanker", true),
            bool("menuentryswapper.swapBirdhouseEmpty", true),
            bool("menuentryswapper.swapBones", false),
            bool("menuentryswapper.swapHerbs", false),
            bool("menuentryswapper.swapChase", true),
            bool("menuentryswapper.swapExchange", true),
            choice("menuentryswapper.swapFairyRing", "LAST_DESTINATION", *MES_FAIRY_RING),
            bool("menuentryswapper.swapHarpoon", false),
            bool("menuentryswapper.swapBait", false),
            bool("menuentryswapper.swapHelp", true),
            choice("menuentryswapper.swapHomePortal", "HOME", *MES_HOUSE),
            bool("menuentryswapper.swapPay", true),
            bool("menuentryswapper.swapJewelleryBox", false),
            bool("menuentryswapper.swapPrivate", false),
            bool("menuentryswapper.swapPortalNexus", false),
            bool("menuentryswapper.swapTemporossLeave", false),
            bool("menuentryswapper.swapPick", false),
            bool("menuentryswapper.swapQuick", true),
            bool("menuentryswapper.swapBoxTrap", true),
            bool("menuentryswapper.removeDeadNpcMenus", false), // RUNELITE-PLUGINS-12/48
            bool("menuentryswapper.swapTeleportItem", false),
            bool("menuentryswapper.swapTeleToPoh", false),
            choice("menuentryswapper.swapKaramjaGloves", "WEAR", *MES_KARAMJA),
            choice("menuentryswapper.swapArdougneCloak", "WEAR", *MES_ARDOUGNE),
            choice("menuentryswapper.swapRadasBlessing", "EQUIP", *MES_RADAS),
            choice("menuentryswapper.swapMorytaniaLegs", "WEAR", *MES_MORYTANIA),
            choice("menuentryswapper.swapDesertAmulet", "WEAR", *MES_DESERT),
            bool("menuentryswapper.swapAbyssTeleport", true),
            bool("menuentryswapper.swapTrade", true),
            bool("menuentryswapper.swapTravel", true),
            choice("menuentryswapper.swapGEItemCollect", "DEFAULT", *MES_GE_COLLECT),
            bool("menuentryswapper.swapGEAbort", false),
            choice("menuentryswapper.shopBuy", "OFF", *MES_BUY),
            choice("menuentryswapper.shopSell", "OFF", *MES_SELL),
            bool("menuentryswapper.swapEssenceMineTeleport", false),
            bool("menuentryswapper.swapTan", false),
            bool("menuentryswapper.swapDepositItems", false),
            choice("menuentryswapper.swapStairsLeftClick", "CLIMB", *MES_STAIRS),
            choice("menuentryswapper.swapStairsShiftClick", "CLIMB", *MES_STAIRS),
            // RUNELITE-PLUGINS-12/08: RuneLite StatusBarsConfig, StatusBarsPlugin enabledByDefault = false.
            bool("statusbars.enabled", false),
            bool("statusbars.enableCounter", false),
            bool("statusbars.enableSkillIcon", true),
            bool("statusbars.enableRestorationBars", true),
            choice("statusbars.leftBarMode", "HITPOINTS", *STATUS_BAR_MODES),
            choice("statusbars.rightBarMode", "PRAYER", *STATUS_BAR_MODES),
            int("statusbars.hideAfterCombatDelay", 0),
            int("statusbars.barWidth", 20, 3, 40),
            // RUNELITE-PLUGINS-12/10: PvP Performance Tracker (Matsyir, plugin hub; installed = on), its config defaults.
            // The server measures every attack (PvpPerformance), so no ring/bolt/level guesses are needed here.
            bool("pvpperformancetracker.enabled", true),
            bool("pvpperformancetracker.showFightHistoryPanel", true),
            bool("pvpperformancetracker.showFightOverlay", true),
            bool("pvpperformancetracker.showOverlayTitle", false),
            bool("pvpperformancetracker.showOverlayNames", true),
            bool("pvpperformancetracker.showOverlayOffPray", true),
            bool("pvpperformancetracker.showOverlayDeservedDmg", true),
            bool("pvpperformancetracker.showOverlayDmgDealt", false),
            bool("pvpperformancetracker.showOverlayMagicHits", false),
            bool("pvpperformancetracker.showOverlayOffensivePray", false),
            bool("pvpperformancetracker.showOverlayHpHealed", false),
            bool("pvpperformancetracker.showOverlayRobeHits", false), // RUNELITE-PLUGINS-12/19
            bool("pvpperformancetracker.statisticLineEnabled_OFF_PRAY", true),
            bool("pvpperformancetracker.statisticLineEnabled_EXPECTED_DMG", true),
            bool("pvpperformancetracker.statisticLineEnabled_DMG_DEALT", true),
            bool("pvpperformancetracker.statisticLineEnabled_MAGIC_HITS", true),
            bool("pvpperformancetracker.statisticLineEnabled_OFFENSIVE_PRAY", true),
            bool("pvpperformancetracker.statisticLineEnabled_HP_HEALED", true),
            bool("pvpperformancetracker.statisticLineEnabled_ROBE_HITS", true),
            bool("pvpperformancetracker.statisticLineEnabled_KO_CHANCES", true), // RUNELITE-PLUGINS-12/46
            bool("pvpperformancetracker.showOverlayKoChance", false),
            choice("pvpperformancetracker.robeHitFilter", "EITHER", "BOTTOM", "TOP", "BOTH", "EITHER"),
            bool("pvpperformancetracker.fightLogInChat", false),
            int("pvpperformancetracker.fightHistoryLimit", 100, 1, PvpPerformance.MAX_SAVED),
            // RUNELITE-PLUGINS-12/06: RuneLite ItemChargeConfig (ItemChargePlugin enabled by default), the name-based charge types.
            bool("itemcharges.enabled", true),
            color("itemcharges.veryLowWarningColor", "ffff0000"),
            color("itemcharges.lowWarningColor", "ffffff00"),
            int("itemcharges.veryLowWarning", 1),
            int("itemcharges.lowWarning", 2),
            bool("itemcharges.showTeleportCharges", true),
            bool("itemcharges.showImpCharges", true),
            bool("itemcharges.showFungicideCharges", true),
            bool("itemcharges.showWateringCanCharges", true),
            bool("itemcharges.showWaterskinCharges", true),
            bool("itemcharges.showBellowCharges", true),
            bool("itemcharges.showBasketCharges", true),
            bool("itemcharges.showSackCharges", true),
            bool("itemcharges.showAbyssalBraceletCharges", true),
            bool("itemcharges.showPotionDoseCount", false),
            bool("itemcharges.showGuthixRestDoses", true),
            // RUNELITE-PLUGINS-12/24: the ItemWithConfig items (charges sent by the server, ItemChargeHud).
            bool("itemcharges.showRingOfForgingCount", true),
            bool("itemcharges.showBindingNecklaceCharges", true),
            bool("itemcharges.showBraceletOfClayCharges", true),
            bool("itemcharges.showExplorerRingCharges", true),
            // RUNELITE-PLUGINS-12/45: ItemChargeConfig 'Notification settings' (client RspsItemCharges.chatMessage).
            bool("itemcharges.recoilNotification", false),
            bool("itemcharges.bindingNotification", true),
            bool("itemcharges.ringOfForgingNotification", true),
            bool("itemcharges.braceletOfClayNotification", true),
            // RUNELITE-PLUGINS-12/49: ItemChargeConfig showInfoboxes (default off).
            bool("itemcharges.showInfoboxes", false),
            // RUNELITE-PLUGINS-12/07: RuneLite BossTimersPlugin (enabled by default, no config items).
            bool("bosstimers.enabled", true),
            // RUNELITE-PLUGINS-12/09: Wilderness Lines (plugin hub, Nightfirecat WildernessLinesConfig).
            bool("wildylines.enabled", true),
            bool("wildylines.onlyShowInWilderness", true),
            color("wildylines.multiLinesColor", "ffff0000"),
            bool("wildylines.showSpearLines", false),
            color("wildylines.spearLinesColor", "ffffc800"),
            bool("wildylines.show20Line", false),
            color("wildylines.twentyLineColor", "ff00ff00"),
            bool("wildylines.show30Line", true),
            color("wildylines.thirtyLineColor", "ff00ffff"),
            // SPELER-20261224-19: RuneLite WorldMapConfig, the teleport items (WorldMapPlugin enabled by default).
            bool("worldmap.enabled", true),
            bool("worldmap.standardSpellbookIcon", true),
            bool("worldmap.ancientSpellbookIcon", true),
            bool("worldmap.lunarSpellbookIcon", true),
            bool("worldmap.jewelleryIcon", true),
            bool("worldmap.scrollIcon", true),
            bool("worldmap.miscellaneousTeleportIcon", true),
            // INTERACT-HIGHLIGHT-2312: RuneLite InteractHighlightConfig 1.13.10 (enabledByDefault = false).
            bool("interacthighlight.enabled", false),
            bool("interacthighlight.npcShowHover", true),
            bool("interacthighlight.npcShowInteract", true),
            color("interacthighlight.npcHoverHighlightColor", "90ffff00"),
            color("interacthighlight.npcAttackHoverHighlightColor", "90ffff00"),
            color("interacthighlight.npcInteractHighlightColor", "90ff0000"),
            color("interacthighlight.npcAttackHighlightColor", "90ff0000"),
            bool("interacthighlight.playerShowHover", true),
            bool("interacthighlight.playerShowInteract", true),
            color("interacthighlight.playerHoverHighlightColor", "9000ffff"),
            color("interacthighlight.playerInteractHighlightColor", "90ff0000"),
            bool("interacthighlight.objectShowHover", true),
            bool("interacthighlight.objectShowInteract", true),
            color("interacthighlight.objectHoverHighlightColor", "9000ffff"),
            color("interacthighlight.objectInteractHighlightColor", "90ff0000"),
            bool("interacthighlight.itemShowHover", true),
            bool("interacthighlight.itemShowInteract", true),
            color("interacthighlight.itemHoverHighlightColor", "9000ffff"),
            color("interacthighlight.itemInteractHighlightColor", "90ff0000"),
            int("interacthighlight.borderWidth", 4, min = 0, max = 50),
            int("interacthighlight.outlineFeather", 4, min = 0, max = 4),
            // RUNELITE-PLUGINS-12/12: Barrows Door Highlighter (hub, BarrowsDoorHighlighterConfig).
            bool("barrowsdoors.enabled", true),
            choice("barrowsdoors.highlightDoors", "BOTH", "LOCKED", "UNLOCKED", "BOTH", "NEITHER"),
            color("barrowsdoors.unlockedDoorColor", "ff00ff00"),
            color("barrowsdoors.lockedDoorColor", "ffff0000"),
            // RUNELITE-PLUGINS-12/11: CoX Timers (hub CoX Additions, CoxTimersConfig); CoxTimers.kt writes the splits.
            bool("coxtimers.enabled", true),
            choice("coxtimers.preciseTimers", "RESPECT_INGAME_SETTING", "TICK_PRECISION", "SECOND_PRECISION", "RESPECT_INGAME_SETTING"),
            bool("coxtimers.showIcePopTime", true),
            bool("coxtimers.showOlmPhaseTimers", true),
            bool("coxtimers.showMuttadileTreeCutTime", true),
            // RUNELITE-PLUGINS-12/28 (nachtrun 06-12): RuneLite NpcIndicatorsConfig, NpcIndicatorsPlugin enabled by default. The
            // "NPCs to highlight" list stays in the client (npcindicators.properties), as the Ground Markers do.
            bool("npcindicators.enabled", true),
            bool("npcindicators.highlightHull", true),
            bool("npcindicators.highlightTile", false),
            bool("npcindicators.highlightTrueTile", false),
            bool("npcindicators.highlightSouthWestTile", false),
            bool("npcindicators.highlightSouthWestTrueTile", false),
            bool("npcindicators.highlightOutline", false),
            color("npcindicators.npcColor", "ff00ffff"),
            color("npcindicators.fillColor", "1400ffff"),
            decimal("npcindicators.borderWidth", 2.0),
            int("npcindicators.outlineFeather", 0, min = 0, max = 4),
            bool("npcindicators.drawNames", false),
            bool("npcindicators.drawMinimapNames", false),
            choice("npcindicators.highlightMenuStyle", "NONE", "NONE", "LEVEL", "NAME", "BOTH"),
            bool("npcindicators.ignoreDeadNpcs", true),
            color("npcindicators.deadNpcMenuColor", "00000000"),
            bool("npcindicators.ignorePets", true),
            bool("npcindicators.showRespawnTimer", false), // RUNELITE-PLUGINS-12/56
            // RUNELITE-PLUGINS-12/29: RuneLite NpcAggroAreaConfig, NpcAggroAreaPlugin enabled by default ("NPC names" = client text).
            bool("npcunaggroarea.enabled", true),
            bool("npcunaggroarea.npcUnaggroAlwaysActive", false),
            bool("npcunaggroarea.npcUnaggroShowTimer", true),
            bool("npcunaggroarea.npcUnaggroShowAreaLines", false),
            color("npcunaggroarea.npcAggroAreaColor", "64ffff00"),
            color("npcunaggroarea.npcUnaggroAreaColor", "ffffff00"),
            bool("npcunaggroarea.notifyExpire", false),
            bool("npcunaggroarea.hideIfOutOfCombat", false),
            bool("npcunaggroarea.showOnSlayerTask", false),
            // RUNELITE-PLUGINS-12/30: RuneLite SlayerConfig, SlayerPlugin enabled by default (SlayerHud sends the task + targets).
            bool("slayer.enabled", true),
            bool("slayer.infobox", true),
            bool("slayer.itemoverlay", true),
            int("slayer.statTimeout", 5, min = 0, max = 60),
            bool("slayer.highlightHull", false),
            bool("slayer.highlightTile", false),
            bool("slayer.highlightOutline", false),
            color("slayer.targetColor", "ffff0000"),
            // RUNELITE-PLUGINS-12/36: SlayerConfig weaknessPrompt "Show monster weakness" (client RspsSlayer.renderWeakness).
            bool("slayer.weaknessPrompt", true),
            // RUNELITE-PLUGINS-12/54: SlayerConfig taskCommand "Task Command" (!task in public chat, SlayerHud.taskCommand).
            bool("slayer.taskCommand", true),
            // RUNELITE-PLUGINS-12/27: plugin-hub Loot Beams Deluxe (off by default like every hub plugin; "Also highlight" is client text).
            bool("lootbeamsdeluxe.enabled", false),
            choice("lootbeamsdeluxe.defaultStyle", "MODERN", *LOOT_BEAM_STYLES),
            choice("lootbeamsdeluxe.fanfareStyle", "LIGHTNING", *LOOT_BEAM_FANFARES),
            bool("lootbeamsdeluxe.showHighlightBeam", true),
            color("lootbeamsdeluxe.highlightBeamColor", "ffaa00ff"),
            color("lootbeamsdeluxe.highlightSecondaryColor", "ffcc66ff"),
            choice("lootbeamsdeluxe.highlightStyle", "DEFAULT", "DEFAULT", *LOOT_BEAM_STYLES),
            choice("lootbeamsdeluxe.highlightFanfare", "OFF", "OFF", "DEFAULT", *LOOT_BEAM_FANFARES),
            *lootBeamTiers().toTypedArray(),
            choice("lootbeamsdeluxe.priceMode", "HIGHEST", "GRAND_EXCHANGE", "HIGH_ALCHEMY", "HIGHEST"),
            bool("lootbeamsdeluxe.syncGroundItems", true),
            choice("lootbeamsdeluxe.ownershipFilter", "SYNC", "SYNC", "ALL", "TAKEABLE", "DROPS"),
            choice("lootbeamsdeluxe.previewDirection", "NORTH", "NORTH", "EAST", "SOUTH", "WEST"),
            int("lootbeamsdeluxe.previewDistance", 2, 1, 25),
            bool("lootbeamsdeluxe.previewHighlight", false),
            *(1..8).map { bool("lootbeamsdeluxe.previewTier$it", false) }.toTypedArray(),
            // RUNELITE-PLUGINS-12/31: RuneLite AgilityConfig (enabled by default; the courses here have no marks of grace, traps,
            // Prifddinas portals, arena or Sepulchre, so those settings are not offered).
            bool("agility.enabled", true),
            bool("agility.showClickboxes", true),
            bool("agility.showLapCount", true),
            int("agility.lapTimeout", 5, min = 0, max = 60),
            bool("agility.lapsToLevel", true),
            bool("agility.lapsPerHour", true),
            color("agility.overlayColor", "ff00ff00"),
            bool("agility.highlightShortcuts", true),
        ) + KEYBIND_TABS.map { (tab, key) -> choice("keybinding.$tab", key, *KEYBIND_KEYS) }

    private val BY_KEY = SETTINGS.associateBy { it.key }

    /** RUNELITE-GELIJK-1212/13: settings that got RuneLite's own key; a value saved under the old one is read as the new one. */
    private val RENAMED = mapOf("timers.showAntiPoison" to "timers.showAntipoison", "timers.showBurn" to "timers.showBurnDamageNextHit", "timers.showPoison" to "poison.showInfoboxes")

    val PLUGINS = listOf("boosts", "opponent", "grounditems", "timers", "poison", "zoom", "minimap", "loottracker", "chatbox", "chatfilter", "chathistory", "chatnotification", "questhelper", "stretchedmode", "toaextended", "antidrag", "tileindicators", "groundmarkers", "menuentryswapper", "xptracker", "statusbars", "pvpperformancetracker", "itemcharges", "bosstimers", "wildylines", "barrowsdoors", "coxtimers", "npcindicators", "npcunaggroarea", "slayer", "lootbeamsdeluxe", "agility", "worldmap", "interacthighlight")

    /**
     * A2 round 3 / N93 (owner 2026-10-17): RuneLite keeps Stretched Mode in the CLIENT's config, so logging in to an account -
     * new or old - never switches it off or changes its scaling. Every login here pushed the account's values, defaults
     * included: a new player who switched Stretched Mode on at the login screen (maximised window) had it switched OFF by his
     * first login, and the game fell back to 765x503 in a black window under the intro's dark opening. A Stretched Mode setting
     * the account never set is therefore not pushed; at login the client is asked to hand its own value over ("cfgadopt"), it
     * answers with an ordinary `hud set`, and from then on the account remembers it. These keys are stored even at their
     * default value, so "set to off" stays off and is told apart from "never set".
     */
    private const val CLIENT_OWNED = "stretchedmode."

    private fun clientOwned(key: String) = key.startsWith(CLIENT_OWNED)

    /**
     * PKHOTKEYS-NIET-BEWAARD (05-12): the Bruine Bonen Technologia page (client RspsHudConfig, plugin id pkhotkeys; the Gear Switcher
     * keys keep their gearswitcher.* names) has ~120 stored settings - key binds such as CTRL+SHIFT+F10, the PK HUD switches, the
     * target overlay, the v3.2 preset/spell keys - and the server knew none of them: 'hud set' refused them and every login brought
     * the defaults back. They are MIRRORED: the server stores what the client sends (prefix + a tight key/value alphabet, at most
     * [MAX_MIRRORED] keys) and pushes back only what it stored, so it never needs the client's defaults and never overwrites them.
     * pkhotkeys.allow* are server-side switches (the owner decides them): a client can never set those.
     */
    private val MIRROR_PREFIXES = listOf("pkhotkeys.", "gearswitcher.")
    private val MIRROR_KEY = Regex("[A-Za-z][A-Za-z0-9_.]{0,59}")
    private val MIRROR_VALUE = Regex("[A-Za-z0-9_+#.-]{1,40}")
    const val MAX_MIRRORED = 200

    fun mirrored(key: String): Boolean =
        MIRROR_PREFIXES.any { key.startsWith(it) } && !key.startsWith("pkhotkeys.allow") && MIRROR_KEY.matches(key)

    private fun mirroredValid(
        key: String,
        value: String,
    ) = mirrored(key) && MIRROR_VALUE.matches(value)

    private val VALUES = AttributeKey<String>(persistenceKey = "hud_settings")
    private val HIGHLIGHT = AttributeKey<String>(persistenceKey = "hud_highlight")
    private val HIDDEN = AttributeKey<String>(persistenceKey = "hud_hidden")

    /**
     * One setting of one account that the owner ordered the team to change once. It is applied at that account's next login
     * (before the login push, so the client gets it at once) and its [id] is recorded in the save, so it never runs again: the
     * player may switch the setting back afterwards. Never through the player's client prefs or a hand-edited save.
     */
    class OneTimeChange(
        val id: String,
        val username: String,
        val key: String,
        val value: String,
    )

    val ONE_TIME_CHANGES: List<OneTimeChange> =
        listOf(
            // A42 (owner 2026-10-14, VRAGEN #2 = B; again 2026-10-15 23:50): his own save had "Esc closes the current interface"
            // off, so Esc left Equipment Stats (667 + 670) open - "interface hanging". Only this key, only his account.
            OneTimeChange("A42", "anudd", "keybinding.escCloses", "true"),
        )

    /** The [OneTimeChange.id]s already applied to this account (comma list; never reset by Restore defaults). */
    private val ONE_TIME_DONE = AttributeKey<String>(persistenceKey = "hud_one_time")

    private val logger = mu.KotlinLogging.logger {}

    /** Applies the account's pending [ONE_TIME_CHANGES] once; returns the ones applied now. */
    fun applyOneTimeChanges(player: Player): List<OneTimeChange> {
        val done = (player.attr[ONE_TIME_DONE] ?: "").split(',').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        val applied = mutableListOf<OneTimeChange>()
        for (change in ONE_TIME_CHANGES) {
            if (change.id in done || !change.username.equals(player.username, ignoreCase = true)) continue
            val before = get(player, change.key)
            if (!set(player, change.key, change.value)) {
                Trace.problem(Trace.Cat.PLUGIN) { "one-time change ${change.id} for ${player.username}: ${change.key}=${change.value} refused" }
                continue
            }
            done += change.id
            applied += change
            logger.info { "one-time change ${change.id} for ${player.username}: ${change.key} $before -> ${get(player, change.key)}" }
        }
        if (applied.isNotEmpty()) player.attr[ONE_TIME_DONE] = done.joinToString(",")
        return applied
    }

    /**
     * Login: pending one-time changes first, then every setting to the client; the Stretched Mode settings this account never
     * set are taken over from the client (see [CLIENT_OWNED]).
     */
    fun login(player: Player) {
        applyOneTimeChanges(player)
        push(player)
        val own = stored(player)
        val adopt = SETTINGS.filter { clientOwned(it.key) && it.key !in own }.joinToString(",") { it.key }
        if (adopt.isNotEmpty()) ClientHud.send(player, "cfgadopt|$adopt")
    }

    const val MAX_LIST = 60

    /** Longest list entry: keeps every entry far inside one packet (item names are well below this). */
    const val MAX_NAME = 50

    fun setting(key: String): Setting? = BY_KEY[key]

    /** The stored values: those that differ from the defaults, and every Stretched Mode value set (invalid or unknown ones are ignored). */
    private fun stored(player: Player): MutableMap<String, String> {
        val map = LinkedHashMap<String, String>()
        for (part in (player.attr[VALUES] ?: "").split(';')) {
            val eq = part.indexOf('=')
            if (eq <= 0) continue
            val key = part.substring(0, eq).let { RENAMED[it] ?: it }
            val value = part.substring(eq + 1)
            if (BY_KEY[key]?.valid(value) == true || (BY_KEY[key] == null && mirroredValid(key, value))) map[key] = value
        }
        return map
    }

    private fun store(
        player: Player,
        map: Map<String, String>,
    ) {
        if (map.isEmpty()) player.attr.remove(VALUES) else player.attr[VALUES] = map.entries.joinToString(";") { "${it.key}=${it.value}" }
    }

    fun get(
        player: Player,
        key: String,
    ): String = stored(player)[key] ?: BY_KEY[key]?.default ?: ""

    fun bool(
        player: Player,
        key: String,
    ): Boolean = get(player, key) == "true"

    /** Sets [key]; false when the key or value is not valid (nothing changes then). */
    fun set(
        player: Player,
        key: String,
        value: String,
    ): Boolean {
        // Case-insensitive: typed or sent commands may arrive in lower case.
        val setting = BY_KEY[key] ?: SETTINGS.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: return setMirrored(player, key, value)
        val normalised =
            when (setting.type) {
                Type.COLOR -> value.lowercase().removePrefix("#")
                Type.ENUM -> value.uppercase()
                Type.BOOL -> value.lowercase()
                Type.INT -> value
                Type.DECIMAL -> value.toDoubleOrNull()?.toString() ?: value
            }
        if (!setting.valid(normalised)) return false
        val map = stored(player)
        if (normalised == setting.default && !clientOwned(setting.key)) map.remove(setting.key) else map[setting.key] = normalised
        // OSRS Keybinding: a key opens one tab - binding it here unbinds the tab that had it.
        if (setting.key.startsWith("keybinding.") && setting.type == Type.ENUM && normalised != "NONE") {
            for ((tab, default) in KEYBIND_TABS) {
                val other = "keybinding.$tab"
                if (other == setting.key || (map[other] ?: default) != normalised) continue
                if (default == "NONE") map.remove(other) else map[other] = "NONE"
            }
        }
        store(player, map)
        return true
    }

    /** A [mirrored] key: stored exactly as the client sent it (case kept: the client's keys and enum names are its own). */
    private fun setMirrored(
        player: Player,
        key: String,
        value: String,
    ): Boolean {
        if (!mirroredValid(key, value)) return false
        val map = stored(player)
        if (key !in map && map.keys.count { mirrored(it) } >= MAX_MIRRORED) return false
        map[key] = value
        store(player, map)
        return true
    }

    /** Back to the defaults: one plugin's settings, or everything (lists included) when [plugin] is null. */
    fun reset(
        player: Player,
        plugin: String? = null,
    ) {
        if (plugin == null) {
            player.attr.remove(VALUES)
            player.attr.remove(HIGHLIGHT)
            player.attr.remove(HIDDEN)
            // Everything back to the defaults: the Stretched Mode defaults are stored, so they are pushed (not taken from the client).
            store(player, SETTINGS.filter { clientOwned(it.key) }.associate { it.key to it.default })
            return
        }
        val map = stored(player)
        // RuneLite's Reset ("reset this plugin's configuration") resets the settings, never switches the plugin off - tested
        // 2026-10-11: Reset turned Stretched Mode off.
        map.keys.removeIf { it.startsWith("$plugin.") && it != "$plugin.enabled" }
        // Stretched Mode: the reset values are stored, so the push sends them instead of leaving the client's own.
        SETTINGS.filter { clientOwned(it.key) && it.key.startsWith("$plugin.") && it.key != "$plugin.enabled" }.forEach { map[it.key] = it.default }
        store(player, map)
        if (plugin == "grounditems") {
            player.attr.remove(HIGHLIGHT)
            player.attr.remove(HIDDEN)
        }
    }

    fun list(
        player: Player,
        hidden: Boolean,
    ): List<String> = (player.attr[if (hidden) HIDDEN else HIGHLIGHT] ?: "").split(',').map { it.trim() }.filter { it.isNotEmpty() }

    /** Adds [name] to a list (and takes it off the other one: an item is highlighted or hidden, never both). */
    fun add(
        player: Player,
        hidden: Boolean,
        name: String,
    ): Boolean {
        val entry = normalise(name)
        if (entry.isEmpty()) return false
        val list = list(player, hidden).toMutableList()
        if (entry in list) return true
        if (list.size >= MAX_LIST) return false
        list += entry
        player.attr[if (hidden) HIDDEN else HIGHLIGHT] = list.joinToString(",")
        val other = list(player, !hidden).toMutableList()
        if (other.remove(entry)) player.attr[if (hidden) HIGHLIGHT else HIDDEN] = other.joinToString(",")
        return true
    }

    fun remove(
        player: Player,
        hidden: Boolean,
        name: String,
    ): Boolean {
        val list = list(player, hidden).toMutableList()
        val removed = list.remove(normalise(name))
        player.attr[if (hidden) HIDDEN else HIGHLIGHT] = list.joinToString(",")
        return removed
    }

    fun clear(
        player: Player,
        hidden: Boolean,
    ) {
        player.attr.remove(if (hidden) HIDDEN else HIGHLIGHT)
    }

    /** Lower case; the separators (,;|=) and markup brackets (<>) removed; "*" stays as a wildcard. */
    fun normalise(name: String): String = name.lowercase().filterNot { it in ",;|=<>" }.trim().take(MAX_NAME)

    /**
     * Pushes every setting (defaults included) and both lists, in as few packets as fit. Not the Stretched Mode settings the
     * account never set: the client keeps its own ([CLIENT_OWNED]).
     */
    fun push(player: Player) {
        val own = stored(player)
        val line = StringBuilder()
        for (setting in SETTINGS) {
            if (clientOwned(setting.key) && setting.key !in own) continue
            val entry = "${setting.key}=${get(player, setting.key)}"
            if (line.isNotEmpty() && line.length + entry.length + 1 > ClientHud.MAX_PAYLOAD) {
                ClientHud.send(player, "cfg|$line")
                line.setLength(0)
            }
            if (line.isNotEmpty()) line.append(';')
            line.append(entry)
        }
        // Mirrored keys: only what this account stored (the client keeps its own defaults for the rest).
        for ((key, value) in own) {
            if (BY_KEY.containsKey(key)) continue
            val entry = "$key=$value"
            if (line.isNotEmpty() && line.length + entry.length + 1 > ClientHud.MAX_PAYLOAD) {
                ClientHud.send(player, "cfg|$line")
                line.setLength(0)
            }
            if (line.isNotEmpty()) line.append(';')
            line.append(entry)
        }
        if (line.isNotEmpty()) ClientHud.send(player, "cfg|$line")
        pushList(player, "hl", list(player, false))
        pushList(player, "hide", list(player, true))
    }

    /**
     * Tours and tests: every setting at its default on the client, without touching what the account saved. Not Stretched
     * Mode: the tour must not change the player's display, and the push at its end would not bring a client-owned value back.
     */
    fun pushDefaults(player: Player) {
        val line = StringBuilder()
        for (setting in SETTINGS) {
            if (clientOwned(setting.key)) continue
            val entry = "${setting.key}=${setting.default}"
            if (line.isNotEmpty() && line.length + entry.length + 1 > ClientHud.MAX_PAYLOAD) {
                ClientHud.send(player, "cfg|$line")
                line.setLength(0)
            }
            if (line.isNotEmpty()) line.append(';')
            line.append(entry)
        }
        if (line.isNotEmpty()) ClientHud.send(player, "cfg|$line")
    }

    private fun pushList(
        player: Player,
        tag: String,
        names: List<String>,
    ) {
        ClientHud.send(player, "$tag|clear")
        val line = StringBuilder()
        for (name in names) {
            if (line.isNotEmpty() && line.length + name.length + 1 > ClientHud.MAX_PAYLOAD) {
                ClientHud.send(player, "$tag|add|$line")
                line.setLength(0)
            }
            if (line.isNotEmpty()) line.append(',')
            line.append(name)
        }
        if (line.isNotEmpty()) ClientHud.send(player, "$tag|add|$line")
    }
}
