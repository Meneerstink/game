package gg.rsmod.plugins.content.items.holidayitems

import gg.rsmod.plugins.content.items.books.openBook
import gg.rsmod.plugins.content.items.holidayitems.FaruqTools.Check

// Ticker
listOf(Items.TICKER, Items.TICKER_A).forEach { ticker ->
    on_item_option(ticker, option = "Tick") {
        val count = FaruqTools.nextTick(player.attr[FaruqTools.TICKS] ?: 0)
        player.attr[FaruqTools.TICKS] = count
        FaruqTools.swap(player, player.getInteractingItemSlot(), ticker, if (count == 0) Items.TICKER else Items.TICKER_A)
        player.message("The ticker is currently at $count.")
    }
    on_item_option(ticker, option = "Read") { player.message("The ticker is currently at ${player.attr[FaruqTools.TICKS] ?: 0}.") }
}
on_item_option(Items.TICKER_A, option = "Advanced") {
    val slot = player.getInteractingItemSlot()
    player.queue {
        when (options("Read the ticker result to my friends chat channel members.", "Reset ticker.", "Cancel.")) {
            1 -> FaruqTools.friends(player)?.forEach { it.message("${FaruqTools.name(player)}'s ticker is at ${player.attr[FaruqTools.TICKS] ?: 0}.") }
            2 -> {
                player.attr[FaruqTools.TICKS] = 0
                FaruqTools.swap(player, slot, Items.TICKER_A, Items.TICKER)
                player.message("You reset the ticker.")
            }
        }
    }
}

// Timepiece
fun startTime(player: Player, item: Int) {
    player.attr[FaruqTools.TIME_SINCE] = world.currentCycle
    FaruqTools.swap(player, player.getInteractingItemSlot(), item, Items.TIMEPIECE_RUNNING)
    player.message("The timepiece is running.")
}

fun pauseTime(player: Player) {
    player.attr[FaruqTools.TIME_TOTAL] = FaruqTools.elapsed(player)
    player.attr.remove(FaruqTools.TIME_SINCE)
}

on_item_option(Items.TIMEPIECE_STOPPED, option = "Start") {
    player.attr[FaruqTools.TIME_TOTAL] = 0
    startTime(player, Items.TIMEPIECE_STOPPED)
}
on_item_option(Items.TIMEPIECE_PAUSED, option = "Unpause") { startTime(player, Items.TIMEPIECE_PAUSED) }
on_item_option(Items.TIMEPIECE_RUNNING, option = "Pause") {
    pauseTime(player)
    FaruqTools.swap(player, player.getInteractingItemSlot(), Items.TIMEPIECE_RUNNING, Items.TIMEPIECE_PAUSED)
    player.message("You pause the timepiece at ${FaruqTools.duration(FaruqTools.elapsed(player))}.")
}
listOf(Items.TIMEPIECE_STOPPED, Items.TIMEPIECE_RUNNING, Items.TIMEPIECE_PAUSED).forEach { piece ->
    on_item_option(piece, option = "Read") { player.message("The timepiece shows ${FaruqTools.duration(FaruqTools.elapsed(player))}.") }
    on_item_option(piece, option = "Advanced") {
        val slot = player.getInteractingItemSlot()
        player.queue {
            when (options("Read the time to my friends chat channel members.", "Reset timepiece.", "Cancel.")) {
                1 -> FaruqTools.friends(player)?.forEach {
                    it.message("${FaruqTools.name(player)}'s timepiece shows ${FaruqTools.duration(FaruqTools.elapsed(player))}.")
                }
                2 -> {
                    player.attr[FaruqTools.TIME_TOTAL] = 0
                    player.attr.remove(FaruqTools.TIME_SINCE)
                    FaruqTools.swap(player, slot, piece, Items.TIMEPIECE_STOPPED)
                    player.message("You reset the timepiece.")
                }
            }
        }
    }
}
on_logout { if (player.attr.has(FaruqTools.TIME_SINCE)) pauseTime(player) }
on_login {
    // The time stood still while the owner was away: a running timepiece picks up where it was.
    if (player.inventory.contains(Items.TIMEPIECE_RUNNING)) player.attr[FaruqTools.TIME_SINCE] = world.currentCycle
}

