package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.message.impl.LocAddChangeMessage
import gg.rsmod.game.message.impl.LocDelMessage
import gg.rsmod.game.message.impl.UpdateZonePartialFollowsMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestLamp
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red
import gg.rsmod.plugins.content.quests.striked

private val VERONICA_POST = Tile(3110, 3330, 0)
private val ODDENSTEIN_POST = Tile(3111, 3367, 2)

/**
 * Ernest the Chicken, the full quest (QUESTS-VOLLEDIG/03; owner 09-12: the short version is replaced, the Armageddon route stays).
 * The puzzle rules follow Void (GregHib, BSD-3: ErnestLeverPuzzle, CompostHeap, DraynorFountain, RubberTubeRoom) on our own 667 map and
 * the course of events OpenRune (ISC: ErnestTheChicken); every conversation is written for 78legacy.
 *
 * Two steps: speak to Oddenstein, then bring him all three parts. The short version had three; somebody who stood at its third one
 * (carrying the rubber tube) is clamped to the second by [stage] and keeps the tube.
 */
object ErnestTheChicken : ShortQuest(
    name = "Ernest the Chicken",
    startPoint = "Speak to Veronica south of Draynor Manor.",
    rewards = "4 Quest Points, 300 coins, an antique lamp (500 XP in a skill of your choice).",
    pointReward = 4,
    questId = Varps.ERNEST_THE_CHICKEN_PROGRESS,
    slot = 5,
    completedValue = 3, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.VERONICA,
    startNpcName = "Veronica",
    startPlace = "south of Draynor Manor",
    startLocation = VERONICA_POST,
) {
    val PARTS = listOf(Items.RUBBER_TUBE, Items.PRESSURE_GAUGE, Items.OIL_CAN)

    override val ownSteps: Boolean get() = true

    // OSRS Wiki: "The ability to defend from a level 22 Skeleton."
    override val recommendation = Recommendation.combat(10)

    override val reward =
        QuestReward(
            icon = Items.RUBBER_TUBE,
            lamps = listOf(QuestLamp(500, FoundationRewards.ALL_SKILLS, 1, "Ernest the Chicken")),
            items = listOf(Items.COINS_995 to 300),
            lines = listOf("300 coins", "An antique lamp (500 XP in any skill)"),
        )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc(
            "Oh, I'm so worried! My fiance Ernest went into the",
            "manor to ask for directions, and that was an hour",
            "ago. He has not come out again.",
            facialExpression = FacialExpression.WORRIED,
        )
        if (options("I'll find Ernest for you.", "Not right now.", title = "Start Ernest the Chicken?") != 1) return false
        chatPlayer("I'll go in and find Ernest for you.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Oh, thank you! Be careful in there - the manor is", "full of the undead.", facialExpression = FacialExpression.HAPPY)
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.PROFESSOR_ODDENSTEIN,
                journal = listOf("I should climb to the top floor of ${red("Draynor Manor")}", "and speak to ${red("Professor Oddenstein")}."),
                done = listOf("Professor Oddenstein turned Ernest into a chicken.", "His machine needs three parts to turn him back."),
                place = "Draynor Manor's top floor",
                location = ODDENSTEIN_POST,
                talk = {
                    chatPlayer("I'm looking for a man called Ernest.", facialExpression = FacialExpression.CALM_TALK)
                    chatNpc("You have found him! He is the chicken over there.", "My machine did not do quite what I planned.", facialExpression = FacialExpression.LAUGH_EXCITED)
                    chatPlayer("Then turn him back, please.", facialExpression = FacialExpression.ANGRY)
                    chatNpc(
                        "I would, but the little pests in this house ran off",
                        "with three of my parts: a rubber tube, a pressure",
                        "gauge and an oil can. They hid them in the manor.",
                        facialExpression = FacialExpression.CALM_TALK,
                    )
                    chatNpc("Bring me all three and Ernest is himself again.", facialExpression = FacialExpression.CALM_TALK)
                    true
                },
            ),
            QuestStep(
                npc = Npcs.PROFESSOR_ODDENSTEIN,
                journal = listOf("I need to bring ${red("Professor Oddenstein")} three parts."),
                done = listOf("I brought the rubber tube, the pressure gauge and the", "oil can. Ernest is a man again."),
                place = "Draynor Manor's top floor",
                location = ODDENSTEIN_POST,
                talk = { handIn() },
            ),
        )

    fun missing(player: Player): List<Int> = PARTS.filter { !player.inventory.contains(it) }

    private fun partName(part: Int): String =
        when (part) {
            Items.RUBBER_TUBE -> "the rubber tube"
            Items.PRESSURE_GAUGE -> "the pressure gauge"
            else -> "the oil can"
        }

    /** Takes exactly one of each part, or nothing at all. */
    fun takeParts(player: Player): Boolean {
        if (missing(player).isNotEmpty()) return false
        PARTS.forEach { player.inventory.remove(it, 1) }
        return true
    }

    private suspend fun QueueTask.handIn(): Boolean {
        val missing = missing(player)
        if (missing.isNotEmpty()) {
            chatNpc("Have you found my parts yet? I am still waiting for", missing.joinToString(", ") { partName(it) } + ".", facialExpression = FacialExpression.CALM_TALK)
            if (FoundationRewards.waitingInBank(player, missing)) chatNpc("They are in your bank. Take them out and come back.", facialExpression = FacialExpression.CALM_TALK)
            return false
        }
        chatPlayer("I have all three parts here.", facialExpression = FacialExpression.HAPPY)
        chatNpc("Splendid! Tube here, gauge there, a drop of oil...", "Stand back!", facialExpression = FacialExpression.LAUGH_EXCITED)
        // The parts are only taken at the very end: walking away during this conversation costs nothing.
        val ernest = Npc(player, Npcs.ERNEST, Tile(3109, 3366, 2), player.world)
        player.playSound(Sfx.ERNEST_CLUNK)
        player.world.spawn(ernest)
        player.world.queue {
            wait(30)
            player.world.remove(ernest)
        }
        wait(2)
        chatNpc("Thank you! It is good to have hands again.", "I must find Veronica - take this for your trouble.", npc = Npcs.ERNEST, facialExpression = FacialExpression.HAPPY)
        return takeParts(player)
    }

    /** Within the last step the Quest Helper points at what is still to be done, in the order a player can do it. */
    override fun helperStep(player: Player, stage: Int): QuestStep? {
        if (stage != 2) return super.helperStep(player, stage)
        val held = { item: Int -> player.inventory.contains(item) }
        return when {
            !held(Items.RUBBER_TUBE) && player.attr[ErnestManor.TUBE_UNLOCKED] != true && !held(Items.GRIMY_KEY) ->
                hint("Search the compost heap west of the manor with a spade.", "the compost heap", Tile(3086, 3361, 0))
            !held(Items.RUBBER_TUBE) -> hint("Use the grimy key on the locked door and take the rubber tube.", "the locked room on the ground floor", Tile(3107, 3367, 0))
            !held(Items.PRESSURE_GAUGE) && player.attr[ErnestManor.FOUNTAIN_POISONED] != true && !held(Items.POISONED_FISH_FOOD) && !held(Items.FISH_FOOD) ->
                hint("Take the fish food on the first floor.", "the manor's first floor", Tile(3107, 3356, 1))
            !held(Items.PRESSURE_GAUGE) && player.attr[ErnestManor.FOUNTAIN_POISONED] != true && !held(Items.POISONED_FISH_FOOD) && !held(Items.POISON) ->
                hint("Take the poison in the manor's kitchen.", "the manor's kitchen", Tile(3100, 3364, 0))
            !held(Items.PRESSURE_GAUGE) && player.attr[ErnestManor.FOUNTAIN_POISONED] != true && !held(Items.POISONED_FISH_FOOD) ->
                hint("Use the poison on the fish food.", "the fountain", Tile(3088, 3337, 0))
            !held(Items.PRESSURE_GAUGE) -> hint("Use the poisoned fish food on the fountain, then search it.", "the fountain", Tile(3088, 3337, 0))
            !held(Items.OIL_CAN) -> hint("Search the candle sconce, climb down and solve the levers for the oil can.", "the manor's west wing", Tile(3097, 3359, 0))
            else -> super.helperStep(player, stage)
        }
    }

    private fun hint(text: String, place: String, location: Tile) = QuestStep(-1, listOf(text), emptyList(), place = place, location = location)

    override fun getObjective(player: Player, stage: Int): QuestStage {
        val base = super.getObjective(player, stage)
        if (stage != 2) return base
        val lines = base.objectives.toMutableList()
        PARTS.forEach { part ->
            val line = partName(part).removePrefix("the ").let { "A $it".replace("A oil", "An oil") }
            lines += if (player.inventory.contains(part)) striked(line) else red(line)
        }
        return QuestStage(lines)
    }

    override fun onReset(player: Player) = ErnestManor.reset(player)
}

