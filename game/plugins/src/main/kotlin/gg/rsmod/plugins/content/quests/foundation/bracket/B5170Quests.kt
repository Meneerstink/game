package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.ShortQuest

/** PROJECT48: the mini-quests of combat bracket 51-70 (Q10-Q16), in the order of VOORTGANG.tsv. */
object B5170Quests {
    val ALL: List<ShortQuest> = listOf(FremennikTrials, FremennikIsles, PlagueCity, Biohazard, UndergroundPass, Regicide, RovingElves, FremennikExiles)

    val NPCS: List<BracketNpc> =
        listOf(
            BracketNpc(Npcs.BRUNDT_THE_CHIEFTAIN, null, Direction.SOUTH, listOf("Rellekka is a proud town.")),
            BracketNpc(Npcs.FREYGERD, null, Direction.SOUTH, listOf("Mind the fish, they bite.")),
            BracketNpc(Npcs.SIGLI_THE_HUNTSMAN, null, Direction.SOUTH, listOf("A good hunter reads the tracks.")),
            BracketNpc(Npcs.THORVALD_THE_WARRIOR, null, Direction.SOUTH, listOf("Strength wins the day.")),
            BracketNpc(Npcs.MANNI_THE_REVELLER, null, Direction.SOUTH, listOf("Hello there, friend!"), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.SIGMUND_THE_MERCHANT, null, Direction.SOUTH, listOf("Hello again."), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.SWENSEN_THE_NAVIGATOR, null, Direction.SOUTH, listOf("Hello."), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.PEER_THE_SEER, null, Direction.SOUTH, listOf("The spirits are quiet today."), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.ASKELADDEN, null, Direction.SOUTH, listOf("Hello, outerlander."), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.LALLI, null, Direction.SOUTH, listOf("Human go away!"), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.YRSA, null, Direction.SOUTH, listOf("Welcome to my shop."), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.FISHERMAN_1302, null, Direction.SOUTH, listOf("Hello there."), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.SKULGRIMEN, null, Direction.SOUTH, listOf("Hello again."), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.COUNCIL_WORKMAN, null, Direction.SOUTH, listOf("Back to work for me."), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.SAILOR, null, Direction.SOUTH, listOf("Hello there."), extra = { gg.rsmod.plugins.content.npcs.TranscriptDialogue.play(this, player.getInteractingNpc()) }),
            BracketNpc(Npcs.EDMOND, null, Direction.SOUTH, listOf("Ah hello. Thank you again for rescuing my daughter.")),
            BracketNpc(Npcs.ALRENA, null, Direction.SOUTH, listOf("I worry about Elena every day.")),
            BracketNpc(
                Npcs.BRAVEK, null, Direction.SOUTH, listOf("My head hurts! I'll speak to you another day..."),
                extra = { afterPlagueCity("Thanks again for the hangover cure.") },
            ),
            // Elena already sits in her cell (spawns_10135, 715 shows 3215 until she is free).
            BracketNpc(Npcs.ELENA_3215, null, Direction.SOUTH, listOf("Please get me out of here!")),
            BracketNpc(Npcs.CLERK, null, Direction.SOUTH, listOf("Welcome to the Civic Office of West Ardougne.")),
            BracketNpc(Npcs.JETHICK, null, Direction.SOUTH, listOf("Hello. We don't get many newcomers around here.")),
            BracketNpc(
                Npcs.TED_REHNISON, null, Direction.SOUTH, listOf("Go away. We don't want any."),
                extra = { afterPlagueCity("Elena is safe? She helped us a lot.") },
            ),
            BracketNpc(
                Npcs.MARTHA_REHNISON, null, Direction.SOUTH, listOf("Go away. We don't want any."),
                extra = { afterPlagueCity("Elena is safe? She helped us a lot.") },
            ),
            BracketNpc(
                Npcs.MILLI_REHNISON, null, Direction.SOUTH, listOf("Mum says I can't talk to strangers."),
                extra = { afterPlagueCity("Thank you for saving Elena!") },
            ),
            BracketNpc(Npcs.MOURNER_3216, null, Direction.SOUTH, listOf("Stay away. This house is full of the plague.")),
            BracketNpc(Npcs.MOURNER_717, null, Direction.SOUTH, listOf("Stay away. This house is full of the plague.")),
            BracketNpc(Npcs.JERICO, null, Direction.SOUTH, listOf("Hello. Mind the pigeons.")),
            BracketNpc(Npcs.OMART, null, Direction.SOUTH, listOf("Hello.")),
            BracketNpc(Npcs.KILRON, null, Direction.SOUTH, listOf("Hello. Keep your head down in this city.")),
            BracketNpc(Npcs.CHEMIST, null, Direction.SOUTH, listOf("Sorry, I'm afraid we are just closing.")),
            BracketNpc(Npcs.HOPS, null, Direction.SOUTH, listOf("Hello. Hic! I'm waiting for an errand.")),
            BracketNpc(Npcs.CHANCY, null, Direction.SOUTH, listOf("Hello! Care for a game of chance?")),
            BracketNpc(Npcs.DA_VINCI, null, Direction.SOUTH, listOf("Hello. I'm looking for inspiration.")),
            BracketNpc(Npcs.HOPS_341, null, Direction.SOUTH, listOf("Hic! This inn has lovely beer.")),
            BracketNpc(Npcs.CHANCY_339, null, Direction.SOUTH, listOf("My luck is about to change, I can feel it.")),
            BracketNpc(Npcs.DA_VINCI_337, null, Direction.SOUTH, listOf("The light in this inn is terrible.")),
            BracketNpc(Npcs.GUARD_368, null, Direction.SOUTH, listOf("Move along, please.")),
            BracketNpc(Npcs.GUIDORS_WIFE, null, Direction.SOUTH, listOf("Hello. I'm busy looking after my husband.")),
            BracketNpc(Npcs.GUIDOR, null, Direction.SOUTH, listOf("Hello. I feel much better now.")),
            BracketNpc(Npcs.KING_LATHAS, null, Direction.SOUTH, listOf("Leave me citizen. I'm far too busy to talk.")),
            BracketNpc(Npcs.KOFTIK, Tile(2438, 3313, 0), Direction.SOUTH, listOf("Hello adventurer, how's things?")),
            BracketNpc(Npcs.ELF_TRACKER, null, Direction.SOUTH, listOf("How goes it?")),
            BracketNpc(Npcs.LORD_IORWERTH, Tile(2204, 3252, 0), Direction.SOUTH, listOf("Sorry, can't stop to talk. So much to do, so little time.")),
            BracketNpc(Npcs.GENERAL_HINING, null, Direction.SOUTH, listOf("Good day adventurer.")),
            BracketNpc(Npcs.ISLWYN, null, Direction.SOUTH, listOf("The forest remembers.")),
            BracketNpc(Npcs.ELUNED_2376, Tile(2292, 3141, 0), Direction.SOUTH, listOf("Sorry, I can't stop to talk.")),
            BracketNpc(Npcs.MORD_GUNNARS, null, Direction.SOUTH, listOf("Hail the conquering hero!")),
            BracketNpc(Npcs.KING_GJUKI_SORVOTT_IV, null, Direction.SOUTH, listOf("Jatizso stands proud.")),
            BracketNpc(
                Npcs.MAWNIS_BUROWGAR_5503, null, Direction.SOUTH, listOf("Neitiznot stands proud."),
                extra = { helmReclaim() },
            ),
            BracketNpc(Npcs.THORKEL_SILKBEARD, null, Direction.SOUTH, listOf("The king is busy. The king is always busy.")),
            BracketNpc(Npcs.SLUG_HEMLIGSSEN, null, Direction.SOUTH, listOf("Shh. I'm not here.")),
            BracketNpc(Npcs.THAKKRAD_SIGMUNDSON_5506, null, Direction.SOUTH, listOf("I can cure your yak-hides, for a small fee.")),
            BracketNpc(Npcs.FRIDLEIF_SHIELDSON_5505, null, Direction.SOUTH, listOf("Welcome to Neitiznot.")),
            BracketNpc(Npcs.FLOSI_DALKSSON, null, Direction.SOUTH, listOf("Fresh fish! Well, fish.")),
            BracketNpc(Npcs.KEEPA_KETTILON, null, Direction.SOUTH, listOf("Hungry? Have a look at what I cooked.")),
            BracketNpc(Npcs.VANLIGGA_GASTFRIHET, Tile(2404, 3813, 0), Direction.SOUTH, listOf("Welcome. Keep your voice down about the yak produce.")),
            BracketNpc(Npcs.SKULI_MYRKA, null, Direction.SOUTH, listOf("My weapons are the best on this isle.")),
            BracketNpc(Npcs.RAUM_URDASTEIN, null, Direction.SOUTH, listOf("Armour? You have come to the right place.")),
            BracketNpc(Npcs.HRING_HRING, null, Direction.SOUTH, listOf("Ore, straight out of our own mine.")),
            BracketNpc(Npcs.BORK_SIGMUNDSON, Tile(2397, 10294, 1), Direction.SOUTH, listOf("The trolls have been quiet since their king fell.")),
        )
}

private suspend fun QueueTask.afterPlagueCity(line: String): Boolean {
    if (!PlagueCity.isFinished(player)) return false
    chatNpc(line, facialExpression = FacialExpression.HAPPY)
    return true
}

/**
 * ONTGR (The Fremennik Isles): after the quest Mawnis Burowgar sells additional Helms of Neitiznot for 50,000 coins (OSRS Wiki).
 * True when he spoke (offer taken or declined).
 */
private suspend fun QueueTask.helmReclaim(): Boolean {
    if (!gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "The Fremennik Isles")) return false
    chatNpc("Another Helm of Neitiznot? They cost 50,000 coins.", facialExpression = FacialExpression.CALM_TALK)
    if (options("Buy a helm (50,000 coins).", "No thanks.", title = "Helm of Neitiznot") != 1) return true
    if (player.inventory.getItemCount(Items.COINS_995) < 50_000) {
        chatNpc("You do not have 50,000 coins.", facialExpression = FacialExpression.SAD)
        return true
    }
    player.inventory.remove(Items.COINS_995, 50_000)
    FoundationRewards.grant(player, Items.HELM_OF_NEITIZNOT, 1)
    chatNpc("Wear it with pride.", facialExpression = FacialExpression.HAPPY)
    return true
}
