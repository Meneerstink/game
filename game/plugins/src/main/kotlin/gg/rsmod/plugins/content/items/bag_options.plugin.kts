package gg.rsmod.plugins.content.items

import gg.rsmod.plugins.content.areas.burthorpe.WarriorsGuildAnimator
import gg.rsmod.plugins.content.quests.foundation.bracket.ShieldOfArrav
import gg.rsmod.plugins.content.skills.hunter.HunterRelease
import gg.rsmod.plugins.content.skills.recipes.GnomeCooking
import gg.rsmod.plugins.content.skills.recipes.WikiRecipes

/*
 * SNELPLAN 31-12 (list 267 "reageert"): options of items a player can own that answered "Nothing interesting happens".
 *  - Fishbowl: lines OSRS Wiki "Transcript:Fishbowl (pet)", animations and feeding 2009scape FishbowlPlugin.
 *  - Ground ashes Dust-hands: 2009scape DustHandListener.
 *  - Bailing bucket Bail-with: 2009scape FishingTrawlerInteractionHandler (above water; the Trawler itself is not in this game).
 *  - Half certificate, Journal: OSRS Wiki "Transcript:Shield of Arrav", "Transcript:Journal (Filliman Tarlock)".
 *  - Cowbells Play and Snothead's bone Bury: RuneScape Wiki 2011. Tea flask: [TeaFlask]. Ferret Release: [HunterRelease].
 *  - Half baked gnome dishes Prepare: OSRS Wiki "The raw ingredients can be added by selecting prepare and choosing a batta type".
 */

// ---------------------------------------------------------------------------------------------------------------------- fishbowl
val FISHBOWLS = intArrayOf(Items.FISHBOWL_6670, Items.FISHBOWL_6671, Items.FISHBOWL_6672)

fun feedFish(player: Player) {
    val food = player.inventory.getItemIndex(Items.FISH_FOOD, skipAttrItems = false)
    when {
        food != -1 && player.inventory.remove(Items.FISH_FOOD, 1, beginSlot = food).hasSucceeded() -> {
            player.inventory.add(Items.EMPTY_BOX, 1, beginSlot = food)
            player.animate(2781)
            player.message("You feed your fish.")
        }
        player.inventory.contains(Items.POISONED_FISH_FOOD) -> player.message("You can't poison your own pet!")
        else -> player.message("You don't have any fish food.")
    }
}
FISHBOWLS.forEach { bowl ->
    on_item_option(item = bowl, option = "Talk-at") {
        player.queue {
            player.animate(2782)
            chatPlayer("Good fish. Just keep swimming...swimming...swimming...")
            messageBox("The fish swims. It is clearly an obedient fish.")
        }
    }
    on_item_option(item = bowl, option = "Play-with") {
        player.queue {
            player.animate(2780)
            chatPlayer("Jump! Come on fishy, jump!")
            messageBox("The fish bumps into the side of the fishbowl. Then it swims some more.")
            chatPlayer("Good fish...")
        }
    }
    on_item_option(item = bowl, option = "Feed") { feedFish(player) }
    on_item_on_item(item1 = Items.FISH_FOOD, item2 = bowl) { feedFish(player) }
}

// ------------------------------------------------------------------------------------------------------------------- short answers
on_item_option(item = Items.BAILING_BUCKET, option = "Bail-with") { player.message("You can't scoop water out up here.") }
on_item_option(item = Items.COWBELLS, option = "Play") { player.message("You must be wearing the penguin suit to play these.") }
on_item_option(item = Items.SNOTHEADS_BONE, option = "Bury") { player.message("You should go to Yu'biusk before you bury this bone.") }
on_item_option(item = Items.JOURNAL, option = "Read") {
    player.queue {
        itemMessageBox(
            "Most of the writing is pretty uninteresting, but something inside refers to a nature spirit. The requirements for which are \"something " +
                "from nature\", \"something with faith\", and \"something of the spirit-to-become freely given\". It's all pretty vague.",
            Items.JOURNAL,
        )
    }
}

