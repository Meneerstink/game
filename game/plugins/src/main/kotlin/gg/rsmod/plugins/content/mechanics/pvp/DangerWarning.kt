package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.isInterfaceVisible

/**
 * The revision-667 Wilderness warning (interface 382) as the one Dangerous-area warning. It opens before a player leaves a
 * Safe zone ([AreaState.isDangerous] is false) for a Dangerous tile - walking, any shortcut, and every teleport whatever
 * started it - because it is decided in [gg.rsmod.game.model.MoveGate] from the source and destination tiles, not per
 * route. Cancel/close keeps the player where they are; "Enter" continues the move.
 *
 * Players can turn the warning on at the Doomsayer or with `warnings` ([ENABLED], saved).
 */
object DangerWarning {
    const val INTERFACE_ID = 382

    /** Interface 382 (667 cache layout): the stacked Enter pause button (normal / hover), the close cross, texts, "don't ask". */
    const val ENTER = 19
    const val ENTER_HOVER = 20
    const val CLOSE = 14
    const val BODY = 26
    const val DONT_ASK = 31
    const val DONT_ASK_TEXT = 32

    /**
     * INTERFACES-OSRS-GROOTTE/08: the OSRS wilderness_warningscreen (475, 375x245, OsrsUiWindowsPort 475) when the cache has the port
     * (data/cfg/osrsui/interfaces.tsv), else 382. Its yes/no/toggle are ordinary buttons that feed the waiting queue a
     * ResumePauseButtonMessage of [ui] - the same answers the 382 pause buttons give.
     */
    val osrs: Int? get() = gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces.of(475)
    val ui: Int get() = osrs ?: INTERFACE_ID
    const val OSRS_MESSAGE = 10
    const val OSRS_YES = 11
    const val OSRS_NO = 12
    const val OSRS_TOGGLE = 13
    const val OSRS_CLOSE = 27
    const val OSRS_YES_TEXT = 29
    const val OSRS_TOGGLE_ON = 33
    const val OSRS_TOGGLE_OFF = 34

    fun body(): Int = if (osrs != null) OSRS_MESSAGE else BODY
    fun enterText(): Int = if (osrs != null) OSRS_YES_TEXT else ENTER_TEXT
    fun isEnter(component: Int): Boolean = if (osrs != null) component == OSRS_YES else component == ENTER || component == ENTER_HOVER
    fun enterComponent(): Int = if (osrs != null) OSRS_YES else ENTER
    fun isToggle(component: Int): Boolean =if (osrs != null) component == OSRS_TOGGLE else component == DONT_ASK

    /** 382:21, the Enter button's label: the cache's "Enter Wilderness" said so for every Dangerous place, the desert too. */
    const val ENTER_TEXT = 21

    /** The Enter button's label for [destination] (quests run 2026-10-10: the Bandit Camp trip read "Enter Wilderness"). */
    fun enterLabel(destination: Tile): String = if (destination.getWildernessLevel() > 0) "Enter Wilderness" else "Enter"

    /** Ticks a confirmed crossing stays valid (the walk or teleport that follows the confirmation). */
    const val BYPASS_TICKS = 50

    const val BODY_TEXT =
        "You are about to enter a <col=ff0000>Dangerous</col> area. Other players can attack you here, and if you die " +
            "you can lose your items. Are you sure you want to continue?"

    /** The player explicitly turned the warning back on (Doomsayer / `warnings`); saved with the player. */
    val ENABLED = AttributeKey<Boolean>("danger_warnings_on")
    private val BYPASS_UNTIL = AttributeKey<Int>()

    /** Opens the warning for a held-back move; installed by `danger_warning.plugin.kts`. */
    var open: ((Player, Tile, Boolean) -> Unit)? = null

    /**
     * Owner 2026-09-26: a quest teleport (the Quest Guide, a quest npc) into a Dangerous place always asks first, whether
     * or not the general warning is on. [confirm] shows interface 382 with [QUEST_TEXT] and runs the teleport on "Enter".
     * Installed by `danger_warning.plugin.kts`; without it (tests) the teleport simply runs.
     */
    var confirm: (suspend (QueueTask, String, Tile) -> Boolean)? = null

