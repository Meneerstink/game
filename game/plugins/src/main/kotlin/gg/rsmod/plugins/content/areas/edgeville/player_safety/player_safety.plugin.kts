package gg.rsmod.plugins.content.areas.edgeville.player_safety

import gg.rsmod.plugins.content.inter.emotes.EmotesTab

// Stronghold of Player Safety; places, flags and sources in [PlayerSafety].

val PROFESSOR = Npcs.PROFESSOR_HENRY
val GUARD = 7142
val ANIM_LEVER_DOWN = 8804
val ANIM_LEVER_UP = 8805
val LOC_LEVER_DOWN = 8802
val LOC_LEVER_UP = 8803

// ---- the training centre ----

on_obj_option(obj = PlayerSafety.EXAM_DOOR, option = "Open") {
    if (!PlayerSafety.mayOpenExamDoor(player)) {
        player.message("The door appears to be locked. You'll have to find another way in.")
        return@on_obj_option
    }
    world.openDoor(player.getInteractingGameObj(), opened = PlayerSafety.EXAM_DOOR_OPENED)
    player.playSound(Sfx.DOOR_OPEN)
}

on_obj_option(obj = 18156, option = "Search") {
    player.queue {
        player.message("You search the books...")
        wait(2)
        player.message(
            listOf("None of them look very interesting.", "You find nothing to interest you.", "You don't find anything that you'd ever want to read.").random(),
        )
    }
}

on_npc_option(npc = PROFESSOR, option = "Talk-to") {
    player.queue {
        chatPlayer("Hello!")
        chatNpc("Good day!")
        chatNpc("Did you want to know about the old jail block? We always need adventurers to keep the cockroaches in check.")
        chatPlayer("Do I need to do your exam?")
        chatNpc("No, the exam isn't really for adventurers like you. Are you looking for the jail block?")
        chatPlayer("Sure, tell me about the jail.")
        chatNpc("In the cells downstairs there's a secret passage into the old prison. I hear that fame and fortune awaits a suitably skilled adventurer.")
        chatPlayer("Thanks, I'll look into that.")
    }
}

suspend fun QueueTask.noTalking() {
    chatNpc("No talking in the exam, please.", npc = PROFESSOR, facialExpression = FacialExpression.ANGRY)
    chatPlayer("Sorry!", facialExpression = FacialExpression.SAD)
}

suspend fun QueueTask.noCheating() {
    chatNpc(
        "Please leave the students alone while they take their exams. We don't want any cheating in here.",
        npc = PROFESSOR,
        facialExpression = FacialExpression.ANGRY,
    )
    chatPlayer("Oh! Sorry about that.", facialExpression = FacialExpression.SAD)
}

fun student(id: Int, talk: suspend QueueTask.() -> Unit) = on_npc_option(npc = id, option = "Talk-to") { player.queue { talk() } }

student(7152) {
    chatPlayer("How are you doing with the exam?")
    chatNpc("...")
    chatPlayer("That good, huh?")
    noTalking()
}
student(7153) {
    chatPlayer("How's the exam going at the moment?")
    chatNpc("What exam?")
    chatPlayer("Uh...the exam you're taking?")
    chatNpc("I'm not taking an exam. I'm drawing pictures.")
    chatPlayer("Oh. I...er...see.")
    noCheating()
}
student(7154) {
    chatNpc("Bah! I hate maths.", facialExpression = FacialExpression.ANGRY)
    chatPlayer("I thought this was a Player Safety exam?")
    chatNpc("Yes, it is - but I just hate maths.", facialExpression = FacialExpression.ANGRY)
    chatPlayer("Ah, okay.")
    noCheating()
}
student(7155) {
    chatNpc("What's 769 x 426?")
    chatPlayer("What? Er...I don't know.")
    chatNpc("Me neither.", facialExpression = FacialExpression.SAD)
    noTalking()
}
student(7156) {
    chatNpc("*Sob!* I'm going to fail! I hate exams.", facialExpression = FacialExpression.SAD)
    chatPlayer("Cheer up! I'm sure you'll do fine. Try to concentrate.")
    noTalking()
}
student(7157) {
    chatNpc("I broke my pencil. Do you have a spare one?", facialExpression = FacialExpression.ANGRY)
    chatPlayer("No, I don't.")
    noCheating()
}

// ---- the jail ----

on_obj_option(obj = 29603, option = "Use") {
    player.setVarbit(PlayerSafety.POSTER_VARBIT, 1)
    player.moveTo(PlayerSafety.JAIL)
}

PlayerSafety.PLAQUES.forEach { (door, window) ->
    on_obj_option(obj = door, option = 1) { player.openInterface(interfaceId = window, parent = 752, child = 13) }
    on_button(interfaceId = window, component = 2) { player.closeComponent(parent = 752, child = 13) }
}

