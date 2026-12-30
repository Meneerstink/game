package gg.rsmod.plugins.content.items.osrs

// QUEST-LAMP 22-12 (owner: quest items are regained as in OSRS): Ilfeen in Isafdar, on her OSRS clearing (Wiki map pin 2260,3213).
spawn_npc(npc = Npcs.ILFEEN, x = 2260, z = 3213, height = 0, walkRadius = 2, direction = Direction.SOUTH)

on_npc_option(Npcs.ILFEEN, option = "talk-to") {
    player.queue {
        if (!gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Roving Elves")) {
            chatPlayer("Hello there.")
            chatNpc("Sorry, I don't have time to talk.")
            return@queue
        }
        chatPlayer("Hello again. Are you still offering to chant seeds?")
        if (!player.inventory.contains(Items.CRYSTAL_SEED)) {
            chatNpc("I am, but you'll need to supply the seed.")
            return@queue
        }
        val done = player.attr[IlfeenEnchanting.ENCHANTED] ?: 0
        val bow = IlfeenEnchanting.bowPrice(done)
        val shield = IlfeenEnchanting.shieldPrice(done)
        chatNpc("I am. What shall I chant your seed into?")
        val (product, price) =
            when (options("Crystal bow (${"%,d".format(bow)} coins).", "Crystal shield (${"%,d".format(shield)} coins).", "Nothing, thanks.")) {
                1 -> Items.CRYSTAL_BOW_OSRS to bow
                2 -> Items.CRYSTAL_SHIELD_FULL to shield
                else -> return@queue
            }
        if (player.inventory.getItemCount(Items.COINS_995) < price) {
            chatNpc("You don't have enough coins with you.")
            return@queue
        }
        if (!player.inventory.remove(Items.CRYSTAL_SEED, 1).hasSucceeded()) return@queue
        if (!player.inventory.remove(Items.COINS_995, price, assureFullRemoval = true).hasSucceeded()) {
            player.inventory.add(Items.CRYSTAL_SEED, 1)
            return@queue
        }
        player.inventory.add(product, 1)
        player.attr[IlfeenEnchanting.ENCHANTED] = done + 1
        itemMessageBox("Ilfeen chants the seed into a ${if (product == Items.CRYSTAL_BOW_OSRS) "crystal bow" else "crystal shield"}.", item = product)
    }
}
