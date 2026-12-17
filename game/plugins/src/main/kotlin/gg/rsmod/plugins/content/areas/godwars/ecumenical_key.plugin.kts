package gg.rsmod.plugins.content.areas.godwars

/**
 * AANVUL-GWD-NEX-MA-1512/10: Ecumenical key holding limit and the shards' Combine option. Rules and sources: [EcumenicalKey].
 */

// Zenyte EcumenicalKeyFloorItemPlugin: no more than 3 / 4 / 5 keys may be owned; the key stays on the floor otherwise.
set_ground_item_condition(EcumenicalKey.KEY) { EcumenicalKey.mayTake(player) }

// Zenyte EcunemincalKeyShardItemAction: Combine 50 shards into one key, after a yes/no question.
on_item_option(item = EcumenicalKey.SHARD, option = "Combine") {
    val shards = player.inventory.getItemCount(EcumenicalKey.SHARD)
    player.queue {
        if (shards < EcumenicalKey.SHARDS_PER_KEY) {
            messageBox(EcumenicalKey.msgTooFewShards())
            return@queue
        }
        val answer = options("Yes.", "No.", title = "Would you like to combine ${EcumenicalKey.SHARDS_PER_KEY} Ecumenical key shards to create a key?")
        if (answer != 1) return@queue
        if (player.inventory.getItemCount(EcumenicalKey.SHARD) < EcumenicalKey.SHARDS_PER_KEY) return@queue
        if (!player.inventory.hasSpace) {
            player.message(EcumenicalKey.MSG_FREE_SLOT)
            return@queue
        }
        if (!player.inventory.remove(EcumenicalKey.SHARD, EcumenicalKey.SHARDS_PER_KEY, assureFullRemoval = true).hasSucceeded()) return@queue
        player.inventory.add(EcumenicalKey.KEY, 1)
        doubleItemMessageBox("You combine ${EcumenicalKey.SHARDS_PER_KEY} shards to create a key.", EcumenicalKey.SHARD, EcumenicalKey.KEY)
    }
}