suspend fun QueueTask.reportAbuse() {
    chatNpc("Should you find a player who acts in a way that breaks one of our rules, you should report them.")
    chatNpc("Reporting is very simple and easy to do. Simply click the Report button at the bottom of the screen.")
    chatNpc("First enter the player's name, then click on the offence that the player has committed.")
    chatNpc("Finally, you'll be given the option to temporarily ignore the player you've reported. That will last until you next log out.")
    chatPlayer("Thank you. I'll bear that in mind.")
}

on_npc_option(npc = GUARD, option = "Talk-to") {
    player.queue {
        if (player.attr[PlayerSafety.GUARD_TALKED] == true) {
            chatNpc("Hello again. Did you want me to tell you about the Report Abuse button?")
            if (options("Yes, please.", "No thanks.") == 1) reportAbuse()
            return@queue
        }
        chatNpc("Can I help you?")
        chatPlayer("I hope so. What is this place?")
        chatNpc("Above us is the Misthalin Training Centre of Excellence, where young adventurers are taught things that will help keep themselves safe.")
        chatNpc("They say that hidden away somewhere here is the entrance to the old jail, which no doubt has fabulous treasures for those willing to search for them.")
        chatNpc("Together they're called the Stronghold of Player Safety, for historical reasons.")
        chatPlayer("So what do you do?")
        chatNpc("I guard this stairway to make sure that prospective students are ready, and to explain the Report Abuse function.")
        player.attr[PlayerSafety.GUARD_TALKED] = true
        when (options("What is this Report Abuse thing?", "That's interesting. Goodbye.")) {
            1 -> {
                chatPlayer("What is this Report Abuse thing?")
                reportAbuse()
            }
            2 -> chatPlayer("That's interesting. Goodbye.")
        }
    }
}

// ---- the old jail ----

on_obj_option(obj = 29586, option = "Pull-back") {
    player.queue {
        messageBox("There appears to be a tunnel behind the poster.")
        player.moveTo(PlayerSafety.OLD_JAIL)
    }
}

// The rope of the old jail hangs in this crevice; whoever climbed out once can also go in here.
on_obj_option(obj = 29729, option = "Climb") {
    player.attr[PlayerSafety.ROPE_CLIMBED] = true
    player.moveTo(Tile(3077, 3462))
}
on_obj_option(obj = 29728, option = "Enter") {
    if (player.attr[PlayerSafety.ROPE_CLIMBED] == true) {
        player.moveTo(PlayerSafety.CREVICE)
    } else {
        player.message("You're not sure if you should go in there; perhaps you should find another way in.")
    }
}

fun pull(player: Player, down: Boolean) {
    player.lockingQueue {
        player.animate(if (down) ANIM_LEVER_DOWN else ANIM_LEVER_UP)
        wait(2)
        player.setVarbit(PlayerSafety.LEVER_VARBIT, if (down) 1 else 0)
        player.message(
            if (down) "You hear cogs and gears moving and a distant unlocking sound."
            else "You hear cogs and gears moving and the sound of heavy locks falling into place.",
        )
    }
}
on_obj_option(obj = 29730, option = "Pull") { pull(player, down = true) }
on_obj_option(obj = 29731, option = "Pull") { pull(player, down = false) }

on_obj_option(obj = 29624, option = "Open") {
    if (player.getVarbit(PlayerSafety.LEVER_VARBIT) == 0) {
        player.message("The door seems to be locked by some kind of mechanism.")
    } else {
        PlayerSafety.JAIL_DOORS[Tile(player.getInteractingGameObj().tile)]?.let { player.moveTo(it) }
    }
}

on_obj_option(obj = 29577, option = "Open") {
    if (!PlayerSafety.roomForChest(player)) {
        player.queue { messageBox("You don't have any room in your inventory for the treasure.") }
        return@on_obj_option
    }
    player.setVarbit(PlayerSafety.CHEST_VARBIT, 1)
    player.inventory.add(Items.COINS_995, PlayerSafety.COINS)
    PlayerSafety.CHEST_ITEMS.forEach { player.inventory.add(it, 1) }
    player.setVarbit(EmotesTab.SAFETY_FIRST_EMOTE_VARBIT, 1)
    player.queue {
        itemMessageBox(
            "You open the chest to find a large pile of gold, along with a pair of safety gloves and two antique lamps. Also in the chest is the " +
                "secret of the 'Safety First' emote.",
            item = Items.SAFETY_GLOVES,
        )
    }
}

on_obj_option(obj = 29578, option = "Search") {
    when {
        PlayerSafety.hasGloves(player) -> player.message("The chest is already open and empty.")
        player.inventory.isFull -> player.message("There are some gloves in the chest, but you have no space for them in your inventory.")
        else -> {
            player.inventory.add(Items.SAFETY_GLOVES, 1)
            player.message("You find another pair of gloves in the chest.")
        }
    }
}
