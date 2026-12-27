package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.QuestLamp
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestSearch
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

/**
 * PROJECT48 Q34, QUESTS-VOLLEDIG/20: Black Knights' Fortress in full (donors Darkan and 2009scape blackknightsfortress). OSRS Wiki: 12 quest
 * points; no fight (evade the knights); 3 QP, 2,500 coins and two antique lamps (1,000 XP in a combat skill each).
 *
 * In through the guards' sturdy door in their uniform, past the meeting room or the secret walls to the grill, and a cabbage down the hole
 * above the cauldron. The grill (loc 2342) can not be clicked in this client (QUESTS-VOLLEDIG/35): whoever stands beside it listens.
 * Three steps as before (completedValue 4), so saves keep their stage.
 */
object BlackKnightsFortress : ShortQuest(
    name = "Black Knights' Fortress",
    startPoint = "Speak to Sir Amik Varze on the second floor of the White Knights' Castle's western tower in Falador.",
    rewards = "3 Quest Points, 2,500 coins and two lamps of 1,000 XP in a combat skill.",
    pointReward = 3,
    questId = Varps.BLACK_KNIGHTS_FORTRESS_PROGRESS,
    slot = 159,
    completedValue = 4, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.SIR_AMIK_VARZE,
    startNpcName = "Sir Amik Varze",
    startPlace = "the White Knights' Castle, Falador",
    startLocation = Tile(2962, 3337, 2),
) {
    const val LISTEN = 1
    const val SABOTAGE = 2

    // Places on the 667 map (cache dump 27-12-2026).
    private val AMIK_POST = Tile(2962, 3337, 2)
    val GUARD_DOOR = Tile(3016, 3514, 0)
    val MEETING_DOOR = Tile(3020, 3515, 0)
    val OUTSIDE = Tile(3016, 3513, 0)
    /** The passage below the ladder of 3021,3510: x 3025-3026. West of it is outside, east of it the witch's room. */
    val GRILL = Tile(3026, 3507, 0)
    val HOLE = Tile(3031, 3507, 1)
    val HOLE_SIDE = Tile(3030, 3506, 1)

    /** Varbit 2494: the cauldron 17163 under the hole, 1 = the ruined potion. */
    const val CAULDRON_VARBIT = 2494

    private const val GUARD = Npcs.FORTRESS_GUARD_4604
    private const val INNER_GUARD = Npcs.FORTRESS_GUARD_4605
    private const val CAPTAIN = Npcs.BLACK_KNIGHT_CAPTAIN
    private const val WITCH = Npcs.WITCH_611

    override val ownSteps: Boolean get() = true

    override val needs = QuestRequirements(questPoints = 12, extra = listOf("Must be able to evade level 33 Black Knights."))

    override val recommendation = Recommendation.combat(25)

    override val reward =
        QuestReward(
            icon = Items.CABBAGE,
            lamps =
                List(2) {
                    QuestLamp(
                        1_000,
                        listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.CONSTITUTION, Skills.RANGED, Skills.MAGIC, Skills.PRAYER),
                        1,
                        "Black Knights' Fortress combat",
                    )
                },
            items = listOf(Items.COINS_995 to 2_500),
            lines = listOf("3 Quest Points", "2,500 coins", "Two lamps of 1,000 combat XP"),
        )

    private suspend fun QueueTask.me(vararg lines: String, mood: FacialExpression = FacialExpression.CALM_TALK) = chatPlayer(*lines, facialExpression = mood)

    private suspend fun QueueTask.say(npc: Int, vararg lines: String, mood: FacialExpression = FacialExpression.CALM_TALK) =
        chatNpc(*lines, npc = npc, facialExpression = mood)

    override suspend fun QueueTask.intro(): Boolean {
        val amik = Npcs.SIR_AMIK_VARZE
        say(amik, "I am the leader of the White Knights of Falador. Why", "do you seek my audience?")
        if (options("I seek a quest!", "I don't, I'm just looking around.") != 1) {
            me("I don't, I'm just looking around.")
            say(amik, "Ok. Please don't break anything.", mood = FacialExpression.WORRIED)
            return false
        }
        me("I seek a quest!")
        say(amik, "Well, I need some spy work doing but it's quite", "dangerous. It will involve going into the Black Knights'", "fortress.")
        if (options("I laugh in the face of danger!", "I go and cower in a corner at the first sign of danger!") == 1) {
            me("I laugh in the face of danger!", mood = FacialExpression.HAPPY)
            say(amik, "Well that's good. Don't get too overconfident though.")
        } else {
            me("I go and cower in a corner at the first sign of danger!", mood = FacialExpression.WORRIED)
            say(amik, "Err... Well... I suppose spy work DOES involve a little", "hiding in corners.")
        }
        say(amik, "You've come along at just the right time actually. All of", "my knights are already known to the Black Knights.", "Subtlety isn't exactly our strong point.")
        me("So... What do you need doing?")
        say(amik, "Well, the Black Knights have started making strange", "threats to us; demanding large amounts of money and", "land, and threatening to invade Falador if we don't pay", "them.", mood = FacialExpression.ANGRY)
        say(amik, "Now, NORMALLY this wouldn't be a problem... But they", "claim to have a powerful new secret weapon.", mood = FacialExpression.WORRIED)
        say(amik, "Your mission, should you decide to accept it, is to", "infiltrate their fortress, find out what their secret", "weapon is, and then sabotage it.")
        if (options("Ok, I'll do my best.", "No, I'm not ready to do that.", title = "Start Black Knights' Fortress?") != 1) {
            me("No, I'm not ready to do that.")
            say(amik, "Come see me again if you change your mind.")
            return false
        }
        me("Ok, I'll do my best.")
        say(amik, "Good luck! Their guards wear an iron chainbody and a", "medium bronze helm: in those you may slip in with", "them. Let me know how you get on.", mood = FacialExpression.HAPPY)
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = -1,
                journal = listOf("I should sneak into the fortress dressed as a ${red("guard")} and listen at the", "${red("grill")} of the room where their captain meets the witch."),
                done = listOf("I overheard the witch and the captain: they brew an invincibility potion."),
                place = "the Black Knights' Fortress",
                location = GRILL,
                travel = OUTSIDE,
                tip = "Wear a bronze med helm and an iron chainbody.",
                search = QuestSearch(GRILL, "You listen at the grill...", 1),
            ),
            QuestStep(
                npc = -1,
                journal = listOf("A wrong cabbage ruins the potion. I should drop a ${red("cabbage")} down the", "${red("hole")} above the witch's cauldron, one floor up."),
                done = listOf("The cabbage fell into the cauldron: the potion is ruined."),
                place = "the Black Knights' Fortress",
                location = HOLE_SIDE,
                travel = OUTSIDE,
                tip = "Any cabbage but one from Draynor Manor.",
            ),
            QuestStep(
                npc = Npcs.SIR_AMIK_VARZE,
                journal = listOf("I should tell ${red("Sir Amik Varze")} that the potion is ruined."),
                done = listOf("Sir Amik Varze rewarded me."),
                place = "the White Knights' Castle, Falador",
                location = AMIK_POST,
                talk = {
                    val amik = Npcs.SIR_AMIK_VARZE
                    me("I have ruined the Black Knights' invincibility potion.", mood = FacialExpression.HAPPY)
                    say(amik, "Yes, we have just received a message from the Black", "Knights saying they withdraw their demands, which", "would seem to confirm your story.", mood = FacialExpression.HAPPY)
                    me("Now I believe there was some talk of a cash reward...")
                    say(amik, "Absolutely right. Please accept this reward.", mood = FacialExpression.HAPPY)
                    true
                },
            ),
        )

    // ------------------------------------------------------------------------------------------------ the plan

    fun syncCauldron(player: Player) = player.setVarbit(CAULDRON_VARBIT, if (isFinished(player) || stage(player) > SABOTAGE) 1 else 0)

    override fun onReset(player: Player) = player.setVarbit(CAULDRON_VARBIT, 0)

    /** Beside the grill: what the captain and the witch say (it is heard already, walking off costs nothing). */
    override fun onStepDone(player: Player, stage: Int) {
        if (stage == LISTEN) player.queue { overheard() }
    }

    private suspend fun QueueTask.overheard() {
        player.animate(4195)
        say(CAPTAIN, "So... how's the secret weapon coming along?")
        say(WITCH, "The invincibility potion is almost ready...", "It's taken me FIVE YEARS, but it's almost ready.", mood = FacialExpression.HAPPY)
        say(WITCH, "Greldo, the goblin here, is just going to fetch the last", "ingredient for me. It's a special cabbage grown by my", "cousin Helda, who lives in Draynor Manor.")
        say(WITCH, "The soil there is slightly magical and it gives the", "cabbages slight magical properties... not to mention the", "trees!")
        say(WITCH, "Now, remember, Greldo, only a Draynor Manor cabbage", "will do! Don't get lazy and bring any old cabbage.", "THAT would ENTIRELY wreck the potion!", mood = FacialExpression.ANGRY)
        say(Npcs.GRELDO, "Yeth, mithtreth.")
        player.animate(4197)
    }

    suspend fun dropCabbage(task: QueueTask, cabbage: Int) {
        val player = task.player
        if (isFinished(player) || stage(player) != SABOTAGE) {
            player.message("Nothing interesting happens.")
            return
        }
        if (cabbage != Items.CABBAGE) {
            task.me("This is the wrong sort of cabbage! I'm supposed to be", "HINDERING the witch, not helping her!", mood = FacialExpression.THINKING)
            return
        }
        if (!player.inventory.remove(Items.CABBAGE, 1).hasSucceeded()) return
        player.animate(9705)
        player.setVarbit(CAULDRON_VARBIT, 1)
        FoundationQuests.completeStep(player, this, SABOTAGE)
        with(task) {
            wait(3)
            say(WITCH, "Where has Greldo got to with that magic cabbage!", mood = FacialExpression.ANGRY)
            say(CAPTAIN, "What's that noise?")
            say(WITCH, "Hopefully Greldo with that cabbage... yes look, here it", "co... NOOOOOoooo!", mood = FacialExpression.SHOCK)
            say(WITCH, "My potion!", mood = FacialExpression.CRYING)
            say(CAPTAIN, "Oh boy, this doesn't look good!", mood = FacialExpression.SCARED)
            say(Npcs.BLACK_CAT, "Meow!")
            me("Looks like my work here is done. Seems like that's", "successfully sabotaged their little secret weapon plan.", mood = FacialExpression.HAPPY)
        }
        FoundationQuests.offerNextStep(task, this, afterKill = false)
    }

    // ------------------------------------------------------------------------------------------------ the doors

    fun wearsUniform(player: Player): Boolean =
        player.equipment[EquipmentType.HEAD.id]?.id == Items.BRONZE_MED_HELM && player.equipment[EquipmentType.CHEST.id]?.id == Items.IRON_CHAINBODY

    /** The sturdy door is on the north side of its tile: from the south only a guard comes in, from inside it opens. */
    suspend fun guardDoor(task: QueueTask, door: GameObject) {
        val player = task.player
        if (player.tile.z > door.tile.z || wearsUniform(player)) {
            DoorCrossing.enter(task, player, door)
            return
        }
        with(task) {
            say(GUARD, "Hey! You can't come in here! This is a high security", "military installation!", mood = FacialExpression.ANGRY)
            when (options("Yes, but I work here!", "Oh, sorry.", "So who does it belong to?")) {
                1 -> {
                    me("Yes, but I work here!")
                    say(GUARD, "Well, this is the guards' entrance. I might be new here", "but I can tell you're not a guard.")
                    me("How can you tell?")
                    say(GUARD, "You're not even wearing proper guards uniform!", mood = FacialExpression.ANGRY)
                    me("So what is this uniform?")
                    say(GUARD, "Well you can see me wearing it. It's an iron chainbody", "and a medium bronze helm.")
                }
                2 -> {
                    me("Oh, sorry.")
                    say(GUARD, "Don't let it happen again.")
                }
                3 -> {
                    me("So who does it belong to?")
                    say(GUARD, "This fortress belongs to the order of Black Knights", "known as the Kinshra.")
                    me("Oh. Okay, thanks.")
                }
            }
        }
    }

    suspend fun meetingDoor(task: QueueTask, door: GameObject) {
        val player = task.player
        if (player.tile.x < door.tile.x) {
            with(task) {
                say(INNER_GUARD, "I wouldn't go in there if I were you. Those Black", "Knights are in an important meeting. They said they'd", "kill anyone who went in there!", mood = FacialExpression.WORRIED)
                if (options("Okay, I won't.", "I don't care. I'm going in anyway.") != 2) {
                    me("Okay, I won't.")
                    say(INNER_GUARD, "Wise move.")
                    return
                }
                me("I don't care. I'm going in anyway.")
            }
        }
        DoorCrossing.enter(task, player, door)
    }
}
