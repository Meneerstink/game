package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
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
 * PROJECT48 Q18 + QUESTS-VOLLEDIG 13: The Grand Tree as in OSRS (donor: 2009scape kandarin/quest/grandtree on this 667 map; OSRS Wiki walkthrough and
 * transcript 25-12-2026). 25 Agility (boostable), a level 172 Black demon; 5 QP, 18,400 Attack XP, 7,900 Agility XP, 2,150 Magic XP.
 * ONTGR: the gnome gliders (mechanics\travel\gnome_glider.plugin.kts), the Gnome Stronghold rocks shortcut and the Grand Tree mine (roots 2451).
 * Conversations: [GrandTreeTalk]; bindings: grand_tree.plugin.kts. Accounts of the old short version (six steps) stand on the step with the same number
 * and play on from there: every step works without anything from the steps before it.
 */
object TheGrandTree : ShortQuest(
    name = "The Grand Tree",
    startPoint = "Speak to King Narnode Shareen in the Grand Tree.",
    rewards = "5 Quest Points, 18,400 Attack XP, 7,900 Agility XP, 2,150 Magic XP, the gnome gliders and the Stronghold rocks.",
    pointReward = 5,
    questId = Varps.THE_GRAND_TREE_PROGRESS,
    slot = 56,
    completedValue = 16, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.KING_NARNODE_SHAREEN,
    startNpcName = "King Narnode Shareen",
    startPlace = "the Grand Tree",
    startLocation = Tile(2466, 3497, 0),
) {
    // The steps, in the order they are played.
    const val HAZELMERE = 1
    const val TRANSLATION = 2
    const val GLOUGH = 3
    const val ROCKS_FOUND = 4
    const val PRISONER = 5
    const val ACCUSE = 6
    const val CELL = 7
    const val SHIPYARD = 8
    const val CHARLIES_ORDER = 9
    const val CHEST_TALK = 10
    const val CHEST = 11
    const val PLANS = 12
    const val DEMON = 13
    const val TUNNEL = 14
    const val ROCK = 15

    // Places on the 667 map (cache dump 25-12-2026).
    private val KING_POST = Tile(2466, 3497, 0)
    val TREE_FLOOR = Tile(2464, 3497, 0)
    val TUNNEL_LADDER = Tile(2464, 9897, 0)
    val TUNNEL_KING = Tile(2466, 9896, 0)
    private val HAZELMERE_POST = Tile(2677, 3088, 1)
    private val GLOUGHS_HOUSE = Tile(2479, 3463, 1)
    private val CUPBOARD = Tile(2477, 3463, 1)
    private val CHEST_FRONT = Tile(2482, 3463, 1)
    val TREE_FOOT = Tile(2485, 3464, 1)
    val PLATFORM = Tile(2487, 3465, 2)
    val CHARLIES_CELL = Tile(2464, 3495, 3)
    val PLAYERS_CELL = Tile(2464, 3496, 3)
    val CELL_DOOR = Tile(2465, 3496, 3)
    private val ERRDO_POST = Tile(2465, 3504, 3)
    val CRASH = Tile(2917, 3054, 0)
    private val CRASHED_ERRDO = Tile(2918, 3057, 0)
    private val SHIPYARD_GATE = Tile(2944, 3041, 0)
    private val FOREMAN_POST = Tile(2999, 3043, 0)
    val OFFICE_FOREMAN = Tile(2954, 3025, 0)
    val OFFICE = Tile(2955, 3025, 0)
    private val ANITA_POST = Tile(2390, 3514, 1)
    val STRONGHOLD_GATE = Tile(2461, 3385, 0)
    private val OUTSIDE_GATE = Tile(2461, 3382, 0)

    /** Under Glough's trapdoor, and where his demon and he himself stand. */
    val BELOW_TRAPDOOR = Tile(2491, 9864, 0)
    val DEMON_FIGHT = Tile(2485, 9864, 0)
    private val GLOUGH_BELOW = Tile(2489, 9864, 0)

    /** T, U, Z, O: the twigs and the pillar each letter belongs on ("tuzo" = open in the translation book). */
    val TWIGS = listOf(Items.TWIGS, Items.TWIGS_790, Items.TWIGS_791, Items.TWIGS_792)
    val PILLARS = listOf(Objs.PILLAR_2440, Objs.PILLAR_2441, Objs.PILLAR_2442, Objs.PILLAR_2443)
    private val PILLAR_TILES = listOf(Tile(2485, 3467, 2), Tile(2486, 3467, 2), Tile(2487, 3467, 2), Tile(2488, 3467, 2))

    /** The roots of the tunnels a player can walk to without the mine behind the roots 2451; one of them hides the rock. */
    val ROOTS =
        listOf(
            Tile(2465, 9891, 0), Tile(2467, 9896, 0), Tile(2468, 9890, 0), Tile(2473, 9897, 0), Tile(2456, 9886, 0), Tile(2457, 9881, 0),
            Tile(2467, 9872, 0), Tile(2485, 9885, 0), Tile(2490, 9889, 0),
        )

    private val openKey = AttributeKey<Boolean>(persistenceKey = "grand_tree_trapdoor")
    private val toldKingKey = AttributeKey<Boolean>(persistenceKey = "grand_tree_told_king")
    private val rockKey = AttributeKey<Int>(persistenceKey = "grand_tree_rock")
    private val gloughKey = AttributeKey<Npc>()

    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.AGILITY to 25),
            boostable = setOf(Skills.AGILITY),
            extra = listOf("Must be able to defeat a level 172 Black demon (it can be safespotted)."),
        )

    override val recommendation = Recommendation.combat(50)

    override val reward =
        QuestReward(
            icon = Items.DACONIA_ROCK,
            xp = listOf(Skills.ATTACK to 18_400.0, Skills.AGILITY to 7_900.0, Skills.MAGIC to 2_150.0),
            lines = listOf("5 Quest Points", "18,400 Attack XP", "7,900 Agility XP", "2,150 Magic XP", "Use of the gnome gliders", "The Stronghold rocks shortcut"),
        )

    override suspend fun QueueTask.intro(): Boolean = with(GrandTreeTalk) { kingIntro() }

    private fun step(npc: Int, journal: List<String>, done: String, place: String, tile: Tile, tip: String? = null, fight: QuestFight? = null, travel: Tile? = null, talk: suspend QueueTask.() -> Boolean = { false }) =
        QuestStep(npc = npc, journal = journal, done = listOf(done), place = place, location = tile, tip = tip, fight = fight, travel = travel, talk = talk)

    override val steps =
        listOf(
            step(
                Npcs.HAZELMERE,
                listOf("I should take the ${red("bark sample")} to ${red("Hazelmere")}, high on a hill on an", "island east of Yanille."),
                "Hazelmere wrote his answer on a scroll in the old tongue.",
                "Hazelmere's island, east of Yanille",
                HAZELMERE_POST,
                talk = { with(GrandTreeTalk) { hazelmere() } },
            ),
            step(
                Npcs.KING_NARNODE_SHAREEN,
                listOf("I should translate ${red("Hazelmere's scroll")} with the translation book", "and tell ${red("King Narnode")} what it says."),
                "Someone with the King's seal took the Daconia rocks, which kill the tree.",
                "the Grand Tree",
                KING_POST,
                tip = "Nothing the king offers first is right. Then: a man came with the King's seal, he got the Daconia rocks, they will kill the tree.",
                talk = { with(GrandTreeTalk) { kingTranslation() } },
            ),
            step(
                Npcs.GLOUGH,
                listOf("I should warn ${red("Glough")}, the chief tree guardian. He lives in a tree", "house in front of the Grand Tree."),
                "Glough said he would take care of it.",
                "Glough's tree house",
                GLOUGHS_HOUSE,
                talk = { with(GrandTreeTalk) { gloughNews() } },
            ),
            step(
                Npcs.KING_NARNODE_SHAREEN,
                listOf("I should go back to ${red("King Narnode")}."),
                "Glough had already caught a human with three Daconia rocks.",
                "the Grand Tree",
                KING_POST,
                talk = { with(GrandTreeTalk) { kingAboutCharlie() } },
            ),
            step(
                Npcs.CHARLIE,
                listOf("I should speak to the ${red("prisoner")} at the top of the Grand Tree."),
                "Charlie told me that Glough paid him to fetch the rocks.",
                "the top floor of the Grand Tree",
                CELL_DOOR,
                talk = { with(GrandTreeTalk) { charliePrisoner() } },
            ),
            step(
                Npcs.GLOUGH,
                listOf("I should search ${red("Glough's home")} and then ask him what he is up to."),
                "Glough had me locked up.",
                "Glough's tree house",
                GLOUGHS_HOUSE,
                talk = { with(GrandTreeTalk) { gloughAccused() } },
            ),
            step(
                Npcs.CHARLIE,
                listOf("I am locked up next to ${red("Charlie")}. I should talk to him."),
                "Charlie sent me to the foreman of the Karamja shipyard; the king let me out.",
                "the top floor of the Grand Tree",
                CELL_DOOR,
                talk = { with(GrandTreeTalk) { charlieCell() } },
            ),
            step(
                Npcs.FOREMAN,
                listOf(
                    "${red("Captain Errdo")} at the top of the tree can fly me to Karamja. I should",
                    "ask the ${red("foreman")} of the shipyard there what Glough is up to.",
                    "The password at the gate is ${red("Ka-Lu-Min")}.",
                ),
                "The foreman gave me Glough's order: lumber for 30 battleships.",
                "the Karamja shipyard",
                FOREMAN_POST,
                tip = "The foreman asks three questions: Glough's wife is dead, he loves worm holes and his girlfriend is Anita.",
                talk = { with(GrandTreeTalk) { foreman() } },
            ),
            step(
                Npcs.KING_NARNODE_SHAREEN,
                listOf("I should tell ${red("King Narnode")} what Glough is planning."),
                "The king did not believe me.",
                "the Grand Tree",
                KING_POST,
                tip = "The guards no longer let you in at the gate; Femi, just outside it, smuggles you in.",
                talk = { with(GrandTreeTalk) { kingAccusation() } },
            ),
            step(
                Npcs.CHARLIE,
                listOf("I need proof. Perhaps ${red("Charlie")} knows more."),
                "Charlie told me that Glough's chest key is at his girlfriend's house.",
                "the top floor of the Grand Tree",
                CELL_DOOR,
                talk = { with(GrandTreeTalk) { charlieKey() } },
            ),
            step(
                -1,
                listOf("I should get Glough's key from ${red("Anita")}, west of the toad swamp, and", "open the ${red("chest")} in his house."),
                "I found Glough's invasion plans in his chest.",
                "Anita's house",
                ANITA_POST,
            ),
            step(
                Npcs.KING_NARNODE_SHAREEN,
                listOf("I should show the ${red("invasion plans")} to ${red("King Narnode")}."),
                "The king called it no proof and gave me the odd twigs of Glough's house.",
                "the Grand Tree",
                KING_POST,
                tip = "Leave three inventory slots free.",
                talk = { with(GrandTreeTalk) { kingPlans() } },
            ),
            step(
                -1,
                listOf("I should find out what the ${red("twigs")} are for. There are pillars on the", "lookout in the tree by Glough's house. A level 172 ${red("Black demon")} may wait", "below."),
                "I defeated Glough's Black demon.",
                "Glough's tree house",
                DEMON_FIGHT,
                travel = TREE_FOOT,
                tip = "The Black demon (level 172) uses melee only: protect from melee, or safespot it north-east of the ladder.",
                fight = QuestFight(Npcs.BLACK_DEMON_677, "Black demon", 172, DEMON_FIGHT, "", challenge = true),
            ),
            step(
                Npcs.KING_NARNODE_SHAREEN,
                listOf("I should follow the tunnel and tell ${red("King Narnode")} what happened."),
                "Glough was found hiding under a horde of Daconia rocks.",
                "the tunnels under the Grand Tree",
                TUNNEL_KING,
                talk = { with(GrandTreeTalk) { kingConvinced() } },
            ),
            step(
                Npcs.KING_NARNODE_SHAREEN,
                listOf("I should search the ${red("roots")} in the tunnels for the last ${red("Daconia rock")}", "and take it to ${red("King Narnode")}."),
                "I found the last Daconia rock. The Grand Tree is saved.",
                "the tunnels under the Grand Tree",
                TUNNEL_KING,
                talk = { with(GrandTreeTalk) { kingRock() } },
            ),
        )

    private fun clue(npc: Int, line: String, place: String, tile: Tile, tip: String? = null) = QuestStep(npc, listOf(line), emptyList(), place, tile, tip = tip)

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when {
            stage == ACCUSE && !Possessions.owns(player, setOf(Items.GLOUGHS_JOURNAL)) -> clue(-1, "Search the cupboard in Glough's house.", "Glough's tree house", CUPBOARD)
            stage == SHIPYARD && !onKaramja(player.tile) -> clue(Npcs.CAPTAIN_ERRDO, "Ask Captain Errdo at the top of the Grand Tree to fly you to Karamja.", "the top floor of the Grand Tree", ERRDO_POST)
            stage == SHIPYARD && player.tile.x < SHIPYARD_GATE.x -> clue(-1, "Open the gate of the shipyard: Glough sent you, the password is Ka-Lu-Min.", "the Karamja shipyard", SHIPYARD_GATE)
            stage == CHEST && !Possessions.owns(player, setOf(Items.GLOUGHS_KEY)) -> clue(Npcs.ANITA, "Ask Anita for Glough's key.", "Anita's house", ANITA_POST)
            stage == CHEST -> clue(-1, "Use Glough's key on the chest in his house.", "Glough's tree house", CHEST_FRONT)
            stage == DEMON && QuestFights.active(player) == null && trapdoorOpen(player) ->
                clue(-1, "Go down the trapdoor on the lookout. Be ready to fight a level 172 Black demon.", "Glough's tree house", PLATFORM, steps[DEMON - 1].tip)
            stage == DEMON && QuestFights.active(player) == null && player.tile.height == PLATFORM.height ->
                clue(-1, "Put the twigs on the four pillars so that they spell TUZO, from the west.", "Glough's tree house", PLATFORM)
            stage == DEMON && QuestFights.active(player) == null -> clue(-1, "Climb the tree by Glough's chest.", "Glough's tree house", TREE_FOOT)
            stage == ROCK && !player.inventory.contains(Items.DACONIA_ROCK) -> clue(-1, "Search every root in the tunnels.", "the tunnels under the Grand Tree", TUNNEL_KING)
            else -> super.helperStep(player, stage)
        }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        if (stage !in HAZELMERE..ROCK || steps[stage - 1].npc == npc) return null
        return when (npc) {
            Npcs.KING_NARNODE_SHAREEN -> ({ with(GrandTreeTalk) { kingWaits(stage) } })
            Npcs.HAZELMERE -> if (stage == TRANSLATION) ({ with(GrandTreeTalk) { hazelmereAgain() } }) else null
            Npcs.GLOUGH -> ({ with(GrandTreeTalk) { if (underground(player.tile)) play(Npcs.GLOUGH, "!Just die, human!") else gloughWaits(stage) } })
            Npcs.CHARLIE ->
                if (stage == CHARLIES_ORDER) {
                    ({ if (with(GrandTreeTalk) { charlieKey() }) skipTo(player, CHARLIES_ORDER, CHEST) })
                } else {
                    ({ with(GrandTreeTalk) { charlieWaits(stage) } })
                }
            Npcs.ANITA -> if (stage == CHEST || stage == PLANS) ({ with(GrandTreeTalk) { anita() } }) else null
            Npcs.CAPTAIN_ERRDO ->
                if (stage != SHIPYARD) {
                    null
                } else if (player.tile.height == ERRDO_POST.height) {
                    ({ if (with(GrandTreeTalk) { errdoFlight() } && gg.rsmod.plugins.content.mechanics.pvp.DangerWarning.confirmQuestTravel(this, CRASH)) fly(player) })
                } else {
                    ({ with(GrandTreeTalk) { errdoAgain() } })
                }
            Npcs.FOREMAN -> if (stage in CHARLIES_ORDER..CHEST_TALK) ({ with(GrandTreeTalk) { foreman() } }) else null
            Npcs.FEMI -> if (stage in SHIPYARD..DEMON && player.tile.z < STRONGHOLD_GATE.z) ({ with(GrandTreeTalk) { femi() } }) else null
            else -> null
        }
    }

    override fun onStepDone(player: Player, stage: Int) {
        if (stage == DEMON) {
            player.attr[gloughKey]?.let { glough ->
                if (glough.isSpawned()) {
                    glough.forceChat("Mummy!")
                    player.world.queue {
                        wait(3)
                        if (glough.isSpawned()) player.world.remove(glough)
                    }
                }
            }
            player.attr.remove(gloughKey)
        }
        if (stage == ROCK) onReset(player)
    }

    override fun onReset(player: Player) = listOf(openKey, toldKingKey, rockKey).forEach { player.attr.remove(it) }

    // ------------------------------------------------------------------------------------------------ state

    fun trapdoorOpen(player: Player): Boolean = player.attr[openKey] == true

    fun toldKing(player: Player): Boolean = player.attr[toldKingKey] == true

    fun tellKing(player: Player) = player.attr.set(toldKingKey, true)

    fun give(player: Player, item: Int) = FoundationRewards.grant(player, item, 1)

    private fun skipTo(player: Player, from: Int, to: Int) {
        if (stage(player) != from) return
        setStage(player, to)
        player.message("Your quest journal has been updated: <col=5861e9>$name")
        QuestHelper.start(player)
    }

    private fun complete(player: Player, stage: Int): Boolean {
        if (isFinished(player) || stage(player) != stage) return false
        FoundationQuests.completeStep(player, this, stage)
        return true
    }

    fun underground(tile: Tile): Boolean = tile.x in 2432..2495 && tile.z in 9856..9919

    fun inOffice(tile: Tile): Boolean = tile.height == 0 && tile.x in 2952..2957 && tile.z in 3022..3027

    private fun onKaramja(tile: Tile): Boolean = tile.x in 2750..3010 && tile.z in 2880..3200

    /** May this player use the king's own trapdoor to the tunnels? */
    fun mayEnterTunnels(player: Player): Boolean = isFinished(player) || stage(player) >= TUNNEL

    // ------------------------------------------------------------------------------------------------ people who come and go

    /** An npc only [player] sees, standing there until he walks away (20 tiles), logs out or [ticks] have passed. */
    private fun guest(player: Player, id: Int, tile: Tile, ticks: Int = 100): Npc {
        val world = player.world
        val npc = Npc(player, id, tile, world)
        npc.respawnOverride = false
        world.spawn(npc)
        world.queue {
            var left = ticks
            while (left > 0 && npc.isSpawned() && player.isOnline && !player.isDead() && player.tile.height == tile.height && player.tile.isWithinRadius(npc.tile, 20)) {
                wait(5)
                left -= 5
            }
            if (npc.isSpawned()) world.remove(npc)
        }
        return npc
    }

    private fun nearest(player: Player, range: Int, match: (Npc) -> Boolean): Npc? {
        var best: Npc? = null
        player.world.npcs.forEach { npc ->
            if (!match(npc) || !npc.isSpawned() || !npc.isAlive() || npc.tile.height != player.tile.height || !npc.tile.isWithinRadius(player.tile, range)) return@forEach
            if (best == null || npc.tile.getDistance(player.tile) < best!!.tile.getDistance(player.tile)) best = npc
        }
        return best
    }

    suspend fun goBelow(task: QueueTask) = climb(task, TUNNEL_LADDER, "Down here.")

    suspend fun goUp(task: QueueTask, to: Tile) = climb(task, to, "Up here.")

    private suspend fun climb(task: QueueTask, to: Tile, call: String) {
        val player = task.player
        nearest(player, 8) { it.id == Npcs.KING_NARNODE_SHAREEN }?.forceChat(call)
        task.wait(1)
        player.animate(Anims.LADDER_CLIMB, idleOnly = true)
        task.wait(2)
        player.moveTo(to) // NOT-QUEST-TRAVEL: a ladder, the cell or a guard on the spot
        task.wait(1)
    }

    /** Glough's guard takes the player to the cell next to Charlie's. */
    suspend fun arrest(task: QueueTask) {
        val player = task.player
        guest(player, Npcs.GNOME_GUARD, GLOUGHS_HOUSE, ticks = 25)
        task.wait(1)
        with(GrandTreeTalk) { task.play(Npcs.GNOME_GUARD, "!Come with me!") }
        player.animate(Anims.LADDER_CLIMB, idleOnly = true)
        task.wait(2)
        player.moveTo(PLAYERS_CELL) // NOT-QUEST-TRAVEL: a ladder, the cell or a guard on the spot
        player.message("The guard locks you up in the cell next to Charlie's.")
        task.wait(1)
    }

    /** The king opens the cell; without a player in it he only speaks. */
    suspend fun release(task: QueueTask, speech: suspend QueueTask.() -> Unit) {
        val player = task.player
        guest(player, Npcs.KING_NARNODE_SHAREEN, Tile(2466, 3496, 3), ticks = 150)
        task.speech()
        if (!player.tile.sameAs(PLAYERS_CELL)) return
        val door = player.world.getObject(CELL_DOOR, ObjectType.LENGTHWISE_WALL)
        if (door == null || !DoorCrossing.enter(task, player, door, openedId = OPEN_CELL_DOOR)) player.moveTo(CELL_DOOR) // NOT-QUEST-TRAVEL: a ladder, the cell or a guard on the spot
    }

    const val OPEN_CELL_DOOR = 5173

    /** Errdo's glider to Karamja; it never gets there in one piece. */
    private fun fly(player: Player) {
        DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
            player.lockingQueue(TaskPriority.WEAK) {
                player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
                wait(3)
                player.moveTo(CRASH) // NOT-QUEST-TRAVEL: confirmQuestTravel asked before the flight
                player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
                wait(2)
                player.closeMainInterface()
                guest(player, Npcs.CAPTAIN_ERRDO, CRASHED_ERRDO, ticks = 1000)
                player.queue(TaskPriority.WEAK) {
                    with(GrandTreeTalk) { errdoCrash() }
                    val jogre = nearest(player, 14) { it.name.equals("Jogre", ignoreCase = true) }
                    jogre?.forceChat("Ug!")
                    jogre?.attack(player)
                }
            }
        }
    }

    private const val FADE_OUT = 115
    private const val FADE_IN = 170

    suspend fun toOffice(task: QueueTask) {
        task.player.moveTo(OFFICE) // NOT-QUEST-TRAVEL: a ladder, the cell or a guard on the spot
        task.wait(1)
    }

    fun foremanAttacks(player: Player) {
        nearest(player, 10) { it.id == Npcs.FOREMAN }?.attack(player)
    }

    /** A killed foreman drops the order for whoever needs it. */
    fun foremanKilled(killer: Player, npc: Npc) {
        if (npc.id != Npcs.FOREMAN || stage(killer) !in SHIPYARD..CHEST_TALK || Possessions.owns(killer, setOf(Items.LUMBER_ORDER))) return
        killer.message("The foreman drops a piece of paper as he dies.")
        killer.world.spawn(GroundItem(Items.LUMBER_ORDER, 1, npc.tile, killer))
    }

    /** The lumber order picked up from the ground counts as the foreman's own hand-out. */
    fun pickedUp(player: Player, item: Int) {
        if (item == Items.LUMBER_ORDER) complete(player, SHIPYARD)
    }

    /** A wrong password: one of the workers comes to the gate with his fists up. */
    fun workerAttacks(player: Player) {
        guest(player, Npcs.SHIPYARD_WORKER, Tile(2943, 3041, 0), ticks = 200).attack(player)
    }

    suspend fun smuggle(task: QueueTask) {
        task.wait(1)
        task.player.moveTo(STRONGHOLD_GATE) // NOT-QUEST-TRAVEL: a ladder, the cell or a guard on the spot
        task.wait(1)
    }

    /** Null = the gate opens; else what the guard says. */
    fun gateGuard(player: Player, entering: Boolean): (suspend QueueTask.() -> Unit)? {
        if (isFinished(player)) return null
        val stage = stage(player)
        return when {
            entering && stage in SHIPYARD..DEMON -> ({ with(GrandTreeTalk) { guardEntering() } })
            !entering && stage == SHIPYARD -> ({ with(GrandTreeTalk) { guardLeaving() } })
            else -> null
        }
    }

    // ------------------------------------------------------------------------------------------------ Glough's house

    /** The open cupboard: the journal, again when it was lost. */
    fun searchCupboard(player: Player): Boolean {
        if (stage(player) < ACCUSE || Possessions.owns(player, setOf(Items.GLOUGHS_JOURNAL))) return false
        if (!player.inventory.hasSpace) return false
        player.inventory.add(Items.GLOUGHS_JOURNAL)
        QuestHelper.start(player)
        return true
    }

    /** Glough's chest with his key: the plans (true), again when they were lost. */
    fun openChest(player: Player): Boolean {
        if (isFinished(player) || stage(player) !in CHEST..PLANS || Possessions.owns(player, setOf(Items.INVASION_PLANS))) return false
        if (!player.inventory.add(Items.INVASION_PLANS).hasSucceeded()) return false
        complete(player, CHEST)
        return true
    }

    /** The twigs lying on the four pillars, west to east (null = nothing). */
    private fun onPillars(player: Player): List<GroundItem?> =
        PILLAR_TILES.map { tile ->
            player.world.chunks.get(tile.chunkCoords)?.getEntities<GroundItem>(EntityType.GROUND_ITEM)?.firstOrNull { it.item in TWIGS && it.tile.sameAs(tile) && it.isOwnedBy(player) }
        }

    fun placed(player: Player): Int = onPillars(player).count { it != null }

    fun spellsOpen(items: List<Int?>): Boolean = items == TWIGS

    /** An hour: long enough for the quest, and nothing stays behind in the world for ever. */
    private const val LYING_CYCLES = 6_000

    enum class Pillar { OPENED, PLACED, TAKEN, REFUSED }

    fun placeTwigs(player: Player, pillar: Int, item: Int): Pillar {
        val at = PILLARS.indexOf(pillar)
        if (at < 0 || item !in TWIGS || isFinished(player) || stage(player) != DEMON) return Pillar.REFUSED
        if (onPillars(player)[at] != null) return Pillar.TAKEN
        if (!player.inventory.remove(item).hasSucceeded()) return Pillar.REFUSED
        player.world.spawn(GroundItem(item, 1, PILLAR_TILES[at], player).also {
            it.publicCycles = Int.MAX_VALUE
            it.despawnCycles = LYING_CYCLES
        })
        val now = onPillars(player)
        if (!spellsOpen(now.map { it?.item })) return Pillar.PLACED
        now.filterNotNull().forEach { player.world.remove(it) }
        player.attr[openKey] = true
        QuestHelper.start(player)
        return Pillar.OPENED
    }

    // ------------------------------------------------------------------------------------------------ the tunnels

    /** Down Glough's trapdoor; during the quest he is waiting there with his pet. */
    fun descend(player: Player) {
        player.lockingQueue(TaskPriority.STRONG, LockState.FULL) {
            player.animate(Anims.LADDER_CLIMB, idleOnly = true)
            wait(2)
            player.moveTo(BELOW_TRAPDOOR) // NOT-QUEST-TRAVEL: a ladder, the cell or a guard on the spot
            if (isFinished(player) || stage(player) != DEMON || QuestFights.active(player) != null) return@lockingQueue
            wait(1)
            for (call in listOf("Hello?", "Anybody?", "Glough?")) {
                player.forceChat(call)
                wait(3)
            }
            val glough = guest(player, Npcs.GLOUGH, GLOUGH_BELOW, ticks = 1000)
            player.attr[gloughKey] = glough
            glough.facePawn(player)
            wait(1)
            with(GrandTreeTalk) { gloughTrap() }
            // Not STRONG: that task would inherit this one's lock and a locked player gets no foe (seen in the client 25-12).
            player.queue {
                wait(1)
                if (player.tile.isWithinRadius(BELOW_TRAPDOOR, 3)) QuestFights.start(player, TheGrandTree, DEMON)
            }
        }
    }

    /** Which root hides this account's rock, drawn the first time it matters. */
    fun rockRoot(player: Player): Tile = ROOTS[(player.attr[rockKey] ?: ROOTS.indices.random().also { player.attr[rockKey] = it }).coerceIn(ROOTS.indices)]

    /** True when the root at [root] gives up the Daconia rock. */
    fun searchRoot(player: Player, root: Tile): Boolean {
        if (isFinished(player) || stage(player) != ROCK || Possessions.owns(player, setOf(Items.DACONIA_ROCK)) || !rockRoot(player).sameAs(root)) return false
        return player.inventory.add(Items.DACONIA_ROCK).hasSucceeded()
    }
}
