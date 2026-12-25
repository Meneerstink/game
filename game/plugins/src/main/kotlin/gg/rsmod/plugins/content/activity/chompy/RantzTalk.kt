package gg.rsmod.plugins.content.activity.chompy

import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.extra.BigChompyBirdHunting

/** Rantz after Big Chompy Bird Hunting: the hats and a lost bow (OSRS Wiki Transcript:Rantz). */
object RantzTalk {
    private suspend fun QueueTask.rantz(vararg lines: String) = chatNpc(*lines, npc = Npcs.RANTZ)

    /** True when he had something to say (the quest is done). */
    suspend fun talk(task: QueueTask): Boolean {
        val p = task.player
        if (!BigChompyBirdHunting.isFinished(p)) return false
        with(task) {
            rantz("Hey deyr, t'anks for da chompy, it was scrumbly!")
            val lostBow = !ChompyHunting.hasBow(p) && !p.bank.contains(Items.OGRE_BOW)
            if (lostBow && options("I hear you're giving away free hats!", "I've lost the 'stabbie chucker'.") == 2) {
                BigChompyBirdHunting.offerBow(this)
                return true
            }
            chatPlayer("Hey, I hear you're giving away free hats!")
            rantz("Huh, dat's a true thing but you's godda be da good shooter wiv da stabbie chucker and stick lotsa chompies for da hatsie.")
            while (true) {
                when (options("What are the hats like?", "Can you show me the hats please?", "How many chompies do I have to stick?", "Can I have a hat please?", "Ok, thanks.")) {
                    1 -> {
                        chatPlayer("What are the hats like?")
                        rantz("Huh der is this many colours... ~ Rantz holds up six fingers. ~ And der is dis many different hatsies... ~ Rantz holds up three fingers. ~")
                    }
                    2 -> showHats()
                    3 -> {
                        chatPlayer("How many Chompies do I have to stick?")
                        rantz("We'll dat's da fing wiv da hatsies, dey's many hatsies for da many chompies dat you stick. But you's godda get at least this many for a hat. ~ Rantz flashes fingers at you, you think he means 30. ~")
                    }
                    4 -> { claim(); return true }
                    else -> { chatPlayer("Ok, thanks."); return true }
                }
            }
        }
        @Suppress("UNREACHABLE_CODE") return true
    }

    private suspend fun QueueTask.showHats() {
        rantz("Ok you's creature, here's da hatsies!", "~ Rantz shows you the hats. ~")
        val hats = ChompyHunting.HATS
        val pick = options(*(hats.map { "${it.title} Hat." } + "-- Close Hat Menu --").toTypedArray(), title = "*** Hat Menu ***")
        val hat = hats.getOrNull(pick - 1) ?: return
        itemMessageBox("${hat.title} hat. ${hat.feathers}. Kills : ${hat.kills}", hat.item)
    }

    private suspend fun QueueTask.claim() {
        val p = player
        chatPlayer("Can I have a hat please?")
        rantz("You's creature show me da bow den!")
        if (!ChompyHunting.hasBow(p)) {
            chatPlayer("Sorry Rantz, I don't have the bow.")
            rantz("Dat's da shame thing dat is! No flapper hat for you den!")
            return
        }
        itemMessageBox("You show Rantz the marks on your bow.", Items.OGRE_BOW)
        val kills = ChompyHunting.kills(p)
        val hats = ChompyHunting.claimable(p)
        when {
            kills == 0 -> rantz("Hey, yous creature needs to hunt da chompie  if you's wants der's flappy hat!")
            kills < ChompyHunting.HATS.first().kills -> rantz("Hey, yous creature needs to hunt more chompies if you's wants der's flappy hat!")
            hats.isEmpty() -> rantz("Sorry, but der's no new hats for you this time! Go shoot some more chompies.")
            else -> {
                rantz("Hey, you did good wiv da stabbie chucker, der's a flappy hat for ya.")
                for (hat in hats) {
                    if (!ChompyHunting.claim(p, hat)) {
                        rantz("You's person has too much junk for da flappy hat... Rantz keeps it insteads! ~ Rantz chuckles to himself. ~")
                        return
                    }
                    itemMessageBox("~ Rantz shows you a new hat that you can take as a reward for your chompy bird kill total. ~ This is the hat for ${hat.title} ~", hat.item)
                }
            }
        }
    }
}
