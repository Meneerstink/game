package gg.rsmod.plugins.content.items.osrs

// SPELER-20261219-7: a clue-import copy of a 667 item (Saradomin bracers = Saradomin vambraces, ...) becomes the 667 item at login.
on_login {
    val changed = DuplicateItems.migrate(player)
    if (changed > 0) {
        player.refreshBonuses()
        player.addBlock(gg.rsmod.game.sync.block.UpdateBlockType.APPEARANCE)
    }
}
