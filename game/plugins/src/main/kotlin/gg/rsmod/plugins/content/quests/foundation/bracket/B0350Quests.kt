package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.ShortQuest

/** PROJECT48: the mini-quests of combat bracket 3-50 (Q01-Q09), in the order of VOORTGANG.tsv. */
object B0350Quests {
    val ALL: List<ShortQuest> = listOf(ErnestTheChicken, GoblinDiplomacy, ShieldOfArrav, MerlinsCrystal, HolyGrail, NatureSpirit, AnimalMagnetism, FairyTaleI, FairyTaleII)

    /** Veronica and Professor Oddenstein stand in the world already (spawns_12340) but have no Talk-to plugin: only bound here. */
    val NPCS: List<BracketNpc> =
        listOf(
            BracketNpc(Npcs.VERONICA, null, gg.rsmod.game.model.Direction.NORTH_WEST, listOf("Thank you for rescuing Ernest.")),
            BracketNpc(Npcs.PROFESSOR_ODDENSTEIN, null, gg.rsmod.game.model.Direction.EAST, listOf("Be careful in here, there's lots of dangerous equipment.")),
            // Goblin Village (spawns_11830, no Talk-to plugin yet): the two generals.
            BracketNpc(Npcs.GENERAL_BENTNOZE_4493, null, gg.rsmod.game.model.Direction.SOUTH, listOf("Grr. Humans. What do you want?"), extra = { goblinGenerals() }),
            BracketNpc(Npcs.BARAEK, null, gg.rsmod.game.model.Direction.WEST, listOf("Furs! Fine furs! Best prices in Varrock!")),
            BracketNpc(Npcs.STRAVEN, null, gg.rsmod.game.model.Direction.NORTH, listOf("What do you want? I am busy.")),
            BracketNpc(Npcs.CHARLIE_THE_TRAMP, null, gg.rsmod.game.model.Direction.WEST, listOf("Got any spare change?")),
            BracketNpc(Npcs.KATRINE, null, gg.rsmod.game.model.Direction.NORTH, listOf("Who sent you?")),
            BracketNpc(Npcs.SIR_GAWAIN, null, gg.rsmod.game.model.Direction.NORTH, listOf("Good day to you!")),
            BracketNpc(
                Npcs.THE_LADY_OF_THE_LAKE, null, gg.rsmod.game.model.Direction.NORTH, listOf("The lake keeps what it keeps."),
                extra = { excaliburReclaim() },
            ),
            BracketNpc(Npcs.GALAHAD, null, gg.rsmod.game.model.Direction.NORTH, listOf("Welcome to my home. It's rare for me to have guests!")),
            BracketNpc(Npcs.FILLIMAN_TARLOCK, Tile(3440, 3336), gg.rsmod.game.model.Direction.SOUTH, listOf("Wooo... woo... the swamp is cold.")),
            BracketNpc(Npcs.ALICES_HUSBAND, Tile(3625, 3523, 0), gg.rsmod.game.model.Direction.EAST, listOf("Woo... the chickens are restless today.")),
            BracketNpc(Npcs.WITCH_5200, null, gg.rsmod.game.model.Direction.NORTH, listOf("Hello deary. Don't worry, I'm friendly.")),
            BracketNpc(Npcs.FAIRY_GODFATHER_11328, Tile(2449, 4430, 0), gg.rsmod.game.model.Direction.SOUTH, listOf("Yous just-a better keep-a your nose outa my business.", "I's da Godfather and I's da one who's inna charge here.")),
            BracketNpc(XNpcs.FAIRY_NUFF, Tile(2445, 4430, 0), gg.rsmod.game.model.Direction.SOUTH, listOf("Fairy Nuff at your service.")),
            BracketNpc(Npcs.MALIGNIUS_MORTIFER, null, gg.rsmod.game.model.Direction.NORTH, listOf("Enchantments are my trade.")),
            BracketNpc(XNpcs.FAIRY_VERY_WISE, Tile(2451, 4424, 0), gg.rsmod.game.model.Direction.SOUTH, listOf("Hush - the Fairy Queen needs rest.")),
            BracketNpc(XNpcs.FAIRY_QUEEN, Tile(2447, 4429, 0), gg.rsmod.game.model.Direction.SOUTH, listOf("Zanaris is quiet, thanks to you.")),
            BracketNpc(Npcs.COSMIC_BEING, Tile(2090, 4830, 0), gg.rsmod.game.model.Direction.SOUTH, listOf("I hope the beauty of my world brings you great joy.")),
            BracketNpc(Npcs.GENERAL_WARTFACE_4494, null, gg.rsmod.game.model.Direction.EAST, listOf("Bentnoze is wrong about everything. Everything!"), extra = { goblinGenerals() }),
        )
}


