package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.bracket.GrandTreeTalk.pick
import gg.rsmod.plugins.content.quests.foundation.bracket.GrandTreeTalk.play

/**
 * QUESTS-VOLLEDIG 16: the conversations of Temple of Ikov (donor 2009scape kandarin/quest/templeofikov: LucienDialogue, WineldaDialogue,
 * GuardianOfArmadylDialogue, LucienEndingDialogue). A line is the npc's own, ">" the player's, "#" a message box, "!" the npc in anger.
 */
object IkovTalk {
    // ------------------------------------------------------------------------------------------------ Lucien at the Flying Horse Inn

    suspend fun QueueTask.lucienIntro(): Boolean {
        val lucien = Npcs.LUCIEN_273
        play(lucien, "I seek a hero to go on an important mission!")
        when (pick("I'm a mighty hero!", "Yep, lots of heroes about these days.")) {
            1 -> play(lucien, "I require the Staff of Armadyl. It is in the deserted Temple of Ikov, near Hemenster, north east of here.", "Take care hero! There is a dangerous monster somewhere in the temple!")
            2 -> {
                play(lucien, "Well, if you see any be sure to point them in my direction.")
                return false
            }
            else -> return false
        }
        while (true) {
            when (pick("Why can't you get it yourself?", "That sounds like a laugh!", "Oh no! Sounds far too dangerous!", "What's the reward?!", title = "Start the Temple of Ikov quest?")) {
                1 -> play(lucien, "The guardians of the Staff of Armadyl fear me!", "They have set up a magical barrier which even my power cannot overcome!")
                2 -> break
                3 -> {
                    play(lucien, "!Wimp! Call yourself a hero?! My daughter is more a hero than you!")
                    return false
                }
                4 -> play(lucien, "I see you are the mercenary type.", ">It's a living.", "I will reward you well if you bring me the staff.")
                else -> return false
            }
        }
        play(
            lucien,
            "It's not as easy as it sounds. The monster can only be killed with a weapon of ice. There are many other dangers.",
            ">I'm up for it!",
            "Take this pendant. Without it you will not be able to enter the Chamber of Fear.",
        )
        FoundationRewards.grant(player, Items.PENDANT_OF_LUCIEN, 1)
        itemMessageBox("Lucien has given you a pendant!", Items.PENDANT_OF_LUCIEN)
        play(lucien, "I cannot stay here much longer.", "I will be west of the Grand Exchange in Varrock. I have a small holding up there.")
        return true
    }

    suspend fun QueueTask.lucienAtTheInn() {
        val lucien = Npcs.LUCIEN_273
        play(lucien, "!I told you not to meet me here again!")
        if (TempleOfIkov.owns(player, Items.PENDANT_OF_LUCIEN)) {
            play(lucien, ">Sorry! Can you remind me of my mission?", "My patience grows thin hero!", "I need the Staff of Armadyl. It's in the Temple of Ikov, near Hemenster, north east of here.", ">I'm up for it!")
        } else {
            play(lucien, ">I've lost the pendant you gave me.", "!Imbecile!")
            pendantAgain()
        }
    }

    suspend fun QueueTask.lucienAfter() {
        val lucien = Npcs.LUCIEN_273
        play(lucien, ">I thought I killed you?!", "Ha! Ha! Ha!", "You can not kill me human!")
        if (TempleOfIkov.owns(player, Items.PENDANT_OF_LUCIEN)) return
        play(lucien, ">I've lost the pendant you gave me.", "Have another, it will remind you of my power!")
        pendantAgain()
    }

    private suspend fun QueueTask.pendantAgain() {
        FoundationRewards.grant(player, Items.PENDANT_OF_LUCIEN, 1)
        itemMessageBox("Lucien has given you another pendant!", Items.PENDANT_OF_LUCIEN)
    }

    // ------------------------------------------------------------------------------------------------ Winelda

    /** True when the witch has her roots: the step counts and she takes the player over ([TempleOfIkov.afterStep]). */
    suspend fun QueueTask.winelda(): Boolean {
        val witch = Npcs.WINELDA
        if (TempleOfIkov.metWinelda(player)) {
            play(witch, "Have you got roots for poor Winelda?")
            val roots = player.inventory.getItemCount(Items.LIMPWURT_ROOT)
            if (roots == 0) {
                play(witch, ">How many did you need again?", "We needs 20 Limpwurt roots for pot.")
                return false
            }
            if (roots < TempleOfIkov.ROOTS) {
                play(witch, ">I've got some limpwurt roots!", "We needs 20 rooteses!")
                return false
            }
            play(witch, ">Yes, I've got them.")
            if (!player.inventory.remove(Items.LIMPWURT_ROOT, TempleOfIkov.ROOTS, assureFullRemoval = true).hasSucceeded()) return false
            itemMessageBox("You give Winelda the limpwurt roots.", Items.LIMPWURT_ROOT)
            return true
        }
        play(witch, "Hehe! We see you're in a pickle!", "Wants to be getting over the nasty lava do we?")
        when (pick("Nah, not bothered!", "Yes we do!", "Yes I do!")) {
            1 -> {
                play(witch, "Hehe! Ye'll come back! They always come back!")
                return false
            }
            2 -> play(witch, "Mocking us are we? Clever one aren't we?")
            3 -> Unit
            else -> return false
        }
        play(
            witch,
            "I'm knowing some magic trickesses! I could get over easy as that!",
            "Don't tell them! They always come! They pester poor Winelda!",
            ">If you're such a great witch, get me over!",
            "See! They pester Winelda!",
            ">I can do something for you!",
            "Good! Don't pester! Help!",
            "Get Winelda 20 limpwurt roots for my pot.",
            "Then we shows them some magic!",
        )
        TempleOfIkov.meetWinelda(player)
        return false
    }

