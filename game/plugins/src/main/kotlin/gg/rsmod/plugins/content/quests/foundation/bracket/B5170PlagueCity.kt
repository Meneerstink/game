package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.Skills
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
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

// PROJECT48 Q12: Plague City (bracket 51-70). OSRS Wiki: no requirements; 1 QP, 2,425 Mining XP.
// ONTGR: the Ardougne Teleport spell is cast only after this quest (magic\\teleports\\teleport_spells.plugin.kts).
// QUESTS-VOLLEDIG 08: the whole OSRS route (mask, tunnel, sewer grill, Rehnisons, Civic Office, plague house) inside the four saved steps.

private val EDMOND_POST = Tile(2571, 3333, 0)
private val ALRENA_POST = Tile(2573, 3333, 0)
private val BRAVEK_POST = Tile(2536, 3314, 1)
private val PLAGUE_HOUSE = Tile(2541, 9672, 0)
private val MUD_PATCH = Tile(2566, 3332)
private val TUNNEL = Tile(2518, 9759)
private val SEWER_EDMOND = Tile(2517, 9752)
private val GRILL = Tile(2514, 9740)
private val PIPE_EXIT = Tile(2529, 3304)
private val ELENAS_PICTURE = Tile(2576, 3334)
private val JETHICK_POST = Tile(2541, 3304)
private val REHNISON_DOOR = Tile(2531, 3328)
private val REHNISONS = Tile(2530, 3331)
private val MILLIS_ROOM = Tile(2531, 3330, 1)
private val HOUSE_DOOR = Tile(2540, 3273)
private val CLERK_POST = Tile(2526, 3319)

