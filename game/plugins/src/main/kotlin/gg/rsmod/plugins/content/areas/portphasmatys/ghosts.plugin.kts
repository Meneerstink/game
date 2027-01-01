package gg.rsmod.plugins.content.areas.portphasmatys

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.hasItem
import gg.rsmod.plugins.content.diaries.DiaryItems
import gg.rsmod.plugins.content.npcs.TranscriptDialogue
import gg.rsmod.plugins.content.npcs.bankers.BankerDialogue

/*
 * The ghosts of Port Phasmatys (run 1-1-2027): the ghostspeak amulet did nothing here. The villagers always answered "You cannot understand the
 * ghost.", also with the amulet on, and the others were understood without it. OSRS Wiki transcripts of each ghost: without the amulet or the
 * Morytania legs 2 a ghost only wails. Ghosts Ahoy counts as done for everyone on this server, so Velorina, Necrovarus, Gravingas and the guards say
 * their lines of after the quest; Velorina hands out the ectophial. The shopkeeper, the captain and the disciples (bonecrusher) have their own plugins.
 */
val WAIL = "Woooo wooo wooooo woooo"

fun ghost(vararg npcs: Int, closed: suspend QueueTask.() -> Unit = { chatNpc(WAIL) }, talk: suspend QueueTask.() -> Unit) {
    npcs.forEach { npc ->
        if (world.definitions.get(NpcDef::class.java, npc).options.none { it?.lowercase() == "talk-to" }) return@forEach
        on_npc_option(npc = npc, option = "talk-to") {
            player.queue { if (DiaryItems.ghostspeak(player)) talk() else closed() }
        }
    }
}

suspend fun QueueTask.cannotUnderstand() {
    chatNpc(WAIL)
    messageBox("You cannot understand the ghost.")
}

ghost(Npcs.GHOST_VILLAGER, Npcs.GHOST_FARMER, closed = { cannotUnderstand() }) {
    chatNpc(
        listOf(
            "What do you want, mortal?",
            "We do not talk to the warm-bloods.",
            "Why did we have to listen to that maniacal priest?",
            "This cold wind blows right through you, doesn't it?",
            "Worship the Ectofuntus all you want, but don't bother us, human.",
        ).random(),
    )
}

/** These say what the wiki transcript has for them ([TranscriptDialogue]), once they are understood. */
ghost(Npcs.GHOST_INNKEEPER, Npcs.GHOST_SAILOR, Npcs.GHOST_CAPTAIN_1705) {
    TranscriptDialogue.play(this, player.getInteractingNpc())
}

ghost(Npcs.GHOST_BANKER) { BankerDialogue.chat(this) }

/** 6075 and 6076 stand on the square, one with and one without his banner. */
ghost(Npcs.GRAVINGAS, 6075, 6076, closed = { cannotUnderstand() }) {
    chatPlayer("Why are you still protesting? I have commanded Necrovarus to let you and your friends do as you like! There's no need for this anymore!")
    chatNpc("There's always a need for a healthy interest in politics.")
    chatPlayer("Okay, suit yourself then.")
}

ghost(Npcs.NECROVARUS) {
    chatPlayer("Told you I'd defeat you, Necrovarus. My advice to you is to pass over to the next world yourself with everybody else.")
    chatNpc("I should fry you for what you have done...")
    chatPlayer("Quiet, evil priest!! If you try anything I will command you again, but this time it will be throw yourself into the Endless Void for the rest of eternity.")
    chatNpc("Please no! I will do whatever you say!!")
}

ghost(
    Npcs.GHOST_GUARD,
    closed = {
        messageBox("The ghostly guards wail at you incomprehensibly, and though you cannot understand their exact words you understand their meaning - you may pass the barriers of Port Phasmatys without charge.")
    },
) {
    chatNpc("All visitors to Port Phasmatys must pay a toll charge of 2 Ectotokens. However, you have done the ghosts of our town a service that surpasses all value, so you may pass without charge.")
}

suspend fun QueueTask.giveEctophial() {
    if (player.inventory.freeSlotCount == 0) {
        player.message("You don't have enough inventory space.")
        return
    }
    chatNpc("Of course you can, you have helped us more than we could ever have hoped.")
    player.inventory.add(Items.ECTOPHIAL)
}

ghost(Npcs.VELORINA) {
    when (options("I thought you were going to pass over to the next world.", "Can I have another Ectophial?")) {
        1 -> {
            chatPlayer("I thought you were going to pass over to the next world.")
            chatNpc("All in good time, ${player.username}. We stand forever in your debt, and will certainly put in a good word for you when we pass over.")
        }
        2 -> {
            chatPlayer("Can I have another Ectophial?")
            if (!player.hasItem(Items.ECTOPHIAL) && !player.hasItem(Items.ECTOPHIAL_4252)) {
                giveEctophial()
                return@ghost
            }
            chatNpc("Really? You've already got an Ectophial.")
            if (options("I know, but can I have another one anyway?", "Have I? Okay, forget it.") == 1) {
                chatPlayer("I know, but can I have another one anyway?")
                giveEctophial()
            } else {
                chatPlayer("Have I? Okay, forget it.")
            }
        }
    }
}