/** The manor itself: the compost heap, the fountain, the tube room, the secret wall and the lever cellar. */
object ErnestManor {
    val TUBE_UNLOCKED = AttributeKey<Boolean>(persistenceKey = "ernest_tube_unlocked")
    val FOUNTAIN_POISONED = AttributeKey<Boolean>(persistenceKey = "ernest_fountain_poisoned")

    val COMPOST = Tile(3084, 3360, 0)
    val FOUNTAIN = Tile(3087, 3334, 0)
    val TUBE_DOOR = Tile(3107, 3368, 0)
    val TUBE_SPAWN = Tile(3112, 3368, 0)
    val OIL_SPAWN = Tile(3092, 9755, 0)
    val SCONCE = Tile(3097, 3360, 0)
    val EXIT_LEVER = Tile(3096, 3357, 0)
    private val WALL_SOUTH = Tile(3097, 3358, 0)
    private val WALL_NORTH = Tile(3097, 3359, 0)

    /** Where the ladder from the manor lands; arriving here puts every lever down again. */
    val CELLAR_LADDER = Tile(3117, 9754, 0)
    const val CELLAR_REGION = 12440

    /** Cache varbits: levers A-F (1 = up), doors 1-9 (1 = unlocked). Per player. */
    const val FIRST_LEVER_VARBIT = 1788
    const val FIRST_DOOR_VARBIT = 1794
    const val LEVERS = 6