// Q01 Ernest the Chicken: B0350Ernest.kt (the full quest, QUESTS-VOLLEDIG/03)

// Q02 Goblin Diplomacy: B0350GoblinDiplomacy.kt (QUESTS-VOLLEDIG/04)

/**
 * ONTGR (Merlin's Crystal): Excalibur comes back from the Lady of the Lake for everybody who has the quest (played, given by the
 * bracket, or a legacy account) and holds no Excalibur anywhere - OSRS: the Lady returns a lost one. True when she spoke.
 */
private suspend fun QueueTask.excaliburReclaim(): Boolean {
    if (!gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Merlin's Crystal")) return false
    val held = player.inventory.contains(Items.EXCALIBUR) || player.bank.contains(Items.EXCALIBUR) || player.equipment.contains(Items.EXCALIBUR)
    if (held) return false
    chatNpc("You have lost Excalibur? It is yours by right.", "Take it back, and guard it better.", facialExpression = FacialExpression.CALM_TALK)
    FoundationRewards.grant(player, Items.EXCALIBUR, 1)
    return true
}

/**
 * ONTBREKEND O05: the two generals' standard OSRS dialogue (wiki Transcript:General_Bentnoze, 'Standard dialogue', one at random;
 * dialogue 1 needs Grubfoot and the Another Slice of H.A.M. ones need that quest - not built). Dialogue 5 only after Goblin Diplomacy.
 */
private suspend fun QueueTask.goblinGenerals(): Boolean {
    val b = Npcs.GENERAL_BENTNOZE_4493
    val w = Npcs.GENERAL_WARTFACE_4494
    val angry = FacialExpression.ANGRY
    val done = gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Goblin Diplomacy")
    when (player.world.random(if (done) 3 else 2)) {
        0 -> {
            chatNpc("What we do now Wartface?", npc = b, facialExpression = FacialExpression.CALM_TALK)
            chatNpc("Me dunno... maybe we change armour colour again.", npc = w, facialExpression = FacialExpression.CALM_TALK)
            chatNpc("Human, what colour you think best?", npc = b, facialExpression = FacialExpression.CALM_TALK)
            chatPlayer("What about brown?")
            chatNpc("Yeah brown is nice.", npc = w)
            chatNpc("Thanks human.", npc = b)
        }
        1 -> {
            chatNpc("Our soldiers need better weapons. We give them all warhammers!", npc = b, facialExpression = angry)
            chatNpc("No no give them battleaxes!", npc = w, facialExpression = angry)
            chatNpc("Axes stupid! They things you cut wood with!", npc = b, facialExpression = angry)
            chatNpc("But hammers things you put nails in wood with! At least axes sharp!", npc = w, facialExpression = angry)
            chatNpc("You not need sharp when you have strong goblin swinging big lump of iron!", npc = b, facialExpression = angry)
            chatPlayer("Do you want me to...")
            chatNpc("Shut up human, we sort this one out ourselves!", npc = w, facialExpression = angry)
        }
        2 -> {
            chatNpc("Me tell Mudknuckles make worm stew for dinner.", npc = w, facialExpression = FacialExpression.CALM_TALK)
            chatNpc("Me not like worm stew! Tell him make beetle pie!", npc = b, facialExpression = angry)
            chatNpc("Beetle pie give you wind! You smell bad enough already!", npc = w, facialExpression = angry)
        }
        else -> {
            chatNpc("Now you've solved our argument, we gotta think of something else to do.", npc = w, facialExpression = FacialExpression.CALM_TALK)
            chatNpc("Yep, we bored now.", npc = b, facialExpression = FacialExpression.CALM_TALK)
        }
    }
    return true
}
