package gg.rsmod.plugins.content.quests.foundation.extra

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.*
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.*

/**
 * OSRS Wiki Fishing Contest. Contest flow from Darkan-727 FishingContest/BonzoFishingContestD (2009scape-530 agrees):
 * pay Bonzo 5gp, garlic in the pipe drives the Sinister stranger off the pipe spot, a red vine worm there catches
 * the giant carp, Bonzo swaps it for the trophy.
 */
object FishingContest : ShortQuest(
    name = "Fishing Contest", startPoint = "Speak to Austri east of White Wolf Mountain.",
    rewards = "1 Quest Point, 2,437 Fishing XP, access to the White Wolf Mountain passage.",
    pointReward = 1, questId = Varps.FISHING_CONTEST_PROGRESS, slot = 47,
    completedValue = 4, usesVarbits = false, startNpc = Npcs.AUSTRI,
    startNpcName = "Austri", startPlace = "east of White Wolf Mountain", startLocation = Tile(2876, 3483, 0),
) {
    override val ownSteps = true
    override val showStartedInList = true
    override val needs = QuestRequirements(skills = listOf(Skills.FISHING to 10))
    override val reward = QuestReward(Items.FISHING_TROPHY, xp = listOf(Skills.FISHING to 2_437.0),
        lines = listOf("2,437 Fishing XP", "Access to the White Wolf Mountain passage"))

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("Win the Hemenster fishing trophy for us", "and we can be friends. Bring a fishing rod,", "garlic and five coins to the contest.")
        if (options("I'll win the trophy.", "Not now.", title = "Start Fishing Contest?") != 1) return false
        ExtraQuests.reclaim(player, Items.FISHING_PASS)
        return true
    }

    override val steps = listOf(
        QuestStep(-1, listOf("Take a spade to the red vine in McGrubor's Wood."), listOf("I collected a red vine worm."),
            place = "the red vine in McGrubor's Wood", location = Tile(2631, 3500, 0),
            search = QuestSearch(Tile(2631, 3500, 0), "You dig by the red vine and find a red vine worm.",
                radius = 6, tools = listOf(Items.SPADE to 1), gives = listOf(Items.RED_VINE_WORM to 1)),
            tip = "Bring a spade; then a fishing rod, garlic and 5 coins to the contest."),
        QuestStep(Npcs.BONZO, listOf("Enter the contest, put garlic in the pipes and", "catch a giant carp by the pipes for Bonzo."), listOf("I won the fishing trophy."),
            place = "the Hemenster fishing contest", location = Tile(2641, 3437, 0),
            talk = {
                if (handIn(player)) {
                    chatNpc("Okay folks, time's up! Let's see who caught the biggest fish!")
                    chatNpc("We have a new winner! The heroic-looking person", "who was fishing by the pipes has caught", "the biggest carp! Here is the fishing trophy.")
                    FoundationQuests.offerNextStep(this, this@FishingContest, false)
                } else if (entered(player)) {
                    chatNpc("So how are you doing so far?")
                    chatPlayer("I think I might be able to find bigger fish...")
                } else {
                    chatNpc("Roll up, roll up! Enter the great Hemenster", "Fishing Contest! Only 5gp entrance fee!", "Use my Pay option to enter.")
                }
                false
            }),
        QuestStep(Npcs.AUSTRI, listOf("Return the fishing trophy to Austri or Vestri."), listOf("The dwarves accepted my trophy."),
            place = "east of White Wolf Mountain", location = startLocation,
            talk = {
                if (!ExtraQuests.take(player, Items.FISHING_TROPHY)) false
                else { chatNpc("You won! You're our friend now.", "You may use the passage beneath the mountain."); true }
            }),
    )

    /** Contest progress within step 2 (2009scape/Darkan DO_ROUNDS and the garlic attribute); saved, so a relog keeps it. */
    val ENTERED = AttributeKey<Boolean>(persistenceKey = "fishing_contest_entered")
    val PIPE_GARLIC = AttributeKey<Boolean>(persistenceKey = "fishing_contest_pipe_garlic")
    /** The spot by the pipes where the Sinister stranger stands (Darkan: npc 233 in region 10549; ours is spot 234 by the pipes). */
    val PIPE_SPOT = Tile(2637, 3444, 0)
    /** Where the player stands to put garlic in the wall pipe (Darkan-727 walkToAndExecute 2638,3445). */
    val PIPE_STAND = Tile(2638, 3445, 0)
    /** The pipe sits in the wall (no route to it): a click within this many tiles starts the walk to [PIPE_STAND]. */
    const val PIPE_APPROACH = 10
    /** Fishing spots of the contest platform (spawns_10549). */
    private val CONTEST_AREA_SW = Tile(2620, 3410, 0)
    private val CONTEST_AREA_NE = Tile(2645, 3450, 0)

    override fun onReset(player: Player) { player.attr.remove(ENTERED, PIPE_GARLIC) }

    fun entered(p: Player) = p.attr[ENTERED] == true
    fun garlicInPipe(p: Player) = p.attr[PIPE_GARLIC] == true

    suspend fun pay(task: QueueTask) {
        val p = task.player
        if (isFinished(p) || stage(p) >= 3) {
            p.message("You've already won the Fishing Competition and don't need to enter again.")
            return
        }
        if (entered(p)) {
            task.chatNpc("You've already paid, you don't need to pay me again!")
            return
        }
        if (stage(p) != 2) {
            task.chatNpc("You need a fishing contest pass from the dwarves", "and some bait before you can enter.")
            return
        }
        if (!enter(p)) {
            task.chatNpc("No pay, no play.")
            return
        }
        task.chatNpc("Marvelous! Ok, we've got all the fishermen!", "It's time to roll!")
        if (garlicInPipe(p)) {
            task.chatNpc("Actually, can I take the willow tree!?", npc = Npcs.SINISTER_STRANGER)
            task.chatNpc("Sure, ${p.username}, you go by the pipes...")
        } else {
            task.chatNpc("Your fishing competition spot is by the pipes.")
        }
    }

    /** Atomic entry, also used by the insufficient-coins and double-click regression tests. */
    fun enter(p: Player): Boolean {
        if (isFinished(p) || stage(p) != 2 || entered(p)) return false
        if (!p.inventory.contains(Items.FISHING_PASS)) {
            p.message("You need your fishing contest pass to enter.")
            return false
        }
        if (!ExtraQuests.take(p, Items.COINS_995, 5)) return false
        p.attr[ENTERED] = true
        return true
    }

    /** OSRS/Darkan: garlic in the pipe drives the vampyric Sinister stranger away from the pipe spot. */
    fun placeGarlic(p: Player): Boolean {
        if (isFinished(p) || stage(p) !in 1..2) {
            p.message("Nothing interesting happens.")
            return false
        }
        if (garlicInPipe(p)) {
            p.message("There is already garlic in the pipe.")
            return false
        }
        if (!ExtraQuests.take(p, Items.GARLIC)) return false
        p.attr[PIPE_GARLIC] = true
        p.message("You place the garlic in the pipe.")
        return true
    }

    enum class SpotResult { NORMAL, PAY_FIRST, STRANGER_SPOT, NEED_BAIT, CARP }

    /** What a Bait click on a contest spot does during step 2; NORMAL = the ordinary fishing skill. */
    fun spotResult(p: Player, spot: Tile): SpotResult {
        if (isFinished(p) || stage(p) != 2) return SpotResult.NORMAL
        if (spot.height != 0 || spot.x !in CONTEST_AREA_SW.x..CONTEST_AREA_NE.x || spot.z !in CONTEST_AREA_SW.z..CONTEST_AREA_NE.z) return SpotResult.NORMAL
        if (!entered(p)) return SpotResult.PAY_FIRST
        if (spot != PIPE_SPOT) return SpotResult.NORMAL
        if (!garlicInPipe(p)) return SpotResult.STRANGER_SPOT
        if (!p.inventory.contains(Items.FISHING_ROD) || !p.inventory.contains(Items.RED_VINE_WORM)) return SpotResult.NEED_BAIT
        return SpotResult.CARP
    }

    /** The red vine worm by the pipes catches the giant carp; one per contest. */
    fun catchCarp(p: Player): Boolean {
        if (spotResult(p, PIPE_SPOT) != SpotResult.CARP || p.inventory.contains(Items.RAW_GIANT_CARP)) return false
        if (p.inventory.freeSlotCount < 1 && p.inventory.getItemCount(Items.RED_VINE_WORM) > 1) {
            p.message("You don't have enough inventory space.")
            return false
        }
        if (!ExtraQuests.take(p, Items.RED_VINE_WORM)) return false
        p.inventory.add(Items.RAW_GIANT_CARP, 1)
        p.message("You catch a giant carp.")
        return true
    }

    /** Fishing.fish hook: true = the contest handled this Bait click, false = ordinary fishing. */
    suspend fun fishContest(task: QueueTask, spot: Npc): Boolean {
        val p = task.player
        when (spotResult(p, spot.tile)) {
            SpotResult.NORMAL -> return false
            SpotResult.PAY_FIRST -> task.chatNpc("Hey, you need to pay to enter the competition first!", "Only 5 coins for the entrance fee!", npc = Npcs.BONZO)
            SpotResult.STRANGER_SPOT -> {
                task.chatNpc("I think you will find that is my spot.", npc = Npcs.SINISTER_STRANGER)
                task.chatPlayer("Can't you go to another spot?")
                task.chatNpc("I like this place. I like to savour the aroma", "coming from these pipes.", npc = Npcs.SINISTER_STRANGER)
            }
            SpotResult.NEED_BAIT -> p.message("You need a fishing rod and a red vine worm to fish here.")
            SpotResult.CARP -> {
                p.message("You cast out your line.")
                p.animate(622)
                task.wait(4)
                p.animate(-1)
                if (catchCarp(p)) p.message("You think you might have a winner! Show it to Bonzo.")
            }
        }
        return true
    }

    /** Bonzo takes the giant carp and hands over the trophy; stage and trophy committed before any dialogue. */
    fun handIn(p: Player): Boolean {
        if (isFinished(p) || stage(p) != 2 || !entered(p) || !p.inventory.contains(Items.RAW_GIANT_CARP)) return false
        if (!ExtraQuests.take(p, Items.RAW_GIANT_CARP)) return false
        FoundationRewards.grant(p, Items.FISHING_TROPHY, 1)
        p.attr.remove(ENTERED)
        p.attr.remove(PIPE_GARLIC)
        FoundationQuests.completeStep(p, this, 2)
        return true
    }
}
