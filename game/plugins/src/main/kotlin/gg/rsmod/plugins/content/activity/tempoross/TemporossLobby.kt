package gg.rsmod.plugins.content.activity.tempoross

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.closeMainInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.playJingle
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import kotlin.math.ceil

/**
 * The Ruins of Unkah, after donor TSPS-241 `Lobby`: the ship at the end of the dock leaves 30 seconds after the first player climbs aboard
 * or with 40 on deck; Solo-start sails at once. The little boats go to and from Al Kharid.
 */
object TemporossLobby {
    const val PUDI = 10583
    const val LADDER = 41305
    const val FERRY = 41311
    val ZONE = Box(3120, 2808, 3200, 2872)
    val BOAT = Box(3126, 2824, 3134, 2848)
    val DECK = Tile(3134, 2840, 0)
    val DOCK = Tile(3137, 2840, 0)
    private val UNKAH_LANDING = Tile(3148, 2842, 0)
    private val AL_KHARID_LANDING = Tile(3272, 3143, 0)

    private const val DEPARTURE = 50
    private const val SAIL_TICKS = 7
    private const val CLIMB = 828
    private const val FADE_OUT = 115
    private const val FADE_BACK = 170

    private val aboard = LinkedHashSet<Player>()
    private var ticks = 0
    private var departAt = -1
    private val sailing = mutableListOf<Pair<Int, List<Player>>>()

    /** What is left until the ship goes, in steps of five seconds. */
    fun seconds(ticks: Int): Int = (ceil(ticks * 0.6 / 5).toInt() * 5).coerceAtLeast(5)

    fun tick(world: World) {
        ticks++
        aboard.removeAll { !it.isOnline || it.tile !in BOAT }
        if (aboard.isEmpty()) departAt = -1
        if (departAt >= 0 && (ticks >= departAt || aboard.size >= TemporossFight.MAX_PLAYERS)) {
            departAt = -1
            depart(aboard.toList())
        }
        for (trip in sailing.filter { it.first <= ticks }) {
            sailing -= trip
            val crew = trip.second.filter { it.isOnline }
            if (crew.isNotEmpty() && !Tempoross.sail(world, crew)) crew.forEach {
                it.message("The sea is too crowded right now. Try again in a moment.")
                it.moveTo(DOCK)
            }
        }
        updateOverlays(world)
    }

    private fun updateOverlays(world: World) {
        val departure = if (departAt < 0) "Awaiting players" else "${seconds(departAt - ticks)} seconds"
        world.players.forEach { player ->
            if (player.tile in ZONE && !isSailing(player)) TemporossHud.lobby(player, aboard.size, departure)
            else if (TemporossHud.lobbyOpen(player)) TemporossHud.closeLobby(player)
        }
    }

    private fun isSailing(player: Player): Boolean = sailing.any { player in it.second }

    fun forget(player: Player) { aboard -= player }

    // ---- the rope ladder ----

    private fun mayBoard(player: Player): Boolean {
        if (player.skills.getMaxLevel(Skills.FISHING) >= Tempoross.FISHING_LEVEL) return true
        UnkahTalk.start(player, "pudi.board", BossIds.npc(PUDI) ?: -1)
        return false
    }

    /** [announce]: Climb says when the ship leaves, Quick-climb does not. */
    fun climb(player: Player, announce: Boolean) {
        if (player.tile in BOAT) return climbTo(player) {
            aboard -= player
            player.moveTo(DOCK)
        }
        if (!mayBoard(player)) return
        route(player) {
            player.moveTo(DECK)
            aboard += player
            if (departAt < 0) departAt = ticks + DEPARTURE
            if (!announce) return@route
            wait(1)
            player.playSound(2213)
            player.message("The mission will begin in the next ${seconds(departAt - ticks)} seconds...")
        }
    }

    fun soloStart(player: Player) {
        if (!mayBoard(player)) return
        aboard -= player
        if (player.tile in BOAT) climbTo(player) { depart(listOf(player)) } else route(player) { depart(listOf(player)) }
    }

    /** Off the dock is an escape like any boat: behind the Deadman countdown. */
    private fun route(player: Player, after: suspend QueueTask.() -> Unit) = DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) { climbTo(player, after) }

    private fun climbTo(player: Player, after: suspend QueueTask.() -> Unit) = player.lockingQueue {
        wait(1)
        player.animate(CLIMB)
        wait(1)
        after()
    }

    private fun depart(crew: List<Player>) {
        aboard -= crew.toSet()
        for (player in crew) {
            player.message("The Spirit Anglers weigh anchor and sail you out to face Tempoross.")
            player.playJingle(TemporossFight.BOAT_JINGLE)
            player.playSound(2163)
            TemporossHud.closeLobby(player)
            player.interruptQueues()
            player.lockingQueue(TaskPriority.STRONG) {
                fade(SAIL_TICKS + 1)
            }
        }
        sailing += ticks + SAIL_TICKS to crew
    }

    // ---- the ferries ----

    fun toUnkah(player: Player) = ferry(player, UNKAH_LANDING, "You ride the little boat south to the Ruins of Unkah.")

    fun toAlKharid(player: Player) = ferry(player, AL_KHARID_LANDING, "You ride the little boat north to Al Kharid.")

    private fun ferry(player: Player, to: Tile, message: String) = DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
        player.lockingQueue(TaskPriority.STRONG) {
            fade(3) {
                player.moveTo(to)
                player.message(message)
                player.playJingle(TemporossFight.BOAT_JINGLE)
                player.playSound(2163)
            }
        }
    }

    /** The screen goes black for [dark] ticks, and comes back. Only in a STRONG task: a standard one waits for its own black window. */
    private suspend fun QueueTask.fade(dark: Int, arrived: () -> Unit = {}) {
        player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(dark)
        arrived()
        player.openInterface(FADE_BACK, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.closeMainInterface()
    }
}