    suspend fun QueueTask.wineldasMagic() {
        play(Npcs.WINELDA, "Good! Good! My potion is nearly ready! Bubble, bubble, toil and trouble!", "Now we shows them ours magic! Hold on tight!")
        player.moveTo(TempleOfIkov.ACROSS_THE_LAVA) // NOT-QUEST-TRAVEL: over the lava inside the temple
    }

    suspend fun QueueTask.wineldaAgain() {
        play(Npcs.WINELDA, ">Hi again. Could you do the honours again please?", "Certainly! We helps those that helps poor Winelda!")
        player.moveTo(TempleOfIkov.ACROSS_THE_LAVA) // NOT-QUEST-TRAVEL: over the lava inside the temple
    }

    // ------------------------------------------------------------------------------------------------ the Guardians of Armadyl

    private fun QueueTask.fight(): Boolean {
        player.getInteractingNpc().attack(player)
        return false
    }

    private fun QueueTask.self(): Int = player.getInteractingNpc().id

    /** The guardians' side: true when the player takes their pendant and turns against Lucien. */
    suspend fun QueueTask.guardian(): Boolean {
        val npc = self()
        if (TempleOfIkov.wears(player, Items.PENDANT_OF_LUCIEN)) {
            play(npc, "!Thou is a foul agent of Lucien! Such an agent must die!")
            return fight()
        }
        play(npc, "Thou hast ventured deep into the tunnels, you have reached the temple of our master. It is many ages since a pilgrim has come here.")
        when (pick("I seek the Staff of Armadyl.", "Out of my way fool!", "What are your kind and what are you doing here?")) {
            1 -> {
                play(npc, "We are the guardians of the staff, our fathers were guardians and our fathers' fathers before that. Why dost thou seek it?")
                when (pick("Lucien will give me a grand reward for it!", "Give it to me!", "I collect rare and powerful artefacts.")) {
                    1 -> play(npc, "Thou art working for that spawn of evil?! Fool! You must be cleansed to save your soul!")
                    2 -> {
                        play(npc, "!The staff is sacred! You will not have it!")
                        return fight()
                    }
                    3 -> {
                        play(npc, "!Your worldly greed has darkened your soul!")
                        return fight()
                    }
                    else -> return false
                }
            }
            2 -> {
                play(npc, "I may be a fool but I will not step aside!")
                when (pick("Why not?!", "Then you must die!", "You're right, I will go now.")) {
                    1 -> play(npc, "Only members of our order are allowed to handle the staff.")
                    2 -> return fight()
                    3 -> play(npc, "That is a wise decision. Stay a while and let your soul be cleansed!")
                }
                return false
            }
            3 -> if (!kind(npc)) return false
            else -> return false
        }
        return cleansed(npc)
    }

    /** Who they are; true when the talk comes to Lucien. */
    private suspend fun QueueTask.kind(npc: Int): Boolean {
        play(npc, "We are the Guardians of Armadyl. We have kept the temple safe for many ages. The evil in the dungeons seek what lies here. The Mahjarrat are the worst.")
        when (pick("What is the Armadyl?", "Who are the Mahjarrat?", "Wow! You must be really old!")) {
            1 -> {
                play(npc, "Armadyl is the god we serve. We have been charged with guarding his sacred artifacts until he requires them.")
                when (pick("Ah ok, thanks.", "Someone told me there were only three gods.", said = mapOf("Someone told me there were only three gods." to "Someone told me there were only three gods. Saradomin, Zamorak and Guthix."))) {
                    1 -> play(npc, "Go in peace.")
                    2 -> play(npc, "Saradominists. Bleh. They only acknowledge those three. There are at least twenty gods!")
                }
            }
            2 -> {
                play(
                    npc,
                    "They are ancient and powerful beings! They are very evil! It is said that they once dominated this plane of existence, Zamorak was supposedly of their blood.",
                    "Some still have presence in this world in their liche forms. Mahjarrat such as Lucien and Azzanadra would become very powerful if they came into possession of the staff.",
                )
                when (pick("Did you say Lucien?", "I hope you're doing a good job then!", said = mapOf("Did you say Lucien?" to "Did you say Lucien? It was Lucien that asked me to get the staff!"))) {
                    1 -> {
                        play(npc, "You are a fool to be working for Lucien! Your soul must be cleansed to save you!")
                        return true
                    }
                    2 -> play(npc, "Do not fear! We are devoted to our charge!")
                }
            }
            3 -> play(npc, "!No! I am not old! My family has guarded the staff for many generations.")
        }
        return false
    }

