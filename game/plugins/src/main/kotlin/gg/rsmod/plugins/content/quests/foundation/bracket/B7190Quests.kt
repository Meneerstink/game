package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.npcs.TranscriptDialogue
import gg.rsmod.plugins.content.quests.foundation.ShortQuest

/** The npc's own OSRS conversation (npcs/TranscriptDialogue). */
private suspend fun QueueTask.ownWords(): Boolean = TranscriptDialogue.play(this, player.getInteractingNpc())

private suspend fun QueueTask.gnomeAfter(talk: suspend TreeGnomeTalk.() -> Unit): Boolean {
    if (!TreeGnomeVillage.isFinished(player)) return ownWords()
    TreeGnomeTalk.talk()
    return true
}

private suspend fun QueueTask.digSiteExaminer(): Boolean {
    if (!TheDigSite.isFinished(player)) return false
    with(DigSiteTalk) { examinerAfter() }
    return true
}

private suspend fun QueueTask.digSiteStudent(student: TheDigSite.Student): Boolean {
    with(DigSiteTalk) { if (TheDigSite.isFinished(player)) student(student, TheDigSite.TABLET) else studentIdle(student) }
    return true
}

private suspend fun QueueTask.digSiteWorkman(): Boolean {
    with(DigSiteTalk) { if (TheDigSite.isFinished(player)) workmanAfter() else workman() }
    return true
}

/** PROJECT48: the mini-quests of combat bracket 71-90 (Q17-Q26), in the order of VOORTGANG.tsv. */
object B7190Quests {
    val ALL: List<ShortQuest> = listOf(TreeGnomeVillage, TheGrandTree, MonkeyMadness, TrollStronghold, TheEyesOfGlouphrie, TheDigSite, HazeelCult, FightArena, EnakhrasLament, TempleOfIkov)

