package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER
import gg.rsmod.game.model.timer.SKULL_ICON_DURATION_TIMER
import gg.rsmod.game.tools.importer.N108InterfaceImportTool
import gg.rsmod.game.tools.importer.N108InterfaceImportTool.I
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.TestClock
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.mechanics.deadman.sigils.AttunedSigilsUi
import gg.rsmod.plugins.content.mechanics.pvp.BeginnerProtection
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket
import gg.rsmod.plugins.content.mechanics.pvp.PvpSkull
import gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach
import gg.rsmod.plugins.content.mechanics.pvp.chest.DeadmanChestWorld
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue.Currency
import gg.rsmod.plugins.content.quests.foundation.QuestBrackets
import gg.rsmod.plugins.content.quests.foundation.StorylineLamps
import java.time.Duration
import kotlin.math.abs

/**
 * VENSTERS-667-STIJL-0101 (owner 1-1-2027: "bouw t maar dit is goed"): the Deadman Info window, nine pages. The client draws it (RspsInfoWindow:
 * the approved drawings, scrolling, filters and clocks); this sends what differs per player in one message and does what he asks for. It took the
 * place of the Info window of 2026-10-24 on interface 1175, and of the Points Info and Sigils Info buttons of the Deadman tab.
 * The rules in the drawings are pinned to the code by QuestTabTests ("the numbers in the Deadman Info drawings").
 */
object DeadmanInfoUi {
    const val INTERFACE = N108InterfaceImportTool.INFO
    const val PICTURE = I.BG
    const val CLOSE = I.CLOSE

    const val STARTING_OUT = 0
    const val MULTIPLIERS = 1
    const val POINTS = 7

    /** Keeps the page and the place the client was on. */
    const val SAME_PAGE = -1

    /** The numbers the client sends with a click on the picture (RspsInfoWindow.ASK_). */
    const val ASK_ATTUNED = 0
    const val ASK_BREACH = 1
    const val ASK_CHEST = 2
    const val ASK_STORY = 10

    private const val EVENTS_OP1 = 0x2

    /** The brackets with two storylines, in the order of the drawing: storyline k is option k % 2 + 1 of bracket k / 2. */
    private val STORY_BRACKETS = Bracket.values().drop(1)

    /** [seconds] run down by themselves in the client: protection, skull, next breach, next chest. */
    internal class Live(
        val words: List<String>,
        val seconds: List<Int>,
        /** The skull time stands still: he is in an instance or stood on one tile for a minute (PvpSkull). */
        val skullStands: Boolean = false,
    )

    private class Sent(val cycle: Int, val live: Live)

    /** The skull among the seconds of [Live]. */
    private const val SKULL = 1

    private val SENT = AttributeKey<Sent>()

    /** He came to the Attuned Sigils from here: its cross leads back. */
    private val FROM_HERE = AttributeKey<Boolean>()

    fun isOpen(player: Player): Boolean = player.interfaces.isVisible(INTERFACE)

    fun open(
        player: Player,
        page: Int = STARTING_OUT,
    ) {
        send(player, page, live(player))
        player.openInterface(INTERFACE, InterfaceDestination.MAIN_SCREEN)
        player.setInterfaceEvents(INTERFACE, PICTURE, -1..-1, EVENTS_OP1)
        player.setInterfaceEvents(INTERFACE, CLOSE, -1..-1, EVENTS_OP1)
    }

    fun close(player: Player) {
        if (isOpen(player)) player.closeInterface(INTERFACE)
    }

    /** Every tick while the window is open: a new message only when something else happened than the clocks running down. */
    fun tick(player: Player) {
        val now = live(player)
        val sent = player.attr[SENT]
        if (sent == null || changed(sent.live, now, player.world.currentCycle - sent.cycle)) send(player, SAME_PAGE, now)
    }

    internal fun changed(
        sent: Live,
        now: Live,
        ticks: Int,
    ): Boolean =
        sent.words != now.words ||
            sent.skullStands != now.skullStands ||
            sent.seconds.indices.any { i ->
                val then = sent.seconds[i]
                val left = now.seconds[i]
                val passed = if (i == SKULL && now.skullStands) 0 else ticks * 6 / 10
                if (then <= 0 || left <= 0) (then > 0) != (left > 0) || then.coerceAtMost(0) != left.coerceAtMost(0) else abs(then - passed - left) > 1
            }

    private fun send(
        player: Player,
        page: Int,
        live: Live,
    ) {
        player.attr[SENT] = Sent(player.world.currentCycle, live)
        ClientHud.send(player, payload(page, live))
    }