    /** Doors 1-9 on our 667 map. 1-5 are crossed east-west, 6-9 north-south. */
    val DOORS = listOf(137, 138, 2373, 140, 141, 2374, 143, 144, 145)

    /**
     * An invisible wall (loc 85) stands against the south or west side of every puzzle door. The door blocks its own tile already, and the
     * wall made the door unreachable from that side ("I can't reach that!" at lever door 8, testserver 13-12), so the walls are taken out.
     */
    val DOOR_BLOCKERS =
        listOf(
            Tile(3104, 9765, 0), Tile(3099, 9765, 0), Tile(3104, 9760, 0), Tile(3099, 9760, 0), Tile(3099, 9755, 0),
            Tile(3102, 9762, 0), Tile(3097, 9762, 0), Tile(3108, 9757, 0), Tile(3102, 9757, 0),
        )
    const val DOOR_BLOCKER = 85

    fun clearDoorBlockers(world: World) =
        DOOR_BLOCKERS.forEach { tile -> world.getObject(tile, ObjectType.LENGTHWISE_WALL)?.takeIf { it.id == DOOR_BLOCKER }?.let { world.remove(it) } }

    /** The visible shapes of door [index]: 47377 locked, 47378 unlocked (has "Open"), 47379 standing open; three per door. */
    fun unlockedShape(index: Int) = Objs.DOOR_47378 + 3 * index