on_item_option(item = Items.GROUND_ASHES, option = "Dust-hands") {
    if (WarriorsGuildAnimator.SHOT_LANES.none { player.tile.isWithinRadius(it, 1) }) {
        player.message("You may only dust your hands while in the shotput throwing areas.")
        return@on_item_option
    }
    val slot = player.getInteractingItemSlot()
    if (player.inventory[slot]?.id != Items.GROUND_ASHES || !player.inventory.remove(Items.GROUND_ASHES, 1, beginSlot = slot).hasSucceeded()) return@on_item_option
    player.message("You dust your hands with the finely ground ash.")
    player.attr[WarriorsGuildAnimator.HAND_DUST] = true
}

on_item_option(item = Items.FERRET, option = "Release") {
    val slot = player.getInteractingItemSlot()
    player.inventory[slot]?.let { HunterRelease.release(player, slot, it, it.amount) }
}

// --------------------------------------------------------------------------------------------------------------- Shield of Arrav
listOf(Items.HALF_CERTIFICATE, Items.HALF_CERTIFICATE_11174).forEach { half ->
    on_item_option(item = half, option = "Read") {
        player.queue {
            if (player.inventory.contains(Items.HALF_CERTIFICATE) && player.inventory.contains(Items.HALF_CERTIFICATE_11174)) {
                if (options("Yes.", "No.", title = "Combine the two half-certificates?") == 1 && ShieldOfArrav.combineCertificate(player)) {
                    itemMessageBox("You combine the two halves to make a complete certificate.", Items.CERTIFICATE)
                }
            } else {
                itemMessageBox("It's half of a certificate for claiming a reward from King Roald.", half)
            }
        }
    }
}

// --------------------------------------------------------------------------------------------------------------------- tea flask
on_item_option(item = Items.TEA_FLASK, option = "Drink") { TeaFlask.drink(player, player.getInteractingItemSlot()) }
on_item_option(item = Items.TEA_FLASK, option = "Look-in") {
    val flask = player.inventory[player.getInteractingItemSlot()]?.takeIf { it.id == Items.TEA_FLASK } ?: return@on_item_option
    player.queue { itemMessageBox(TeaFlask.lookIn(flask), Items.TEA_FLASK) }
}

/** The clicked flask and the clicked cup, whichever way round they were used on each other. */
fun flaskAndCup(player: Player, cup: Int): Pair<Int, Int>? {
    val clicked = listOf(player.getInteractingItemSlot(), player.getInteractingOtherItemSlot())
    val flask = clicked.firstOrNull { player.inventory[it]?.id == Items.TEA_FLASK } ?: return null
    return clicked.firstOrNull { player.inventory[it]?.id == cup }?.let { flask to it }
}
TeaFlask.PLAIN_TEA.forEach { cup ->
    on_item_on_item(item1 = Items.TEA_FLASK, item2 = cup) { flaskAndCup(player, cup)?.let { (flask, at) -> TeaFlask.add(player, flask, at) } }
}
on_item_on_item(item1 = Items.TEA_FLASK, item2 = Items.EMPTY_CUP) {
    flaskAndCup(player, Items.EMPTY_CUP)?.let { (flask, at) -> TeaFlask.pour(player, flask, at) }
}

// ----------------------------------------------------------------------------------------------------------------- gnome cooking
fun itemName(id: Int): String = world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, id)?.name ?: "item"
listOf(Items.HALF_BAKED_BATTA, Items.HALF_BAKED_BOWL, Items.HALF_BAKED_CRUNCHY).forEach { half ->
    val dishes = GnomeCooking.RECIPES.filter { it.parts.keys.first() == half }
    on_item_option(item = half, option = "Prepare") {
        val ready = dishes.filter { WikiRecipes.refusal(player, it, ::itemName) == null }
        if (ready.isEmpty()) {
            WikiRecipes.refusal(player, dishes.first(), ::itemName)?.let { player.message(it) }
            return@on_item_option
        }
        player.queue {
            produceItemBox(*ready.map { it.result }.toIntArray(), maxItems = ready.maxOf { WikiRecipes.sets(player, it) }) { item, amount ->
                ready.firstOrNull { it.result == item }?.let { dish -> queue(TaskPriority.WEAK) { WikiRecipes.make(this, dish, amount, ::itemName) } }
            }
        }
    }
}
