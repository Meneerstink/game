package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestFights
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

/**
 * PROJECT48 Q17 + QUESTS-VOLLEDIG 14: Tree Gnome Village in full (donors: 2009scape kandarin/quest/tree and Darkan quests/treegnomevillage on this
 * 667 map; order and places of the OSRS quest from RuneLite's Quest Helper). No skill requirements; 2 QP, 11,450 Attack XP, the gnome amulet and the
 * use of the spirit trees (mechanics/travel/SpiritTrees.kt). Conversations: [TreeGnomeTalk]; bindings: tree_gnome_village.plugin.kts. Accounts of the
 * old short version (four steps) stand on the step with the same number and play on from there.
 */
object TreeGnomeVillage : ShortQuest(
    name = "Tree Gnome Village",
    startPoint = "Speak to King Bolren in the centre of the Tree Gnome Village maze.",
    rewards = "2 Quest Points, 11,450 Attack XP, the Gnome amulet, the use of the spirit trees.",
    pointReward = 2,
    questId = Varps.TREE_GNOME_VILLAGE_PROGRESS,
    slot = 110,
    completedValue = 8, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.KING_BOLREN,
    startNpcName = "King Bolren",
    startPlace = "the Tree Gnome Village",
    startLocation = Tile(2542, 3169, 0),
) {
    // The steps, in the order they are played.
    const val MONTAI = 1
    const val WOOD = 2
    const val PLAN = 3
    const val TRACKERS = 4
    const val ORB = 5
    const val WARLORD = 6
    const val RETURN = 7

    /** Loads of normal logs the commander wants. */
    const val LOADS = 6

    enum class Tracker(val npc: Int, val coordinate: String, val place: String, val post: Tile, val talkFrom: Tile = post) {
        HEIGHT(Npcs.TRACKER_GNOME_1, "height coordinate", "the north-west of the battlefield", Tile(2502, 3261, 0)),
        Y(Npcs.TRACKER_GNOME_2, "y coordinate", "the jail east of the Khazard stronghold", Tile(2524, 3257, 0), Tile(2524, 3256, 0)),
        X(Npcs.TRACKER_GNOME_3, "x coordinate", "the west of the battlefield", Tile(2496, 3235, 0)),
    }

    /** What the third tracker says for the x coordinates 0001 to 0004. */
    val RIDDLES = listOf("Less than my hands.", "More than my head, less than my fingers.", "More than we but less than our feet.", "My legs and your legs.")

    // Places on the 667 map (cache dump 25-12-2026).
    private val BOLREN_POST = Tile(2542, 3169, 0)
    private val MONTAI_POST = Tile(2523, 3211, 0)
    val BALLISTA = Tile(2508, 3210, 0)
    private val BALLISTA_FRONT = Tile(2509, 3209, 0)
    val WALL = Tile(2509, 3253, 0)
    val WALL_SOUTH = Tile(2509, 3252, 0)
    val WALL_NORTH = Tile(2509, 3254, 0)
    val TOWER_LADDER = Tile(2503, 3252, 0)
    val CHEST = Tile(2506, 3259, 1)
    val CHEST_FRONT = Tile(2506, 3258, 1)
    val WARLORD_POST = Tile(2457, 3302, 0)
    val MAZE_ENTRANCE = Tile(2504, 3192, 0)
    val MAZE_VILLAGE = Tile(2515, 3159, 0)
    private val SPIRIT_TREE = Tile(2543, 3168, 0)

    private val stateKey = AttributeKey<Int>(persistenceKey = "tree_gnome_trackers")
    private val xKey = AttributeKey<Int>(persistenceKey = "tree_gnome_x")

    override val ownSteps: Boolean get() = true

    override val needs = QuestRequirements(extra = listOf("Must be able to defeat a level 112 Khazard warlord (it can be safespotted)."))

    override val recommendation = Recommendation.combat(60)

    override val reward =
        QuestReward(
            icon = Items.GNOME_AMULET,
            xp = listOf(Skills.ATTACK to 11_450.0),
            items = listOf(Items.GNOME_AMULET to 1),
            lines = listOf("2 Quest Points", "11,450 Attack XP", "The Gnome amulet", "Use of the spirit trees"),
        )

    override suspend fun QueueTask.intro(): Boolean = with(TreeGnomeTalk) { bolrenIntro() }

    override suspend fun QueueTask.afterStep(stage: Int) {
        with(TreeGnomeTalk) {
            when (stage) {
                0 -> shownOut("We're out of the maze now. Please hurry, we must have the orb if we are to survive.")
                ORB -> shownOut("Good luck friend.")
            }
        }
    }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.COMMANDER_MONTAI,
                journal = listOf("Khazard troops stole an orb of protection. ${red("Commander Montai")}, on", "the battlefield north of the maze, can help me get it back."),
                done = listOf("I offered Commander Montai my help."),
                place = "the Khazard battlefield",
                location = MONTAI_POST,
                talk = { with(TreeGnomeTalk) { montaiWood() } },
            ),
            QuestStep(
                npc = Npcs.COMMANDER_MONTAI,
                journal = listOf("Commander Montai asked me for ${red("6 normal logs")}, to make more", "battlements."),
                done = listOf("I brought Commander Montai six loads of logs."),
                place = "the Khazard battlefield",
                location = MONTAI_POST,
                tip = "Bring 6 normal logs.",
                talk = { with(TreeGnomeTalk) { montaiLogs() } },
            ),
            QuestStep(
                npc = Npcs.COMMANDER_MONTAI,
                journal = listOf("I should ask ${red("Commander Montai")} for further instructions."),
                done = listOf("Commander Montai told me about the ballista."),
                place = "the Khazard battlefield",
                location = MONTAI_POST,
                talk = { with(TreeGnomeTalk) { montaiTrackers() } },
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I need three coordinates from the three ${red("tracker gnomes")} on the", "battlefield. Then I can fire the ${red("ballista")} at the Khazard stronghold."),
                done = listOf("I breached the Khazard stronghold with the ballista."),
                place = "the Khazard battlefield",
                location = BALLISTA_FRONT,
            ),
            QuestStep(
                npc = Npcs.KING_BOLREN,
                journal = listOf("There is a hole in the stronghold. I should climb in, find the ${red("orb of")}", "${red("protection")} and take it to ${red("King Bolren")}."),
                done = listOf("I returned the first orb of protection to King Bolren."),
                place = "the Tree Gnome Village",
                location = BOLREN_POST,
                talk = { with(TreeGnomeTalk) { bolrenOrb() } },
            ),
            QuestStep(
                npc = Npcs.KHAZARD_WARLORD,
                journal = listOf("Khazard troops took the other orbs as well. A ${red("Khazard warlord")}", "(level 112) north of the stronghold carries them."),
                done = listOf("I defeated the Khazard warlord and took the orbs."),
                place = "the Khazard warlord",
                location = WARLORD_POST,
                tip = "The Khazard warlord hits hard. Bring good food.",
                gives = listOf(Items.ORBS_OF_PROTECTION to 1),
                fight = QuestFight(Npcs.KHAZARD_WARLORD, "Khazard warlord", 112, WARLORD_POST, "", challenge = true),
                talk = {
                    if (with(TreeGnomeTalk) { warlord() }) QuestFights.start(player, TreeGnomeVillage, WARLORD)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.KING_BOLREN,
                journal = listOf("I should return the ${red("orbs of protection")} to ${red("King Bolren")}."),
                done = listOf("I returned the orbs of protection to King Bolren."),
                place = "the Tree Gnome Village",
                location = BOLREN_POST,
                talk = { with(TreeGnomeTalk) { bolrenReturn() } },
            ),
        )

    // ------------------------------------------------------------------------------------------------ the Quest Helper

    private fun clue(npc: Int, line: String, place: String, tile: Tile, tip: String? = null) = QuestStep(npc, listOf(line), emptyList(), place, tile, tip = tip)

    private fun owns(player: Player, item: Int) = Possessions.owns(player, setOf(item))

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when {
            stage == TRACKERS && !knowsAll(player) -> {
                val next = Tracker.values().first { !knows(player, it) }
                clue(next.npc, "Ask ${next.article()} tracker gnome for the ${next.coordinate}.", next.place, next.talkFrom)
            }
            stage == TRACKERS -> clue(-1, "Fire the ballista: the x coordinate is 000${xCoordinate(player)}.", "the Khazard battlefield", BALLISTA_FRONT)
            stage == ORB && !owns(player, Items.ORB_OF_PROTECTION) ->
                if (player.tile.height == 1) {
                    clue(-1, "Take the orb of protection from the chest.", "the Khazard stronghold", CHEST_FRONT)
                } else if (inStronghold(player.tile)) {
                    clue(-1, "Climb the ladder to the chest.", "the Khazard stronghold", TOWER_LADDER)
                } else {
                    clue(-1, "Climb over the crumbled wall of the Khazard stronghold.", "the Khazard stronghold", WALL_SOUTH, "A level 48 Khazard commander waits on both floors.")
                }
            stage == RETURN && !owns(player, Items.ORBS_OF_PROTECTION) -> clue(Npcs.KHAZARD_WARLORD, "Defeat the Khazard warlord again for the orbs of protection.", "the Khazard warlord", WARLORD_POST)
            else -> super.helperStep(player, stage)
        }

    private fun Tracker.article() = when (this) { Tracker.HEIGHT -> "the first"; Tracker.Y -> "the second"; Tracker.X -> "the third" }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        if (stage !in MONTAI..RETURN || steps[stage - 1].npc == npc) return null
        val tracker = Tracker.values().firstOrNull { it.npc == npc }
        return when {
            npc == Npcs.KING_BOLREN -> ({ with(TreeGnomeTalk) { bolrenWaits(stage) } })
            npc == Npcs.COMMANDER_MONTAI -> ({ with(TreeGnomeTalk) { montaiWaits(stage) } })
            tracker != null && stage >= TRACKERS -> ({ with(TreeGnomeTalk) { tracker(tracker, stage) } })
            npc == Npcs.KHAZARD_WARLORD && stage in ORB..RETURN -> ({ with(TreeGnomeTalk) { warlordWaits() } })
            npc == Npcs.REMSAI -> ({ with(TreeGnomeTalk) { remsai(stage) } })
            else -> null
        }
    }

    override fun onReset(player: Player) {
        player.attr.remove(stateKey)
        player.attr.remove(xKey)
    }

    override fun onStepDone(player: Player, stage: Int) {
        if (stage == WARLORD) vapour(player)
    }

    // ------------------------------------------------------------------------------------------------ state

    fun stageOf(player: Player): Int = if (isFinished(player)) completedValue else stage(player)

    private fun complete(player: Player, stage: Int): Boolean {
        if (isFinished(player) || stage(player) != stage) return false
        FoundationQuests.completeStep(player, this, stage)
        return true
    }

    fun knows(player: Player, tracker: Tracker): Boolean = (player.attr[stateKey] ?: 0) and (1 shl tracker.ordinal) != 0

    fun knowsAll(player: Player): Boolean = Tracker.values().all { knows(player, it) }

    fun learn(player: Player, tracker: Tracker) {
        if (stageOf(player) != TRACKERS || knows(player, tracker)) return
        player.attr[stateKey] = (player.attr[stateKey] ?: 0) or (1 shl tracker.ordinal)
        QuestHelper.start(player)
    }

    /** The x coordinate of this account (1..4), rolled once. */
    fun xCoordinate(player: Player): Int = player.attr[xKey] ?: (player.world.random(3) + 1).also { player.attr[xKey] = it }

    fun outsideMaze(tile: Tile): Boolean = tile.z > WALL_OF_THE_VILLAGE

    fun inStronghold(tile: Tile): Boolean = tile.height == 0 && tile.x in 2500..2512 && tile.z in 3251..3259 && !(tile.x >= 2505 && tile.z <= 3252) && !(tile.x >= 2506 && tile.z <= 3253)

    // ------------------------------------------------------------------------------------------------ the ballista and the stronghold

    /** True when [aim] breaks the wall now. */
    fun shoot(player: Player, aim: Int): Boolean = knowsAll(player) && aim == xCoordinate(player) && complete(player, TRACKERS)

    /** The crumbled wall lets the player through once his ballista hit it. */
    fun breached(player: Player): Boolean = stageOf(player) >= ORB

    /** Fresh over the wall and after the orb: the commander on the ground floor stops the player. */
    fun intruder(player: Player) {
        if (stageOf(player) != ORB) return
        val commander = commander(player) ?: return
        player.world.queue {
            commander.forceChat("What? How did you manage to get in here.")
            wait(2)
            player.forceChat("I've come for the orb.")
            wait(1)
            if (!commander.isSpawned() || !commander.isAlive() || !player.isOnline || player.isDead()) return@queue
            commander.forceChat("I'll never let you take it.")
            commander.attack(player)
        }
    }

    /** The Khazard commander on the player's floor of the stronghold; null when he is dead or fights somebody else. */
    fun commander(player: Player): Npc? {
        var found: Npc? = null
        player.world.npcs.forEach { npc ->
            if (npc.id == Npcs.KHAZARD_COMMANDER && npc.isSpawned() && npc.isAlive() && npc.tile.height == player.tile.height && npc.tile.isWithinRadius(player.tile, 8)) found = npc
        }
        return found
    }

    /** True when the chest gives up the orb now. */
    fun searchChest(player: Player): Boolean =
        stageOf(player) == ORB && !owns(player, Items.ORB_OF_PROTECTION) && player.inventory.add(Items.ORB_OF_PROTECTION).hasSucceeded().also { if (it) QuestHelper.start(player) }

    // ------------------------------------------------------------------------------------------------ the warlord

    /** A warlord killed without the conversation (Attack) carries the orbs too; so does the next one for a player who lost them. */
    fun warlordKilled(killer: Player, npc: Npc) {
        if (npc.id != Npcs.KHAZARD_WARLORD) return
        if (complete(killer, WARLORD)) return
        if (stageOf(killer) != RETURN || owns(killer, Items.ORBS_OF_PROTECTION)) return
        FoundationRewards.grant(killer, Items.ORBS_OF_PROTECTION, 1)
        vapour(killer)
    }

    private fun vapour(player: Player) {
        player.queue { messageBox("As the warlord falls to the ground, a ghostly vapour floats upwards from his battle-worn armour. You search his satchel and find the orbs of protection.") }
    }

    // ------------------------------------------------------------------------------------------------ Elkoy and the ceremony

    /**
     * Elkoy shows the way through the maze. A conversation (STANDARD) stands still behind a main-screen window
     * (PawnQueueTaskSet.isPaused), so the walk is a task of its own and the conversation goes on after it: inside the conversation
     * the screen stayed black for ever (seen in the client 25-12).
     */
    suspend fun escort(task: QueueTask, to: Tile) {
        val player = task.player
        var arrived = false
        player.lockingQueue(TaskPriority.WEAK) {
            player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(3)
            player.moveTo(to) // NOT-QUEST-TRAVEL: Elkoy leads the way through the maze
            player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(3)
            player.closeMainInterface()
            arrived = true
        }
        task.wait { arrived }
    }

    /** The gnomes round the spirit tree chant and the orbs settle in its branches (donor 2009scape KingBolrenDialogue). */
    suspend fun ceremony(task: QueueTask) {
        val player = task.player
        val world = player.world
        player.faceTile(SPIRIT_TREE)
        var chanting = 0
        world.npcs.forEach { npc ->
            if (npc.id != Npcs.LOCAL_GNOME_485 || !npc.isSpawned() || !npc.tile.isWithinRadius(SPIRIT_TREE, 8)) return@forEach
            npc.faceTile(SPIRIT_TREE)
            npc.animate(CHANT_ANIM)
            npc.forceChat(if (chanting++ < 2) "En tanai." else "Su tana.")
        }
        task.wait(1)
        player.graphic(ORBS_GFX)
        task.wait(2)
        world.getObject(SPIRIT_TREE, ObjectType.INTERACTABLE)?.let { player.write(LocAnimMessage(it, ORBS_IN_TREE_ANIM)) }
        task.wait(2)
    }

    private const val WALL_OF_THE_VILLAGE = 3161
    private const val CHANT_ANIM = 197
    private const val ORBS_GFX = 79
    private const val ORBS_IN_TREE_ANIM = 333
    private const val FADE_IN = 115
    private const val FADE_OUT = 170
}