    private fun openShape(index: Int) = Objs.DOOR_47379 + 3 * index

    fun reset(player: Player) {
        player.attr.remove(TUBE_UNLOCKED)
        player.attr.remove(FOUNTAIN_POISONED)
        setLevers(player, 0)
    }

    /* ---------------------------------------------------------------- compost, fountain, tube room */

    suspend fun searchCompost(task: QueueTask) {
        val player = task.player
        if (!player.inventory.contains(Items.SPADE)) {
            player.message("You need a spade to search through all that compost.")
            return
        }
        if (Possessions.owns(player, setOf(Items.GRIMY_KEY))) {
            player.message("You have already found the key that was buried here.")
            return
        }
        player.message("You dig through the compost...")
        player.animate(Anims.DIG_SPADE)
        player.playSound(Sfx.DIGSPADE)
        task.wait(3)
        if (Possessions.owns(player, setOf(Items.GRIMY_KEY))) return
        if (player.inventory.add(Items.GRIMY_KEY, 1).hasSucceeded()) {
            player.message("...and find a small key.")
        } else {
            player.message("...and see a small key, but you have no room to take it.")
        }
    }

    suspend fun searchFountain(task: QueueTask) {
        val player = task.player
        if (player.attr[FOUNTAIN_POISONED] != true) {
            task.chatPlayer("There is a pressure gauge down there...", facialExpression = FacialExpression.THINKING)
            bite(player)
            task.chatPlayer("Ow! The water is full of piranhas. I can't reach the", "gauge like this.", facialExpression = FacialExpression.ANGRY)
            return
        }
        if (Possessions.owns(player, setOf(Items.PRESSURE_GAUGE))) {
            player.message("There is nothing in the fountain but dead fish.")
            return
        }
        if (player.inventory.add(Items.PRESSURE_GAUGE, 1).hasSucceeded()) {
            player.message("You reach past the dead fish and take the pressure gauge.")
        } else {
            player.message("You don't have enough inventory space to take the pressure gauge.")
        }
    }

    /** One hitpoint, and it never kills: nobody loses a Deadman bank to a fountain. */
    private fun bite(player: Player) {
        player.message("Something in the water bites you.")
        if (player.getCurrentLifepoints() > 1) player.hit(1)
    }

    fun useOnFountain(
        player: Player,
        item: Int,
    ) {
        when (item) {
            Items.POISONED_FISH_FOOD -> {
                if (!player.inventory.remove(item, 1).hasSucceeded()) return
                player.attr[FOUNTAIN_POISONED] = true
                player.message("You pour the poisoned fish food into the fountain.")
                player.message("The piranhas eat it, and float to the surface one by one.")
            }
            Items.FISH_FOOD -> {
                if (!player.inventory.remove(item, 1).hasSucceeded()) return
                player.message("You pour the fish food into the fountain.")
                player.message("The piranhas eat it and look hungrier than before.")
            }
        }
    }

    fun mixFood(player: Player) {
        if (!player.inventory.contains(Items.FISH_FOOD) || !player.inventory.contains(Items.POISON)) return
        player.inventory.remove(Items.FISH_FOOD, 1)
        player.inventory.remove(Items.POISON, 1)
        player.inventory.add(Items.POISONED_FISH_FOOD, 1)
        player.message("You poison the fish food.")
    }

    suspend fun tubeDoor(
        task: QueueTask,
        door: GameObject,
    ) {
        val player = task.player
        if (player.attr[TUBE_UNLOCKED] != true) {
            if (!player.inventory.contains(Items.GRIMY_KEY)) {
                player.message("The door is locked.")
                return
            }
            player.attr[TUBE_UNLOCKED] = true
            player.message("The grimy key fits. You unlock the door.")
        }
        DoorCrossing.enter(task, player, door, open = { DoorCrossing.swingOpenFor(player, door, door.id, 2) })
    }

