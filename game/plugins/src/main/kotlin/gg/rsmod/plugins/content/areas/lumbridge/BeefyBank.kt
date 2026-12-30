package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.game.model.container.ItemContainer

/** Beefy Bill carries a load to the bank and keeps 1 in 10 (beefy_bill.plugin.kts). */
object BeefyBank {
    enum class Result { DONE, LOAD_CHANGED, BANK_FULL }

    /**
     * Nothing moves unless all of it can (audit 30-12): a full bank used to swallow the whole load, and a pack that held less than Bill had
     * counted was still paid out in full.
     */
    fun send(
        pack: ItemContainer,
        bank: ItemContainer,
        item: Int,
        carried: Int,
        banked: Int,
    ): Result {
        if (carried <= 0 || pack.getItemCount(item) < carried) return Result.LOAD_CHANGED
        if (banked > 0 && bank.add(item = item, amount = banked, assureFullInsertion = true).hasFailed()) return Result.BANK_FULL
        pack.remove(item = item, amount = carried, assureFullRemoval = true)
        return Result.DONE
    }
}
