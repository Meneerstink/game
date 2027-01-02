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

/*
 * Ring of seeking (RuneScape Wiki "Ring of seeking (hide)/(seek)/(both)"): a worn seeking ring speaks every 15 ticks. ADAPTED: no source
 * says what the worn option "Operate" does; here it gives the same answer at once.
 */
val SEEK_TIMER = gg.rsmod.game.model.timer.TimerKey()
FaruqTools.SEEKING.forEach { ring ->
    on_item_equip(ring) { player.timers[SEEK_TIMER] = FaruqTools.SEEK_TICKS }
    on_equipment_option(ring, option = "Operate") { FaruqTools.seek(player) }
}
on_login { if (FaruqTools.wearsRing(player, FaruqTools.SEEKING)) player.timers[SEEK_TIMER] = FaruqTools.SEEK_TICKS }
on_timer(SEEK_TIMER) {
    if (!FaruqTools.wearsRing(player, FaruqTools.SEEKING)) return@on_timer
    FaruqTools.seek(player)
    player.timers[SEEK_TIMER] = FaruqTools.SEEK_TICKS
}

on_equipment_option(Items.BUBBLE_MAKER, option = "Blow-bubbles") { player.itemEmote(10940, ticks = 5, 721) }
/*
 * RuneScape Wiki "Firecracker" (07-11-2011): "When thrown, it leaves a small smoke cloud"; it goes off one space ahead, or on your own
 * square when that space cannot be walked on. Graphic 1918 = the smoke model on sequence 10953, in the cache right behind the confetti's
 * 10952. ADAPTED: the throw is the plain 806; the page only says "the same animation as calling beads", which no source gives an id for.
 */
on_item_option(Items.FIRECRACKER, option = "Throw") {
    val busy = (player.attr[EMOTE_UNTIL] ?: 0) > world.currentCycle
    if (!busy && !player.inventory.remove(Items.FIRECRACKER, 1).hasSucceeded()) return@on_item_option
    player.itemEmote(806, ticks = 3)
    if (busy) return@on_item_option
    val face = player.faceDirection
    val at = if (world.collision.canTraverse(player.tile, face, projectile = false, water = false)) player.tile.step(face) else player.tile
    player.queue {
        wait(1)
        world.spawn(gg.rsmod.game.model.TileGraphic(at, 1918, 0))
    }
}

// OSRS Wiki "Crier bell": "an emote of Town Crier's bell ringing", with the Slayer bell's sound. Sequence 6865 = Jagex "town_crier_bell_ring".
fun ringCrierBell(player: Player) {
    player.itemEmote(6865, ticks = 5)
    player.playSound(Sfx.SLAYER_MOLANISK_BELL)
}
on_item_option(FaruqTools.CRIER_BELL, option = "Ring") { ringCrierBell(player) }
on_equipment_option(FaruqTools.CRIER_BELL, option = "Ring") { ringCrierBell(player) }

/*
 * Pet rock (RuneScape Wiki 10-02-2012, donor 2009scape PetRock.kt): the rock itself does nothing, the player does.
 * Jagex names: 1333 viking_pet_rock_stroke, 6664 petrock_human_stay with graphic 1156, 6665 the stick with graphic 1157 and projectile 1158.
 */
on_item_option(Items.PET_ROCK, option = "Interact") {
    player.queue {
        when (options("Talk-to", "Stroke", "Feed", "Fetch", "Stay", title = "Interact with your pet rock")) {
            1 -> {
                chatPlayer("Who's a good rock then? Yes you are... You're such a good rock... ooga booga googa.")
                player.message("Your rock seems a little happier.")
            }
            2 -> {
                player.message("You stroke your pet rock.")
                player.animate(1333)
                wait(4)
                player.message("Your rock seems much happier.")
            }
            3 -> {
                player.message("You try and feed the rock.")
                player.message("Your rock doesn't seem hungry.")
            }
            4 -> {
                chatPlayer("Want to fetch the stick, rock? Of course you do...")
                player.animate(6665)
                player.graphic(1157)
                val to = player.tile.transform(world.random(-5..5), world.random(-5..5))
                world.spawn(gg.rsmod.game.model.entity.Projectile.Builder().setTiles(start = player.tile, target = to).setGfx(1158).setHeights(startHeight = 40, endHeight = 0).setSlope(angle = 25, steepness = 0).setTimes(delay = 30, lifespan = 90).build())
            }
            5 -> {
                chatPlayer("Be a good rock...")
                player.animate(6664)
                player.graphic(1156)
            }
        }
    }
}

// OSRS Wiki "Inoculation bracelet": 275 points of protection. This server has no disease, so a worn one never loses any.
on_equipment_option(Items.INOCULATION_BRACE, option = "Check") { player.message("Your inoculation brace can absorb 275 more points of disease damage.") }

// OSRS Wiki "Master scroll book" and "Gnomish firelighter": both come empty out of a casket.
on_item_option(25373, option = "Open") { player.message("The master scroll book is empty.") }
on_item_option(25361, option = "Check") { player.message("The gnomish firelighter has no charges.") }

// Donor 2009scape GoblinDiplomacyPlugin.java: "Wear" on goblin mail of any colour. OSRS Wiki: "cannot be equipped by players as it is too small".
(listOf(Items.ORANGE_GOBLIN_MAIL, Items.BLUE_GOBLIN_MAIL, Items.GOBLIN_MAIL) + (9054..9059)).forEach { mail ->
    if (world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, mail).inventoryMenu.any { it == "Wear" }) {
        on_item_option(mail, option = "Wear") { player.message("That armour is too small for a human.") }
    }
}
