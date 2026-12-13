package gg.rsmod.plugins.content.activity.toa.ui

import gg.rsmod.plugins.content.activity.toa.ToaRewards
import gg.rsmod.plugins.content.activity.toa.ToaSupplies
import gg.rsmod.plugins.content.activity.toa.ToaUi
import gg.rsmod.plugins.content.activity.toa.core.ToaLootItems

// N462: the ported OSRS ToA windows on the raid's UI seams (ToaUi). Each one only when its window is imported (data/cfg/toa/interfaces.tsv);
// otherwise the raid keeps its chatbox fallback (ToaUi defaults).

if (ToaInterfaces.of(ToaInterfaces.HUD) != null) {
    val previous = ToaUi.draw
    ToaUi.draw = { player, state ->
        if (state == null) {
            ToaHudUi.close(player)
        } else {
            ToaHudUi.open(player)
            ToaHudUi.drawRaid(player, state.raidLevel, state.elapsedCycles, currentPath = state.currentPath, pathLevels = state.pathLevels.toIntArray())
            ToaHudUi.drawParty(player, state.party.map { slot -> slot?.let { ToaHudUi.Slot(it.name, it.status) } }, state.self)
        }
        previous(player, state)
    }
    val previousTick = ToaUi.everyTick
    ToaUi.everyTick = { player -> ToaHudUi.syncOrbs(player) or previousTick(player) }
}

if (ToaInterfaces.of(ToaInterfaces.REWARDS) != null) {
    ToaUi.showRewards = { player ->
        val token = ToaRewards.stored(player)?.raidToken
        fun items() = ToaRewards.stored(player)?.items?.map { it.id to it.amount } ?: emptyList()
        val onItem = { slot: Int, option: Int ->
            val clicked = ToaRewards.stored(player)?.items?.getOrNull(slot)
            fun take(amount: Int) {
                if (clicked != null) ToaRewards.takeItem(player, slot, clicked.id, amount, token)
                ToaRewardsUi.refresh(player, items())
            }
            when (option) {
                1 -> take(1)
                2 -> take(5)
                3 -> take(Int.MAX_VALUE)
                // ROOT_CAUSES 92: an amount asked with a window open needs a WEAK task.
                4 -> player.queue(gg.rsmod.game.model.queue.TaskPriority.WEAK) { val n = inputInt("Enter amount:"); if (n > 0) take(n) }
                5 -> clicked?.let { player.world.sendExamine(player, it.id, gg.rsmod.game.model.ExamineEntityType.ITEM) }
            }
            Unit
        }
        val rewards = items()
        gg.rsmod.plugins.content.mechanics.hud.LootTracker.raid(
            player, "Tombs of Amascut", "toa:$token",
            rewards.map { (id, amount) -> gg.rsmod.game.model.item.Item(id, amount) },
            announceValue = rewards.none { (id, _) -> ToaLootItems.uniqueOsrsId(id) != null },
        )
        ToaRewardsUi.open(player, rewards, onItem) { action ->
            when (action) {
                ToaRewardsUi.Action.TAKE -> ToaRewards.take(player, expectedToken = token)
                ToaRewardsUi.Action.BANK -> ToaRewards.take(player, toBank = true, expectedToken = token)
                ToaRewardsUi.Action.DISCARD ->
                    player.queue {
                        if (ToaUi.confirmRewards(this) && ToaRewards.stored(player)?.raidToken == token) ToaRewards.discard(player)
                        ToaRewardsUi.refresh(player, items())
                    }
            }
            ToaRewardsUi.refresh(player, items())
        }
    }
}

if (ToaInterfaces.of(ToaInterfaces.SUPPLIES) != null) {
    ToaUi.showSupplies = { player, raid ->
        val choices = ToaSupplies.Choice.values()
        val stage = raid.checkpoints.stage
        val offers = raid.supplies.offers(player)
        // One stack per item type (ultrareview #4: one entry per unit filled the 9 slots with Nectar x1 and hid dressings/scarabs/ambrosia).
        ToaSuppliesUi.open(player, choices.map { choice ->
            offers[choice].orEmpty().groupBy { it.id }.map { (id, units) -> id to units.sumOf { it.amount } }
        }) { index ->
            if (raid.checkpoints.stage == stage) raid.supplies.claim(player, choices[index])
        }
    }
}

if (ToaInterfaces.of(ToaInterfaces.BAG) != null) {
    ToaUi.showBag = { player, raid, inventorySlot ->
        val bagItem = player.inventory[inventorySlot]
        fun contents() = player.inventory[inventorySlot]?.let { raid.supplies.bag(player, it) }?.contents()?.map { id -> id?.let { it to 1 } }
            ?: emptyList()
        if (bagItem != null) {
            ToaBagUi.open(player, contents()) { slot, action ->
                if (player.inventory[inventorySlot] === bagItem) {
                    when (action) {
                        ToaBagUi.Action.WITHDRAW_1 -> raid.supplies.withdraw(player, inventorySlot, supplySlot = slot)
                        // Up to five of the clicked supply: each withdrawal takes the next slot holding that item (the clicked slot is empty
                        // after the first one - ultrareview #4).
                        ToaBagUi.Action.WITHDRAW_5 -> {
                            val id = raid.supplies.bag(player, bagItem)?.contents()?.getOrNull(slot)
                            if (id != null) repeat(5) {
                                val item = player.inventory[inventorySlot] ?: return@repeat
                                val next = raid.supplies.bag(player, item)?.contents()?.indexOfFirst { it == id }?.takeIf { it >= 0 } ?: return@repeat
                                raid.supplies.withdraw(player, inventorySlot, supplySlot = next)
                            }
                        }
                        ToaBagUi.Action.WITHDRAW_ALL -> raid.supplies.withdraw(player, inventorySlot, all = true)
                        ToaBagUi.Action.DROP -> raid.supplies.drop(player, inventorySlot, slot)
                        ToaBagUi.Action.EXAMINE -> {
                            raid.supplies.bag(player, bagItem)?.contents()?.getOrNull(slot)?.let { id ->
                                player.world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, id)?.examine?.let { player.message(it) }
                            }
                        }
                    }
                    ToaBagUi.refresh(player, contents())
                }
            }
        }
    }
}
