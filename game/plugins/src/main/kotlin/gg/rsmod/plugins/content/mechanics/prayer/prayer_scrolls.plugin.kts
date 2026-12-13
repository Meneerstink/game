package gg.rsmod.plugins.content.mechanics.prayer

PrayerScrolls.SCROLLS.forEach { scroll ->
    on_item_option(item = scroll, option = "read") {
        val prayer = if (scroll == Items.DEXTEROUS_PRAYER_SCROLL) "Rigour" else "Augury"
        if (PrayerScrolls.read(player, scroll)) {
            PrayerScrolls.syncUnlocks(player)
            player.playSound(Sfx.TRAILBLAZER_UNLOCK_POWER)
            player.message("<col=ef1020>You study the scroll and learn the prayer $prayer.</col> (It also needs ${PrayerScrolls.DEFENCE_LEVEL} Defence.)")
        } else {
            player.message("You already know the prayer $prayer.")
        }
    }
}

/**
 * SPELER-20261210-9/04, OSRS Wiki "Deadeye prayer scroll" / "Mystic vigour prayer scroll": the text, the Learn / Cancel question and
 * the line afterwards. Reading needs the Prayer level of the prayer itself.
 */
PrayerScrolls.Upgrade.values().forEach { upgrade ->
    on_item_option(item = upgrade.scroll, option = "read") {
        player.queue {
            val intro = "You can make out some faded words on the ancient parchment. It appears to be an archaic invocation of the gods!"
            if (upgrade.learned(player)) {
                messageBox("$intro There is nothing more you can learn from this.")
                return@queue
            }
            if (player.skills.getMaxLevel(Skills.PRAYER) < upgrade.level) {
                messageBox("You need a Prayer level of at least ${upgrade.level} to learn ${upgrade.named}.")
                return@queue
            }
            messageBox("$intro Would you like to absorb its power? This will consume the scroll.")
            if (options("Learn ${upgrade.named}", "Cancel", title = "This will consume the scroll") != 1) return@queue
            if (PrayerScrolls.learn(player, upgrade)) {
                PrayerScrolls.syncUnlocks(player)
                // The book is drawn when the tab opens (clientscript 1237), so the new name and icon need a fresh tab, and the client
                // must have the unlock varbit by then: without the flush it arrives after the open and the old cell stays.
                player.flushVarpsNow()
                player.openInterface(gg.rsmod.plugins.api.InterfaceDestination.PRAYER_TAB)
                player.playSound(Sfx.TRAILBLAZER_UNLOCK_POWER)
                itemMessageBox("You study the scroll and learn a new prayer: <col=8b0000>${upgrade.named}</col>", item = upgrade.scroll)
            }
        }
    }
}

// N358: the prayer book keeps Rigour and Augury grey until their scroll is read.
on_login {
    PrayerScrolls.syncUnlocks(player)
    // The tab of this login is drawn before the unlock varbits arrive: draw it again a tick later for who learned one.
    if (PrayerScrolls.Upgrade.values().any { it.learned(player) }) {
        player.world.queue {
            wait(1)
            if (player.isOnline) player.openInterface(gg.rsmod.plugins.api.InterfaceDestination.PRAYER_TAB)
        }
    }
}
