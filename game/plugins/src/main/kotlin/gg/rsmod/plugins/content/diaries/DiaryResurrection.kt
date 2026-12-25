package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.poison.Venom

/** The free daily resurrection of an elite diary: at 0 lifepoints the player gets all stats back and the fight goes on. */
open class DiaryResurrection(private val diary: Diaries.Diary, key: String, private val line: String) {
    private val usedOn = AttributeKey<Int>(persistenceKey = key)

    open fun available(player: Player): Boolean =
        Diaries.hasClaimed(player, diary, Diaries.Tier.ELITE) && player.attr[usedOn] != DiaryItems.utcDay()

    /** Called at 0 lifepoints: true when [player] lives on. */
    fun use(player: Player): Boolean {
        if (!available(player)) return false
        player.attr[usedOn] = DiaryItems.utcDay()
        // Hits on their way and venom would kill again at once.
        player.clearHits()
        Venom.cure(player, immunityTicks = 0, announce = false)
        Poison.cure(player)
        player.stopMovement()
        player.resetInteractions()
        player.skills.restoreAll()
        player.setCurrentLifepoints(player.getMaximumLifepoints())
        // The line itself has no OSRS source; without it the save looks like a fault.
        player.message(line)
        return true
    }
}
