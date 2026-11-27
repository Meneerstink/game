package gg.rsmod.plugins.content.inter.slayer

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.slayer.*

/** Server-only access to the complete catalogue while the baked 667 panels have only five Unlock boxes. */
object SlayerRewardsMenu {
    fun open(player: Player, initialTab: Int = -1) {
        player.closeInterface(gg.rsmod.game.tools.importer.SlayerRewardsInterfaceImportTool.INTERFACE_ID)
        player.queue {
            var tab = initialTab
            var page = 0
            while (true) {
                if (tab == -1) {
                    val selected = options("Unlock", "Extend", "Buy", "Tasks", "Cancel", title = "Slayer Rewards (${player.getSlayerPointsCount()} points)")
                    if (selected !in 1..4) return@queue
                    tab = selected - 1
                    page = 0
                }
                if (tab == 2) { SlayerRewardsUi.open(player, SlayerRewardsUi.TAB_BUY); return@queue }
                if (tab == 3) {
                    when (options("View current task and blocks", "Store current task", "Unstore / swap task", "Manage blocked tasks", "Back", title = "Tasks")) {
                        1 -> { SlayerRewardsBridge.openAssignment?.invoke(player); return@queue }
                        2 -> player.message(if (SlayerStorage.store(player)) "Your task has been stored." else "You need Task Storage, an active task and an empty storage slot.")
                        3 -> player.message(if (SlayerStorage.retrieve(player)) "Your stored task has been retrieved or swapped." else "You do not have a stored task.")
                        4 -> manageBlocks(this)
                        else -> tab = -1
                    }
                    continue
                }
                val entries = if (tab == 0) SlayerRewards.unlocks.map { r ->
                    "${r.name} (${if (SlayerRewards.enabled(player, r)) "Unlocked" else "${r.cost} points"})"
                } else SlayerRewards.extensions.map { r ->
                    "${r.name} (${if (SlayerRewards.extended(player, r)) "Extended" else "${r.cost} points"})"
                }
                val count = if (tab == 1) entries.size + 1 else entries.size
                val pageCount = (count + 2) / 3
                page = page.coerceIn(0, pageCount - 1)
                val all = if (tab == 1) entries + "Extend remaining tasks (${SlayerRewards.remainingCost(player)} points)" else entries
                val visible = all.drop(page * 3).take(3)
                val selected = options(*(visible + listOf("Next page", "Back")).toTypedArray(), title = "${if (tab == 0) "Unlock" else "Extend"} ${page + 1}/$pageCount")
                if (selected == visible.size + 1) { page = (page + 1) % pageCount; continue }
                if (selected !in 1..visible.size) { tab = -1; continue }
                val index = page * 3 + selected - 1
                if (tab == 1 && index == entries.size) {
                    if (options("Confirm", "Cancel", title = "Pay ${SlayerRewards.remainingCost(player)} points?") == 1 && !SlayerRewards.extendAll(player)) player.message("You do not have enough Slayer points.")
                    continue
                }
                val active = if (tab == 0) SlayerRewards.enabled(player, SlayerRewards.unlocks[index]) else SlayerRewards.extended(player, SlayerRewards.extensions[index])
                val price = if (tab == 0) SlayerRewards.unlocks[index].cost else SlayerRewards.extensions[index].cost
                if (options(if (active) "Disable" else "Unlock", "Cancel", title = if (active) "No points are refunded." else "Pay $price points?") != 1) continue
                val changed = if (tab == 0) {
                    val reward = SlayerRewards.unlocks[index]
                    if (active) SlayerRewards.disable(player, reward) else SlayerRewards.unlock(player, reward)
                } else {
                    val reward = SlayerRewards.extensions[index]
                    if (active) SlayerRewards.disableExtension(player, reward) else SlayerRewards.extend(player, reward)
                }
                if (!changed) player.message("This reward is already active, permanent, or you do not meet its requirements.")
            }
        }
    }

    private suspend fun manageBlocks(q: gg.rsmod.game.model.queue.QueueTask) = with(q) {
        var page = 0
        while (true) {
            val blocked = SlayerBlocks.tasks(player, SlayerBlocks.master(player))
            if (blocked.isEmpty()) { player.message("This master has no blocked tasks."); return@with }
            val pageCount = (blocked.size + 2) / 3
            page = page.coerceIn(0, pageCount - 1)
            val visible = blocked.drop(page * 3).take(3)
            val selected = options(*(visible + listOf("Next page", "Back")).toTypedArray(), title = "Blocked tasks ${page + 1}/$pageCount")
            if (selected == visible.size + 1) { page = (page + 1) % pageCount; continue }
            if (selected !in 1..visible.size) return@with
            val task = visible[selected - 1]
            if (options("Unblock", "Cancel", title = task) == 1) SlayerBlocks.tasks(player, SlayerBlocks.master(player)).remove(task)
        }
    }
}
