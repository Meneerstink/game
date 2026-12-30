package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red
import gg.rsmod.plugins.content.quests.striked

/**
 * PROJECT48 Q27, QUESTS-VOLLEDIG/18: Dragon Slayer in full (donors Darkan quests/dragonslayer and 2009scape varrock/quest/dragonslayer).
 * OSRS Wiki: 32 quest points; Melzar the Mad (43) and Elvarg (83); 2 QP, 18,650 Strength + 18,650 Defence XP. The Rune platebody, Green
 * d'hide body and Dragon platebody are worn, and sold by Oziach, only after this quest (OsrsQuestRequirements.WEAR + his shop).
 *
 * Oziach sets the task, the Guildmaster explains it, and then the player gathers everything in any order: the three map pieces (Melzar's
 * Maze, the magic door of the Dwarven Mine, Wormbrain), the Lady Lumbridge (bought from Klarense, three planks in her hull) and Ned as her
 * captain. The steps 3-6 only say how far that is ([advance]); what counts is what the player has. Eight steps as before (completedValue
 * 9): the old step 7 and 8 mean the same, and a player of the old steps 3-6 keeps the map pieces he has.
 * The voyage itself: [DragonSlayerVoyage].
 */
object DragonSlayer : ShortQuest(
    name = "Dragon Slayer",
    startPoint = "Speak to the Guildmaster in the Champions' Guild, south-west of Varrock.",
    rewards = "2 Quest Points, 18,650 Strength XP, 18,650 Defence XP, the right to wear the Rune platebody, Green d'hide body and Dragon platebody.",
    pointReward = 2,
    questId = Varps.DRAGON_SLAYER_PROGRESS,
    slot = 4,
    completedValue = 9, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.GUILDMASTER,
    startNpcName = "Guildmaster",
    startPlace = "the Champions' Guild",
    startLocation = Tile(3190, 3358, 0),
) {
    const val OZIACH = 1
    const val GUILDMASTER = 2
    const val MAP = 3
    const val SHIP = 4
    const val REPAIR = 5
    const val CAPTAIN = 6
    const val ELVARG = 7
    const val REPORT = 8

    // Places on the 667 map (cache dump 27-12-2026).
    private val GUILDMASTER_POST = Tile(3190, 3358, 0)
    private val OZIACH_POST = Tile(3069, 3516, 0)
    private val ORACLE_POST = Tile(3010, 3502, 0)
    private val WORMBRAIN_POST = Tile(3014, 3189, 0)
    private val NED_POST = Tile(3098, 3257, 0)
    val MAZE_DOOR = Tile(2941, 3248, 0)
    val MAGIC_DOOR = Tile(3050, 9839, 0)
    val MAGIC_DOOR_WEST = Tile(3049, 9840, 0)
    val MAGIC_DOOR_EAST = Tile(3051, 9840, 0)
    val THALZAR_CHEST = Tile(3057, 9841, 0)
    val MELZAR_CHEST = Tile(2935, 9657, 0)
    val SHIP_QUAY = Tile(3046, 3203, 0)
    val SHIP_HOLE = Tile(3047, 3207, 0)
    val CRANDOR_BEACH = Tile(2849, 3239, 0)
    val ELVARG_LAIR = Tile(2854, 9636, 0)
    const val MAZE_BASEMENT_REGION = 11670
    const val MAZE_REGION = 11570

    /** Varbit 1837 (varp 177): the hull of the Lady Lumbridge, loc 25036: 0 = the hole 2589 'Repair', 1 = the mended hull 25037. */
    const val HULL_VARBIT = 1837
    const val BOARDS_NEEDED = 3
    const val NAILS_PER_BOARD = 30
    const val SHIP_PRICE = 2_000
    const val WORMBRAIN_PRICE = 10_000

    // o10_sourced_options (Transcript:Dragon Slayer I): Lozar's piece 1535, Melzar's 1536, Thalzar's 1537.
    const val LOZAR_PIECE = Items.MAP_PART
    const val MELZAR_PIECE = Items.MAP_PART_1536
    const val THALZAR_PIECE = Items.MAP_PART_1537
    val PIECES = listOf(LOZAR_PIECE, MELZAR_PIECE, THALZAR_PIECE)

    /** The coloured doors of Melzar's Maze and the key each takes (2009scape: the key disintegrates). */
    val COLOURED_DOORS =
        mapOf(
            2596 to Items.KEY_1543,
            2597 to Items.KEY_1544,
            2598 to Items.KEY_1545,
            2599 to Items.KEY_1546,
            2600 to Items.KEY_1547,
            2601 to Items.KEY_1548,
        )

    /** Who drops which key, inside the maze only; [oneIn] 1 = always. */
    class KeyDrop(val region: Int, val key: Int, val oneIn: Int, vararg val npcs: Int)

    val KEY_DROPS =
        listOf(
            KeyDrop(MAZE_REGION, Items.KEY_1543, 4, Npcs.ZOMBIE_RAT, 6089, 6090),
            KeyDrop(MAZE_REGION, Items.KEY_1544, 4, Npcs.GHOST_6094, 6095, 6096, 6097, 6098),
            KeyDrop(MAZE_REGION, Items.KEY_1545, 4, Npcs.SKELETON_6091, 6092, 6093),
            KeyDrop(MAZE_BASEMENT_REGION, Items.KEY_1546, 3, Npcs.ZOMBIE_75, 76),
            KeyDrop(MAZE_BASEMENT_REGION, Items.KEY_1547, 1, Npcs.MELZAR_THE_MAD),
            KeyDrop(MAZE_BASEMENT_REGION, Items.KEY_1548, 1, Npcs.LESSER_DEMON_4694),
        )

    // ------------------------------------------------------------------------------------------------ what the player has done

    private val stateKey = AttributeKey<Int>("dragon_slayer_state")
    private val boardsKey = AttributeKey<Int>("dragon_slayer_boards")

    /** The Guildmaster's six subjects are bits 0-5. */
    private const val ALL_TOPICS = 0x3F
    private const val ORACLE_ASKED = 1 shl 6
    private const val BOUGHT = 1 shl 7

    /** Ned waits on the ship: set when he takes the map, gone once Crandor is reached (a player of the old quest never has it). */
    private const val NED_WAITS = 1 shl 8

    /** What the magic door of the Dwarven Mine takes (the Oracle's riddle), with its bit; the crayfish cage is the 667 lobster pot of the riddle. */
    val DOOR_OFFERINGS =
        mapOf(
            Items.WIZARDS_MIND_BOMB to (1 shl 9),
            Items.SILK to (1 shl 10),
            Items.LOBSTER_POT to (1 shl 11),
            Items.CRAYFISH_CAGE to (1 shl 11),
            Items.BOWL_UNFIRED to (1 shl 12),
        )
    private val ALL_OFFERINGS = DOOR_OFFERINGS.values.fold(0, Int::or)

    private fun state(player: Player) = player.attr[stateKey] ?: 0

    private fun has(player: Player, bits: Int) = state(player) and bits == bits

    private fun mark(player: Player, bits: Int) { player.attr[stateKey] = state(player) or bits }

    private fun unmark(player: Player, bits: Int) { player.attr[stateKey] = state(player) and bits.inv() }

    /** Between the Guildmaster's briefing and the voyage: everything can be gathered, in any order. */
    fun gathering(player: Player): Boolean = !isFinished(player) && stage(player) in MAP..CAPTAIN

    private fun owns(player: Player, item: Int) = Possessions.owns(player, setOf(item))

    /** Whether [piece] still has to be found: not in the player's possession and not already part of the whole map. */
    fun misses(player: Player, piece: Int): Boolean = gathering(player) && !owns(player, piece) && !owns(player, Items.CRANDOR_MAP)

    fun ownsShip(player: Player): Boolean = has(player, BOUGHT) || (!isFinished(player) && stage(player) > SHIP)

    fun boards(player: Player): Int = player.attr[boardsKey] ?: 0

    fun shipMended(player: Player): Boolean = boards(player) >= BOARDS_NEEDED

    fun nedWaits(player: Player): Boolean = !isFinished(player) && stage(player) == ELVARG && has(player, NED_WAITS)

    /** The secret wall under Crandor opens from Karamja once the player has set foot on the island (OSRS Wiki). */
    fun reachedCrandor(player: Player): Boolean = isFinished(player) || (stage(player) >= ELVARG && !nedWaits(player))

    private fun stepDone(player: Player, stage: Int): Boolean =
        when (stage) {
            MAP -> owns(player, Items.CRANDOR_MAP) || PIECES.all { owns(player, it) }
            SHIP -> ownsShip(player)
            REPAIR -> shipMended(player)
            else -> false
        }

    /** After every find: the steps that are behind the player now are ticked off. */
    fun advance(player: Player) {
        while (gathering(player) && stepDone(player, stage(player))) FoundationQuests.completeStep(player, this, stage(player))
    }

    fun syncHull(player: Player) = player.setVarbit(HULL_VARBIT, if (shipMended(player)) 1 else 0)

    override fun onReset(player: Player) {
        player.attr.remove(stateKey)
        player.attr.remove(boardsKey)
        syncHull(player)
    }

    // ------------------------------------------------------------------------------------------------ the steps

    override val ownSteps: Boolean get() = true

    override val needs = QuestRequirements(questPoints = 32, extra = listOf("Must be able to defeat a level 83 dragon (Elvarg)."))

    override val recommendation = Recommendation.combat(60)

    override val reward =
        QuestReward(
            icon = Items.ANTIDRAGON_SHIELD,
            xp = listOf(Skills.STRENGTH to 18_650.0, Skills.DEFENCE to 18_650.0),
            lines = listOf("2 Quest Points", "18,650 Strength XP", "18,650 Defence XP", "The right to wear a Rune platebody,", "Green d'hide body and Dragon platebody"),
        )

    override suspend fun QueueTask.intro(): Boolean = with(DragonSlayerTalk) { guildmasterStart() }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.OZIACH,
                journal = listOf("I should speak to ${red("Oziach")}, west of Edgeville. He sets the quests", "that champions must complete to wear rune platebodies."),
                done = listOf("Oziach told me to slay the dragon of Crandor."),
                place = "Edgeville",
                location = OZIACH_POST,
                talk = { with(DragonSlayerTalk) { oziachTask() } },
            ),
            QuestStep(
                npc = Npcs.GUILDMASTER,
                journal = listOf("I should ask the ${red("Guildmaster")} of the Champions' Guild how to reach", "Crandor and how to survive the dragon."),
                done = listOf("The Guildmaster told me everything about Crandor and its dragon."),
                place = "the Champions' Guild",
                location = GUILDMASTER_POST,
                tip = "Ask him about every subject.",
                talk = { with(DragonSlayerTalk) { guildmasterBriefing() } },
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I need the three pieces of the ${red("map to Crandor")}."),
                done = listOf("I found the three pieces of the map to Crandor."),
                place = "Melzar's Maze",
                location = MAZE_DOOR,
            ),
            QuestStep(
                npc = Npcs.KLARENSE,
                journal = listOf("I need a ship. ${red("Klarense")} sells the Lady Lumbridge in Port Sarim."),
                done = listOf("I bought the Lady Lumbridge from Klarense."),
                place = "the docks of Port Sarim",
                location = SHIP_QUAY,
                talk = { with(DragonSlayerTalk) { klarense() }; false },
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I must mend the ${red("hole")} in the hold of the Lady Lumbridge."),
                done = listOf("I mended the Lady Lumbridge."),
                place = "the docks of Port Sarim",
                location = SHIP_QUAY,
                tip = "A hammer, 3 planks and 90 steel nails.",
            ),
            QuestStep(
                npc = Npcs.NED,
                journal = listOf("I need a captain. ${red("Ned")} in Draynor Village was a sailor once."),
                done = listOf("Ned has the map and sails the Lady Lumbridge for me."),
                place = "Draynor Village",
                location = NED_POST,
                talk = { with(DragonSlayerTalk) { nedHired() }; false },
            ),
            QuestStep(
                npc = Npcs.NED,
                journal = listOf("I must slay ${red("Elvarg")} (level 83) in her lair under Crandor."),
                done = listOf("I slew Elvarg of Crandor!"),
                place = "Crandor",
                location = ELVARG_LAIR,
                travel = CRANDOR_BEACH,
                tip = "Wear the anti-dragon shield: Elvarg breathes fire.",
                gives = listOf(Items.ELVARGS_HEAD to 1),
                fight = QuestFight(Npcs.ELVARG, "Elvarg", 83, ELVARG_LAIR, "ROAR!", behindObstacle = true),
                talk = {
                    chatNpc("You're back? Now I see why the other captains said", "I'd be mad to go near Crandor!", facialExpression = FacialExpression.WORRIED)
                    chatPlayer("Elvarg is still alive. I have to go back.", facialExpression = FacialExpression.CALM_TALK)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.OZIACH,
                journal = listOf("I should bring ${red("Elvarg's head")} to ${red("Oziach")}."),
                done = listOf("Oziach called me a true hero and sells me rune platebodies."),
                place = "Edgeville",
                location = OZIACH_POST,
                talk = { with(DragonSlayerTalk) { oziachReport() } },
            ),
        )

    // ------------------------------------------------------------------------------------------------ helper and journal

    private fun clue(npc: Int, line: String, place: String, tile: Tile, tip: String? = null) = QuestStep(npc, listOf(line), emptyList(), place, tile, tip = tip)

    private val PIECE_CLUES: Map<Int, (Player) -> QuestStep> =
        mapOf(
            MELZAR_PIECE to { _: Player ->
                clue(-1, "Find ${red("Melzar's")} map piece at the end of Melzar's Maze.", "Melzar's Maze", MAZE_DOOR, "Red, orange, yellow, blue, magenta, green key.")
            },
            THALZAR_PIECE to { p: Player ->
                if (has(p, ORACLE_ASKED)) {
                    clue(-1, "Open the ${red("magic door")} in the Dwarven Mine for Thalzar's piece.", "the Dwarven Mine", MAGIC_DOOR_WEST, "Mind bomb, silk, lobster pot, unfired bowl.")
                } else {
                    clue(Npcs.ORACLE, "Ask the ${red("Oracle")} on Ice Mountain about Thalzar's map piece.", "Ice Mountain", ORACLE_POST)
                }
            },
            LOZAR_PIECE to { _: Player ->
                clue(Npcs.WORMBRAIN, "Get Lozar's map piece from ${red("Wormbrain")} in the Port Sarim jail.", "the Port Sarim jail", WORMBRAIN_POST, "10,000 coins, or Telekinetic Grab.")
            },
        )

    private val COMBINE = clue(-1, "Put the three map pieces together.", "Draynor Village", NED_POST, "Use one piece on another.")

    override fun helperStep(player: Player, stage: Int): QuestStep? {
        if (nedWaits(player)) return clue(Npcs.NED, "Meet ${red("Ned")} on board the Lady Lumbridge in Port Sarim.", "the docks of Port Sarim", SHIP_QUAY, "Bring the anti-dragon shield and food.")
        if (stage !in MAP..CAPTAIN) return super.helperStep(player, stage)
        PIECES_IN_ORDER.firstOrNull { misses(player, it) }?.let { return PIECE_CLUES.getValue(it)(player) }
        if (!ownsShip(player)) return steps[SHIP - 1]
        if (!shipMended(player)) return steps[REPAIR - 1]
        if (!owns(player, Items.CRANDOR_MAP)) return COMBINE
        return steps[CAPTAIN - 1]
    }

    private val PIECES_IN_ORDER = listOf(MELZAR_PIECE, THALZAR_PIECE, LOZAR_PIECE)

    /** While gathering the journal lists everything at once, as in OSRS: what is done is struck through. */
    override fun getObjective(player: Player, stage: Int): QuestStage {
        if (nedWaits(player)) return QuestStage(steps.take(CAPTAIN).flatMap { it.done }.map { striked(it) } + helperStep(player, stage)!!.journal)
        if (stage !in MAP..CAPTAIN) return super.getObjective(player, stage)
        val lines = steps.take(GUILDMASTER).flatMap { it.done }.map { striked(it) }.toMutableList()
        for (piece in PIECES_IN_ORDER) {
            val line = PIECE_CLUES.getValue(piece)(player).journal.single()
            lines += if (misses(player, piece)) line else striked(PIECE_FOUND.getValue(piece))
        }
        if (PIECES.none { misses(player, it) } && !owns(player, Items.CRANDOR_MAP)) lines += COMBINE.journal
        for (step in listOf(SHIP, REPAIR)) lines += if (stepDone(player, step)) steps[step - 1].done.map { striked(it) } else steps[step - 1].journal
        lines += steps[CAPTAIN - 1].journal
        lines += if (owns(player, Items.ANTIDRAGON_SHIELD)) striked("I have a shield against dragonfire.") else "The ${red("Duke of Lumbridge")} has a shield against dragonfire."
        return QuestStage(lines)
    }

    private val PIECE_FOUND =
        mapOf(MELZAR_PIECE to "I found Melzar's map piece.", THALZAR_PIECE to "I found Thalzar's map piece.", LOZAR_PIECE to "I got Lozar's map piece from Wormbrain.")

    // ------------------------------------------------------------------------------------------------ the people

    fun knowsTopic(player: Player, topic: Int) = has(player, 1 shl topic)

    /** The Guildmaster told about [topic] (0-5); the one about Melzar comes with the key of his maze, again when it is lost. */
    fun hearTopic(player: Player, topic: Int) = mark(player, 1 shl topic)

    fun fullyBriefed(player: Player) = has(player, ALL_TOPICS)

    fun oracleAnswered(player: Player) = mark(player, ORACLE_ASKED)

    fun aboardShip(player: Player) = player.tile.height > 0 && player.tile.isWithinRadius(Tile(3046, 3208, player.tile.height), 8)

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? =
        with(DragonSlayerTalk) {
            when (npc) {
                Npcs.GUILDMASTER ->
                    when (stage) {
                        OZIACH -> ({ guildmasterWaits() })
                        in MAP..CAPTAIN -> ({ guildmasterAgain() })
                        ELVARG -> ({ guildmasterAgain() })
                        REPORT -> ({ guildmasterDone() })
                        else -> null
                    }
                Npcs.OZIACH -> if (stage in GUILDMASTER..ELVARG) ({ oziachWaits() }) else null
                Npcs.ORACLE -> if (misses(player, THALZAR_PIECE)) ({ oracle() }) else null
                Npcs.WORMBRAIN -> if (misses(player, LOZAR_PIECE)) ({ wormbrain() }) else null
                Npcs.KLARENSE -> ({ klarense() })
                Npcs.CABIN_BOY_JENKINS -> ({ jenkins() })
                Npcs.NED ->
                    when {
                        nedWaits(player) -> if (aboardShip(player)) ({ nedAboard() }) else ({ nedMeet() })
                        aboardShip(player) && stage < ELVARG -> ({ nedStroll() })
                        stage in MAP..REPAIR -> ({ nedAsked() })
                        else -> null
                    }
                Npcs.DUKE_HORACIO -> if (stage in GUILDMASTER..ELVARG && !owns(player, Items.ANTIDRAGON_SHIELD)) ({ duke() }) else null
                else -> null
            }
        }

    /** After a conversation: offers the trip to what the Quest Helper points at now. */
    suspend fun QueueTask.offerClue() {
        val step = helperStep(player, stage(player)) ?: return
        val place = step.place ?: return
        val tile = step.travel ?: step.location ?: return
        offerTravel(place, tile, step.npc.takeIf { it >= 0 && step.fight == null })
    }

    /** The Duke's shield, after the quest too (OSRS Wiki Anti-dragon shield). */
    fun giveShield(player: Player) = FoundationRewards.grant(player, Items.ANTIDRAGON_SHIELD, 1)

    fun buyShip(player: Player): Boolean {
        if (!gathering(player) || ownsShip(player)) return false
        if (!player.inventory.remove(Items.COINS_995, SHIP_PRICE, assureFullRemoval = true).hasSucceeded()) return false
        mark(player, BOUGHT)
        advance(player)
        return true
    }

    fun buyFromWormbrain(player: Player): Boolean {
        if (!misses(player, LOZAR_PIECE)) return false
        if (!player.inventory.remove(Items.COINS_995, WORMBRAIN_PRICE, assureFullRemoval = true).hasSucceeded()) return false
        FoundationRewards.grant(player, LOZAR_PIECE, 1)
        advance(player)
        return true
    }

    fun nedTakesMap(player: Player): Boolean {
        if (stage(player) != CAPTAIN || !player.inventory.remove(Items.CRANDOR_MAP, 1).hasSucceeded()) return false
        // At once, not after his last words: whoever closes the conversation here has handed over the map all the same.
        mark(player, NED_WAITS)
        FoundationQuests.completeStep(player, this, CAPTAIN)
        return true
    }

    /** Elvarg sets the ship on fire: the player wakes up on the beach, the Lady Lumbridge has a hole again. */
    fun wrecked(player: Player) {
        unmark(player, NED_WAITS)
        player.attr.remove(boardsKey)
        syncHull(player)
    }

    // ------------------------------------------------------------------------------------------------ Melzar's Maze

    /** The key [npc] leaves behind for [killer], or null; nobody gets a key he already carries. */
    fun keyDropped(killer: Player, npc: Npc): Int? {
        val drop = KEY_DROPS.firstOrNull { npc.id in it.npcs && npc.tile.regionId == it.region } ?: return null
        if (killer.inventory.contains(drop.key)) return null
        return drop.key.takeIf { drop.oneIn == 1 || killer.world.random(1..drop.oneIn) == 1 }
    }

    fun onKilled(killer: Player, npc: Npc) {
        keyDropped(killer, npc)?.let { killer.world.spawn(GroundItem(it, 1, Tile(npc.tile), killer)) }
        if (npc.id == Npcs.WORMBRAIN && misses(killer, LOZAR_PIECE)) {
            killer.world.spawn(GroundItem(LOZAR_PIECE, 1, Tile(npc.tile), killer))
            killer.message("Wormbrain drops a map piece on the floor.")
        }
    }

    /** The front door: the maze key opens it from outside (it stays), from inside it is open. */
    suspend fun frontDoor(task: QueueTask, door: GameObject) {
        val player = task.player
        if (player.tile.x >= door.tile.x && !player.inventory.contains(Items.MAZE_KEY)) {
            player.message("This door is securely locked.")
            return
        }
        DoorCrossing.enter(task, player, door)
    }

    suspend fun colouredDoor(task: QueueTask, door: GameObject) {
        val player = task.player
        val key = COLOURED_DOORS[door.id] ?: return
        if (!player.inventory.contains(key)) {
            player.message("This door is securely locked.")
            return
        }
        // The key goes once the player stands on the other side: a blocked door costs nothing.
        if (DoorCrossing.enter(task, player, door) && player.inventory.remove(key, 1).hasSucceeded()) {
            player.message("The key disintegrates as it unlocks the door.")
        }
    }

    /** The exit doors only open from the side of the maze they lead out of: the door's own tile. */
    suspend fun exitDoor(task: QueueTask, door: GameObject) {
        if (task.player.tile.x < door.tile.x) {
            task.player.message("The door is locked.")
            return
        }
        DoorCrossing.enter(task, task.player, door)
    }

    suspend fun searchMelzarChest(task: QueueTask) {
        val player = task.player
        if (!misses(player, MELZAR_PIECE)) {
            player.message("You find nothing in the chest.")
            return
        }
        if (player.inventory.freeSlotCount < 1) {
            player.message("You don't have enough inventory space.")
            return
        }
        FoundationRewards.grant(player, MELZAR_PIECE, 1)
        advance(player)
        task.itemMessageBox("You find a map piece in the chest.", item = MELZAR_PIECE)
        with(task) { offerClue() }
    }

    // ------------------------------------------------------------------------------------------------ the magic door

    fun doorOpen(player: Player) = has(player, ALL_OFFERINGS)

    /** One of the Oracle's four things put into the magic door; true when the door took it. */
    fun offerToDoor(player: Player, item: Int): Boolean {
        val bit = DOOR_OFFERINGS[item] ?: return false
        if (!gathering(player) || has(player, bit)) return false
        if (!player.inventory.remove(item, 1).hasSucceeded()) return false
        mark(player, bit)
        return true
    }

    suspend fun openThalzarChest(task: QueueTask) {
        val player = task.player
        if (!misses(player, THALZAR_PIECE)) {
            player.message(if (owns(player, THALZAR_PIECE)) "You already have the map piece." else "You find nothing in the chest.")
            return
        }
        if (player.inventory.freeSlotCount < 1) {
            player.message("You don't have enough inventory space.")
            return
        }
        player.animate(536)
        task.messageBox("As you open the chest, you notice an inscription on the lid:")
        task.messageBox("Here I rest the map to my beloved home. To whoever finds it, I beg", "of you, let it be. I was honour-bound not to destroy the map piece,", "but I have used all my magical skill to keep it from being recovered.")
        task.messageBox("This map leads to the lair of the beast that destroyed my home,", "devoured my family, and burned to a cinder all that I love. But", "revenge would not benefit me now, and to disturb this beast is to risk", "bringing its wrath down upon another land.")
        task.messageBox("I cannot stop you from taking this map piece now, but think on this:", "if you can slay the Dragon of Crandor, you are a greater hero than", "my land ever produced. There is no shame in backing out now.")
        if (!misses(player, THALZAR_PIECE) || player.inventory.freeSlotCount < 1) return
        FoundationRewards.grant(player, THALZAR_PIECE, 1)
        advance(player)
        task.itemMessageBox("You find a map piece in the chest.", item = THALZAR_PIECE)
        with(task) { offerClue() }
    }

    fun joinPieces(player: Player) {
        if (PIECES.any { !player.inventory.contains(it) }) {
            player.message("You need all three map pieces to see the whole map.")
            return
        }
        PIECES.forEach { player.inventory.remove(it, 1) }
        player.inventory.add(Items.CRANDOR_MAP, 1)
        player.message("You put the three pieces together: the map to Crandor is whole.")
        advance(player)
    }

    // ------------------------------------------------------------------------------------------------ the ship

    suspend fun repair(task: QueueTask) {
        val player = task.player
        if (!gathering(player) || !ownsShip(player)) {
            task.chatPlayer("This isn't my boat, better not touch it...", facialExpression = FacialExpression.CALM_TALK)
            return
        }
        if (shipMended(player)) return syncHull(player)
        if (player.inventory.getItemCount(Items.STEEL_NAILS) < NAILS_PER_BOARD) return task.messageBox("You need 30 steel nails to attach the plank with.")
        if (!player.inventory.contains(Items.PLANK)) return task.messageBox("You'll need to use wooden planks on this hole to patch it up.")
        if (!player.inventory.contains(Items.HAMMER)) return task.messageBox("You need a hammer to force the nails in with.")
        player.animate(3676)
        task.wait(2)
        if (shipMended(player) || !player.inventory.contains(Items.PLANK)) return
        if (!player.inventory.remove(Items.STEEL_NAILS, NAILS_PER_BOARD, assureFullRemoval = true).hasSucceeded()) return
        player.inventory.remove(Items.PLANK, 1)
        player.attr[boardsKey] = boards(player) + 1
        if (!shipMended(player)) {
            task.messageBox("You nail a plank over the hole, but you still need more planks to", "close the hole completely.")
            return
        }
        syncHull(player)
        advance(player)
        task.messageBox("You nail a final plank over the hole. You have successfully patched", "the hole in the ship.")
        with(task) { offerClue() }
    }
}
