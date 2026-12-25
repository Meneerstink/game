package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.isInterfaceVisible
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.content.skills.summoning.FAMILIAR_ATTR

/**
 * The waiting room of Fist of Guthix. RuneScape Wiki: "as long as there are a minimum of 4 players in the waiting room" (was 8 and 16 in
 * older years; four suits this server), 250 players at once, the supplies are handed out in here and taken back when leaving. The pairing
 * (by rating) and the countdown: donor darkanrs `FogQueue.kt`.
 */
object FogQueue {
    const val MINIMUM = 4
    private const val FULL = 16
    private const val CAPACITY = 250
    private const val COUNTDOWN = 100
    private const val FULL_COUNTDOWN = 25

    private val waiting = LinkedHashSet<Player>()
    private val matches = LinkedHashSet<FogMatch>()
    private var countdown = 0
    private val OVERLAY_SHOWN = AttributeKey<Boolean>()

    /** Skips the four-player minimum (staff test command). */
    var minimum = MINIMUM

    fun isWaiting(player: Player): Boolean = player in waiting

    /** Why [player] can't go into the waiting room; [showForbidden] also puts the item on the lobby overlay. */
    fun entryRefusal(player: Player): String? {
        val forbidden = FistOfGuthix.forbiddenItem(player)
        showForbidden(player, forbidden?.id)
        return when {
            waiting.size + matches.size * 2 >= CAPACITY -> "The arena is full at the moment. Try again shortly."
            player.timers.has(ACTIVE_COMBAT_TIMER) -> "You can't go in there while you're under attack."
            player.attr[FAMILIAR_ATTR]?.get()?.isSpawned() == true -> "You can't take a familiar into the arena."
            forbidden != null -> "You can't take ${nameOf(player, forbidden.id)} into the arena."
            player.inventory.freeSlotCount < FistOfGuthix.SUPPLY_SLOTS -> "You need ${FistOfGuthix.SUPPLY_SLOTS} free inventory spaces for your match supplies."
            else -> null
        }
    }

    private fun nameOf(player: Player, item: Int): String = player.world.definitions.get(ItemDef::class.java, item).name.lowercase()

    fun enter(player: Player) {
        player.moveTo(FogArena.WAITING_PASSAGE)
        if (!waiting.add(player)) return
        FistOfGuthix.giveSupplies(player)
        player.message("You enter the waiting room. Matches begin a minute after $minimum players are waiting.")
        refresh()
    }

    fun leave(player: Player, move: Boolean) {
        if (waiting.remove(player)) {
            FistOfGuthix.takeSupplies(player)
            refresh()
        }
        if (move) player.moveTo(FogArena.LOBBY_PASSAGE)
    }

    fun tick(world: World) {
        waiting.filter { !it.isOnline || !FogArena.inWaitingRoom(it.tile) }.forEach { leave(it, move = false) }
        countdown = nextCountdown(countdown, waiting.size, minimum)
        if (countdown == 1) pair() else if (countdown > 0 && countdown % 5 == 0) refresh()
        matches.forEach { match -> runCatching { match.tick() }.onFailure { gg.rsmod.game.model.Trace.crash("fist of guthix match", it) } }
        matches.removeAll { it.over }
        if (world.currentCycle % 2 == 0) world.players.forEach { updateOverlay(it) }
    }

    /** 0 = nobody to pair; 1 = pair now. Sixteen waiting players shorten the minute to a quarter. */
    fun nextCountdown(current: Int, waiting: Int, minimum: Int = MINIMUM): Int =
        when {
            waiting < minimum -> 0
            current <= 1 -> if (waiting >= FULL) FULL_COUNTDOWN else COUNTDOWN
            waiting >= FULL -> minOf(current - 1, FULL_COUNTDOWN)
            else -> current - 1
        }

    /** Neighbours in rating meet; with an odd number the last one in keeps waiting. */
    private fun pair() {
        val entrants = waiting.toList().let { if (it.size % 2 == 1) it.dropLast(1) else it }
        waiting.removeAll(entrants.toSet())
        entrants.sortedBy { FogResults.rating(it) }.chunked(2).forEach { (first, second) -> start(first, second) }
        refresh()
    }

    private fun start(first: Player, second: Player) {
        listOf(first, second).forEach { it.attr.remove(OVERLAY_SHOWN) }
        matches += FogMatch(first, second).also { it.begin() }
    }

    // ---- the lobby overlay (interface 731) ----

    private fun updateOverlay(player: Player) {
        val shown = player.attr[OVERLAY_SHOWN] == true
        val wanted = !FistOfGuthix.isPlaying(player) && (FogArena.inLobby(player.tile) || FogArena.inWaitingRoom(player.tile))
        if (shown == wanted) return
        player.attr[OVERLAY_SHOWN] = wanted
        if (wanted) {
            player.openInterface(LOBBY_OVERLAY, InterfaceDestination.PVP_OVERLAY)
            showForbidden(player, null)
            refresh(player)
        } else if (player.isInterfaceVisible(LOBBY_OVERLAY)) { // another activity may have put its own overlay there already
            player.closeInterface(InterfaceDestination.PVP_OVERLAY)
        }
    }

    fun forget(player: Player) = player.attr.remove(OVERLAY_SHOWN)

    private fun refresh() = waiting.forEach { refresh(it) }

    private fun refresh(player: Player) {
        player.setComponentText(LOBBY_OVERLAY, RATING_TEXT, "Rating: ${FogResults.rating(player)}")
        player.setComponentText(LOBBY_OVERLAY, STATUS_TEXT, status(player))
    }

    private fun status(player: Player): String =
        when {
            player !in waiting -> "Waiting: ${waiting.size}"
            countdown == 0 -> "Waiting: ${waiting.size}/$minimum"
            else -> "Starts in: ${(countdown * 6 + 9) / 10}s"
        }

    private fun showForbidden(player: Player, item: Int?) {
        player.setComponentHidden(LOBBY_OVERLAY, FORBIDDEN_LAYER, item == null)
        if (item != null) player.setComponentText(LOBBY_OVERLAY, FORBIDDEN_TEXT, "The following item is not allowed in the arena: ${nameOf(player, item)}")
    }

    private const val LOBBY_OVERLAY = 731
    private const val RATING_TEXT = 7
    private const val STATUS_TEXT = 16
    private const val FORBIDDEN_TEXT = 25
    private const val FORBIDDEN_LAYER = 26
}
