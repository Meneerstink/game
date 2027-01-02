package gg.rsmod.plugins.content.areas.portphasmatys

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/*
 * SPELER-20270102-18 (owner 2027-01-02): Pirate Pete only had the talk of somebody who may not start Rum Deal, so nobody could reach
 * Braindeath Island. This game has no Rum Deal: everyone gets the standard dialogue of OSRS (Transcript:Pirate Pete, every line), which ends
 * in the trip. Tiles from Darkan (667): Pete 2826 at 2163,5113,1 on the jetty of the island, arrivals 2163,5112,1 and 3680,3536,0.
 */
val PETE_PORT = Npcs.PIRATE_PETE
val PETE_ISLAND = Npcs.PIRATE_PETE_2826
val TO_BRAINDEATH = Tile(2163, 5112, 1)
val TO_PHASMATYS = Tile(3680, 3536, 0)
val FADE_INTERFACE = 170

spawn_npc(npc = PETE_ISLAND, x = 2163, z = 5113, height = 1, walkRadius = 0, direction = Direction.SOUTH)

listOf(PETE_PORT to TO_BRAINDEATH, PETE_ISLAND to TO_PHASMATYS).forEach { (pete, destination) ->
    on_npc_option(npc = pete, option = "talk-to") {
        player.queue { peteTalk(pete, destination) }
    }
}

suspend fun QueueTask.peteTalk(pete: Int, destination: Tile) {
    chatPlayer("Do I know you?")
    chatNpc("Yes, you owe me some money.")
    if (pete == PETE_PORT) {
        chatNpc("Want a lift to Braindeath Island?")
        chatPlayer("Well, possibly, but could I go to Mos Le'Harmless instead?")
        chatNpc("Nope. It's Braindeath island or nothing. Interested?")
    } else {
        chatNpc("Want a lift to Port Phasmatys?")
    }
    when (options("Okay!", "Not now", "Why do I get a headache every time I see you?", "Are you any relation to Party Pete?")) {
        1 -> {
            chatPlayer("Okay!")
            distraction()
            knockOut(player, pete, destination)
        }
        2 -> {
            chatPlayer("Not now.")
            chatPlayer("I'm getting an awful headache talking to you. Any idea why?")
            chatNpc("No idea whatsoever.")
        }
        3 -> {
            chatPlayer("Why do I get a headache every time I see you?")
            chatNpc("Well, it's possibly the weight of all of your expensive items giving you a sore back.")
            chatNpc("As a doctor I can tell you that sometimes a bad back can manifest as a headache.")
            chatPlayer("You're a doctor?")
            chatNpc("I'm on a break.")
            chatNpc("Regardless, I can tell you that if you hand me your most expensive items, then the pain will disappear.")
            chatNpc("CoughonceyouturnaroundagainCough!")
            chatPlayer("What was that last bit?")
            chatNpc("Nothing...")
        }
        4 -> {
            chatPlayer("Are you any relation to Party Pete?")
            chatNpc("Yes I am, he's my cousin.")
            chatPlayer("Well, you don't sound too happy about it. What happened?")
            chatNpc("Well, I arranged with all my friends to have a party at his place.")
            chatNpc("But then I humiliated myself by trying to dance with the knights.")
            chatNpc("All of them collapsed on me in a horrific, jangling pile.")
            chatNpc("I tried to salvage the night by having all the balloons come down...")
            chatPlayer("So what happened?")
            chatNpc("I didn't know that someone had swapped the balloons with cannonballs!")
            chatNpc("The casualties were horrific...")
            chatNpc("That was the worst fifth birthday party in the history of the world.")
            chatPlayer("I'm sure it wasn't that bad.")
            chatNpc("Not according to the Official History of Gielinor!")
            chatNpc("Every edition... the pictures bring it all back...")
            chatPlayer("Ouch...")
        }
    }
}

/** One of the five ways he makes you look away. */
suspend fun QueueTask.distraction() {
    when (player.world.random(4)) {
        0 -> {
            chatNpc("All right. I'll need to use my Magical Teleporting Bottle.")
            chatPlayer("Magical Teleporting Bottle?")
            chatNpc("Yes. Just turn around three times, then clap your hands and say the place you want to go.")
            chatPlayer("This I have to see.")
            chatPlayer("Oh well, here goes.")
            chatPlayer("One...")
        }
        1 -> {
            chatNpc("Would you like a hand with your stuff? You seemed to have dropped something.")
            chatPlayer("Where?")
        }
        2 -> {
            chatNpc("All right. You know that it's going to cost extra to take your friend as well, right?")
            chatPlayer("What friend?")
        }
        3 -> {
            chatNpc("Certainly. By the way, you have a spider in your hair.")
            chatPlayer("Oh no! Get it out, get it out!")
            chatNpc("Sure, turn around and I'll get it for you.")
            chatPlayer("Thanks!")
        }
        else -> {
            chatNpc("Well I'll be more than happy to...")
            chatNpc("Egad! Did you see that?")
            chatPlayer("What? Where?")
        }
    }
}

/** Every transport waits for the Deadman timer; the knock and the trip only start when that is over. */
fun knockOut(p: Player, pete: Int, destination: Tile) {
    p.interruptQueues()
    DeadmanTimerGate.requestRoute(p, SevenSecondAction.Kind.TRANSPORT) {
        p.lockingQueue(TaskPriority.WEAK) {
            p.forceChat("OW!")
            wait(1)
            p.openInterface(FADE_INTERFACE, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(2)
            p.moveTo(destination)
            wait(3)
            p.closeMainInterface()
            p.queue(TaskPriority.WEAK) { wakeUp(if (pete == PETE_PORT) PETE_ISLAND else PETE_PORT) }
        }
    }
}

suspend fun QueueTask.wakeUp(pete: Int) {
    chatPlayer("Ooooh... my head...")
    chatNpc("Are you ok? You, errr...", npc = pete)
    when (player.world.random(3)) {
        0 -> chatNpc("...missed your mouth while drinking from a bottle. Hence the bottle-shaped bruises.", npc = pete)
        1 -> chatNpc("...slipped and slid into a brick wall.", npc = pete)
        2 -> chatNpc("...managed to fall onto my boot while I was practicing kicking.", npc = pete)
        else -> {
            chatNpc("...hit your head on my oars while I was rowing over.", npc = pete)
            chatNpc("Twice.", npc = pete)
        }
    }
    chatPlayer("Wow... I'm lucky I wasn't seriously hurt!")
}