object PlagueCity : ShortQuest(
    name = "Plague City",
    startPoint = "Speak to Edmond in the north-west house of East Ardougne.",
    rewards = "1 Quest Point, 2,425 Mining XP, the Ardougne Teleport spell.",
    pointReward = 1,
    questId = Varps.PLAGUE_CITY_PROGRESS,
    slot = 83,
    completedValue = 5, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.EDMOND,
    startNpcName = "Edmond",
    startPlace = "East Ardougne",
    startLocation = EDMOND_POST,
) {
    /** In the order they are played: [syncWorld] and the doors compare positions in this list. */
    private enum class Progress { PLAN, DIG, GRILL, ROPE, PULL, CITY, DOOR, FAMILY, MILLI, HOUSE, CLERK, BRAVEK, CURE, WARRANT, EDMOND }

    private val progressKey = AttributeKey<String>(persistenceKey = "plague_city_progress")
    private val waterKey = AttributeKey<Int>(persistenceKey = "plague_city_water")

    private const val WATER_NEEDED = 4
    const val EDMOND_IN_SEWER = 1783
    const val ELENA_GONE = 1784
    const val TUNNEL_DUG = 1785
    const val SEWER_GRILL = 1787

    override val ownSteps: Boolean get() = true

    override val reward =
        QuestReward(
            icon = Items.GAS_MASK,
            xp = listOf(Skills.MINING to 2_425.0),
            lines = listOf("2,425 Mining XP", "The Ardougne Teleport spell"),
        )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc(
            "My daughter Elena went to West Ardougne to find a",
            "cure for the plague, and has not come back. The",
            "wall is closed. Will you find her?",
            facialExpression = FacialExpression.WORRIED,
        )
        if (options("I'll find Elena.", "Not right now.", title = "Start Plague City?") != 1) return false
        chatPlayer("I'll bring her home.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc(
            "My wife Alrena can make you a gas mask, but she",
            "needs dwellberries for it. They grow in",
            "McGrubor's Wood, west of Seers' Village.",
            facialExpression = FacialExpression.HAPPY,
        )
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.ALRENA,
                journal =
                    listOf(
                        "I should bring ${red("dwellberries")} to ${red("Alrena")}, Edmond's wife.",
                        "They grow in ${red("McGrubor's Wood")}, west of Seers' Village.",
                    ),
                done = listOf("Alrena made me a gas mask."),
                place = "East Ardougne",
                location = ALRENA_POST,
                gives = listOf(Items.GAS_MASK to 1),
                talk = { makeMask() },
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should ask ${red("Edmond")} how to get past the wall."),
                done = listOf("Edmond and I found a way under the wall.", "Bravek gave me a warrant."),
                place = "East Ardougne",
                location = EDMOND_POST,
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should free ${red("Elena")} from the plague house."),
                done = listOf("I freed Elena from the plague house."),
                place = "the plague house in West Ardougne",
                location = HOUSE_DOOR,
                gives = listOf(Items.WARRANT to 1),
            ),
            QuestStep(
                npc = Npcs.EDMOND,
                journal = listOf("I should tell ${red("Edmond")} that Elena is safe."),
                done = listOf("Edmond thanked me for finding Elena."),
                place = "East Ardougne",
                location = EDMOND_POST,
                talk = {
                    chatNpc("Elena is safe! I cannot thank you enough. Please", "accept this - and the Ardougne Teleport spell.", facialExpression = FacialExpression.HAPPY)
                    true
                },
            ),
        )

    // ---- progress -----------------------------------------------------------------------------------------------------------

    /** An account that was on the old short version (no saved progress) continues at the matching point: it has the mask or the warrant. */
    private fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 2..4) return null
        player.attr[progressKey]?.let { return Progress.valueOf(it) }
        return when (stage) {
            2 -> Progress.CITY
            3 -> Progress.WARRANT
            else -> Progress.EDMOND
        }
    }

    private fun reached(player: Player, step: Progress): Boolean = isFinished(player) || progress(player).let { it != null && it >= step }

    private fun advance(player: Player, next: Progress, step: Int = stage(player)) {
        player.attr[progressKey] = next.name
        if (stage(player) != step) setStage(player, step)
        syncWorld(player)
        player.message("Your quest journal has been updated: <col=5861e9>Plague City")
        QuestHelper.start(player)
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        player.attr.remove(waterKey)
        syncWorld(player)
    }

    /** The player's own view of the tunnel, the grill, Edmond in the sewer and Elena in her cell (all bits of varp 667). */
    fun syncWorld(player: Player) {
        val now = progress(player)
        val done = isFinished(player)
        player.setVarbit(EDMOND_IN_SEWER, if (now != null && now >= Progress.GRILL && now < Progress.EDMOND) 1 else 0)
        // The mourners fill the tunnel in once Biohazard has started.
        player.setVarbit(TUNNEL_DUG, if (!Biohazard.tunnelClosed(player) && (done || now != null && now >= Progress.GRILL)) 1 else 0)
        player.setVarbit(
            SEWER_GRILL,
            when {
                done || now != null && now >= Progress.CITY -> 2
                now == Progress.PULL -> 1
                else -> 0
            },
        )
        player.setVarbit(ELENA_GONE, if (done || now == Progress.EDMOND) 1 else 0)
    }

    private fun clue(npc: Int, text: String, place: String, tile: Tile) = QuestStep(npc, listOf(text), emptyList(), place, tile)

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (progress(player, stage)) {
            null -> super.helperStep(player, stage)
            Progress.PLAN -> clue(Npcs.EDMOND, "Ask Edmond how to get past the wall.", "East Ardougne", EDMOND_POST)
            Progress.DIG ->
                if (water(player) < WATER_NEEDED) {
                    clue(-1, "Pour ${WATER_NEEDED - water(player)} more buckets of water on the mud patch.", "Edmond's garden", MUD_PATCH)
                } else {
                    clue(-1, "Dig a tunnel at the mud patch with a spade.", "Edmond's garden", MUD_PATCH)
                }
            Progress.GRILL -> clue(-1, "Try to open the grill in the sewer.", "the Ardougne sewer", GRILL)
            Progress.ROPE -> clue(-1, "Use a rope on the grill.", "the Ardougne sewer", GRILL)
            Progress.PULL -> clue(-1, "Ask Edmond in the sewer to help you pull.", "the Ardougne sewer", SEWER_EDMOND)
            Progress.CITY ->
                if (player.inventory.contains(Items.PICTURE_1510)) {
                    clue(Npcs.JETHICK, "Wear the mask and show Jethick the picture.", "West Ardougne", JETHICK_POST)
                } else {
                    clue(-1, "Take Elena's picture from Edmond's house.", "East Ardougne", ELENAS_PICTURE)
                }
            Progress.DOOR -> clue(-1, "Bring Jethick's book to the Rehnison family.", "West Ardougne", REHNISON_DOOR)
            Progress.FAMILY -> clue(Npcs.TED_REHNISON, "Ask Ted or Martha Rehnison about Elena.", "West Ardougne", REHNISONS)
            Progress.MILLI -> clue(Npcs.MILLI_REHNISON, "Ask Milli upstairs what she saw.", "West Ardougne", MILLIS_ROOM)
            Progress.HOUSE -> clue(-1, "Search the plague house in the south-east.", "West Ardougne", HOUSE_DOOR)
            Progress.CLERK -> clue(Npcs.CLERK, "Ask the clerk for permission to enter.", "the Civic Office", CLERK_POST)
            Progress.BRAVEK -> clue(Npcs.BRAVEK, "Speak to Bravek, the city warder.", "the Civic Office", BRAVEK_POST)
            Progress.CURE -> clue(Npcs.BRAVEK, "Bring Bravek a hangover cure.", "the Civic Office", BRAVEK_POST)
            Progress.WARRANT -> clue(Npcs.ELENA_3215, "Find the key in the plague house and free Elena.", "the plague house in West Ardougne", PLAGUE_HOUSE)
            Progress.EDMOND -> steps[3]
        }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        val now = progress(player, stage) ?: return super.getObjective(player, stage)
        val lines = steps.take(stage - 1).flatMap { it.done } + helperStep(player, stage)?.journal.orEmpty()
        return QuestStage(if (now == Progress.CURE) lines + "Bravek's note explains how to make it." else lines)
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val now = progress(player, stage) ?: return null
        return when (npc) {
            Npcs.EDMOND -> if (now == Progress.EDMOND) null else ({ talkToEdmond(now) })
            Npcs.ALRENA -> if (now == Progress.CURE && !Possessions.owns(player, setOf(Items.PESTLE_AND_MORTAR))) ({ lendPestle() }) else null
            Npcs.JETHICK -> if (now == Progress.CITY || now == Progress.DOOR) ({ talkToJethick(now) }) else null
            Npcs.TED_REHNISON, Npcs.MARTHA_REHNISON -> if (now >= Progress.FAMILY) ({ talkToParents(now) }) else null
            Npcs.MILLI_REHNISON -> if (now >= Progress.MILLI) ({ talkToMilli(now) }) else null
            Npcs.MOURNER_3216, Npcs.MOURNER_717 -> if (now in Progress.HOUSE..Progress.WARRANT) ({ talkToMourner(npc) }) else null
            Npcs.CLERK -> if (now in Progress.CLERK..Progress.CURE) ({ talkToClerk(now) }) else null
            Npcs.BRAVEK -> if (now in Progress.BRAVEK..Progress.WARRANT) ({ talkToBravek(now) }) else null
            Npcs.ELENA_3215 -> if (now == Progress.WARRANT) ({ freeElena() }) else null
            else -> null
        }
    }

    // ---- East Ardougne: the mask and the tunnel ----------------------------------------------------------------------------

    private suspend fun QueueTask.makeMask(): Boolean {
        if (!player.inventory.contains(Items.DWELLBERRIES)) {
            chatNpc("I can make you a gas mask, but I need some", "dwellberries for it. They grow in McGrubor's Wood,", "west of Seers' Village.", facialExpression = FacialExpression.WORRIED)
            return false
        }
        chatPlayer("I have the dwellberries you need.")
        if (!player.inventory.remove(Items.DWELLBERRIES).hasSucceeded()) return false
        FoundationRewards.grant(player, Items.GAS_MASK, 1)
        player.attr[progressKey] = Progress.PLAN.name
        itemMessageBox("Alrena crushes the berries into a mask and gives it to you.", Items.GAS_MASK)
        chatNpc("The air over there is thick with plague, so wear it.", "I keep a spare in the wardrobe. Speak to Edmond,", "he has a plan.", facialExpression = FacialExpression.WORRIED)
        return true
    }

    private suspend fun QueueTask.lendPestle() {
        chatPlayer("Do you have something I can grind chocolate with?")
        chatNpc("Take my old pestle and mortar, dear.", facialExpression = FacialExpression.HAPPY)
        if (!Possessions.owns(player, setOf(Items.PESTLE_AND_MORTAR))) FoundationRewards.grant(player, Items.PESTLE_AND_MORTAR, 1)
    }

    private fun water(player: Player): Int = player.attr[waterKey] ?: 0

    private suspend fun QueueTask.talkToEdmond(now: Progress) {
        val inSewer = player.tile.z > 9000
        when (now) {
            Progress.PLAN -> {
                chatPlayer("I have the gas mask. How do I get past the wall?")
                chatNpc("Through the sewer. The ground in my garden is too", "hard to dig, so pour four buckets of water on the", "mud patch first.", facialExpression = FacialExpression.THINKING)
                chatNpc("Then dig there with a spade. I will follow you down.", "Bring a rope as well, just in case.", facialExpression = FacialExpression.CALM_TALK)
                if (progress(player) == Progress.PLAN) advance(player, Progress.DIG)
            }
            Progress.DIG ->
                if (water(player) < WATER_NEEDED) {
                    chatNpc("The mud patch in the garden still needs ${WATER_NEEDED - water(player)} more", "buckets of water before you can dig.", facialExpression = FacialExpression.CALM_TALK)
                } else {
                    chatNpc("The ground is soft now. Dig there with a spade.", facialExpression = FacialExpression.HAPPY)
                }
            Progress.GRILL -> chatNpc("The sewer pipe to the south goes under the wall.", "See if you can open the grill in front of it.", facialExpression = FacialExpression.CALM_TALK)
            Progress.ROPE -> {
                chatPlayer("The grill is stuck. I can't move it alone.")
                chatNpc("Tie a rope to it, and we will pull it off together.", facialExpression = FacialExpression.THINKING)
            }
            Progress.PULL ->
                if (inSewer) pullGrill() else chatNpc("I'm ready to pull. Meet me in the sewer below.", facialExpression = FacialExpression.CALM_TALK)
            Progress.CITY ->
                chatNpc("Climb up through the pipe, and wear your gas mask.", "Take the picture of Elena from our table, and ask", "Jethick about her. He is an old friend.", facialExpression = FacialExpression.WORRIED)
            else -> {
                chatNpc("Have you found my Elena yet?", facialExpression = FacialExpression.WORRIED)
                chatPlayer("Not yet, but I'm on her trail.")
            }
        }
    }

    /** One bucket of water on the mud patch; four of them make the ground soft enough to dig. */
    fun pourWater(player: Player): Boolean {
        if (progress(player) != Progress.DIG) {
            player.message("I see no reason to do that.")
            return false
        }
        if (water(player) >= WATER_NEEDED) {
            player.message("The soil is already soft enough to dig into.")
            return false
        }
        if (!player.inventory.remove(Items.BUCKET_OF_WATER).hasSucceeded()) return false
        player.inventory.add(Items.BUCKET)
        player.animate(Anims.POUR_COMPOST)
        val poured = water(player) + 1
        player.attr[waterKey] = poured
        player.message("You pour water onto the soil. " + if (poured < WATER_NEEDED) "It softens slightly." else "It is now soft enough to dig into.")
        return true
    }

    /** The spade on the mud patch (or its Dig option beside it). False = not this quest's spot, the normal dig goes on. */
    fun dig(player: Player): Boolean {
        if (progress(player) != Progress.DIG || player.tile.height != 0 || !player.tile.isWithinRadius(MUD_PATCH, 2)) return false
        if (!player.inventory.contains(Items.SPADE)) return false
        if (water(player) < WATER_NEEDED) {
            player.message("The ground is too hard to dig. It needs more water.")
            return true
        }
        player.lockingQueue(lockState = LockState.FULL) {
            player.animate(Anims.DIG_SPADE)
            player.playSound(Sfx.DIGSPADE)
            wait(3)
            player.animate(-1)
            player.moveTo(TUNNEL) // NOT-QUEST-TRAVEL: the tunnel and the pipe on the spot
            advance(player, Progress.GRILL)
            player.message("You dig a tunnel and drop into the sewer. Edmond climbs down after you.")
        }
        return true
    }

    // ---- the sewer ---------------------------------------------------------------------------------------------------------

    fun openGrill(player: Player) {
        player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
            player.animate(Anims.HUMANOID_3192)
            wait(3)
            player.message("The grill is too secure. You can't pull it off alone.")
            if (progress(player) == Progress.GRILL) advance(player, Progress.ROPE)
        }
    }

    suspend fun QueueTask.tieRope() {
        when (progress(player)) {
            Progress.GRILL -> chatPlayer("Maybe I should try opening it first.")
            Progress.ROPE -> {
                if (!player.tile.sameAs(GRILL)) {
                    player.walkTo(this, GRILL)
                    var waited = 0
                    while (!player.tile.sameAs(GRILL) && waited++ < 8) wait(1)
                    if (!player.tile.sameAs(GRILL)) return
                }
                if (progress(player) != Progress.ROPE || !player.inventory.remove(Items.ROPE).hasSucceeded()) return
                player.faceTile(GRILL.transform(0, -1))
                player.animate(Anims.HUMANOID_3191)
                player.playSound(Sfx.PLAGUE_ATTACH)
                advance(player, Progress.PULL)
                itemMessageBox("You tie the rope to the grill. Now you need Edmond.", Items.ROPE)
            }
            else -> player.message("Nothing interesting happens.")
        }
    }

    private suspend fun QueueTask.pullGrill() {
        val edmond = player.getInteractingNpc()
        chatPlayer("I've tied a rope to the grill. Will you help me pull?")
        chatNpc("Of course. Let's get to it. 1... 2... 3... Pull!", facialExpression = FacialExpression.HAPPY)
        if (progress(player) != Progress.PULL) return
        player.animate(Anims.HUMANOID_3187)
        edmond.animate(Anims.HUMANOID_3187)
        player.playSound(Sfx.PLAGUE_PULL_GRILL)
        wait(4)
        if (progress(player) != Progress.PULL) return
        advance(player, Progress.CITY)
        messageBox("Together you pull the grill off the pipe.")
        chatNpc("Put your gas mask on before you climb up. Ask for", "Jethick, he is an old friend of mine. And take", "Elena's picture from our house with you.", facialExpression = FacialExpression.WORRIED)
    }

    suspend fun QueueTask.climbPipe() {
        if (!reached(player, Progress.CITY)) {
            messageBox("There is a grill blocking your way.")
            return
        }
        if (!player.equipment.contains(Items.GAS_MASK)) {
            chatPlayer("I should put my gas mask on first.", "Alrena keeps a spare one in her wardrobe.")
            return
        }
        player.lockingQueue(lockState = LockState.FULL) {
            player.animate(Anims.HUMANOID_10580)
            wait(3)
            player.animate(-1)
            player.moveTo(PIPE_EXIT) // NOT-QUEST-TRAVEL: the tunnel and the pipe on the spot
            player.message("You climb up through the sewer pipe.")
        }
    }

    fun climbManhole(player: Player) {
        player.lockingQueue(lockState = LockState.FULL) {
            player.animate(Anims.LADDER_CLIMB)
            wait(2)
            player.moveTo(GRILL.transform(0, -1)) // NOT-QUEST-TRAVEL: the tunnel and the pipe on the spot
            player.message("You climb down through the manhole.")
        }
    }

    // ---- West Ardougne -----------------------------------------------------------------------------------------------------

    private suspend fun QueueTask.talkToJethick(now: Progress) {
        if (now == Progress.DOOR) {
            chatNpc("The Rehnisons live in the small timbered house at", "the far north of town.", facialExpression = FacialExpression.CALM_TALK)
            if (!Possessions.owns(player, setOf(Items.BOOK_1509))) {
                chatPlayer("I'm afraid I lost their book.")
                giveItem(Items.BOOK_1509, "Jethick finds you another copy of the book.")
            }
            return
        }
        chatPlayer("I'm looking for a woman from East Ardougne.", "Her name is Elena.")
        if (!player.inventory.contains(Items.PICTURE_1510)) {
            chatNpc("That name means little to me. Do you have a", "picture of her?", facialExpression = FacialExpression.THINKING)
            chatPlayer("There is one in her parents' house. I'll fetch it.")
            return
        }
        itemMessageBox("You show Jethick the picture.", Items.PICTURE_1510)
        chatNpc("I know her. She came to help the plague victims, and", "stayed with the Rehnison family. Their timbered", "house is at the far north of town.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("I borrowed this book from them. Would you take it", "back for me?", facialExpression = FacialExpression.CALM_TALK)
        if (options("Yes, I'll return it for you.", "No, I don't have time for that.") != 1) return
        if (progress(player) != Progress.CITY) return
        advance(player, Progress.DOOR)
        if (!Possessions.owns(player, setOf(Items.BOOK_1509))) giveItem(Items.BOOK_1509, "Jethick gives you a book.")
    }

    private suspend fun QueueTask.giveItem(item: Int, text: String) {
        FoundationRewards.grant(player, item, 1)
        itemMessageBox(text, item)
    }

    /** Where the quest's doors stand and which side of them is the room; leaving is always allowed. */
    fun isInside(door: Tile, from: Tile): Boolean =
        when (door) {
            REHNISON_DOOR -> from.z > door.z
            Tile(2533, 3273), HOUSE_DOOR -> from.z < door.z
            Tile(2533, 3315, 1) -> from.x >= door.x
            Tile(2539, 9672) -> from.x > door.x
            else -> true
        }

    suspend fun QueueTask.openDoor(door: GameObject, openedId: Int) {
        if (isInside(door.tile, player.tile) || isFinished(player) || mayEnter(door)) {
            DoorCrossing.enter(this, player, door, openedId = openedId)
        }
    }

    /** From the outside, during (or before) the quest. */
    private suspend fun QueueTask.mayEnter(door: GameObject): Boolean =
        when (door.id) {
            Objs.DOOR_2537 -> rehnisonDoor()
            Objs.DOOR_2528 ->
                reached(player, Progress.BRAVEK).also {
                    if (!it) chatNpc("Bravek has asked not to be disturbed.", npc = Npcs.CLERK, facialExpression = FacialExpression.CALM_TALK)
                }
            Objs.DOOR_35991 -> plagueHouseDoor()
            Objs.DOOR_2526 ->
                (reached(player, Progress.EDMOND) || player.inventory.contains(Items.A_SMALL_KEY)).also {
                    if (it) {
                        if (!reached(player, Progress.EDMOND)) player.message("You unlock the door with the small key.")
                    } else {
                        player.message("The door is locked.")
                        if (progress(player) == Progress.WARRANT) {
                            chatNpc("Is someone there? The mourners keep the key", "somewhere upstairs!", npc = Npcs.ELENA_3215, facialExpression = FacialExpression.WORRIED)
                        }
                    }
                }
            else -> true
        }

    private suspend fun QueueTask.rehnisonDoor(): Boolean {
        if (reached(player, Progress.FAMILY)) return true
        if (progress(player) != Progress.DOOR || !player.inventory.contains(Items.BOOK_1509)) {
            chatNpc("Go away. We don't want any.", npc = Npcs.TED_REHNISON, facialExpression = FacialExpression.ANGRY)
            return false
        }
        chatPlayer("I'm a friend of Jethick. I've come to return the", "book he borrowed.")
        chatNpc("Oh, why didn't you say so? Come in.", npc = Npcs.TED_REHNISON, facialExpression = FacialExpression.HAPPY)
        if (progress(player) != Progress.DOOR || !player.inventory.remove(Items.BOOK_1509).hasSucceeded()) return false
        advance(player, Progress.FAMILY)
        return true
    }

    private suspend fun QueueTask.plagueHouseDoor(): Boolean {
        val now = progress(player)
        if (reached(player, Progress.EDMOND)) return true
        if (now == Progress.WARRANT && player.inventory.contains(Items.WARRANT)) {
            player.message("You show the mourners your warrant, and they let you pass.")
            return true
        }
        messageBox("The door won't open. A black cross is painted on it.")
        talkToMourner(Npcs.MOURNER_717)
        return false
    }

    private suspend fun QueueTask.talkToMourner(npc: Int) {
        when (val now = progress(player)) {
            Progress.WARRANT ->
                if (player.inventory.contains(Items.WARRANT)) {
                    chatPlayer("I have a warrant from Bravek to enter this house.")
                    chatNpc("This is highly irregular... but very well, go in.", npc = npc, facialExpression = FacialExpression.ANGRY)
                } else {
                    chatNpc("Nobody enters without a warrant from Bravek.", npc = npc, facialExpression = FacialExpression.ANGRY)
                }
            else -> {
                chatNpc("Stay away. This house is full of the plague.", npc = npc, facialExpression = FacialExpression.ANGRY)
                if (now == null || now < Progress.HOUSE) return
                chatPlayer("I think a kidnapped woman is being held in there.")
                chatNpc("Nobody goes in without permission from Bravek, the", "city warder. Ask at the Civic Office.", npc = npc, facialExpression = FacialExpression.ANGRY)
                if (progress(player) == Progress.HOUSE) advance(player, Progress.CLERK)
            }
        }
    }

    private suspend fun QueueTask.talkToParents(now: Progress) {
        if (now > Progress.MILLI) {
            chatNpc("Any luck finding Elena yet?", facialExpression = FacialExpression.WORRIED)
            chatPlayer(if (now == Progress.EDMOND) "Yes, she is safe now." else "Not yet...")
            return
        }
        chatPlayer("I hear a woman called Elena is staying here.")
        chatNpc("She was, but she never made it home. Our daughter", "Milli saw shadowy figures jump out and grab her.", "Milli is upstairs if you wish to speak to her.", facialExpression = FacialExpression.SAD)
        if (progress(player) == Progress.FAMILY) advance(player, Progress.MILLI)
    }

    private suspend fun QueueTask.talkToMilli(now: Progress) {
        if (now > Progress.HOUSE) {
            chatNpc("Have you found Elena yet?", facialExpression = FacialExpression.SAD)
            chatPlayer(if (now == Progress.EDMOND) "Yes, she is safe now." else "Not yet...")
            return
        }
        chatPlayer("Your parents say you saw what happened to Elena.")
        chatNpc("*sniff* I was near the south-east corner when I saw", "her walking by. Then men in black jumped out and", "pushed her into a building.", facialExpression = FacialExpression.SAD)
        chatNpc("It was the boarded up house with no windows, in the", "south-east corner of West Ardougne.", facialExpression = FacialExpression.SAD)
        if (progress(player) == Progress.MILLI) advance(player, Progress.HOUSE)
    }

    private suspend fun QueueTask.talkToClerk(now: Progress) {
        if (now > Progress.CLERK) {
            chatNpc("Bravek will see you now, but keep it short!", facialExpression = FacialExpression.CALM_TALK)
            return
        }
        chatNpc("Welcome to the Civic Office of West Ardougne. How", "can I help you?", facialExpression = FacialExpression.HAPPY)
        chatPlayer("I need permission to enter a plague house.", "Someone has been kidnapped and is being held there!")
        chatNpc("Rather you than me! Bravek does not like to be", "disturbed, but this sounds urgent. Go on in.", facialExpression = FacialExpression.WORRIED)
        if (progress(player) == Progress.CLERK) advance(player, Progress.BRAVEK)
    }

    private suspend fun QueueTask.talkToBravek(now: Progress) {
        when (now) {
            Progress.BRAVEK -> {
                chatNpc("My head hurts! Speak to me another day...", facialExpression = FacialExpression.SAD)
                chatPlayer("This is important. Can I do anything to help?")
                chatNpc("Trudi used to make me a hangover cure. She wrote", "down what goes into it. Bring me one, and I will", "listen to you.", facialExpression = FacialExpression.THINKING)
                if (progress(player) != Progress.BRAVEK) return
                advance(player, Progress.CURE)
                if (!Possessions.owns(player, setOf(Items.A_SCRUFFY_NOTE))) giveItem(Items.A_SCRUFFY_NOTE, "Bravek hands you a tatty piece of paper.")
            }
            Progress.CURE -> {
                chatNpc("Uurgh! My head still hurts too much to think", "straight.", facialExpression = FacialExpression.SAD)
                if (!player.inventory.contains(Items.HANGOVER_CURE)) {
                    if (!Possessions.owns(player, setOf(Items.A_SCRUFFY_NOTE, Items.HANGOVER_CURE))) {
                        chatPlayer("I lost your note.")
                        giveItem(Items.A_SCRUFFY_NOTE, "Bravek hands you another scruffy note.")
                    }
                    return
                }
                chatPlayer("Try this.")
                if (progress(player) != Progress.CURE || !player.inventory.remove(Items.HANGOVER_CURE).hasSucceeded()) return
                val bravek = player.getInteractingNpc()
                bravek.animate(Anims.HUMANOID_1330)
                bravek.forceChat("Grruurgh!")
                FoundationRewards.grant(player, Items.WARRANT, 1)
                advance(player, Progress.WARRANT, step = 3)
                itemMessageBox("Bravek gulps down the foul-looking liquid.", Items.HANGOVER_CURE)
                chatNpc("Ooh, that's much better! Now, what was it you", "wanted?", facialExpression = FacialExpression.HAPPY)
                chatPlayer("A woman called Elena is being held in a plague", "house. The mourners won't let me in.")
                itemMessageBox("Bravek hands you a warrant.", Items.WARRANT)
            }
            else -> {
                chatNpc("Thanks again for the hangover cure.", facialExpression = FacialExpression.HAPPY)
                if (!Possessions.owns(player, setOf(Items.WARRANT))) {
                    chatPlayer("I lost the warrant.")
                    giveItem(Items.WARRANT, "Bravek writes you a new warrant.")
                }
            }
        }
    }

    // ---- the plague house --------------------------------------------------------------------------------------------------

    fun searchBarrel(player: Player) {
        if (progress(player) == Progress.WARRANT && !Possessions.owns(player, setOf(Items.A_SMALL_KEY))) {
            FoundationRewards.grant(player, Items.A_SMALL_KEY, 1)
            player.message("You search the barrel and find a small key.")
        } else {
            player.message("You search the barrel but find nothing.")
        }
    }

    private suspend fun QueueTask.freeElena() {
        chatPlayer("Hi, you're free to go! Your kidnappers don't seem", "to be about right now.")
        chatNpc("Thank you! Tell my father I am safe. He has a", "reward for you. I will make my own way home.", facialExpression = FacialExpression.HAPPY)
        if (progress(player) != Progress.WARRANT) return
        player.inventory.remove(Items.WARRANT)
        player.inventory.remove(Items.A_SMALL_KEY)
        advance(player, Progress.EDMOND, step = 4)
        offerTravel("East Ardougne", EDMOND_POST, Npcs.EDMOND)
    }

    // ---- small things ------------------------------------------------------------------------------------------------------

    /** Alrena's spare mask: for everybody who got the first one, and after the quest too (the pipe still asks for it). */
    fun searchWardrobe(player: Player) {
        if ((isFinished(player) || stage(player) >= 2) && !Possessions.owns(player, setOf(Items.GAS_MASK))) {
            FoundationRewards.grant(player, Items.GAS_MASK, 1)
            player.message("You find the spare gas mask that Alrena keeps here.")
        } else {
            player.message("You search the wardrobe but find nothing.")
        }
    }

    fun readNote(player: Player) {
        listOf(
            "Got a bncket of rnilk",
            "Tlen qrind sorne lhoculate",
            "vnith a pestal and rnortar",
            "ald it to tbe rnilk",
            "fnales add 5cme snape gras5",
        ).forEachIndexed { index, line -> player.setComponentText(222, 3 + index, line) }
        player.openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 222)
    }
}
