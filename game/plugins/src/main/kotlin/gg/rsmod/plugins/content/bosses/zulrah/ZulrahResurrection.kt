package gg.rsmod.plugins.content.bosses.zulrah

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.diaries.DiaryItems
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.poison.Venom

/**
 * DIARIES-OSRS 37, elite Western Provinces Diary: "one free daily resurrection at Zulrah which restores all stats and allows the player to
 * continue the fight from the current point"; the fight pauses until the next click, and a new one needs a login after the daily reset
 * (OSRS Wiki Zulrah). Donor: TSPS-241 bosses/zulrah/Resurrection.Zulrah.js.
 */
object ZulrahResurrection {
    private val USED_ON = AttributeKey<Int>(persistenceKey = "zulrah_resurrected_day")
    private val LOGIN_DAY = AttributeKey<Int>()

    fun loggedIn(player: Player) { player.attr[LOGIN_DAY] = DiaryItems.utcDay() }

    fun available(player: Player): Boolean {
        val today = DiaryItems.utcDay()
        return Diaries.claimed(player, Diaries.Diary.WESTERN) >= 4 && player.attr[LOGIN_DAY] == today && player.attr[USED_ON] != today
    }

    /** Called at 0 lifepoints: true when [player] lives on. */
    fun use(player: Player): Boolean {
        if (!available(player)) return false
        player.attr[USED_ON] = DiaryItems.utcDay()
        // Hits on their way and venom would kill again at once.
        player.clearHits()
        Venom.cure(player, immunityTicks = 0, announce = false)
        Poison.cure(player)
        player.stopMovement()
        player.resetInteractions()
        player.skills.restoreAll()
        player.setCurrentLifepoints(player.getMaximumLifepoints())
        // The line itself has no OSRS source; without it the pause looks like a fault.
        player.message("Your Western Provinces Diary saves you from death. Zulrah waits for your next move.")
        return true
    }
}
