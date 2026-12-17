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
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

// PROJECT48 Q24: Fight Arena (bracket 71-90). OSRS Wiki: no requirements, fights against a level 63 Khazard ogre, a level 44 Khazard
// scorpion and a level 137 Bouncer; 2 QP, 12,175 Attack XP, 2,175 Thieving XP, 1,000 coins, the Khazard armour set. ONTGR: none.
// QUESTS-VOLLEDIG 12 deel A (Darkan-727 quests/fightarena: FightArena, LadyServil/JeremyServil/LazyGuard/AngorFightArenaD): borrow
// the Khazard armour from the suit of armour (loc 41498 -> 41490 'Borrow', varbit 5626), the prison doors 81 only open in it, talk
// to Jeremy in his cell, a Khali brew from Angor's bar (5 coins) for the lazy guard (multi-npc 7550, varbit 5627: 7524 -> 7525
// drinking -> 7526 'Steal-keys' asleep -> 7527 keys gone), the cell keys on Jeremy's Prison door 80. Deel B (the arena cutscene)
// still uses the QuestFight chain. Four steps as before (completedValue 5), so saves keep their stage.

private val SERVIL_POST = Tile(2575, 3205, 0)
private val JEREMY_POST = Tile(2616, 3167, 0) // in his cell, behind Prison door 80 (667 cache spawn of multi-npc 265)
private val ARENA = Tile(2608, 3163, 0)

