package gg.rsmod.plugins.content.activity.tempoross

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.isInterfaceVisible
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentPosition
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces
import java.util.WeakHashMap

/**
 * OSRS `tempoross_hud` (437) and `tempoross_lobby_hud` (687), drawn by the server the way client script 4074 does: three bars of 172
 * pixels, the points, a red cross over every broken mast and a flame per quarter of the cove. This client has no script that sets a
 * width, so a bar slides out of its own layer instead.
 */
object TemporossHud {
    private const val HUD = 437
    private const val LOBBY = 687
    private const val BAR_WIDTH = 172
    private const val WAVE_LAYER = 3
    private const val WAVE_FADE = 5
    private const val WAVE_MODEL = 6
    private const val POINTS = 25

    /** The port's script that sets how see-through a component is. */
    private const val TRANS_SCRIPT = 437001

    private enum class Bar(val title: String, val bar: Int, val text: Int) { ENERGY("Energy", 28, 35), ESSENCE("Essence", 38, 45), STORM("Storm Intensity", 48, 55) }

    /** Quarter of the cove to its cross and its flame, by where they sit on the HUD's compass. */
    private val AREAS = listOf(Triple("north", 22, 7), Triple("west", 18, 9), Triple("east", 17, 8), Triple("south", 20, 13))

    fun percent(value: Int, max: Int): Int = if (value <= 0 || max <= 0) 0 else (value.toLong() * 100 / max).toInt().coerceIn(1, 100)

    fun width(value: Int, max: Int): Int = if (value <= 0 || max <= 0) 0 else (value.toLong() * BAR_WIDTH / max).toInt().coerceIn(1, BAR_WIDTH)

    fun draw(sailor: Sailor, fight: TemporossFight) {
        val id = OsrsUiInterfaces.of(HUD) ?: return
        val player = sailor.player
        if (!player.isInterfaceVisible(id)) {
            player.openInterface(id, InterfaceDestination.PVP_OVERLAY)
            sailor.shown.clear()
            player.setComponentHidden(id, WAVE_MODEL, true)
        }
        val intro = fight.phase == TemporossFight.Phase.INTRO
        bar(sailor, id, Bar.ENERGY, if (intro) fight.introBar else fight.energy, if (intro) TemporossFight.INTRO_TO else fight.maxEnergy)
        bar(sailor, id, Bar.ESSENCE, fight.essence, fight.maxEssence)
        bar(sailor, id, Bar.STORM, fight.storm, TemporossFight.STORM_MAX)
        val points = "Points: ${sailor.points}"
        show(sailor, POINTS, points) { player.setComponentText(id, POINTS, if (sailor.points < Tempoross.FIRST_PERMIT) "<col=ff0000>$points" else "<col=ffffff>$points") }
        for ((area, cross, flame) in AREAS) {
            val broken = fight.stations.tethers.any { it.spec.area == area && it.broken }
            show(sailor, cross, broken) { player.setComponentHidden(id, cross, !broken) }
            val burning = fight.burningIn(area)
            show(sailor, flame, burning) { player.setComponentHidden(id, flame, !burning) }
        }
        wave(sailor, id, fight.waveView)
    }

    private fun bar(sailor: Sailor, id: Int, bar: Bar, value: Int, max: Int) {
        val width = width(value, max)
        show(sailor, bar.bar, width) { sailor.player.setComponentPosition(id, bar.bar, width - BAR_WIDTH, 0) }
        val text = "${bar.title}: ${percent(value, max)}%"
        show(sailor, bar.text, text) { sailor.player.setComponentText(id, bar.text, text) }
    }

    /** The screen turns the colour of water as the wave comes closer (OSRS: transparency 255 down to 51). */
    private fun wave(sailor: Sailor, id: Int, step: Int) = show(sailor, WAVE_LAYER, step) {
        val player = sailor.player
        if (step > 0) OsrsUiInterfaces.script(TRANS_SCRIPT)?.let { player.runClientScript(it, (id shl 16) or WAVE_FADE, 255 - 204 * step / TemporossFight.WAVE_STEPS) }
        player.setComponentHidden(id, WAVE_LAYER, step == 0)
    }

    private fun show(sailor: Sailor, component: Int, value: Any, send: () -> Unit) {
        if (sailor.shown.put(component, value) != value) send()
    }

    fun close(player: Player) = close(player, HUD)

    // ---- the lobby ----

    private val lobbyShown = WeakHashMap<Player, Pair<Int, String>>()

    fun lobby(player: Player, ready: Int, departure: String) {
        val id = OsrsUiInterfaces.of(LOBBY) ?: return
        // This layer lies over the windows, OSRS has it behind them: out of the way while a shop or a bank is open.
        if (player.interfaces.getModal() != -1) return closeLobby(player)
        if (!player.isInterfaceVisible(id)) {
            player.openInterface(id, InterfaceDestination.PVP_OVERLAY)
            lobbyShown.remove(player)
        }
        if (lobbyShown.put(player, ready to departure) == ready to departure) return
        player.setComponentText(id, 3, "Players Ready<br><col=ffffff>${if (ready == 0) "None" else ready}</col>")
        player.setComponentText(id, 4, "Next Departure<br><col=ffffff>$departure</col>")
    }

    fun lobbyOpen(player: Player): Boolean = OsrsUiInterfaces.of(LOBBY)?.let { player.isInterfaceVisible(it) } ?: false

    fun closeLobby(player: Player) = close(player, LOBBY)

    private fun close(player: Player, osrsInterface: Int) {
        OsrsUiInterfaces.of(osrsInterface)?.takeIf { player.isInterfaceVisible(it) }?.let { player.closeInterface(it) }
    }
}
