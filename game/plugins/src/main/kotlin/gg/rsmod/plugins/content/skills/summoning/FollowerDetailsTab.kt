package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.focusTab
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setVarc

/**
 * The Follower Details entry point, restored to the sidebar tab strip on the owner's direct
 * instruction (2026-09-09): "make sure to put the follower details always in the empty tab on
 * the screenshot ... if the player has no familiar active the follower details still needs to be
 * visible in the empty tab but it has to be empty". This reverses an earlier round's removal
 * (commit `c43ecf46`, "no separate tab, no follower tab button") - the owner has since asked for
 * exactly that placement, pointed at with a marker on a live client screenshot, so the newer,
 * explicit instruction stands per this project's own authority rule for superseding decisions.
 *
 * ## Why it has to live here rather than as a menu entry
 *
 * A component's op **labels** are baked into the cache and there is no server packet in this
 * revision that can change them: `ServerConnectionReader` has branches that rewrite a component's
 * `events` mask and its target parameter, and nothing else. `IF_SETEVENTS` can therefore *enable*
 * an op but cannot *name* one, so "Follower Details" could not simply be added as a new right-click
 * entry on some existing component.
 *
 * What the cache does provide is a genuinely empty tab slot. The fixed gameframe's second tab row
 * (548:81) holds Friends List, Friends Chat, Clan Chat, Options, Emotes, Music Player and Notes at
 * x = 33, 63, 93, 123, 153, 183, 213 - and one further button, **548:99**, at x = 3, with every op
 * label blank and only op10 baked. That is the spare tab, the one `disasm 8` maps to gameframe
 * slot 8 and that Stealing Creation and the tutorial borrow. It sits in the row directly beneath
 * the one containing the Skills ("Stats") tab.
 *
 * Its icon is the sibling graphic at the matching x offset - 548:107, baked with sprite 1825 - and
 * the resizable pane repeats the pair exactly: button **746:47** at x = 210 with icon **746:31**,
 * also sprite 1825.
 *
 * Left-clicking a tab does not need a label: the blank op1 still delivers `IF_BUTTON1` to the
 * server. Only a right-click menu would show the empty string, and a tab is not right-clicked.
 *
 * ## Always visible, empty when idle
 *
 * The tab is armed once at login and stays armed for the whole session, whether or not a familiar
 * is out - it does not get hidden or disarmed on dismiss/expiry/death the way the panel content
 * does. What changes with familiar state is only what [SummoningUi.refreshPanel] draws on the
 * slot the tab opens: a real familiar when one is active, a genuinely blank panel (model layer
 * hidden, name cleared, every familiar-only row hidden) when none is. Clicking the tab always
 * works; what it shows depends on whether there is anything to show.
 *
 * ## What is authentic here and what is not
 *
 * The components, their ids and the slot-8 mapping are all read from this cache. The **decision**
 * to put Follower Details on that slot is the owner's own design, not 2011 behaviour - real 2011
 * reaches the panel from the orb. The icon sprite is likewise a presentation choice: [ICON_SPRITE]
 * is the cache's own Summoning skill icon (the one interface 320 draws on the Summoning skill
 * button), chosen rather than invented, because no authentic sprite exists for a tab that never
 * existed.
 */
object FollowerDetailsTab {
    /** Fixed gameframe: the spare tab button and its icon. */
    private const val FIXED_PANE = 548
    private const val FIXED_BUTTON = 99
    private const val FIXED_ICON = 107

    /** Resizable gameframe: the same pair. */
    private const val RESIZABLE_PANE = 746
    private const val RESIZABLE_BUTTON = 47
    private const val RESIZABLE_ICON = 31

    /**
     * The Summoning orb's own familiar-head icon, as baked on interface 747's orb (`747:6
     * type=GRAPHIC box=6,7 20x20 sprite=1200`, read with `runInterfaceHookProbeTool layout 747`).
     * Owner instruction 2026-09-11 (`C:\RSPS\SUMM ICON.png`): the red-marked tab showed the gold
     * Summoning *skill* icon (320:153, sprite 3028) and must show a *summon* icon instead. 1200 is
     * the only summon icon this cache draws anywhere, and at 20x20 it is already tab-button sized.
     */
    private const val ICON_SPRITE = 1200

    /**
     * `events` mask enabling op1 only. Bit 0 is the pause-button flag and op *i* is bit *i + 1*,
     * per `ServerActiveProperties.isOpEnabled` - so op1 is bit 1, i.e. 0x2. This is the same value
     * the cache bakes on every other tab button in the strip (`events=0x000002` on 548:129..136).
     */
    private const val OP1_ONLY = 0x2

