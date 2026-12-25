package gg.rsmod.plugins.content.skills.farming.logic.handler

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.skills.farming.LunarFarming
import gg.rsmod.plugins.content.skills.farming.constants.CompostState
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.logic.PatchState

/**
 * Logic related to composting an empty patch
 */
class CompostHandler(
    private val state: PatchState,
    private val patch: Patch,
    private val player: Player,
) {
    private val farmingTimerDelayer = FarmingTimerDelayer(player)

    /** OSRS Wiki "Disease (Farming)": compost works before and after planting, until the crop is grown (the same rules as Fertile Soil). */
    fun addCompost(compost: CompostState) {
        if (compost == CompostState.None || !player.inventory.contains(compost.itemId)) return
        if (refused()) return
        player.lockingQueue {
            player.animate(Anims.POUR_COMPOST)
            player.playSound(sound)
            farmingTimerDelayer.delayIfNeeded(compostWaitTime)
            wait(compostWaitTime)
            if (refused()) return@lockingQueue
            val slot = player.inventory.getItemIndex(compost.itemId, false)
            if (player.inventory.remove(compost.itemId, beginSlot = slot).hasSucceeded()) {
                player.inventory.add(compost.replacement, beginSlot = slot)
                LunarFarming.fertilise(state, compost)
                player.addXp(Skills.FARMING, compost.xp * gg.rsmod.plugins.content.diaries.DiaryItems.faladorFarmFactor(player, state.patch))
                player.filterableMessage("You treat the ${patch.patchName} with compost.")
            }
        }
    }

    private fun refused(): Boolean {
        val reason = LunarFarming.fertileRefusal(LunarFarming.View.of(state)) ?: return false
        player.message(reason)
        return true
    }

    companion object {
        private const val sound = 2427
        private const val compostWaitTime = 3
    }
}