    internal fun payload(
        page: Int,
        live: Live,
    ): String {
        val (combat, bracket, points, stories, breach, chest) = Words(live.words)
        val (protection, skull, nextBreach, nextChest) = live.seconds
        fun event(place: String, next: Int) = if (place.isEmpty()) "0|$next" else "1|$place"
        return "info78|$page|$combat|$bracket|$protection|$skull|$points|$stories|${event(breach, nextBreach)}|${event(chest, nextChest)}|${if (live.skullStands) 1 else 0}"
    }

    private class Words(private val words: List<String>) {
        operator fun component1() = words[0]
        operator fun component2() = words[1]
        operator fun component3() = words[2]
        operator fun component4() = words[3]
        operator fun component5() = words[4]
        operator fun component6() = words[5]
    }

    internal fun live(player: Player): Live {
        val breach = DeadmanBreach.active
        val chest = DeadmanChestWorld.activeTimed()
        fun ticks(timer: gg.rsmod.game.model.timer.TimerKey) = if (player.timers.exists(timer)) seconds(player.timers[timer]).coerceAtLeast(1) else 0
        return Live(
            listOf(
                "${player.combatLevel}",
                "${DeadmanBrackets.of(player).ordinal}",
                listOf(Currency.DEADMAN, Currency.DONATOR, Currency.LOYALTY).joinToString(",") { "${DeadmanTabValues.balance(player, it)}" },
                stories(player),
                breach?.sites?.joinToString(", ") { place(player, it.name) }.orEmpty(),
                chest?.let { place(player, it.name) }.orEmpty(),
            ),
            listOf(
                if (BeginnerProtection.isProtected(player)) ticks(NEW_PLAYER_PROTECTION_TIMER) else -1,
                // A loot key counts as a skull without a time of its own.
                if (!PvpSkull.isSkulled(player)) -1 else ticks(SKULL_ICON_DURATION_TIMER),
                if (breach != null) -1 else Duration.between(TestClock.utcNow(), DeadmanBreach.nextOpening).seconds.toInt().coerceAtLeast(0),
                if (chest != null || DeadmanChestWorld.ticksUntilTimed < 0) -1 else seconds(DeadmanChestWorld.ticksUntilTimed),
            ),
            player.timers.isPaused(SKULL_ICON_DURATION_TIMER),
        )
    }

    private fun seconds(ticks: Int) = ticks * 6 / 10

    /** What the line beside "Show on map" holds after "Breach open: ", in the small letters. */
    private const val PLACE_ROOM = 200

    private fun place(
        player: Player,
        name: String,
    ) = QuestTab.placeLabel(player.world, name.replace('|', ' ').replace(", ", " ").replaceFirstChar { it.titlecase() }, PLACE_ROOM)

    /** Per storyline: Y = his, C = to choose now, N = the other one was chosen (Nigel sells it), L = the bracket is not reached. */
    internal fun stories(player: Player): String {
        if (!QuestBrackets.applies(player)) return "Y".repeat(STORY_BRACKETS.size * 2)
        val choices = QuestBrackets.openChoices(player)
        val reached = QuestBrackets.reached(player)
        return STORY_BRACKETS.joinToString("") { bracket ->
            val step = QuestBrackets.step(bracket)
            (1..2).joinToString("") { option ->
                when {
                    QuestBrackets.hasStoryline(player, bracket, option) -> "Y"
                    step !in reached -> "L"
                    step in choices -> "C"
                    else -> "N"
                }
            }
        }
    }

    /** A click on the picture with its number; what it may do is asked again here. */
    fun click(
        player: Player,
        number: Int,
    ) {
        if (!isOpen(player)) return
        when (number) {
            ASK_ATTUNED -> {
                AttunedSigilsUi.open(player)
                player.attr[FROM_HERE] = true
            }
            ASK_BREACH -> DeadmanBreach.active?.sites?.firstOrNull()?.spawners?.firstOrNull()?.let { WorldMapPoint.open(player, it) }
            ASK_CHEST -> DeadmanChestWorld.activeTimed()?.let { WorldMapPoint.open(player, it.tile) }
            in ASK_STORY until ASK_STORY + STORY_BRACKETS.size * 2 -> {
                val story = number - ASK_STORY
                if (stories(player)[story] != 'C') return
                QuestBrackets.choose(player, STORY_BRACKETS[story / 2], story % 2 + 1, StorylineLamps.WISH)
                QuestTab.refresh(player)
            }
        }
    }

    /** The cross of the Attuned Sigils window: back to the page he came from. */
    fun back(player: Player) {
        if (player.attr[FROM_HERE] != true) return
        player.attr.remove(FROM_HERE)
        open(player, SAME_PAGE)
    }

    /** The Attuned Sigils window opened by another way. */
    fun forget(player: Player) {
        player.attr.remove(FROM_HERE)
    }
}
