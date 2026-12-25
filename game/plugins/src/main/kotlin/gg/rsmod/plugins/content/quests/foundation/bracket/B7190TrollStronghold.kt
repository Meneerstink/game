package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestFights
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

// PROJECT48 Q20: Troll Stronghold (bracket 71-90). OSRS Wiki: Death Plateau (a non-bracket quest = done for everybody), 15 Agility
// (boostable), a level 113 Troll General; 1 QP, 2,000 Agility XP, the Law talisman.
// ONTGR: Dunstan sells the Law talisman again for 1,000 coins (OSRS Wiki; the BracketNpc.extra of Dunstan).

private val DENULTH_POST = Tile(2898, 3528, 0)
private val DAD_FIGHT = Tile(2920, 3606, 0)
private val GENERAL_FIGHT = Tile(2832, 10088, 2)
private val GODRIC_POST = Tile(2826, 10078, 0)
private val DUNSTAN_POST = Tile(2919, 3576, 0)

object TrollStronghold : ShortQuest(
    name = "Troll Stronghold",
    startPoint = "Speak to Denulth in Burthorpe.",
    rewards = "1 Quest Point, 2,000 Agility XP, a Law talisman.",
    pointReward = 1,
    questId = Varps.TROLL_STRONGHOLD_PROGRESS,
    slot = 113,
    completedValue = 5, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.DENULTH,
    startNpcName = "Denulth",
    startPlace = "Burthorpe",
    startLocation = DENULTH_POST,
) {
    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.AGILITY to 15),
            quests = listOf("Death Plateau"),
            boostable = setOf(Skills.AGILITY),
            extra = listOf("Must be able to defeat a level 113 Troll General (it can be safespotted).", "Level 30 Thieving might be useful."),
        )

    override val recommendation = Recommendation.combat(70)

    override val reward =
        QuestReward(
            icon = Items.LAW_TALISMAN,
            xp = listOf(Skills.AGILITY to 2_000.0),
            items = listOf(Items.LAW_TALISMAN to 1),
            lines = listOf("1 Quest Point", "2,000 Agility XP", "A Law talisman", "Access to Trollheim and the Troll Stronghold"),
        )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc(
            "The trolls have taken Godric, Dunstan's",
            "son, to their stronghold. The pass is",
            "full of them, and their general keeps",
            "the prison key. Can you free him?",
            facialExpression = FacialExpression.WORRIED,
        )
        if (options("I'll free Godric.", "Not right now.", title = "Start Troll Stronghold?") != 1) return false
        chatPlayer("I'll bring him home.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Start with Dad, the troll who", "guards the pass on Trollheim.", facialExpression = FacialExpression.CALM_TALK)
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.DENULTH,
                journal = listOf("I must defeat ${red("Dad")} (level 101), the troll who guards the pass", "up Trollheim."),
                done = listOf("I defeated Dad and may enter the stronghold."),
                place = "the Trollheim pass",
                location = DAD_FIGHT,
                tip = "Dad hits hard in melee and can be safespotted.",
                fight = QuestFight(Npcs.DAD, "Dad", 101, DAD_FIGHT, "Raaargh! Nobody passes Dad!", challenge = true),
                talk = {
                    chatNpc("Dad is the troll on the Trollheim pass. Beat", "him and the way to the stronghold is open.", facialExpression = FacialExpression.CALM_TALK)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.DENULTH,
                journal = listOf("I must defeat the ${red("Troll General")} (level 113) in the stronghold", "for the prison key."),
                done = listOf("I defeated the Troll General and took the prison key."),
                place = "the Troll Stronghold",
                location = GENERAL_FIGHT,
                tip = "The Troll General hits hard. Bring food.",
                gives = listOf(Items.PRISON_KEY to 1),
                fight = QuestFight(Npcs.TROLL_GENERAL, "Troll General", 113, GENERAL_FIGHT, "Puny human! Stronghold is mine!"),
                talk = {
                    chatNpc("The Troll General carries the prison key. Take it", "from him!", facialExpression = FacialExpression.ANGRY)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.GODRIC,
                journal = listOf("I should free ${red("Godric")} and ${red("Eadgar")} from their cells. The guards", "${red("Twig")} and ${red("Berry")} carry the cell keys."),
                done = listOf("I freed Godric and Eadgar from the prison."),
                place = "the Troll Stronghold prison",
                location = GODRIC_POST,
                tip = "Pickpocket Twig and Berry for the cell keys.",
                talk = {
                    chatNpc("The guards Twig and Berry carry the keys to our", "cells. Please get us out of here!", facialExpression = FacialExpression.WORRIED)
                    false
                },
            ),
            QuestStep(
                npc = Npcs.DUNSTAN,
                journal = listOf("I should tell ${red("Dunstan")}, the blacksmith, that Godric is free."),
                done = listOf("Dunstan thanked me and gave me a Law talisman."),
                place = "Burthorpe",
                location = DUNSTAN_POST,
                talk = {
                    chatNpc("My son is safe! Please take this Law talisman as", "thanks - the stronghold has an altar for it.", facialExpression = FacialExpression.HAPPY)
                    true
                },
            ),
        )

    // QUESTS-VOLLEDIG 17 deel A: the prison, after 2009scape-530 TrollStrongholdListeners (same loc/npc/item ids in revision 667:
    // Prison Door 3780 'Unlock' -> opened 3781, Cell Door 3765 Eadgar / 3767 Godric 'Unlock' -> opened 3766 / 3768, Twig 1128 and
    // Berry 1129 'Pickpocket', Cell key 1 3136 / Cell key 2 3137). Step 3 stays one step (completedValue 5): saves keep their stage.
    val PRISON_UNLOCKED = AttributeKey<Boolean>(persistenceKey = "troll_stronghold_prison_unlocked")
    val EADGAR_FREED = AttributeKey<Boolean>(persistenceKey = "troll_stronghold_eadgar_freed")
    val GODRIC_FREED = AttributeKey<Boolean>(persistenceKey = "troll_stronghold_godric_freed")
    const val PRISON_DOOR_OPENED = 3781
    private const val PRISON_STAGE = 3

    private fun inPrisonStep(p: Player): Boolean = !isFinished(p) && stage(p) == PRISON_STAGE

    override fun onReset(player: Player) {
        player.attr.remove(PRISON_UNLOCKED)
        player.attr.remove(EADGAR_FREED)
        player.attr.remove(GODRIC_FREED)
    }

    // QUESTS-VOLLEDIG 17 deel B: Dad's challenge in his arena, after Darkan-727 DadD (lines as in Transcript:Troll Stronghold). Dad
    // (1125, cache ops Talk-to/Attack) only fights the player who accepts; the quest foe then appears (QuestFight.challenge).
    private const val DAD_STAGE = 1

    suspend fun talkToDad(task: QueueTask) {
        val p = task.player
        if (isFinished(p) || stage(p) != DAD_STAGE || QuestFights.active(p) != null) {
            p.message("He doesn't seem interested in talking right now.")
            return
        }
        task.chatNpc("What tiny human do in troll arena? Dad challenge", "human to fight!", npc = Npcs.DAD, facialExpression = FacialExpression.CALM_TALK)
        while (true) {
            when (task.options("Why are you called Dad?", "I accept your challenge!", "Eek! No thanks.")) {
                1 -> {
                    task.chatPlayer("Why are you called Dad?", facialExpression = FacialExpression.CONFUSED)
                    task.chatNpc("Troll named after first thing try to eat!", npc = Npcs.DAD, facialExpression = FacialExpression.HAPPY_TALKING)
                }
                2 -> {
                    task.chatPlayer("I accept your challenge!", facialExpression = FacialExpression.CALM_TALK)
                    task.chatNpc("Tiny human brave. Dad squish!", npc = Npcs.DAD, facialExpression = FacialExpression.SHOCK)
                    if (QuestFights.start(p, this, DAD_STAGE)) QuestFights.active(p)?.let { watchSurrender(p, it) }
                    return
                }
                else -> {
                    task.chatPlayer("Eek! No thanks.", facialExpression = FacialExpression.SCARED)
                    task.chatNpc("Coward. Dad wait for braver fighter.", npc = Npcs.DAD, facialExpression = FacialExpression.LAUGH)
                    return
                }
            }
        }
    }

    /**
     * Darkan-727 Dad.kt: at 330 of his 1200 lifepoints or less Dad gives up, unless the player chose to fight on. Our lifepoints
     * are x1 (Dad 120), so 33: at 330 the first hit already made him give up (hoofdchat 22, server log 14:05:18).
     */
    private const val SURRENDER_LIFEPOINTS = 33
    private val SURRENDERED = gg.rsmod.game.model.attr.AttributeKey<Boolean>()
    private val FIGHT_ON = gg.rsmod.game.model.attr.AttributeKey<Boolean>()

    /**
     * QUESTS-VOLLEDIG/40 (Darkan-727 Dad.kt processNPC/handlePreHit/killDialogue): the hit that brings Dad to 33 (Darkan 330) lifepoints or
     * less - a killing hit leaves him 1 - makes him stop: "Stop! You win. Not hurt Dad." "I'll be going now." passes the step
     * ("You have defeated Dad.") and he stays at his post; "I'm not done yet! Prepare to die!" fights on to the kill.
     */
    private fun watchSurrender(p: Player, dad: Npc) {
        dad.attr.remove(SURRENDERED)
        dad.attr.remove(FIGHT_ON)
        dad.hitModifier = hit@{ hit ->
            if (QuestFights.foeOf(dad) != p || dad.attr[FIGHT_ON] == true) return@hit
            // Darkan handlePreHit: no damage while he begs (a hit still on its way when he gave up).
            if (dad.attr[SURRENDERED] == true) {
                hit.hitmarks.forEach { it.damage = 0 }
                return@hit
            }
            val hp = dad.getCurrentLifepoints()
            val damage = hit.hitmarks.sumOf { it.damage.coerceAtLeast(0) }
            if (hp - damage > SURRENDER_LIFEPOINTS) return@hit
            var left = (hp - 1).coerceAtLeast(0)
            hit.hitmarks.forEach { mark ->
                mark.damage = minOf(mark.damage, left)
                left -= mark.damage.coerceAtLeast(0)
            }
            dad.attr[SURRENDERED] = true
            dad.resetInteractions()
            // Darkan killDialogue combat.target = null: Dad stops hitting during the talk (hoofdchat 22: he kept swinging every
            // 5 s - Combat.kt retaliation re-targets an npc only when it is not locked). An npc lock has no owning task, so
            // [holdDad] frees him at the end of the talk and a world task frees him after a minute whatever happens.
            holdDad(dad)
            p.resetInteractions()
            // Darkan killDialogue: target.lock() for the talk - a click on Dad (Attack) closed the talk and the fight went on to
            // the kill (hoofdchat 22). The locking queue releases the lock when the talk ends or is cut off.
            p.lockingQueue(gg.rsmod.game.model.queue.TaskPriority.STRONG, gg.rsmod.game.model.LockState.FULL) { surrender(this, dad) }
        }
    }

    private val HELD = gg.rsmod.game.model.attr.AttributeKey<Boolean>()

    private fun holdDad(dad: Npc) {
        dad.lock = gg.rsmod.game.model.LockState.FULL
        dad.attr[HELD] = true
        dad.world.queue {
            wait(100)
            freeDad(dad)
        }
    }

    private fun freeDad(dad: Npc) {
        if (dad.attr[HELD] != true) return
        dad.attr.remove(HELD)
        dad.unlock()
    }

    private suspend fun surrender(task: QueueTask, dad: Npc) {
        try {
            surrenderTalk(task, dad)
        } finally {
            freeDad(dad)
        }
    }

    private suspend fun surrenderTalk(task: QueueTask, dad: Npc) {
        val p = task.player
        dad.facePawn(p)
        task.chatNpc("Stop! You win. Not hurt Dad.", npc = Npcs.DAD, facialExpression = FacialExpression.SCARED)
        if (QuestFights.foeOf(dad) != p || stage(p) != DAD_STAGE) return
        if (task.options("I'll be going now.", "I'm not done yet! Prepare to die!") == 1) {
            task.chatPlayer("I'll be going now.", facialExpression = FacialExpression.CALM_TALK)
            if (QuestFights.foeOf(dad) != p || stage(p) != DAD_STAGE) return
            QuestFights.yielded(p, dad)
            dad.setCurrentLifepoints(dad.getMaximumLifepoints())
            p.message("You have defeated Dad.")
            FoundationQuests.completeStep(p, this, DAD_STAGE)
        } else {
            task.chatPlayer("I'm not done yet! Prepare to die!", facialExpression = FacialExpression.ANGRY)
            if (QuestFights.foeOf(dad) != p || !dad.isAlive()) return
            dad.attr[FIGHT_ON] = true
            freeDad(dad)
            dad.attack(p)
        }
    }

    /** Prison door 3780: the prison key unlocks it once (the key is used up); afterwards, and after the quest, it simply opens. */
    suspend fun prisonDoor(task: QueueTask, door: GameObject) {
        val p = task.player
        if (isFinished(p) || stage(p) > PRISON_STAGE || p.attr[PRISON_UNLOCKED] == true) {
            DoorCrossing.enter(task, p, door, openedId = PRISON_DOOR_OPENED)
            return
        }
        if (!p.inventory.contains(Items.PRISON_KEY)) {
            p.message("The prison door is locked.")
            return
        }
        p.inventory.remove(Items.PRISON_KEY)
        p.attr[PRISON_UNLOCKED] = true
        p.message("You unlock the prison door.")
        DoorCrossing.enter(task, p, door, openedId = PRISON_DOOR_OPENED)
    }

    /** The three Troll Generals of the stronghold (world spawns; the quest fight's own foe is the first id). */
    val GENERALS = setOf(Npcs.TROLL_GENERAL, Npcs.TROLL_GENERAL_1116, Npcs.TROLL_GENERAL_1117)

    /**
     * TROLL-PRISONKEY-1712: a prison key lost before the Prison Door was unlocked left the quest stuck (only the quest fight
     * gave one). As 2009scape-530 TrollGeneralsNpc (finalizeDeath: PRISON_KEY on the ground while the quest runs): a Troll
     * General killed in the prison step drops a new key for its killer, unless he still has one (inventory or bank).
     * The quest fight's own foe (owned npc) is left to [gg.rsmod.plugins.content.quests.foundation.QuestFights].
     */
    fun generalKilled(p: Player, npc: Npc) {
        if (npc.id !in GENERALS || npc.owner != null) return
        if (!inPrisonStep(p) || p.attr[PRISON_UNLOCKED] == true) return
        if (p.inventory.contains(Items.PRISON_KEY) || p.bank.contains(Items.PRISON_KEY)) return
        p.world.spawn(gg.rsmod.game.model.entity.GroundItem(Items.PRISON_KEY, 1, npc.tile, p))
    }

    /** Twig (cell key 1) and Berry (cell key 2): Thieving 30; a key only while the prisoner it frees is still locked up. */
    suspend fun pickpocket(task: QueueTask, guard: Npc, key: Int) {
        val p = task.player
        val name = if (key == Items.CELL_KEY_1) "Twig" else "Berry"
        if (p.skills.getCurrentLevel(Skills.THIEVING) < 30) {
            p.message("You need to be a level 30 thief to pickpocket $name.")
            return
        }
        p.animate(881)
        task.wait(3)
        val level = p.skills.getCurrentLevel(Skills.THIEVING).toDouble()
        val chance = kotlin.math.ceil((level * 50 - 30) / 30 / 3 * 4)
        if (chance < kotlin.random.Random.nextInt(100)) {
            guard.forceChat("What you think you doing?")
            guard.attack(p)
            return
        }
        val freed = if (key == Items.CELL_KEY_1) EADGAR_FREED else GODRIC_FREED
        if (inPrisonStep(p) && p.attr[freed] != true && !p.inventory.contains(key)) {
            if (p.inventory.freeSlotCount < 1) {
                p.message("You don't have enough inventory space.")
                return
            }
            p.inventory.add(key, 1)
            p.message("You find a small key on $name.")
        } else {
            p.message("You find nothing on $name.")
        }
    }

    /** Both prisoners free: step 3 is done. True when it was completed now. */
    internal fun finishPrison(p: Player): Boolean {
        if (p.attr[EADGAR_FREED] != true || p.attr[GODRIC_FREED] != true || !inPrisonStep(p)) return false
        FoundationQuests.completeStep(p, this, PRISON_STAGE)
        return true
    }

    /** Cell door 3765 (Eadgar, cell key 1) or 3767 (Godric, cell key 2); both freed = step 3 done. */
    suspend fun cellDoor(task: QueueTask, door: GameObject) {
        val p = task.player
        val eadgar = door.id == Objs.CELL_DOOR_3765
        val key = if (eadgar) Items.CELL_KEY_1 else Items.CELL_KEY_2
        val freed = if (eadgar) EADGAR_FREED else GODRIC_FREED
        // Audit 25-12: walking away from the last prisoner's thanks left both cells open and the step undone; such an account goes on here.
        if (finishPrison(p)) return
        if (!p.inventory.contains(key) || !inPrisonStep(p) || p.attr[freed] == true) {
            p.message("The cell door is locked.")
            return
        }
        p.message("You unlock the cell door.")
        DoorCrossing.swingOpenFor(p, door, if (eadgar) 3766 else 3768, ticks = 2)
        p.attr[freed] = true
        finishPrison(p)
        if (eadgar) {
            task.chatNpc("Thanks! I'm off back home!", npc = Npcs.EADGAR, facialExpression = FacialExpression.HAPPY)
        } else {
            task.chatNpc("Thank you, my friend.", npc = Npcs.GODRIC, facialExpression = FacialExpression.HAPPY)
        }
    }
}

/**
 * ONTGR (Troll Stronghold): after the quest Dunstan hands out a lost Law talisman again for 1,000 coins (OSRS Wiki).
 * True when he spoke (offer taken or declined).
 */
suspend fun QueueTask.lawTalismanReclaim(): Boolean {
    if (!gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, "Troll Stronghold")) return false
    chatNpc("Lost your Law talisman? I can", "make another for 1,000 coins.", facialExpression = FacialExpression.CALM_TALK)
    if (options("Buy a Law talisman (1,000 coins).", "No thanks.", title = "Law talisman") != 1) return true
    if (player.inventory.contains(Items.LAW_TALISMAN)) {
        chatNpc("You already have one.", facialExpression = FacialExpression.CALM_TALK)
        return true
    }
    if (player.inventory.getItemCount(Items.COINS_995) < 1_000) {
        chatNpc("You do not have 1,000 coins.", facialExpression = FacialExpression.SAD)
        return true
    }
    player.inventory.remove(Items.COINS_995, 1_000)
    FoundationRewards.grant(player, Items.LAW_TALISMAN, 1)
    chatNpc("Here you go. Keep it safe this time.", facialExpression = FacialExpression.HAPPY)
    return true
}
