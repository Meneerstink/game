package gg.rsmod.plugins.content.skills.farming.logic.handler

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.logic.PatchState

/**
 * Logic related to protecting a patch through payment
 */
class ProtectHandler(
    private val state: PatchState,
    private val patch: Patch,
    private val player: Player,
) {
    /** Every item of the payment, notes accepted (OSRS Wiki: "This payment can be noted"). */
    fun protect(): Boolean {
        if (!hasEnoughToPay()) return false
        state.seed!!.growth.payments.forEach { pay ->
            val unnotedToRemove = player.inventory.getItemCount(pay.id).coerceAtMost(pay.amount)
            player.inventory.remove(pay.id, amount = unnotedToRemove)
            player.inventory.remove(noted(pay.id), amount = pay.amount - unnotedToRemove)
        }
        state.protect()
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "farming_protect:${state.seed!!.name.lowercase()}") // DIARIES-OSRS
        return true
    }

    fun canProtect() =
        state.seed != null &&
            !state.isPlantFullyGrown &&
            !state.isDead &&
            !state.isDiseased &&
            !state.isProtectedThroughPayment &&
            state.seed!!.growth.protectionPayment != null

    fun hasEnoughToPay(): Boolean =
        canProtect() &&
            state.seed!!.growth.payments.all { pay ->
                player.inventory.getItemCount(noted(pay.id)) + player.inventory.getItemCount(pay.id) >= pay.amount
            }

    private fun noted(unnoted: Int) = player.world.definitions.get(ItemDef::class.java, unnoted).noteLinkId
}