// Voting hat, orb of counting, empty bag caller
mapOf(Items.VOTING_HAT_RED to Items.VOTING_HAT_BLUE, Items.VOTING_HAT_BLUE to Items.VOTING_HAT_RED).forEach { (from, to) ->
    on_item_option(from, option = "Turn-out") { FaruqTools.swap(player, player.getInteractingItemSlot(), from, to) }
}
on_item_option(Items.ORB_OF_COUNTING, option = "Nearby-count") { FaruqTools.vote(player, nearby = true) }
on_item_option(Items.ORB_OF_COUNTING, option = "World-count") { FaruqTools.vote(player, nearby = false) }
on_item_option(Items.EMPTY_BAG_CALLER, option = "Read-pack") { FaruqTools.call(player, Check.PACK) }
on_item_option(Items.EMPTY_BAG_CALLER, option = "Read-worn") { FaruqTools.call(player, Check.WORN) }
on_item_option(Items.EMPTY_BAG_CALLER, option = "Read-both") { FaruqTools.call(player, Check.BOTH) }

// Magic skullball
(FaruqTools.ANSWERS.keys + Items.MAGIC_SKULLBALL).forEach { ball ->
    on_item_option(ball, option = "Choose-answers") {
        val slot = player.getInteractingItemSlot()
        player.queue { FaruqTools.chooseAnswers(this, player, slot, ball) }
    }
}
FaruqTools.ANSWERS.keys.forEach { ball ->
    on_item_option(ball, option = "Private-check") { FaruqTools.ask(player, ball, friends = false) }
    on_item_option(ball, option = "Friends-check") { FaruqTools.ask(player, ball, friends = true) }
    on_item_option(ball, option = "Reset") { FaruqTools.swap(player, player.getInteractingItemSlot(), ball, Items.MAGIC_SKULLBALL) }
}

// Marker seeds
on_item_option(Items.MARKER_SEEDS, option = "Plant-marker") { FaruqTools.plant(player, Npcs.MARKER_PLANT) }
on_item_option(Items.MARKER_SEEDS, option = "Directional-marker") {
    player.queue {
        val names = FaruqTools.PLANTS.keys.toList()
        val pick = options(*names.map { it.name.lowercase().replace('_', '-').replaceFirstChar(Char::uppercase) }.toTypedArray(), title = "Which way should it point?")
        names.getOrNull(pick - 1)?.let { FaruqTools.plant(player, FaruqTools.PLANTS.getValue(it)) }
    }
}
FaruqTools.PLANT_IDS.forEach { plant ->
    on_npc_option(npc = plant, option = "pull-up") { FaruqTools.removePlant(player, player.getInteractingNpc()) }
}

// Starting horn and the book
on_item_option(Items.STARTING_HORN, option = "Start") { FaruqTools.race(player) }
on_item_option(Items.FARUQS_TOOLONOMICON, option = "Read") {
    if (player.interfaces.currentModal == -1) player.openBook(FaruqTools.TOOLONOMICON) else player.message("Please close the interface before reading.")
}

/*
 * Diango's royal wedding toys (19 April 2011). Animations and graphics: donor darkan CelebrationItems.java (confetti 10952 + gfx 1341,
 * souvenir mug 10942). RuneScape Wiki "Firework": light it with a tinderbox, no level and no experience, the level-up fireworks.
 */
on_item_option(Items.CONFETTI, option = "Throw") { player.itemEmote(10952, ticks = 5, 1341) }
on_item_option(Items.SOUVENIR_MUG, option = "Polish") { player.itemEmote(10942, ticks = 5) }
on_item_option(Items.FIREWORK_20720, option = "Light") {
    if (!player.inventory.contains(Items.TINDERBOX_590)) {
        player.message("You need a tinderbox to light the firework.")
        return@on_item_option
    }
    if (player.inventory.remove(Items.FIREWORK_20720, 1, beginSlot = player.getInteractingItemSlot()).hasSucceeded()) player.graphic(Gfx.LEVEL_UP_FIREWORKS)
}

// OSRS Wiki "Master scroll book" and "Gnomish firelighter": both come empty out of a casket.
on_item_option(25373, option = "Open") { player.message("The master scroll book is empty.") }
on_item_option(25361, option = "Check") { player.message("The gnomish firelighter has no charges.") }