    fun mayTakeTube(
        player: Player,
        at: Tile,
    ): Boolean {
        if (!at.sameAs(TUBE_SPAWN) || (player.attr[TUBE_UNLOCKED] == true && beside(player, at))) return true
        player.message("You need to be inside the locked room to take that.")
        return false
    }

    fun mayTakeOil(
        player: Player,
        at: Tile,
    ): Boolean {
        if (!at.sameAs(OIL_SPAWN) || beside(player, at)) return true
        player.message("You need to be inside the room to take the oil can.")
        return false
    }

    private fun beside(
        player: Player,
        at: Tile,
    ) = player.tile.height == at.height && Math.max(Math.abs(player.tile.x - at.x), Math.abs(player.tile.z - at.z)) <= 1

    /* ---------------------------------------------------------------- the secret wall */

    /** Both wall leaves turn into the western room and back; it is the manor's one shared door, so everybody sees it move. */
    suspend fun secretWall(task: QueueTask) {
        val player = task.player
        val world = player.world
        val south = world.getObject(WALL_SOUTH, ObjectType.LENGTHWISE_WALL)
        val north = world.getObject(WALL_NORTH, ObjectType.LENGTHWISE_WALL)
        if (south == null || north == null || south.id != Objs.WALL_47529 || north.id != Objs.WALL_47531) {
            player.message("The secret passage is already moving.")
            return
        }
        DoorCrossing.enter(
            task,
            player,
            north,
            open = {
                if (world.getObject(WALL_NORTH, ObjectType.LENGTHWISE_WALL)?.id == Objs.WALL_47531) {
                    player.message("Something clicks, and the wall swings open.")
                    player.playSound(Sfx.ERNEST_CLUNK)
                    val open =
                        listOf(
                            DynamicObject(id = Objs.WALL_47530, type = south.type, rot = 3, tile = Tile(3096, 3358, 0)),
                            DynamicObject(id = Objs.WALL_47532, type = north.type, rot = 1, tile = Tile(3096, 3359, 0)),
                        )
                    world.remove(south)
                    world.remove(north)
                    open.forEach { world.spawn(it) }
                    world.queue {
                        wait(4)
                        open.forEach { world.remove(it) }
                        world.spawn(DynamicObject(south))
                        world.spawn(DynamicObject(north))
                    }
                }
            },
        )
    }

    /* ---------------------------------------------------------------- the lever cellar */

    fun levers(player: Player): Int = (0 until LEVERS).sumOf { player.getVarbit(FIRST_LEVER_VARBIT + it) shl it }

    fun setLevers(
        player: Player,
        mask: Int,
    ) {
        val doors = doorMask(mask)
        for (i in 0 until LEVERS) player.setVarbit(FIRST_LEVER_VARBIT + i, (mask shr i) and 1)
        for (i in DOORS.indices) player.setVarbit(FIRST_DOOR_VARBIT + i, (doors shr i) and 1)
    }

    /** Which of the nine doors are unlocked for the six [levers] (bit 0 = A, 1 = up). Void ErnestLeverPuzzle.ernestDoorMask. */
    fun doorMask(levers: Int): Int {
        val a = levers and 1 != 0
        val b = levers and 2 != 0
        val c = levers and 4 != 0
        val d = levers and 8 != 0
        val e = levers and 16 != 0
        val f = levers and 32 != 0
        val finalPassage = !a && !b && c && d && !e && f
        val open =
            listOf(
                !a && !b && d && e && f,
                !b && d && f,
                a && b && d,
                d,
                !e && f,
                finalPassage,
                !b && d && !f,
                a && b && !c && !d && !e && !f,
                !c && d || finalPassage,
            )
        return open.withIndex().sumOf { (index, unlocked) -> if (unlocked) 1 shl index else 0 }
    }

