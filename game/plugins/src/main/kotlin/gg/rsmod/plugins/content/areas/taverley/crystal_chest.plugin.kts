package gg.rsmod.plugins.content.areas.taverley

import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType
import gg.rsmod.plugins.content.items.ContainerLoot

val TOOTH = Items.TOOTH_HALF_OF_A_KEY
val LOOP = Items.LOOP_HALF_OF_A_KEY
val CRYSTAL_KEY = Items.CRYSTAL_KEY
val CRYSTAL_CHEST = Objs.CLOSED_CHEST_172

on_item_on_item(item1 = TOOTH, item2 = LOOP) {
    player.inventory.remove(item = TOOTH)
    player.inventory.remove(item = LOOP)
    player.inventory.add(item = CRYSTAL_KEY)
    player.message("You join the two halves of the key together.")
}

on_item_on_obj(obj = CRYSTAL_CHEST, item = CRYSTAL_KEY) {
    val obj = player.getInteractingGameObj()
    player.faceTile(obj.tile)
    player.lockingQueue(TaskPriority.STRONG) {
        if (!player.inventory.remove(CRYSTAL_KEY, 1).hasSucceeded()) return@lockingQueue
        val closedChest = DynamicObject(obj)
        val openChest =
            DynamicObject(id = 173, type = obj.type, rot = obj.rot, tile = Tile(x = obj.tile.x, z = obj.tile.z))
        world.remove(closedChest)
        world.spawn(openChest)

        player.animate(Anims.REACH_DOWN_OPEN)
        player.message("You unlock the chest with your key.")
        gg.rsmod.plugins.content.diaries.Diaries.event(player, "chest:crystal") // DIARIES-OSRS Falador medium 3
        // CON-XLOG-MATERIALEN 02 (01-12): the loot in the tick the key goes - a logout during wait(2) lost the key without loot.
        val drop = DropTableFactory.createDropInventory(player, CRYSTAL_KEY, DropTableType.CHEST)

        wait(2)

        world.remove(openChest)
        world.spawn(closedChest)
        if (drop != null) player.message("You find some treasure in the chest!")
    }
}

on_obj_option(obj = CRYSTAL_CHEST, option = "open") {
    player.message("This chest is securely locked shut.")
}
DropTableFactory.register(
    { ContainerLoot.crystalChest(player.appearance.gender.isMale()).build(this) },
    CRYSTAL_KEY,
    type = DropTableType.CHEST,
)
