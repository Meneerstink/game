package gg.rsmod.plugins.content.mechanics.prayer

/** SPELER-20261225-19: the lines, the Learn / Cancel question and the closing box of OSRS Wiki "Transcript:Dexterous prayer scroll" / "Arcane". */
PrayerScrolls.SCROLLS.forEach { scroll ->
    on_item_option(item = scroll, option = "read") {
        player.queue {
            val prayer = if (scroll == Items.DEXTEROUS_PRAYER_SCROLL) "Rigour" else "Augury"
            if (PrayerScrolls.knows(player, scroll)) {
                messageBox(
                    "You can make out some faded words on the ancient parchment. It appears to be an archaic invocation of the gods. " +
                        "However there's nothing more for you to learn.",
                )
                return@queue
            }
            messageBox(
                "You can make out some faded words on the ancient parchment. It appears to be an archaic invocation of the gods! " +
                    "Would you like to absorb its power?",
            )
            if (options("Learn $prayer", "Cancel", title = "This will consume the scroll") != 1) return@queue
            if (PrayerScrolls.read(player, scroll)) {
                PrayerScrolls.syncUnlocks(player)
                redrawPrayerBook(player)
                player.playSound(Sfx.TRAILBLAZER_UNLOCK_POWER)
                itemMessageBox("You study the scroll and learn a new prayer: <col=8b0000>$prayer</col>", item = scroll)
            }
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
                redrawPrayerBook(player)
                player.playSound(Sfx.TRAILBLAZER_UNLOCK_POWER)
                itemMessageBox("You study the scroll and learn a new prayer: <col=8b0000>${upgrade.named}</col>", item = upgrade.scroll)
            }
        }
    }
}

// N358: the prayer book keeps Rigour and Augury grey until their scroll is read.
on_login {
    PrayerScrolls.syncUnlocks(player)
    if (PrayerScrolls.Upgrade.values().any { it.learned(player) }) redrawPrayerBook(player)
}

/**
 * Draws the cells of the book again: clientscript 1237 on 271:8, as the tab's own scripts call it. A tick later, because the client
 * applies a varp only after the packets it came with: a script or a tab opened in the same tick still reads the old unlock varbit.
 */
fun redrawPrayerBook(player: Player) {
    player.world.queue {
        wait(2) // a world task counts its first wait in the tick it starts: 1 would still be the same tick
        if (player.isOnline) player.runClientScript(1237, (271 shl 16) or 8)
    }
}
