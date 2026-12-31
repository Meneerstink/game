package gg.rsmod.plugins.content.objs

import gg.rsmod.plugins.content.skills.agility.shortcut

/* SNELPLAN 31-12 (list 268): small object options that answered nothing. */

// The bell outside the Wizards' Guild in Yanille (2009scape ZogreFleshEatersListeners: message and sound).
shortcut(Objs.BELL_6847, "ring") {
    player.message("You ring the bell.")
    player.playSound(Sfx.ZOGRE_BELL)
}

// The piano in the Witch's House (2009scape WitchsHousePlugin).
shortcut(Objs.PIANO_24721, "play") { player.message("You decide to not attract the attention of the witch by playing the piano.") }