object FightArena : ShortQuest(
    name = "Fight Arena",
    startPoint = "Speak to Lady Servil west of the Ardougne Monastery, outside the north-eastern corner of the Gnome Maze.",
    rewards = "2 Quest Points, 12,175 Attack XP, 2,175 Thieving XP, 1,000 coins, the Khazard armour.",
    pointReward = 2,
    questId = Varps.FIGHT_ARENA_PROGRESS,
    slot = 46,
    completedValue = 5, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.LADY_SERVIL,
    startNpcName = "Lady Servil",
    startPlace = "west of the Ardougne Monastery",
    startLocation = SERVIL_POST,
) {
    override val ownSteps: Boolean get() = true

    /** Varbit 5626: the suit of armour on loc 41498 (1 = 41490 'Borrow'); varbit 5627: the lazy guard, multi-npc 7550 (cache 667). */
    const val ARMOUR_VARBIT = 5626
    const val LAZY_GUARD_VARBIT = 5627
    const val LAZY_GUARD_NPC = 7550
    const val SUIT_OF_ARMOUR = 41490
    const val PRISON_DOOR = 80
    const val JAIL_DOOR = 81
    val LAZY_GUARD_POST = Tile(2616, 3143, 0)
    val CELL_DOOR = Tile(2617, 3167, 0)
    private val JAIL_DOOR_WEST = Tile(2584, 3141, 0)
    private val JAIL_DOOR_NORTH = Tile(2617, 3172, 0)
    private const val KEYS_STAGE = 2

    override val needs = QuestRequirements(extra = listOf("Must be able to defeat a level 44, a level 63 and a level 137 enemy (all can be safespotted)."))

    override val recommendation = Recommendation.combat(60)

    override val reward =
        QuestReward(
            icon = Items.KHAZARD_HELMET,
            xp = listOf(Skills.ATTACK to 12_175.0, Skills.THIEVING to 2_175.0),
            items = listOf(Items.COINS_995 to 1_000), // the Khazard armour itself is borrowed from the suit of armour (OSRS Wiki)
            lines = listOf("2 Quest Points", "12,175 Attack XP", "2,175 Thieving XP", "1,000 coins", "The Khazard armour"),
        )

    /** Darkan-727 FightArena login handler: the suit of armour is on its stand once the quest has started; the guard is awake again. */
    fun syncVarbits(p: Player) {
        val st = stage(p)
        p.setVarbit(ARMOUR_VARBIT, if (st > 0 && !isFinished(p)) 1 else 0)
        if (st != KEYS_STAGE || isFinished(p)) p.setVarbit(LAZY_GUARD_VARBIT, 0)
    }

    override suspend fun QueueTask.intro(): Boolean {
        chatPlayer("Hi there. It looks like your cart has broken down.", "Do you need any help?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("*sob* Oh I don't care about the cart. *sob* If only", "Justin were here, he'd fix it. My poor Justin! *sob*", facialExpression = FacialExpression.SAD)
        chatNpc("*sob* How could anyone be so inhumane? *wail* My", "poor boy! *sob* I've got to find them. *sob*", facialExpression = FacialExpression.SAD)
        chatPlayer("I hope you can find them too.", facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("But, umm, can I help you?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Would you, please? I'm Lady Servil, and my husband", "is Sir Servil. We were travelling north with our son", "Jeremy when we were ambushed by General Khazard's men.", facialExpression = FacialExpression.WORRIED)
        chatPlayer("General Khazard?", facialExpression = FacialExpression.CONFUSED)
        chatNpc("He has been victimising my family ever since we", "declined to hand over our lands. Now he's kidnapped", "my husband and son to fight in his arena!", facialExpression = FacialExpression.WORRIED)
        chatNpc("I hate to think what he'll do to them. They're not", "warriors and won't survive against the creatures of", "the arena!", facialExpression = FacialExpression.SAD)
        if (options("I'll try my best to return your family.", "Not right now.", title = "Start Fight Arena?") != 1) return false
        chatPlayer("I'll try my best to return your family.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Please do. My family can reward you for your", "troubles. I'll be waiting here for you.", facialExpression = FacialExpression.SAD)
        player.setVarbit(ARMOUR_VARBIT, 1)
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.JEREMY_SERVIL,
                journal = listOf(
                    "Lady Servil's husband and child have been taken captive!",
                    "I should find a way into the ${red("Khazard prison")} by wearing the",
                    "soldiers' armour - there may be a ${red("suit of armour")} around here.",
                ),
                done = listOf("I sneaked into the prison in the Khazard armour and found Jeremy."),
                place = "the Khazard prison cells",
                location = JEREMY_POST,
                tip = "Borrow the Khazard helmet and armour from the suit of armour north of the arena and wear both: the prison doors only open for a guard.",
                talk = {
                    chatPlayer("Hello.", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("Please, don't hurt me.", facialExpression = FacialExpression.SAD)
                    messageBox("You give Jeremy a friendly wink.")
                    chatPlayer("Shhh. I am in disguise; I'm here to help you and", "your father escape, but I need your help. Do you", "know where they keep the keys?", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("The guard always keeps hold of them.", facialExpression = FacialExpression.CALM_TALK)
                    chatPlayer("Which guard?", facialExpression = FacialExpression.CONFUSED)
                    chatNpc("The bald, fat, lazy guard with a goatee. He's the", "one who usually locks up.", facialExpression = FacialExpression.ANGRY)
                    chatPlayer("Right, I'll look for him. Don't lose heart - I'll be back.", facialExpression = FacialExpression.CALM_TALK)
                    true
                },
            ),
            QuestStep(
                npc = -1,
                journal = listOf(
                    "I need to find a way to open the ${red("jail cell")}. Perhaps one of",
                    "the guards has the keys. If I could get the ${red("lazy guard")} drunk enough...",
                ),
                done = listOf("I stole the cell keys from the lazy guard and opened Jeremy's cell."),
                place = "the Khazard prison cells",
                location = CELL_DOOR,
                tip = "Buy a Khali brew (5 coins) from Angor at the bar, give it to the lazy guard, steal his keys while he sleeps and use them on Jeremy's cell door.",
            ),
            QuestStep(
                npc = Npcs.JEREMY_SERVIL,
                journal = listOf("I must win the three fights in ${red("General Khazard's arena")}: a Khazard", "ogre (level 63), a Khazard scorpion (44) and the Bouncer (137)."),
                done = listOf("I won the arena fights and Justin Servil was freed."),
                place = "General Khazard's arena",
                location = ARENA,
                tip = "Three foes, one by one. Bring food.",
                fight = QuestFight(
                    Npcs.KHAZARD_OGRE, "Khazard ogre", 63, ARENA, "Grrr! Fresh meat!",
                    chain = listOf(Npcs.KHAZARD_SCORPION to "Skkrrt!", Npcs.BOUNCER to "ROAR!"),
                    chainAtTile = true,
                ),
                talk = {
                    chatNpc("I overheard a guard talking. I think they've taken", "my dad to the arena. Fight the ogre, the scorpion", "and the Bouncer to free him!", facialExpression = FacialExpression.WORRIED)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.LADY_SERVIL,
                journal = listOf("I should return to ${red("Lady Servil")}."),
                done = listOf("Lady Servil rewarded me for saving her family."),
                place = "west of the Ardougne Monastery",
                location = SERVIL_POST,
                talk = {
                    chatNpc("You're alive!", facialExpression = FacialExpression.HAPPY)
                    chatPlayer("Yes.", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("I thought Khazard's men had taken you. My son and", "husband are safe and sound, as you can see! Without", "you they would surely be dead.", facialExpression = FacialExpression.HAPPY)
                    chatNpc("I am truly grateful for your service. All I can offer", "in return is a small amount of material wealth.", facialExpression = FacialExpression.HAPPY)
                    true
                },
            ),
        )

    fun wearsKhazardArmour(p: Player): Boolean =
        p.equipment[EquipmentType.HEAD.id]?.id == Items.KHAZARD_HELMET && p.equipment[EquipmentType.CHEST.id]?.id == Items.KHAZARD_ARMOUR

    /** Suit of armour 41490 'Borrow' (Darkan-727 handleArmourStand): the helmet and the armour, each only if not carried or worn. */
    fun borrowArmour(p: Player) {
        var got = false
        if (!p.inventory.contains(Items.KHAZARD_HELMET) && p.equipment[EquipmentType.HEAD.id]?.id != Items.KHAZARD_HELMET &&
            p.inventory.add(Items.KHAZARD_HELMET, 1).hasSucceeded()
        ) got = true
        if (!p.inventory.contains(Items.KHAZARD_ARMOUR) && p.equipment[EquipmentType.CHEST.id]?.id != Items.KHAZARD_ARMOUR &&
            p.inventory.add(Items.KHAZARD_ARMOUR, 1).hasSucceeded()
        ) got = true
        p.message(if (got) "You borrow the Khazard armour." else "You already have the Khazard armour.")
    }

    /**
     * Door 81 (Darkan-727 handleJailEntrance): the two Khazard prison doors (2584,3141 rot 2 and 2617,3172 rot 3) open from inside, and
     * from outside only in the Khazard helmet and armour. Every other door 81 in the world stays an ordinary door (Void pair 81 -> 1531).
     */
    suspend fun jailDoor(task: QueueTask, door: GameObject) {
        val p = task.player
        val west = door.tile.sameAs(JAIL_DOOR_WEST)
        val north = door.tile.sameAs(JAIL_DOOR_NORTH)
        val inside = (west && p.tile.x > door.tile.x) || (north && p.tile.z < door.tile.z)
        if ((!west && !north) || inside) {
            DoorCrossing.enter(task, p, door, openedId = 1531)
            return
        }
        task.chatPlayer("This door appears to be locked.", facialExpression = FacialExpression.ANGRY)
        if (wearsKhazardArmour(p)) {
            task.chatNpc("Nice observation, guard. You could have asked to", "be let in like any normal person.", npc = Npcs.KHAZARD_GUARD, facialExpression = FacialExpression.CALM_TALK)
            DoorCrossing.enter(task, p, door, openedId = 1531)
        } else {
            task.chatNpc("Nice observation.", npc = Npcs.KHAZARD_GUARD, facialExpression = FacialExpression.CALM_TALK)
        }
    }

    /** Prison door 80: Jeremy's cell is locked; the cell keys open it in the quest (Darkan-727 keyOnCell). Other doors 80 stay ordinary. */
    suspend fun prisonDoor(task: QueueTask, door: GameObject) {
        if (!door.tile.sameAs(CELL_DOOR)) {
            DoorCrossing.enter(task, task.player, door, openedId = 43046)
            return
        }
        task.player.message("The door is locked.")
    }

    suspend fun keysOnCell(task: QueueTask) {
        val p = task.player
        if (stage(p) != KEYS_STAGE) {
            p.message("Nothing interesting happens.")
            return
        }
        task.chatPlayer("Jeremy! Look, I have the keys.", facialExpression = FacialExpression.HAPPY)
        task.chatNpc("Wow! Please set me free so we can find my dad. I", "overheard a guard talking. I think they've taken him", "to the arena.", npc = Npcs.JEREMY_SERVIL, facialExpression = FacialExpression.WORRIED)
        task.chatPlayer("Okay, we'd better hurry.", facialExpression = FacialExpression.CALM_TALK)
        if (stage(p) == KEYS_STAGE) FoundationQuests.completeStep(p, this, KEYS_STAGE)
    }

    /** The lazy guard's Talk-to (Darkan-727 LazyGuardFightArenaD), on every awake form 7524/7525/7527. */
    suspend fun lazyGuardTalk(task: QueueTask) {
        val p = task.player
        val guard = Npcs.LAZY_KHAZARD_GUARD
        if (stage(p) == KEYS_STAGE && p.inventory.contains(Items.KHAZARD_CELL_KEYS)) {
            task.chatNpc("Phew, almost fell asleep there.", npc = guard, facialExpression = FacialExpression.DRUNK_HAPPY_TIRED)
            task.chatPlayer("Yeah, you almost did...", facialExpression = FacialExpression.CALM_TALK)
            task.chatNpc("Blimey, I lost my keys too. Looks like I will have to", "make a new set again.", npc = guard, facialExpression = FacialExpression.CALM_TALK)
            task.chatPlayer("Yup, looks like you will...", facialExpression = FacialExpression.CALM_TALK)
            return
        }
        if (stage(p) == KEYS_STAGE && p.inventory.contains(Items.KHALI_BREW)) {
            task.chatPlayer("Hello again.", facialExpression = FacialExpression.CALM_TALK)
            task.chatNpc("Bored, bored, bored. You'd think suffering and slaughter", "would be more entertaining. The slaves hardly make any", "effort to make the fights fun. Selfish, the lot of them.", npc = guard, facialExpression = FacialExpression.CALM_TALK)
            task.chatPlayer("Do you still fancy a drink? I just happen to have a", "bottle of the good stuff on me.", facialExpression = FacialExpression.HAPPY)
            task.chatNpc("No, no, I really shouldn't. Not while I'm on duty.", npc = guard, facialExpression = FacialExpression.CALM_TALK)
            task.chatPlayer("Go on... you've worked hard all day. A quick sip will", "be just enough to keep you going.", facialExpression = FacialExpression.HAPPY)
            task.chatNpc("Well, I have had a hard day. Oh, go on.", npc = guard, facialExpression = FacialExpression.CALM_TALK)
            if (!p.inventory.remove(Items.KHALI_BREW, 1).hasSucceeded()) return
            p.setVarbit(LAZY_GUARD_VARBIT, 1)
            task.messageBox("You hand a bottle of Khali brew to the guard. He takes", "a mouthful of the drink.")
            task.chatNpc("Blimey! This stuff is pretty good. It isn't Khali brew,", "is it?", npc = guard, facialExpression = FacialExpression.DRUNK_HAPPY_TIRED)
            task.chatPlayer("No, of course not. Don't worry, it's just a quick", "pick-me-up. You'll be fine.", facialExpression = FacialExpression.CALM_TALK)
            task.messageBox("The guard quickly drinks half of the bottle and sways", "slightly.")
            task.wait(4)
            p.setVarbit(LAZY_GUARD_VARBIT, 2)
            p.message("The guard falls asleep.")
            return
        }
        if (stage(p) == KEYS_STAGE) {
            task.chatPlayer("Long live General Khazard!", facialExpression = FacialExpression.HAPPY)
            task.chatNpc("Erm, yes... quite right. Have you come to laugh at the", "fighting slaves? I used to really enjoy it but, after a", "while, it gets a bit boring.", npc = guard, facialExpression = FacialExpression.CALM_TALK)
            task.chatNpc("To be honest, now I've locked them up, all I want is a", "decent drink. Mind you, too much Khali brew and I", "fall asleep.", npc = guard, facialExpression = FacialExpression.CALM_TALK)
            task.chatPlayer("Hard stuff, that Khali brew. Tastes great though,", "doesn't it?", facialExpression = FacialExpression.HAPPY)
            task.chatNpc("Well, yes. Between you and me, I find it hard to turn", "down a nice cold bottle of Khali brew from the bar.", npc = guard, facialExpression = FacialExpression.CALM_TALK)
            task.chatNpc("Mmmm, yes. Ahem! Well, yes, enough chit-chat - back", "to work, guard.", npc = guard, facialExpression = FacialExpression.CALM_TALK)
            task.chatPlayer("Yessir!", facialExpression = FacialExpression.CALM_TALK)
            return
        }
        task.chatNpc("Whatchu want?", npc = guard, facialExpression = FacialExpression.CALM_TALK)
        task.chatPlayer("Nothing.", facialExpression = FacialExpression.CALM_TALK)
    }

    /** 7526 'Steal-keys' on the sleeping guard (Darkan-727 LazyGuardFightArenaD). */
    fun stealKeys(p: Player) {
        if (stage(p) != KEYS_STAGE || p.getVarbit(LAZY_GUARD_VARBIT) != 2) return
        if (p.inventory.freeSlotCount < 1) {
            p.message("You don't have enough inventory space.")
            return
        }
        p.inventory.add(Items.KHAZARD_CELL_KEYS, 1)
        p.setVarbit(LAZY_GUARD_VARBIT, 3)
        p.message("You grab the keys.")
    }

    /** Angor's bar (Darkan-727 AngorFightArenaD): a beer or a Khali brew for 5 coins. */
    suspend fun angorBar(task: QueueTask): Boolean {
        val p = task.player
        task.chatPlayer("Hello.", facialExpression = FacialExpression.CALM_TALK)
        task.chatNpc("Hi, what can I get you? We have a range of quality", "brews.", npc = Npcs.ANGOR, facialExpression = FacialExpression.CALM_TALK)
        val choice = task.options("I'll have a beer, please.", "I'd like a Khali brew please.", "Got any news?")
        when (choice) {
            1, 2 -> {
                val (drink, name) = if (choice == 2) Items.KHALI_BREW to "Khali brew" else Items.BEER to "beer"
                task.chatPlayer(if (drink == Items.BEER) "I'll have a beer, please." else "I'd like a Khali brew please.", facialExpression = FacialExpression.HAPPY)
                task.chatNpc("That will be 5 coins...", npc = Npcs.ANGOR, facialExpression = FacialExpression.CALM_TALK)
                if (p.inventory.getItemCount(Items.COINS_995) < 5) {
                    task.messageBox("You don't have enough coins...")
                } else if (p.inventory.freeSlotCount < 1 && p.inventory.getItemCount(Items.COINS_995) != 5) {
                    p.message("You don't have enough inventory space.")
                } else if (p.inventory.remove(Items.COINS_995, 5).hasSucceeded()) {
                    p.inventory.add(drink, 1)
                    task.chatPlayer("Okiedokie.", facialExpression = FacialExpression.HAPPY)
                    task.messageBox("He passes you a $name.")
                }
            }
            else -> {
                task.chatPlayer("Got any news?", facialExpression = FacialExpression.CALM_TALK)
                task.chatNpc("Nothing fresh, just a bunch of drunks around here...", npc = Npcs.ANGOR, facialExpression = FacialExpression.CALM_TALK)
                task.chatPlayer("Umm, thanks.", facialExpression = FacialExpression.CALM_TALK)
            }
        }
        return true
    }
}