    val NPCS: List<BracketNpc> =
        listOf(
            // Tree Gnome Village: without quest business every gnome (and the warlord) has his own OSRS conversation.
            BracketNpc(Npcs.KING_BOLREN, null, Direction.SOUTH, listOf("The gnomes thank you for your help, friend."), extra = { ownWords() }),
            BracketNpc(Npcs.COMMANDER_MONTAI, null, Direction.SOUTH, listOf("The battle against the Khazard troops is far from over."), extra = { gnomeAfter { montaiWaits(TreeGnomeVillage.RETURN) } }),
            BracketNpc(Npcs.TRACKER_GNOME_1, null, Direction.SOUTH, listOf("Shh - the Khazard guards are not far from here."), extra = { gnomeAfter { tracker(TreeGnomeVillage.Tracker.HEIGHT, TreeGnomeVillage.RETURN) } }),
            BracketNpc(Npcs.TRACKER_GNOME_2, null, Direction.SOUTH, listOf("Leave before they find you."), extra = { gnomeAfter { tracker(TreeGnomeVillage.Tracker.Y, TreeGnomeVillage.RETURN) } }),
            BracketNpc(Npcs.TRACKER_GNOME_3, null, Direction.SOUTH, listOf("Hee hee!"), extra = { gnomeAfter { tracker(TreeGnomeVillage.Tracker.X, TreeGnomeVillage.RETURN) } }),
            BracketNpc(Npcs.REMSAI, null, Direction.SOUTH, listOf("Have a look around and enjoy."), extra = { ownWords() }),
            BracketNpc(Npcs.KHAZARD_WARLORD, null, Direction.SOUTH, listOf("Don't speak to me you insignificant wretch!"), extra = { ownWords() }),
            BracketNpc(Npcs.ELKOY, null, Direction.SOUTH, listOf("Have fun."), extra = { true.also { with(TreeGnomeTalk) { elkoy() } } }),
            BracketNpc(Npcs.HAZELMERE, null, Direction.SOUTH, listOf("Blah, blah...blah, blah.")),
            BracketNpc(Npcs.CHARLIE, TheGrandTree.CHARLIES_CELL, Direction.EAST, listOf("Let me out of here, will you?")),
            BracketNpc(Npcs.FOREMAN, null, Direction.SOUTH, listOf("The foreman is too busy to talk."), extra = { true.also { messageBox("The foreman is too busy to talk.") } }),
            BracketNpc(Npcs.DENULTH, null, Direction.SOUTH, listOf("Welcome back friend!")),
            BracketNpc(Npcs.GODRIC, null, Direction.SOUTH, listOf("I never want to see a troll again.")),
            BracketNpc(Npcs.DUNSTAN, null, Direction.SOUTH, listOf("Anvil work is honest work."), extra = { lawTalismanReclaim() }),
            BracketNpc(Npcs.ZOOKNOCK, null, Direction.SOUTH, listOf("Monkeys are fascinating creatures.")),
            BracketNpc(Npcs.AWOWOGEI, Tile(2803, 2764, 0), Direction.SOUTH, listOf("Ook ook.")),
            BracketNpc(Npcs.BRIMSTAIL, null, Direction.SOUTH, listOf("Hello adventurer, what can I do for you?"), extra = { crystalSawReclaim() }),
            // The Dig Site: posts of 2009scape npc_spawns; the students and workmen walk around (dig_site.plugin.kts). Doug's shaft lies twice in the cache.
            BracketNpc(Npcs.EXAMINER, Tile(3364, 3342, 0), Direction.SOUTH, listOf("Hello there."), extra = { digSiteExaminer() }),
            BracketNpc(Npcs.EXAMINER_4566, Tile(3360, 3343, 0), Direction.SOUTH, listOf("Hello there."), extra = { digSiteExaminer() }),
            BracketNpc(Npcs.EXAMINER_4567, Tile(3364, 3339, 0), Direction.SOUTH, listOf("Hello there."), extra = { digSiteExaminer() }),
            BracketNpc(Npcs.RESEARCHER, Tile(3365, 3333, 0), Direction.SOUTH, listOf("Hello there."), extra = { true.also { with(DigSiteTalk) { researcher() } } }),
            BracketNpc(Npcs.ARCHAEOLOGICAL_EXPERT, Tile(3355, 3333, 0), Direction.SOUTH, listOf("Good day to you."), extra = { true.also { with(DigSiteTalk) { expert() } } }),
            BracketNpc(Npcs.DOUG_DEEPING, Tile(3351, 9756, 0), Direction.SOUTH, listOf("Well, well... I have a visitor."), extra = { true.also { with(DigSiteTalk) { doug(0) } } }),
            BracketNpc(Npcs.DOUG_DEEPING, Tile(3351, 9820, 0), Direction.SOUTH, listOf("Well, well... I have a visitor.")),
            BracketNpc(Npcs.STUDENT, null, Direction.SOUTH, listOf("Hello there."), extra = { digSiteStudent(TheDigSite.Student.GREEN) }),
            BracketNpc(Npcs.STUDENT_616, null, Direction.SOUTH, listOf("Hello there."), extra = { digSiteStudent(TheDigSite.Student.ORANGE) }),
            BracketNpc(Npcs.STUDENT_617, null, Direction.SOUTH, listOf("Hello there."), extra = { digSiteStudent(TheDigSite.Student.PURPLE) }),
            BracketNpc(Npcs.DIGSITE_WORKMAN, null, Direction.SOUTH, listOf("Why hello there!"), extra = { digSiteWorkman() }),
            BracketNpc(Npcs.DIGSITE_WORKMAN_4564, null, Direction.SOUTH, listOf("Why hello there!"), extra = { digSiteWorkman() }),
            BracketNpc(Npcs.DIGSITE_WORKMAN_4565, null, Direction.SOUTH, listOf("Why hello there!"), extra = { digSiteWorkman() }),
            BracketNpc(Npcs.CURATOR_HAIG_HALEN, null, Direction.SOUTH, listOf("Welcome to the museum of Varrock.")),
            BracketNpc(Npcs.CERIL_CARNILLEAN, null, Direction.SOUTH, listOf("The family armour was our pride.")),
            BracketNpc(Npcs.CLIVET, Tile(2567, 9683, 0), Direction.SOUTH, listOf("You have no business here. Leave now.")),
            BracketNpc(Npcs.LADY_SERVIL, Tile(2566, 3199, 0), Direction.SOUTH, listOf("Hello there. My husband and son are resting while I wait for the cart fixer.")),
            BracketNpc(Npcs.KHAZARD_GUARD_254, null, Direction.SOUTH, listOf("I don't know you, stranger. Get off our land.")),
            BracketNpc(Npcs.JEREMY_SERVIL, null, Direction.SOUTH, listOf("I just want to go home.")),
            BracketNpc(Npcs.LAZIM, Tile(3191, 2926, 0), Direction.SOUTH, listOf("The desert is harsh, but it has its beauty.")),
            BracketNpc(Npcs.LAZIM, Tile(3127, 9325, 0), Direction.SOUTH, listOf("The temple is quiet at last.")),
            BracketNpc(Npcs.BONEGUARD_3140, Tile(3105, 9299, 1), Direction.SOUTH, listOf("...")),
            BracketNpc(Npcs.AKTHANAKOS, Tile(3105, 9297, 1), Direction.SOUTH, listOf("My brother and I are free.")),
            BracketNpc(Npcs.ENAKHRA, Tile(3104, 9286, 1), Direction.SOUTH, listOf("Leave me.")),
            BracketNpc(Npcs.LUCIEN_273, Tile(2573, 3321, 0), Direction.SOUTH, listOf("Keep your voice down."), extra = { with(IkovTalk) { innAfter() } }),
            BracketNpc(Npcs.LUCIEN, TempleOfIkov.LUCIENS_HOUSE, Direction.SOUTH, listOf("Not here."), extra = { with(IkovTalk) { homeAfter() } }),
            BracketNpc(Npcs.WINELDA, null, Direction.SOUTH, listOf("Hee hee hee."), extra = { with(IkovTalk) { wineldaAfter() } }),
            BracketNpc(Npcs.GUARDIAN_OF_ARMADYL, null, Direction.SOUTH, listOf("Armadyl watches over this temple.")),
            BracketNpc(Npcs.GUARDIAN_OF_ARMADYL_275, null, Direction.SOUTH, listOf("Armadyl watches over this temple.")),
        )
}
