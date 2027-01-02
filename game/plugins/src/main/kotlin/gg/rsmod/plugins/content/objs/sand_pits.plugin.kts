package gg.rsmod.plugins.content.objs

/**
 * OSRS Wiki "Sandpit": "Buckets of sand can be obtained simply by using an empty bucket on a sand pit, which will cause the player to start
 * automatically filling all buckets in the inventory." 2-1-2027: none of the five pits did anything. Animation and sound: RuneLite gameval
 * HUMAN_FILLBUCKET_SANDPIT 895 and SAND_BUCKET 2584.
 */
val SAND_PITS = intArrayOf(1344, 2645, 4373, 10814, 22726) // Zanaris, Entrana, Rellekka, Yanille, Dorgesh-Kaan

SAND_PITS.forEach { pit ->
    on_item_on_obj(obj = pit, item = Items.BUCKET) {
        player.queue {
            repeat(player.inventory.getItemCount(Items.BUCKET)) {
                if (!player.inventory.remove(Items.BUCKET, assureFullRemoval = true).hasSucceeded()) return@queue
                player.animate(Anims.HUMANOID_895)
                player.playSound(Sfx.SAND_BUCKET)
                player.inventory.add(Items.BUCKET_OF_SAND)
                player.filterableMessage("You fill the bucket with sand.")
                wait(2)
            }
        }
    }
}
