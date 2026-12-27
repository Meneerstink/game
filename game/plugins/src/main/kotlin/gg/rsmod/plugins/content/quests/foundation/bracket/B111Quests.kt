package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestSearch
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

/**
 * PROJECT48: the mini-quests of combat bracket 111+ (Q34-Q40), in the order of VOORTGANG.tsv.
 * Npcs that already have a Talk-to plugin or a QuestNpcPost are NOT listed here (their handler calls FoundationQuests.talk first).
 */
object B111Quests {
    val ALL: List<ShortQuest> = listOf(BlackKnightsFortress, MurderMystery, JunglePotion, ShiloVillage, OneSmallFavour, ATailOfTwoCats, DeviousMinds, SecretsOfTheNorth, MakingFriendsWithMyArm, TheGeneralsShadow, HisFaithfulServants, RecipeForDisaster)

    val NPCS: List<BracketNpc> =
        B111Rfd.NPCS + listOf(
            BracketNpc(Npcs.MURPHY, null, Direction.SOUTH, listOf("Well hello my brave adventurer.")),
            // PROJECT48 X4-X6: Making Friends with My Arm, The General's Shadow, His Faithful Servants.
            BracketNpc(Npcs.BURNTMEAT, null, Direction.SOUTH, listOf("Hmm? What human do in troll kitchen?", "Burntmeat tired of cooking goats. Human look tasty.")),
            BracketNpc(Npcs.MY_ARM, null, Direction.SOUTH, listOf("My Arm is a happy troll.")),
            BracketNpc(Npcs.GENERAL_KHAZARD, Tile(2723, 3622, 0), Direction.SOUTH, listOf("Wooo... the Shadow Realm is cold.")),
            BracketNpc(Npcs.SIN_SEER, Tile(2700, 3475, 1), Direction.SOUTH, listOf("Augh! Your sins! They BLIND me!")),
            BracketNpc(Npcs.SCOUT, Tile(2826, 3066, 0), Direction.SOUTH, listOf("Wooo...")),
            BracketNpc(Npcs.SCOUT_5568, Tile(2461, 3374, 0), Direction.SOUTH, listOf("Wooo...")),
            BracketNpc(Npcs.SCOUT_5569, Tile(3072, 3344, 0), Direction.SOUTH, listOf("Wooo...")),
            BracketNpc(Npcs.SCOUT_5570, Tile(3303, 3110, 0), Direction.SOUTH, listOf("Wooo...")),
            BracketNpc(Npcs.STRANGE_OLD_MAN, null, Direction.SOUTH, listOf("Heh heh heh.")),
            // Q41 Secrets of the North: the guard and the barman stand in the world already; Hazeel, Claus and Big Fish get a post.
            BracketNpc(Npcs.GUARD_887, null, Direction.SOUTH, listOf("Move along. Nothing to see at the mansion.")),
            BracketNpc(Npcs.ANGOR, null, Direction.NORTH, listOf("What can I get you?"), extra = { FightArena.angorBar(this) }), // QUESTS-VOLLEDIG 12: the bar
            BracketNpc(Npcs.HAZEEL, Tile(2607, 9673, 0), Direction.SOUTH, listOf("The north remembers its masters.")),
            BracketNpc(Npcs.CLAUS_THE_CHEF, Tile(2570, 9668, 0), Direction.SOUTH, listOf("Mind the pots, they are hot.")),
            BracketNpc(SotnNpcs.BIG_FISH, Tile(2868, 3938, 0), Direction.SOUTH, listOf("Blub.")),
            BracketNpc(Npcs.TRAIBORN, null, Direction.SOUTH, listOf("Ello young thingummywut.")),
            BracketNpc(Npcs.DORIS, null, Direction.SOUTH, listOf("Hello again dearie. How are you doing?")),
            BracketNpc(Npcs.SIR_AMIK_VARZE, null, Direction.SOUTH, listOf("Hello, friend!")),
            BracketNpc(Npcs.GUARD_812, MurderMystery.GUARD_POST, Direction.SOUTH, listOf("I'm on duty at the moment."), extra = { MurderMystery.afterwards(this, Npcs.GUARD_812) }),
            BracketNpc(Npcs.POISON_SALESMAN, null, Direction.SOUTH, listOf("Poisons for every occasion, friend."), extra = { MurderMystery.afterwards(this, Npcs.POISON_SALESMAN) }),
            BracketNpc(Npcs.MOSOL_REI, null, Direction.SOUTH, listOf("Shilo Village is a sad place, bwana.")),
            BracketNpc(Npcs.YANNI_SALIKA, null, Direction.SOUTH, listOf("Greetings Bwana! My name is Yanni and I buy and sell antiques.")),
            BracketNpc(Npcs.JUNGLE_FORESTER, null, Direction.SOUTH, listOf("The jungle is full of things that bite.")),
            BracketNpc(Npcs.UNFERTH, Tile(2920, 3559, 0), Direction.SOUTH, listOf("It's just not the same without Bob around.")),
            BracketNpc(Npcs.HILD, null, Direction.SOUTH, listOf("Burthorpe is a fine place to live.")),
            BracketNpc(Npcs.BOB_2635, Tile(2917, 3561, 0), Direction.SOUTH, listOf("Meow.")),
            BracketNpc(Npcs.APOTHECARY, null, Direction.SOUTH, listOf("I am the Apothecary. I brew potions.")),
            BracketNpc(Npcs.MONK_803, Tile(3406, 3492, 0), Direction.SOUTH, listOf("Greetings traveller.")),
            BracketNpc(Npcs.HIGH_PRIEST, null, Direction.SOUTH, listOf("Welcome to the church of Entrana.")),
            BracketNpc(Npcs.SIR_TIFFY_CASHIEN, null, Direction.SOUTH, listOf("Good day. Falador's park is lovely.")),
            BracketNpc(Npcs.TRUFITUS, null, Direction.SOUTH, listOf("My greatest respects Bwana, I have communed with my gods and the future", "looks good for my people.")),
        )
}