    private suspend fun QueueTask.cleansed(npc: Int): Boolean {
        when (
            pick(
                "How dare you call me a fool!",
                "I just thought of something I must do!",
                "You're right, it's time for my yearly bath.",
                said = mapOf("How dare you call me a fool!" to "How dare you call me a fool! I will work for whom I want!"),
            )
        ) {
            1 -> {
                play(npc, "!We must cleanse the temple!")
                return fight()
            }
            2 -> {
                play(npc, "!An agent of evil cannot be allowed to leave!")
                return fight()
            }
            3 -> Unit
            else -> return false
        }
        play(
            npc,
            "#The guardian splashes holy water over you.",
            "You have been cleansed!",
            "Lucien must not get hold of the staff! He would become too powerful!",
            "Hast thou come across the undead necromancer? It was he that raised an army of the undead against Varrock a generation ago. If you know where he is you can help us.",
        )
        when (pick("Ok! I'll help!", "No! I shall not turn against my employer!", "I need time to think.")) {
            1 -> play(npc, "So he is close by?", ">Yes!", "He must be gaining in power again. If you can defeat him he will be banished from this plane for a while. You will need this pendant to attack him.")
            2 -> {
                play(npc, "!Fool! You will die for your sins!")
                return fight()
            }
            3 -> {
                play(npc, "Linger a while and be at peace.")
                return false
            }
            else -> return false
        }
        pendant()
        // The step is completed here, with the choice that belongs to it.
        TempleOfIkov.choose(player, TempleOfIkov.FOR_ARMADYL)
        return false
    }

    private suspend fun QueueTask.pendant() {
        FoundationRewards.grant(player, Items.ARMADYL_PENDANT, 1)
        itemMessageBox("The guardian has given you a pendant.", Items.ARMADYL_PENDANT)
    }

    suspend fun QueueTask.guardianWaits(stage: Int) {
        val npc = self()
        when {
            stage == TempleOfIkov.TEMPLE -> guardian()
            TempleOfIkov.wears(player, Items.PENDANT_OF_LUCIEN) -> {
                play(npc, "!Thou is a foul agent of Lucien! Such an agent must die!")
                fight()
            }
            stage != TempleOfIkov.LUCIEN || TempleOfIkov.endingOf(player) != TempleOfIkov.FOR_ARMADYL -> play(npc, "Go in peace.")
            TempleOfIkov.owns(player, Items.ARMADYL_PENDANT) -> play(npc, "Lucien must not get hold of the staff! He would become too powerful!")
            else -> {
                play(npc, ">I have lost the pendant you gave me.")
                pendant()
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ Lucien at home

    /** True when Lucien gets the staff. */
    suspend fun QueueTask.lucienAtHome(): Boolean {
        val lucien = Npcs.LUCIEN
        play(lucien, "Have you got the Staff of Armadyl yet?")
        if (!player.inventory.contains(Items.STAFF_OF_ARMADYL)) {
            play(lucien, ">No, not yet.")
            return false
        }
        if (pick("Yes! Here it is.", "No, not yet.") != 1) return false
        itemMessageBox("You give Lucien the Staff of Armadyl.", Items.STAFF_OF_ARMADYL)
        play(
            lucien,
            "Muhahahhahahaha!",
            "I can feel the power of the staff running through me! I will be more powerful and they shall bow down to me!",
            "I suppose you want your reward? I shall grant you much power!",
        )
        return player.inventory.remove(Items.STAFF_OF_ARMADYL).hasSucceeded()
    }

    suspend fun QueueTask.lucienNotYet() = play(Npcs.LUCIEN, "Have you got the Staff of Armadyl yet?", ">No, not yet.")

    suspend fun QueueTask.lucienFalls() = play(Npcs.LUCIEN, "!You have defeated me for now! I shall reappear in the North!")

    // ------------------------------------------------------------------------------------------------ without quest business

    /** Lucien at the inn: only the finished quest gives him these words. */
    suspend fun QueueTask.innAfter(): Boolean {
        if (!TempleOfIkov.isFinished(player)) return false
        lucienAfter()
        return true
    }

    suspend fun QueueTask.homeAfter(): Boolean {
        if (TempleOfIkov.isFinished(player)) {
            player.message("You feel that fighting this individual will be of little practical use.")
            player.message("You have completed the Temple of Ikov quest.")
        } else {
            play(Npcs.LUCIEN, "Not here. Meet me at the Flying Horse Inn in East Ardougne.")
        }
        return true
    }

    suspend fun QueueTask.wineldaAfter(): Boolean {
        if (!TempleOfIkov.isFinished(player)) return false
        wineldaAgain()
        return true
    }
}
