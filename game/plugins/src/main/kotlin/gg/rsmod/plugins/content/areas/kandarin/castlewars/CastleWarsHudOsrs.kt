package gg.rsmod.plugins.content.areas.kandarin.castlewars

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.setComponentPosition
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces

/**
 * INTERFACES-OSRS-GROOTTE/12-13 (08-12): the OSRS Castle Wars status overlays castlewars_status_overlay_saradomin 58 /
 * _zamorak 59 (side box 106x172 with the own castle, flags + score row on top, timer bottom right), ported by
 * OsrsInterfacePortTool 'osrsui' (data/cfg/osrsui/interfaces.tsv). OSRS fills the texts with [clientscript,castlewars_overlay_saradomin]
 * 887 / _zamorak 888 from the castlewars vars; the 667 client cannot run those, so the server writes the same texts here
 * (Joshua-F/osrs-dumps script 887/888, letter for letter). The castle doors here cannot break and there are no tunnel
 * states: those lines show OSRS's untouched values (Health 100%, Locked, Collapsed). The catapult line follows [CastleWarsCatapult].
 *
 * [clientscript,castlewars_hud_init] 884 runs interface_dodger_init on the side box and the top row with 65256 (bit 10 = below the
 * mouse-over text row): on desktop both move 23 px down (same as ToA's HUD, ToaHudUi.DODGER_MOUSEOVER_OFFSET); the timer (bits 12/13)
 * stays.
 */
object CastleWarsHudOsrs {
    /** Component ids of the texts the 887/888 call fills (onLoad args of 58:20 / 59:19). */
    class Ids(
        val mainDoor: Int, val sideDoor: Int, val tunnel1: Int, val tunnel2: Int, val catapult: Int, val barricades: Int,
        val saradominFlag: Int, val zamorakFlag: Int, val saradominScore: Int, val zamorakScore: Int, val timer: Int,
    ) {
        val all get() = listOf(mainDoor, sideDoor, tunnel1, tunnel2, catapult, barricades, saradominFlag, zamorakFlag, saradominScore, zamorakScore, timer)
    }

    val SARADOMIN = Ids(5, 7, 9, 11, 13, 15, 23, 25, 28, 27, 18)
    val ZAMORAK = Ids(5, 7, 9, 11, 13, 15, 22, 24, 27, 26, 28)

    /** dodger_side / dodger_top (884 args 1 and 2, same ids in 58 and 59). */
    const val DODGER_SIDE = 2
    const val DODGER_TOP = 16
    const val MOUSEOVER_OFFSET = 23

    fun osrsGroup(team: CastleWarsTeam) = if (team == CastleWarsTeam.SARADOMIN) 58 else 59

    fun ids(team: CastleWarsTeam) = if (team == CastleWarsTeam.SARADOMIN) SARADOMIN else ZAMORAK

    /** The ported overlay for [team], or null when the cache has no port (then the 667 overlay 58/59 stays). */
    fun interfaceFor(team: CastleWarsTeam): Int? = OsrsUiInterfaces.of(osrsGroup(team))

    /** [proc] 887/888 flag line. */
    fun flag(status: FlagStatus) = when (status) {
        FlagStatus.SAFE -> "Safe"
        FlagStatus.TAKEN -> "<col=ff0000>Taken</col>"
        FlagStatus.DROPPED -> "<col=ffff00>Dropped</col>"
    }

    /** Every text of the overlay of [team] (component -> text), as 887/888 writes them. */
    fun texts(
        team: CastleWarsTeam,
        doorHealth: Int,
        barricades: Int,
        saradominFlag: FlagStatus,
        zamorakFlag: FlagStatus,
        saradominScore: Int,
        zamorakScore: Int,
        minutes: Int,
        catapultDestroyed: Boolean = false,
    ): Map<Int, String> {
        val c = ids(team)
        return linkedMapOf(
            c.mainDoor to if (doorHealth > 0) "Health $doorHealth%" else "<col=ff0000>Health $doorHealth%</col>",
            c.sideDoor to "Locked",
            c.tunnel1 to "Collapsed",
            c.tunnel2 to "Collapsed",
            c.catapult to if (catapultDestroyed) "<col=ff0000>Destroyed</col>" else "Operational",
            c.barricades to "$barricades/10 Barricades",
            c.saradominFlag to flag(saradominFlag),
            c.zamorakFlag to flag(zamorakFlag),
            c.saradominScore to "$saradominScore = Saradomin",
            c.zamorakScore to "Zamorak = $zamorakScore",
            c.timer to "$minutes Min",
        )
    }

    /** Opens the ported overlay (caller checked [interfaceFor]) and moves the side box / top row below the mouse-over text. */
    fun placeDodgers(player: Player, iface: Int) {
        player.setComponentPosition(iface, DODGER_SIDE, 0, MOUSEOVER_OFFSET)
        player.setComponentPosition(iface, DODGER_TOP, 0, MOUSEOVER_OFFSET)
    }

    fun draw(player: Player, team: CastleWarsTeam, iface: Int) {
        texts(
            team,
            doorHealth = CastleWarsHandler.DOOR_FULL_HEALTH,
            barricades = CastleWarsRound.barricadeCount[team]!!,
            saradominFlag = CastleWarsRound.flagStatus[CastleWarsTeam.SARADOMIN]!!,
            zamorakFlag = CastleWarsRound.flagStatus[CastleWarsTeam.ZAMORAK]!!,
            saradominScore = CastleWarsRound.score[CastleWarsTeam.SARADOMIN]!!,
            zamorakScore = CastleWarsRound.score[CastleWarsTeam.ZAMORAK]!!,
            minutes = CastleWarsRound.minutesLeft.coerceAtLeast(0),
            catapultDestroyed = CastleWarsCatapult.isDestroyed(team),
        ).forEach { (component, text) -> player.setComponentText(iface, component, text) }
    }
}
