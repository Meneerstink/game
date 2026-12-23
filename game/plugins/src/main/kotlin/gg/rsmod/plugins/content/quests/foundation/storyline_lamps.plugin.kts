package gg.rsmod.plugins.content.quests.foundation

/* QUEST-LAMP: Rub and Destroy of the quest lamps. */

on_item_option(item = Items.QUEST_LAMP, option = "rub") {
    player.queue { StorylineLamps.rub(this) }
}
on_item_option(item = Items.QUEST_LAMP, option = "destroy") {
    player.queue(TaskPriority.WEAK) {
        destroyItem(Items.QUEST_LAMP, "Are you sure you want to destroy the quest lamp?", "You can claim it again from any Combat Tutor in Lumbridge.")
    }
}
StorylineLamps.Lamp.values().forEach { lamp ->
    on_item_option(item = lamp.itemId, option = "rub") { StorylineLamps.rub(player, lamp) }
    on_item_option(item = lamp.itemId, option = "destroy") {
        player.queue(TaskPriority.WEAK) {
            destroyItem(lamp.itemId, "Are you sure you want to destroy the quest lamp?", "You will not be able to reclaim it.")
        }
    }
}
