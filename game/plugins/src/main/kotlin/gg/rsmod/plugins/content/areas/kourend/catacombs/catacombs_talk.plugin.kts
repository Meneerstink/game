package gg.rsmod.plugins.content.areas.kourend.catacombs

/*
 * FIX-LIJST-2412 (owner 24-12 "fix alles van de lijst"): the four lost people of the Catacombs of Kourend had a Talk-to option that
 * did nothing. Lines: OSRS Wiki transcripts "Kineer", "Man (Catacombs of Kourend)", "Pirate (Catacombs of Kourend)" and "Lillia"
 * (donor TSPS-241 npc-dialogues.json). Local npc ids: data/cfg/npcs/osrs-spawns.json (OSRS 7280-7283).
 */
val KINEER = 15473
val LOST_MAN = 15474
val LOST_PIRATE = 15475
val LILLIA = 15476

on_npc_option(npc = KINEER, option = "talk-to") {
    player.queue {
        chatNpc("It was the bewk that told me ta come here.")
        chatPlayer("What book?")
        chatNpc("Circles within trees it is. And hopping too.")
        chatPlayer("Are you ok?")
        chatNpc("I'll find the light, that will see me through.")
        chatPlayer("Oookay then, I'll just go explore then.")
        chatNpc("Jelly shards in the dark.")
    }
}

on_npc_option(npc = LOST_MAN, option = "talk-to") {
    player.queue {
        chatPlayer("Hello.")
        chatNpc("DON'T EAT ME!")
        chatPlayer("Umm, I'm not going to eat you. Are you ok?")
        chatNpc("She said she would return after the second fork.")
        chatPlayer("Fork?")
        chatNpc("You can't eat jelly with a fork. Are you mad?")
        chatPlayer("Ummm... no... I'll just leave you to it.")
        chatNpc("Green tongue snakes.")
    }
}

on_npc_option(npc = LOST_PIRATE, option = "talk-to") {
    player.queue {
        chatPlayer("Hello.")
        chatNpc("Arrr?")
        chatPlayer("What are you doing down here?")
        chatNpc("You can't have me treasure!")
        chatPlayer("What treasure?")
        chatNpc("Where's the treasure? Who told ye about me treasure?")
        chatPlayer("I don't know, you said something about treasure.")
        chatNpc("Ain't no treasure down 'ere.")
        chatPlayer("So why are you here?")
        chatNpc("Takin' a walk, gettin' some air.")
        chatPlayer("Riiiiight.")
    }
}

on_npc_option(npc = LILLIA, option = "talk-to") {
    player.queue {
        chatPlayer("Hello.")
        chatNpc("Greetings. No I'm not.")
        chatPlayer("Are you lost?")
        chatNpc("Possibly.")
        chatPlayer("Hang on, did you just answer my question before I asked it?")
        chatNpc("Absolutely not!")
        chatPlayer("Are you a little... mad?")
    }
}
