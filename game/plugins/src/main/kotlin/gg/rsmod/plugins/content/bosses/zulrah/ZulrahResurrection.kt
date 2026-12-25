package gg.rsmod.plugins.content.bosses.zulrah

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.diaries.DiaryItems
import gg.rsmod.plugins.content.diaries.DiaryResurrection

/**
 * DIARIES-OSRS 37, elite Western Provinces Diary: "one free daily resurrection at Zulrah which restores all stats and allows the player to
 * continue the fight from the current point"; the fight pauses until the next click, and a new one needs a login after the daily reset
 * (OSRS Wiki Zulrah). Donor: TSPS-241 bosses/zulrah/Resurrection.Zulrah.js.
 */
object ZulrahResurrection : DiaryResurrection(
    Diaries.Diary.WESTERN,
    "zulrah_resurrected_day",
    "Your Western Provinces Diary saves you from death. Zulrah waits for your next move.",
) {
    private val LOGIN_DAY = AttributeKey<Int>()

    fun loggedIn(player: Player) { player.attr[LOGIN_DAY] = DiaryItems.utcDay() }

    override fun available(player: Player): Boolean = player.attr[LOGIN_DAY] == DiaryItems.utcDay() && super.available(player)
}
