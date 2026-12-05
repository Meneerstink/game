package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ChatMessageType
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.hud.ClientHudConfig
import java.util.concurrent.ConcurrentHashMap

/**
 * RUNELITE-PLUGINS-12/11: CoX Timers (plugin hub "CoX Additions", dey0/pluginhub-plugins de0.coxtimers.CoxTimersPlugin, BSD-2). The
 * donor works out in the client when a room's obstacle (crystal/barrier) goes, when the Olm's hole spawns and despawns and when a
 * floor's 'level complete' message arrives, and adds splits as friends-chat notifications. Our server knows those moments itself, so
 * the same messages are written here for every raider who has the plugin on (setting coxtimers.*):
 * - "Combat room `Tekton` complete! Duration: m:ss Total: m:ss" / "Puzzle `Crabs` complete! ..." when an encounter is done;
 * - Middle/Lower 'level complete! Duration: <floor> Total: <raid>' (Upper unchanged: there floor = total);
 * - "Olm phase N duration: m:ss Total: m:ss" when a phase ends, "Olm head duration: m:ss" when the Olm dies (showOlmPhaseTimers);
 * - "Congratulations - your raid is complete! ... Olm duration: m:ss".
 * Clock = ticks since the raid began (donor: varbit 6386 = the raid timer). preciseTimers: TICK_PRECISION gives m:ss.s
 * (MiscUtil.to_mmss_precise); RESPECT_INGAME_SETTING follows the default (we have no in-game precise-timer setting) = m:ss.
 */
object CoxTimers {

    const val PLUGIN = "coxtimers"

    private class Splits(val raidId: Long, var split: Int, var floor: Int, var olmPhase: Int = -1)

    private val splits = ConcurrentHashMap<String, Splits>()

    fun on(player: Player): Boolean = ClientHudConfig.bool(player, "$PLUGIN.enabled")

    fun clock(raid: CoxRaid): Int = if (raid.startCycle < 0) 0 else raid.world.currentCycle - raid.startCycle

    private fun state(player: Player, raid: CoxRaid): Splits {
        val key = player.username.lowercase()
        val s = splits[key]
        if (s != null && s.raidId == raid.id) return s
        return Splits(raid.id, 0, 0).also { splits[key] = it }
    }

    /** MiscUtil.to_mmss / to_mmss_precise. */
    fun mmss(ticks: Int, precise: Boolean): String {
        val t = ticks.coerceAtLeast(0)
        if (!precise) {
            val seconds = t * 6 / 10
            return "%d:%02d".format(seconds / 60, seconds % 60)
        }
        val tenths = t * 6
        return "%d:%02d.%d".format(tenths / 600, tenths / 10 % 60, tenths % 10)
    }

    private fun time(player: Player, ticks: Int) = mmss(ticks, ClientHudConfig.get(player, "$PLUGIN.preciseTimers") == "TICK_PRECISION")

    private fun raiders(raid: CoxRaid) = raid.world.players.entries.filterNotNull().filter { raid.map.area.contains(it.tile) && on(it) }

    private fun notify(player: Player, text: String) = player.message(text, ChatMessageType.FRIENDS_CHAT_NOTIFICATION)

    /** The text after "Duration: " of a split: "<col=ff0000>x</col> Total: <col=ff0000>y</col>". */
    private fun durTotal(player: Player, since: Int, now: Int) =
        "<col=ff0000>${time(player, now - since)}</col> Total: <col=ff0000>${time(player, now)}</col>"

    /** An encounter is done (CoxRoom.completed turned true). */
    fun roomDone(raid: CoxRaid, name: String, combat: Boolean) {
        val now = clock(raid)
        raiders(raid).forEach { p ->
            val s = state(p, raid)
            notify(p, "${if (combat) "Combat room `" else "Puzzle `"}$name` complete! Duration: ${durTotal(p, s.split, now)}")
            s.split = now
        }
    }

    /** The 'level complete' line for [player] (the vanilla line when the plugin is off or for Upper). */
    fun levelComplete(player: Player, raid: CoxRaid, level: String): String {
        val now = clock(raid)
        val vanilla = "<col=ff289d>$level level complete! Duration: </col><col=ff0000>${CoxRaids.duration(raid)}</col>"
        if (!on(player)) return vanilla
        val s = state(player, raid)
        val line = if (level == "Upper") vanilla
        else "<col=ff289d>$level level complete! Duration: </col><col=ff0000>${time(player, now - s.floor)}</col> Total: <col=ff0000>${time(player, now)}</col>"
        s.split = now
        s.floor = now
        return line
    }

    /** The donor's suffix on "Congratulations - your raid is complete!": the Olm's floor time. */
    fun raidCompleteSuffix(player: Player, raid: CoxRaid): String =
        if (on(player)) " Olm duration: <col=ff0000>${time(player, clock(raid) - state(player, raid).floor)}</col>" else ""

    private fun olmOn(p: Player) = ClientHudConfig.bool(p, "$PLUGIN.showOlmPhaseTimers")

    /** The Olm rose (its first rise, and each new phase). */
    fun olmPhaseStart(raid: CoxRaid) {
        val now = clock(raid)
        raiders(raid).forEach { p ->
            val s = state(p, raid)
            if (s.olmPhase < 0) {
                s.split = now
                s.olmPhase = s.olmPhase.inv()
            }
        }
    }

    /** A phase ended: the head sank (switch sides) or the final stand began (last phase over: claws down). */
    fun olmPhaseEnd(raid: CoxRaid, finalStand: Boolean) {
        val now = clock(raid)
        raiders(raid).filter(::olmOn).forEach { p ->
            val s = state(p, raid)
            if (s.olmPhase == 99) return@forEach
            val phase = (if (s.olmPhase < 0) s.olmPhase.inv() else s.olmPhase) + 1
            notify(p, "Olm phase $phase duration: ${durTotal(p, s.split, now)}")
            s.split = now
            s.olmPhase = if (finalStand) 99 else phase.inv()
        }
    }

    /** The Olm died: the head's time since the final stand. */
    fun olmDead(raid: CoxRaid) {
        val now = clock(raid)
        raiders(raid).filter(::olmOn).forEach { p ->
            val s = state(p, raid)
            if (s.olmPhase != 99) return@forEach
            notify(p, "Olm head duration: <col=ff0000>${time(p, now - s.split)}</col>")
            s.split = now
            s.olmPhase = 99.inv()
        }
    }

    /** Partial room times: the Ice Demon breaks out / the Muttadile tree is cut. */
    fun partial(raid: CoxRaid, what: String, settingKey: String) {
        val now = clock(raid)
        raiders(raid).filter { ClientHudConfig.bool(it, "$PLUGIN.$settingKey") }.forEach { p ->
            val s = state(p, raid)
            notify(p, "$what duration: ${durTotal(p, s.split, now)}")
        }
    }

    internal fun clearForTests() = splits.clear()
}
