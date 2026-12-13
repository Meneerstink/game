package gg.rsmod.plugins.content.areas.mudskipperpoint

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*

suspend fun QueueTask.soberUp(using: Int? = null, offerWater: Boolean = true) {
    val stage = Skippy.stage(player)
    val item = using ?: stage.supply
    val speaker = Skippy.forms[stage.ordinal]
    when (stage) {
        Skippy.Stage.DRUNK -> {
            if (!offerWater || item != Items.BUCKET_OF_WATER || !player.inventory.contains(item)) {
                chatNpc("Leave me alone! You'll need more than talk to sober me up.", npc = speaker)
            } else if (options("Throw the water over Skippy.", "Leave him alone.") == 1 && Skippy.give(player, item)) {
                chatNpc("That's freezing! Bring me some hot nettle tea to warm up.", npc = Skippy.forms[1])
            }
        }
        Skippy.Stage.COLD -> {
            if (item != null && Skippy.give(player, item)) {
                chatNpc("Thanks for the tea. Now my head hurts. Chocolate milk mixed with snape grass should cure it.", npc = Skippy.forms[2])
            } else {
                chatNpc("I'm still cold. Could you bring me some hot nettle tea?", npc = speaker)
            }
        }
        Skippy.Stage.HUNGOVER -> {
            if (item != null && Skippy.give(player, item)) {
                chatNpc("Much better. I was fishing with explosives when a mogre attacked me.", npc = Skippy.forms[3])
                chatNpc("They hide near Mudskipper Point. You'll need level 32 Slayer to fight them.", npc = Skippy.forms[3])
            } else {
                chatNpc("Add chocolate dust to a bucket of milk, then mix in some snape grass.", npc = speaker)
            }
        }
        Skippy.Stage.SOBER -> chatNpc("The mogres are at Mudskipper Point. That's where I was attacked.", npc = speaker)
    }
}

Skippy.forms.forEach { form ->
    on_npc_option(npc = form, option = "Sober-Up") { player.queue { soberUp() } }
    on_npc_option(npc = form, option = "Talk-To") { player.queue { soberUp(offerWater = false) } }
    Skippy.Stage.values().mapNotNull { it.supply }.forEach { item ->
        on_item_on_npc(item = item, npc = form) { player.queue { soberUp(using = item) } }
    }
}

listOf(
    Triple(Items.CHOCOLATE_DUST, Items.BUCKET_OF_MILK, Items.CHOCOLATEY_MILK),
    Triple(Items.SNAPE_GRASS, Items.CHOCOLATEY_MILK, Items.HANGOVER_CURE),
).forEach { (ingredient, bucket, result) ->
    on_item_on_item(item1 = ingredient, item2 = bucket) {
        if (player.inventory.contains(ingredient) && player.inventory.contains(bucket)) {
            player.inventory.remove(ingredient, 1)
            player.inventory.remove(bucket, 1)
            player.inventory.add(result, 1)
        }
    }
}
