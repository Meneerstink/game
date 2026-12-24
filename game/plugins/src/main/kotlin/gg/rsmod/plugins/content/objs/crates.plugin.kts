package gg.rsmod.plugins.content.objs

val crateIds = listOf(
    67646, 68280, 68281, 69214, 71720, 71722, 72791, 72792, 68282, 68568, 69215, 71721, // Great Kourend (OSRS map import)
    Objs.CRATE_21806,                   // Lumbridge
    Objs.CRATE_2974, Objs.CRATE_3035,   // Draynor
    Objs.CRATE_31137, Objs.CRATES_31138 // Legends Guild Basement
)

crateIds.forEach {
    on_obj_option(it, "Search") {
        player.lockingQueue(lockState = LockState.FULL) {
            wait(1)
            player.filterableMessage("You search the crate but find nothing.")
            wait(1)
        }
    }
}