    /** Clientscript 1766's gate for the spare ("Production") tab: icon + op1 only when it equals 2. */
    private const val PRODUCTION_TAB_VARC = 823
    private const val PRODUCTION_TAB_ENABLED = 2

    /** Every (pane, button, icon) triple, so both layout modes are armed together. */
    private val SURFACES =
        listOf(
            Triple(FIXED_PANE, FIXED_BUTTON, FIXED_ICON),
            Triple(RESIZABLE_PANE, RESIZABLE_BUTTON, RESIZABLE_ICON),
        )

    /** The (pane, button) pairs, for callers that need the tab's primary surface. */
    val buttons: List<Pair<Int, Int>> = SURFACES.map { it.first to it.second }

    /**
     * Both the cache's tab graphic and its overlaid icon can receive the click. The icon is a
     * sibling graphic, not a child of the button; activating only the button leaves the visible
     * icon as a non-interactive hit target in the 667 client.
     */
    val clickTargets: List<Pair<Int, Int>>
        get() = FOLLOWER_SURFACES.flatMap { (pane, button, icon) -> listOf(pane to button, pane to icon) }

    /**
     * TAB-SUMMONING-CLANCHAT/24 (owner 10-12 22:1x 'vervang de clanchat tab daar komt de summoning follower details tab en
     * andersom'): the first button (spare tab 8, armed above) now shows the Clan Chat; Follower Details is the third button (tab 10,
     * 548:101 + icon 109 / 746:49 + icon 33). ClanAccountPolishTool swapped the panes and icons in the cache.
     */
    private val FOLLOWER_SURFACES =
        listOf(
            Triple(FIXED_PANE, 101, 109),
            Triple(RESIZABLE_PANE, 49, 33),
        )

    /**
     * Arms the tab in both layout modes, unconditionally - it stays available for the whole
     * session regardless of whether the player currently has a familiar. Called on login, after
     * the gameframe has been built, for the same reason the rest of the Summoning gating is: every
     * component an interface rebuilds comes back with its baked flags, and the baked flags here
     * are "no op, icon hidden".
     */
    fun install(player: Player) {
        /*
         * Owner live report 2026-09-13: icon vanished on every tab refresh and was never clickable.
         * Cache proof: gameframe clientscript 1766 treats this slot as the "Production" tab. Unless
         * VARC 823 == 2 it sets 548:107/746:31 to graphic -1 and clears every op on 548:99/746:47
         * (IF_CLEAROPS), on every tab refresh; the client only offers a click for a non-blank op label
         * (InterfaceManager.getOp), so the tab could never be clicked. With 823 == 2 the script itself
         * shows the icon and sets op1 (patched in both caches to the summon sprite and "Follower Details").
         */
        player.setVarc(PRODUCTION_TAB_VARC, PRODUCTION_TAB_ENABLED)
        SURFACES.forEach { (pane, button, icon) ->
            player.setEvents(interfaceId = pane, component = button, from = -1, to = -1, setting = OP1_ONLY)
            player.setEvents(interfaceId = pane, component = icon, from = -1, to = -1, setting = OP1_ONLY)
            player.setComponentHidden(pane, button, false)
            player.setComponentHidden(pane, icon, false)
            player.setComponentSprite(pane, icon, gg.rsmod.game.tools.importer.BottomTabRowTool.CLAN_CHAT_ICON)
        }
        FOLLOWER_SURFACES.forEach { (pane, button, icon) ->
            player.setEvents(interfaceId = pane, component = button, from = -1, to = -1, setting = OP1_ONLY)
            player.setEvents(interfaceId = pane, component = icon, from = -1, to = -1, setting = OP1_ONLY)
            player.setComponentSprite(pane, icon, gg.rsmod.game.tools.importer.BottomTabRowTool.SUMMONING_ICON)
        }
    }

    /**
     * Opens the Follower Details panel, whatever it currently contains. It is permanently mounted
     * on gameframe slot 95 ([Tabs.SUMMONING]), and the cache maps this tab's page to that same slot
     * (SummoningInterfaceScriptTool point 3), so focusing tab 8 shows the panel AND highlights this
     * tab's button. The click already did that client-side (onOp 1303(8)); re-focusing the same tab
     * is a no-op. [SummoningUi.refreshPanel] decides whether that slot shows a familiar or sits empty.
     */
    fun open(player: Player) {
        player.focusTab(Tabs.FOLLOWER_DETAILS)
    }
}
