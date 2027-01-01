package gg.rsmod.plugins.content.items

/* HANDIG-0101: the Dice bag and its eight dice ([DiceBag]). */
suspend fun chooseDice(
    it: QueueTask,
    slot: Int,
    from: Int,
) {
    val picked = it.options(*DiceBag.DICE.map { die -> die.named }.toTypedArray(), title = "Choose your dice")
    DiceBag.DICE.getOrNull(picked - 1)?.let { die -> DiceBag.swap(it.player, slot, from, die.item) }
}

fun roll(
    player: Player,
    die: DiceBag.Die,
    friends: Boolean,
) {
    if (friends && !DiceBag.inChannel(player)) {
        player.message("You need to be in a Friends Chat channel to use this option.")
        return
    }
    if (!DiceBag.start(player)) return
    player.message("Rolling...")
    player.animate(DiceBag.ROLL_ANIMATION)
    player.graphic(die.graphic)
    val rolled = die.roll(player.world)
    player.queue(TaskPriority.STRONG) {
        wait(DiceBag.ROLL_TICKS)
        if (friends) DiceBag.tellFriends(player, die, rolled) else player.message(DiceBag.privateText(die, rolled))
    }
}

on_item_option(Items.DICE_BAG, "choose-dice") {
    val slot = player.getInteractingItemSlot()
    player.queue { chooseDice(this, slot, Items.DICE_BAG) }
}

DiceBag.DICE.forEach { die ->
    on_item_option(die.item, "private-roll") { roll(player, die, friends = false) }
    on_item_option(die.item, "friends-roll") { roll(player, die, friends = true) }
    on_item_option(die.item, "choose-dice") {
        val slot = player.getInteractingItemSlot()
        player.queue { chooseDice(this, slot, die.item) }
    }
    on_item_option(die.item, "put-away") { DiceBag.swap(player, player.getInteractingItemSlot(), die.item, Items.DICE_BAG) }
}