    suspend fun pull(
        task: QueueTask,
        lever: Int,
    ) {
        val player = task.player
        val up = levers(player) and (1 shl lever) == 0
        player.animate(if (up) Anims.HUMANOID_2139 else Anims.LEVER_PULL)
        player.playSound(Sfx.LEVER)
        task.wait(1)
        val mask = levers(player)
        setLevers(player, if (up) mask or (1 shl lever) else mask and (1 shl lever).inv())
        player.message("You pull lever ${'A' + lever} ${if (up) "up" else "down"}.")
        player.message("You hear a clunk.")
    }

    fun inspect(
        player: Player,
        lever: Int,
    ) = player.message("Lever ${'A' + lever} is ${if (levers(player) and (1 shl lever) != 0) "up" else "down"}.")

    /** Arriving down the ladder: the levers start over, so nobody is ever shut out by how they left them. */
    fun arrive(player: Player) {
        if (player.tile.height == 0 && player.tile.isWithinRadius(CELLAR_LADDER, 2)) setLevers(player, 0)
    }

    /**
     * The tile in front of puzzle door [index] on the side of [from]. The wall line runs along the west (doors 1-5) or south (6-9) face of
     * the door's own tile, so somebody who stands beside the door in line with it is in the eastern or northern room.
     */
    fun doorFront(
        index: Int,
        from: Tile,
        door: Tile,
    ): Tile =
        if (index >= 5) {
            door.transform(0, if (from.z >= door.z) 1 else -1)
        } else {
            door.transform(if (from.x >= door.x) 1 else -1, 0)
        }

    /**
     * Through puzzle door [index]. The doors are locked per player, so the world's door and its collision stay: only this player's own
     * client sees it open, and he takes the one bounded step through it.
     */
    suspend fun puzzleDoor(
        task: QueueTask,
        index: Int,
        door: GameObject,
    ) {
        val player = task.player
        if (doorMask(levers(player)) and (1 shl index) == 0) {
            player.message("The door is locked.")
            return
        }
        val near = doorFront(index, player.tile, door.tile)
        if (!player.tile.sameAs(near)) {
            val route = player.walkTo(task, near)
            var waited = 0
            while (route.success && !player.tile.sameAs(near) && player.movementQueue.hasDestination() && waited++ < 12) task.wait(1)
            if (!player.tile.sameAs(near)) {
                player.stopMovement()
                player.message("I can't reach that!")
                return
            }
        }
        DoorCrossing.enter(task, player, door, open = { showOpen(player, index, door) })
    }

    private fun showOpen(
        player: Player,
        index: Int,
        door: GameObject,
    ) {
        player.playSound(Sfx.DOOR_OPEN)
        val openSettings = (ObjectType.LENGTHWISE_WALL.value shl 2) or ((door.rot + 1) and 3)
        val shutSettings = (door.type shl 2) or (door.rot and 3)
        draw(player, door.tile, remove = shutSettings, add = openSettings, id = openShape(index))
        player.world.queue {
            wait(4)
            if (!player.isOnline) return@queue
            draw(player, door.tile, remove = openSettings, add = shutSettings, id = door.id)
            player.playSound(Sfx.DOOR_CLOSE)
        }
    }

    private fun draw(
        player: Player,
        tile: Tile,
        remove: Int,
        add: Int,
        id: Int,
    ) {
        val base = player.lastKnownRegionBase ?: return
        if (!player.tile.isWithinRadius(tile, 32)) return
        val local = base.toLocal(tile)
        val zone = UpdateZonePartialFollowsMessage(local.x shr 3, local.z shr 3, tile.height)
        val hash = (tile.chunkOffsetX shl 4) or (tile.chunkOffsetZ and 0x7)
        player.write(zone, LocDelMessage(remove, hash))
        player.write(zone, LocAddChangeMessage(id, add, hash))
    }
}