    /** Owner 2026-09-27, word for word. */
    const val QUEST_TEXT =
        "This destination is in a <col=ff0000>Dangerous</col> area. Other players can attack you and you can lose your " +
            "items. Continue?"

    /**
     * The one gate of every quest move (Quest Tutor and short-quest teleports, quest boat and glider trips, a fight's
     * return trip): true when [destination] is Safe, or Dangerous and the player clicked "Enter". A confirmed move then
     * passes the movement gate once and follows the normal Deadman rules.
     *
     * Owner 2027-01-02 (SPELER-20270102-44): "de melding alleen bij safe naar dangerous. en waar is t vinkje hier om uit te
     * zetten" - a player who already stands in a Dangerous area is not asked, and the window's own switch turns this
     * question off ([QUEST_OFF], saved). It starts on, apart from the general warning that starts off.
     */
    suspend fun confirmQuestTravel(task: QueueTask, destination: Tile): Boolean {
        if (!asksQuestTravel(task.player, task.player.tile, destination)) return true
        val ask = confirm ?: return true
        if (!ask(task, QUEST_TEXT, destination)) return false
        allowNextCrossing(task.player)
        return true
    }

    /** The player switched the quest-travel question off in its own window; `warnings` and the Doomsayer bring it back. */
    val QUEST_OFF = AttributeKey<Boolean>("quest_danger_warning_off")

    fun asksQuestTravel(player: Player, from: Tile, destination: Tile): Boolean =
        AreaState.isDangerous(destination) && !AreaState.isDangerous(from) && isQuestActive(player)

    fun isQuestActive(player: Player): Boolean = player.attr[QUEST_OFF] != true

    fun setQuestActive(player: Player, active: Boolean) {
        if (active) player.attr.remove(QUEST_OFF) else player.attr[QUEST_OFF] = true
    }

    fun isActive(player: Player): Boolean = player.attr[ENABLED] == true

    fun setActive(
        player: Player,
        active: Boolean,
    ) {
        if (active) {
            player.attr[ENABLED] = true
            setQuestActive(player, true)
            player.attr.remove(gg.rsmod.plugins.content.areas.home.FeroxExitWarning.NO_WARNING)
        } else {
            player.attr.remove(ENABLED)
        }
        syncVarp(player)
    }

    /**
     * The 667 client keeps its warning switches in varp 1045 (and 1046): interface 382's "don't ask again" row reads bit
     * [WARNING_BIT] (clientscript 348 args 382:31, 382:33, 7) and the Doomsayer's warning screen 583 draws the same bit on its
     * Wilderness tile (583:35, clientscript 165 arg 7; its Toggle button is 583:[SETTINGS_TOGGLE]). A set bit = warning off.
     * The server preference stays the only truth; this mirrors it so both screens show it.
     */
    const val WARNING_VARP = 1045
    const val WARNING_BIT = 7
    const val SETTINGS_INTERFACE = 583
    const val SETTINGS_TOGGLE = 66

    fun syncVarp(player: Player) {
        val value = player.varps.getState(WARNING_VARP)
        val next = if (isActive(player)) value and (1 shl WARNING_BIT).inv() else value or (1 shl WARNING_BIT)
        if (next != value) player.varps.setState(WARNING_VARP, next)
    }

    fun allowNextCrossing(player: Player) {
        player.attr[BYPASS_UNTIL] = player.world.currentCycle + BYPASS_TICKS
    }

    fun needsWarning(
        player: Player,
        from: Tile,
        to: Tile,
    ): Boolean {
        if (player.entityType != EntityType.CLIENT || !player.initiated) return false
        if (!isActive(player)) return false
        if (AreaState.isDangerous(from) || !AreaState.isDangerous(to)) return false
        val bypass = player.attr[BYPASS_UNTIL]
        if (bypass != null) {
            player.attr.remove(BYPASS_UNTIL)
            if (bypass >= player.world.currentCycle) return false
        }
        return true
    }

    /** The [gg.rsmod.game.model.MoveGate] body: true holds the move back (warning shown or already open). */
    fun intercept(
        player: Player,
        from: Tile,
        to: Tile,
        destination: Tile,
        walk: Boolean,
    ): Boolean {
        if (!needsWarning(player, from, to)) return false
        if (player.isInterfaceVisible(ui)) return true
        open?.invoke(player, destination, walk)
        return true
    }
}
