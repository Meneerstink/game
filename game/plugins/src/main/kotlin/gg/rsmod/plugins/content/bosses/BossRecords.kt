package gg.rsmod.plugins.content.bosses

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message

/** A player's fastest kill per boss, with OSRS's two "Fight duration" lines (wording: TSPS-241 `Shrine.Zulrah.js`, recorded in OSRS). */
object BossRecords {
    private val keys = HashMap<String, AttributeKey<Int>>()

    private fun key(boss: String) = keys.getOrPut(boss) { AttributeKey(persistenceKey = "boss_best_$boss") }

    fun best(player: Player, boss: String): Int? = player.attr[key(boss)]

    fun finish(player: Player, boss: String, ticks: Int) {
        val best = best(player, boss)
        if (best == null || ticks < best) player.attr[key(boss)] = ticks
        player.message(line(ticks, best))
    }

    internal fun line(ticks: Int, best: Int?): String =
        if (best == null || ticks < best) "Fight duration: <col=ff0000>${format(ticks)}</col> (new personal best)"
        else "Fight duration: <col=ff0000>${format(ticks)}</col>. Personal best: ${format(best)}"

    /** m:ss.cc, one tick being 0.6 seconds. */
    fun format(ticks: Int): String {
        val hundredths = ticks * 60
        return "%d:%02d.%02d".format(hundredths / 6000, hundredths / 100 % 60, hundredths % 100)
    }
}
