package gg.rsmod.plugins.content.objs

import gg.rsmod.plugins.content.skills.agility.shortcut

/* SNELPLAN 31-12 (list 268): small object options that answered nothing. */

// The bell outside the Wizards' Guild in Yanille (2009scape ZogreFleshEatersListeners: message and sound).
shortcut(Objs.BELL, "ring") {
    player.message("You ring the bell.")
    player.playSound(Sfx.ZOGRE_BELL)
}

// The piano in the Witch's House (2009scape WitchsHousePlugin).
shortcut(Objs.PIANO_24721, "play") { player.message("You decide to not attract the attention of the witch by playing the piano.") }

// The railing around the lesser demon on top of the Wizards' Tower (2009scape DemonTauntHandler): the demon comes closer and growls.
shortcut(Objs.RAILING_37668, "taunt-through") {
    val demon = world.npcs.firstOrNull { it.id == Npcs.LESSER_DEMON && it.tile.isWithinRadius(player.tile, 10) } ?: return@shortcut
    demon.walkTo(player.tile)
    player.faceTile(demon.tile)
    demon.faceTile(player.tile)
    player.message("You taunt the demon, making it growl.")
    demon.forceChat("Graaaagh!")
    player.animate(Anims.EMOTE_RASPBERRY)
}
