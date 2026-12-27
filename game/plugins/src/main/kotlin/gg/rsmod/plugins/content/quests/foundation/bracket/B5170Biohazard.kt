package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.queue.QueueTask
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
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

// PROJECT48 Q13: Biohazard (bracket 51-70). OSRS Wiki: Plague City; 3 QP; 1,250 Thieving XP; free passage through the West Ardougne gate.
// QUESTS-VOLLEDIG 08: the whole OSRS route (pigeons, the wall, the Mourner headquarters, the vials, Guidor) inside the five saved steps.

private val ELENA_HOUSE = Tile(2592, 3336, 0)
private val JERICO_POST = Tile(2612, 3324, 0)
private val OMART_POST = Tile(2559, 3266, 0)
private val WATCHTOWER = Tile(2563, 3301, 0)
private val HQ_CAULDRON = Tile(2542, 3331, 0)
private val HQ_DOOR = Tile(2551, 3320, 0)
private val HQ_CRATE = Tile(2554, 3327, 1)
private val CHEMIST_POST = Tile(2932, 3209, 0)
private val VARROCK_GATE = Tile(3262, 3405, 0)
private val GUIDOR_POST = Tile(3283, 3381, 0)
private val GUIDOR_DOOR = Tile(3282, 3382, 0)
private val LATHAS_POST = Tile(2575, 3297, 1)
private val WALL_EAST = Tile(2559, 3267, 0)
private val WALL_WEST = Tile(2556, 3267, 0)

object Biohazard : ShortQuest(
    name = "Biohazard",
    startPoint = "Speak to Elena in East Ardougne.",
    rewards = "3 Quest Points, 1,250 Thieving XP, free passage through the West Ardougne gate.",
    pointReward = 3,
    questId = Varps.BIOHAZARD_PROGRESS,
    slot = 21,
    completedValue = 6, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.ELENA,
    startNpcName = "Elena",
    startPlace = "East Ardougne",
    startLocation = ELENA_HOUSE,
) {
    /** In the order they are played, with the saved [step] each belongs to. */
    private enum class Progress(val step: Int) {
        JERICO(1), OMART(1), IDEAS(1), PIGEONS(1), CROSS(1),
        HQ(2), POISONED(2),
        DISTILLATOR(3),
        CHEMIST(4), VIALS(4), ELENA(4),
        KING(5),
    }

    /** An errand boy of the chemist: outside Varrock he takes a vial, in the Dancing Donkey Inn he returns only [safe]. */
    private class Errand(val outside: Int, val inTown: Int, val safe: Int, key: String, val lost: List<String>) {
        val carries = AttributeKey<Int>(persistenceKey = key)
    }

    private val ERRANDS =
        listOf(
            Errand(Npcs.HOPS, Npcs.HOPS_341, Items.SULPHURIC_BROLINE, "biohazard_hops", listOf("Hic! Sorry, I got thirsty on the way, so I", "drank it. It tasted lovely!")),
            Errand(Npcs.CHANCY, Npcs.CHANCY_339, Items.LIQUID_HONEY, "biohazard_chancy", listOf("Ah... I met a man with a pair of dice. I was sure", "I would win, but I lost your vial.")),
            Errand(Npcs.DA_VINCI, Npcs.DA_VINCI_337, Items.ETHENEA, "biohazard_da_vinci", listOf("I needed just that shade for my new painting.", "Art asks for sacrifices, my friend!")),
        )

    private val progressKey = AttributeKey<String>(persistenceKey = "biohazard_progress")
    private val feedKey = AttributeKey<Int>(persistenceKey = "biohazard_feed")

    val VIALS = listOf(Items.LIQUID_HONEY, Items.ETHENEA, Items.SULPHURIC_BROLINE)
    private const val PIGEON_GFX = 72

    override val ownSteps: Boolean get() = true

    override val needs = QuestRequirements(quests = listOf("Plague City"))

    override val recommendation = Recommendation.combat(10)

    override val reward =
        QuestReward(
            icon = Items.PLAGUE_SAMPLE,
            xp = listOf(Skills.THIEVING to 1_250.0),
            lines = listOf("1,250 Thieving XP", "Free passage through the West Ardougne gate", "Use of the Combat Training Camp"),
        )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc(
            "Thank you for freeing me before - but the",
            "mourners took my equipment. Without it I can't",
            "find out what this plague really is.",
            facialExpression = FacialExpression.WORRIED,
        )
        if (options("I'll help you, Elena.", "Not right now.", title = "Start Biohazard?") != 1) return false
        chatPlayer("What do you need?", facialExpression = FacialExpression.CALM_TALK)
        chatNpc(
            "My distillator. It must be in their headquarters",
            "in West Ardougne. They have closed your tunnel,",
            "so you need another way over the wall.",
            facialExpression = FacialExpression.THINKING,
        )
        chatNpc(
            "My father's friend Jerico may be able to help. He",
            "lives a little to the east of here.",
            facialExpression = FacialExpression.CALM_TALK,
        )
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = -1,
                journal = listOf("I should ask ${red("Jerico")} how to get over the wall of", "West Ardougne."),
                done = listOf("Pigeons kept the watchtower busy while Omart got me", "over the wall of West Ardougne."),
                place = "East Ardougne",
                location = JERICO_POST,
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should get into the ${red("Mourner headquarters")}."),
                done = listOf("I got into the Mourner headquarters and found", "Elena's distillator."),
                place = "West Ardougne",
                location = HQ_CAULDRON,
            ),
            QuestStep(
                npc = Npcs.ELENA,
                journal = listOf("I should take the distillator to ${red("Elena")} in East Ardougne."),
                done = listOf("Elena gave me a plague sample and three vials."),
                place = "East Ardougne",
                location = ELENA_HOUSE,
                gives = listOf(Items.PLAGUE_SAMPLE to 1) + VIALS.map { it to 1 },
                talk = { returnDistillator() },
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should visit the ${red("chemist")} in Rimmington."),
                done = listOf("Guidor tested the sample: there is no plague."),
                place = "Rimmington",
                location = CHEMIST_POST,
            ),
            QuestStep(
                npc = Npcs.KING_LATHAS,
                journal = listOf("I should tell ${red("King Lathas")} in Ardougne Castle that the", "plague is a hoax."),
                done = listOf("King Lathas told me about his brother Tyras, and", "opened the gate to West Ardougne for me."),
                place = "Ardougne Castle",
                location = LATHAS_POST,
                talk = { tellKing() },
            ),
        )

    // ---- progress -----------------------------------------------------------------------------------------------------------

    /** Without saved progress for this step (the old short version) the account continues at the matching point. */
    private fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1..5) return null
        player.attr[progressKey]?.let { saved -> Progress.values().firstOrNull { it.name == saved && it.step == stage } }?.let { return it }
        return when (stage) {
            1 -> Progress.JERICO
            2 -> Progress.HQ
            3 -> Progress.DISTILLATOR
            4 -> Progress.CHEMIST
            else -> Progress.KING
        }
    }

    private fun advance(player: Player, next: Progress) {
        player.attr[progressKey] = next.name
        if (stage(player) != next.step) setStage(player, next.step)
        PlagueCity.syncWorld(player)
        player.message("Your quest journal has been updated: <col=5861e9>Biohazard")
        QuestHelper.start(player)
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        player.attr.remove(feedKey)
        ERRANDS.forEach { player.attr.remove(it.carries) }
        PlagueCity.syncWorld(player)
    }

    /** The mourners closed the tunnel of Plague City once Elena asked for help again. */
    fun tunnelClosed(player: Player): Boolean = isFinished(player) || stage(player) > 0

    private fun owns(player: Player, item: Int): Boolean = Possessions.owns(player, setOf(item))

    private fun carried(player: Player, vial: Int): Boolean = ERRANDS.any { player.attr[it.carries] == vial }

    private fun missingVials(player: Player): List<Int> = VIALS.filter { !owns(player, it) && !carried(player, it) }

    private fun missingSupplies(player: Player): List<Int> =
        missingVials(player) + listOf(Items.PLAGUE_SAMPLE).filter { !owns(player, it) }

    private fun disguised(player: Player): Boolean = player.equipment.contains(Items.DOCTORS_GOWN)

    private fun priest(player: Player): Boolean =
        player.equipment.contains(Items.PRIEST_GOWN) && player.equipment.contains(Items.PRIEST_GOWN_428)

    private fun clue(npc: Int, text: String, place: String, tile: Tile) = QuestStep(npc, listOf(text), emptyList(), place, tile)

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (progress(player, stage)) {
            null -> super.helperStep(player, stage)
            Progress.JERICO -> clue(Npcs.JERICO, "Ask Jerico how to get over the wall.", "East Ardougne", JERICO_POST)
            Progress.OMART -> clue(Npcs.OMART, "Speak to Omart by the wall, south of the gate.", "East Ardougne", OMART_POST)
            Progress.IDEAS -> clue(Npcs.JERICO, "Ask Jerico how to distract the watchtower.", "East Ardougne", JERICO_POST)
            Progress.PIGEONS ->
                when {
                    player.attr[feedKey] == 1 && !player.inventory.contains(Items.PIGEON_CAGE) ->
                        clue(-1, "Take a pigeon cage from behind Jerico's house.", "East Ardougne", JERICO_POST)
                    player.attr[feedKey] == 1 -> clue(-1, "Open the pigeon cage by the watchtower fence.", "East Ardougne", WATCHTOWER)
                    !player.inventory.contains(Items.BIRD_FEED) -> clue(-1, "Take bird feed from Jerico's cupboard.", "East Ardougne", JERICO_POST)
                    else -> clue(-1, "Throw the bird feed over the watchtower fence.", "East Ardougne", WATCHTOWER)
                }
            Progress.CROSS -> clue(Npcs.OMART, "Ask Omart to get you over the wall.", "East Ardougne", OMART_POST)
            Progress.HQ -> clue(-1, "Put a rotten apple in the cauldron behind the HQ.", "West Ardougne", HQ_CAULDRON)
            Progress.POISONED ->
                when {
                    !disguised(player) -> clue(-1, "Wear a doctors' gown. Nurse Sarah has a box.", "West Ardougne", Tile(2517, 3277))
                    !player.inventory.contains(Items.KEY) -> clue(Npcs.MOURNER_370, "Kill a mourner upstairs for his key.", "West Ardougne", HQ_DOOR)
                    else -> clue(-1, "Search the crate behind the gate upstairs.", "West Ardougne", HQ_CRATE)
                }
            Progress.DISTILLATOR -> steps[2]
            Progress.CHEMIST -> clue(Npcs.CHEMIST, "Ask the chemist for touch paper.", "Rimmington", CHEMIST_POST)
            Progress.VIALS ->
                when {
                    missingSupplies(player).isNotEmpty() -> clue(Npcs.ELENA, "Ask Elena for new vials.", "East Ardougne", ELENA_HOUSE)
                    !owns(player, Items.TOUCH_PAPER) -> clue(Npcs.CHEMIST, "Ask the chemist for new touch paper.", "Rimmington", CHEMIST_POST)
                    ERRANDS.any { player.attr[it.carries] != null } -> clue(-1, "Collect the vials in the Dancing Donkey Inn.", "south-east Varrock", Tile(3270, 3390))
                    player.tile.x < 3264 -> clue(-1, "Give each errand boy at the chemist one vial.", "Rimmington", CHEMIST_POST)
                    !priest(player) -> clue(-1, "Wear a priest gown. Thessalia sells them.", "Varrock", Tile(3206, 3416))
                    else -> clue(Npcs.GUIDOR, "Take everything to Guidor.", "south-east Varrock", GUIDOR_POST)
                }
            Progress.ELENA -> clue(Npcs.ELENA, "Tell Elena what Guidor found.", "East Ardougne", ELENA_HOUSE)
            Progress.KING -> steps[4]
        }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        if (progress(player, stage) == null) return super.getObjective(player, stage)
        return QuestStage(steps.take(stage - 1).flatMap { it.done } + helperStep(player, stage)?.journal.orEmpty())
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val now = progress(player, stage) ?: return null
        ERRANDS.firstOrNull { it.outside == npc || it.inTown == npc }?.let { boy ->
            return when {
                boy.outside == npc && now in Progress.CHEMIST..Progress.VIALS -> ({ sendErrand(boy) })
                boy.inTown == npc && now in Progress.CHEMIST..Progress.VIALS -> ({ collectErrand(boy) })
                else -> null
            }
        }
        return when (npc) {
            Npcs.ELENA -> if (now == Progress.DISTILLATOR) null else ({ talkToElena(now) })
            Npcs.JERICO -> if (now.step == 1) ({ talkToJerico(now) }) else null
            Npcs.OMART -> if (now in Progress.OMART..Progress.DISTILLATOR) ({ talkToOmart(now) }) else null
            Npcs.KILRON -> if (now in Progress.HQ..Progress.DISTILLATOR) ({ talkToKilron() }) else null
            Npcs.CHEMIST -> if (now in Progress.CHEMIST..Progress.VIALS) ({ talkToChemist(now) }) else null
            Npcs.GUIDORS_WIFE -> if (now == Progress.VIALS) ({ talkToGuidorsWife() }) else null
            Npcs.GUIDOR -> if (now in Progress.CHEMIST..Progress.ELENA) ({ talkToGuidor(now) }) else null
            else -> null
        }
    }

    // ---- East Ardougne: pigeons and the wall -------------------------------------------------------------------------------

    private suspend fun QueueTask.talkToElena(now: Progress) {
        when (now) {
            Progress.CHEMIST, Progress.VIALS -> {
                if (missingSupplies(player).isEmpty()) {
                    chatNpc("The chemist in Rimmington sells touch paper. Then", "take everything to Guidor in Varrock, please.", facialExpression = FacialExpression.CALM_TALK)
                } else {
                    chatPlayer("I'm afraid I lost some of the things you gave me.")
                    chatNpc("Oh dear! It's lucky I made some more. Please be", "careful this time.", facialExpression = FacialExpression.WORRIED)
                    restock(player)
                }
            }
            Progress.ELENA -> {
                chatNpc("You're back! What did Guidor say?", facialExpression = FacialExpression.WORRIED)
                chatPlayer("He tested the sample twice. There is no plague.", "There never was one.")
                chatNpc("No plague? Then the wall, the mourners, all those", "people taken away... it was all a lie!", facialExpression = FacialExpression.ANGRY)
                chatNpc("King Lathas must hear about this. He is in the", "castle, south of the market.", facialExpression = FacialExpression.CALM_TALK)
                if (progress(player) != Progress.ELENA) return
                advance(player, Progress.KING)
                offerTravel("Ardougne Castle", LATHAS_POST, Npcs.KING_LATHAS)
                return
            }
            else -> {
                chatNpc("Have you found my distillator yet?", facialExpression = FacialExpression.CALM_TALK)
                chatPlayer("Not yet, but I'm working on it.")
            }
        }
        val next = helperStep(player, stage(player)) ?: return
        offerTravel(next.place ?: return, next.location ?: return, next.npc.takeIf { it >= 0 })
    }

    private suspend fun QueueTask.talkToJerico(now: Progress) {
        when (now) {
            Progress.JERICO -> {
                chatPlayer("Elena sent me. I need to get into West Ardougne,", "but the mourners closed our tunnel.")
                chatNpc("I send messages to West Ardougne with my pigeons,", "but you are a little too big for that.", facialExpression = FacialExpression.THINKING)
                chatNpc("Try my friends Omart and Kilron. They have a rope", "ladder. Omart waits by the wall, south of the gate.", facialExpression = FacialExpression.CALM_TALK)
                if (progress(player) != Progress.JERICO) return
                advance(player, Progress.OMART)
                offerTravel("Omart", OMART_POST, Npcs.OMART)
            }
            Progress.IDEAS -> {
                chatPlayer("Omart says the watchtower sees everything. How can", "I distract the guards?")
                chatNpc("Hmm... my pigeons love to eat, and they are very", "noisy when they do.", facialExpression = FacialExpression.THINKING)
                chatPlayer("So if I throw their food at the watchtower and let", "them out...")
                chatNpc("The guards won't be looking at the wall! The bird", "feed is in my cupboard, and the pigeons are in", "cages behind the house.", facialExpression = FacialExpression.HAPPY)
                if (progress(player) == Progress.IDEAS) advance(player, Progress.PIGEONS)
            }
            Progress.PIGEONS -> chatNpc("The bird feed is in my cupboard, and the pigeons", "are in cages behind the house. The watchtower", "stands north of the city gate.", facialExpression = FacialExpression.CALM_TALK)
            else -> chatNpc("Omart waits by the wall, south of the gate.", facialExpression = FacialExpression.CALM_TALK)
        }
    }

    private suspend fun QueueTask.talkToOmart(now: Progress) {
        when (now) {
            Progress.OMART -> {
                chatPlayer("Jerico said you can get me over the wall.")
                chatNpc("I can. Kilron is on the other side with a rope", "ladder. But the guards in the watchtower would", "see you.", facialExpression = FacialExpression.SECRETLY_TALKING)
                chatNpc("You have to distract them first. Ask Jerico, he", "always has ideas.", facialExpression = FacialExpression.SECRETLY_TALKING)
                if (progress(player) == Progress.OMART) advance(player, Progress.IDEAS)
            }
            Progress.IDEAS, Progress.PIGEONS -> chatNpc("The guards in the watchtower are still looking this", "way. Distract them, then come back.", facialExpression = FacialExpression.SECRETLY_TALKING)
            else -> {
                if (now == Progress.CROSS) {
                    chatNpc("Good work, the guards have their hands full with", "those birds! Now is your chance.", facialExpression = FacialExpression.HAPPY)
                }
                if (options("I'm ready, let's go over the wall.", "I'm not ready yet.") != 1) return
                chatPlayer("I'm ready, let's go.")
                crossWall(player, WALL_WEST)
            }
        }
    }

    private suspend fun QueueTask.talkToKilron() {
        chatNpc("Do you want to go back over the wall?", facialExpression = FacialExpression.SECRETLY_TALKING)
        if (options("Yes, please.", "Not yet.") != 1) return
        crossWall(player, WALL_EAST)
    }

    /** The rope ladder hangs over both sides of the wall while the player climbs. */
    private fun crossWall(player: Player, to: Tile) {
        if (progress(player).let { it == null || it < Progress.CROSS }) return
        player.lockingQueue(lockState = LockState.FULL) {
            val world = player.world
            for (tile in listOf(Tile(2557, 3267), Tile(2558, 3267))) {
                val wall = ObjectType.values().mapNotNull { world.getObject(tile, it) }.firstOrNull { it.id == Objs.WALL_36308 } ?: continue
                world.spawnTemporaryObject(DynamicObject(wall, Objs.ROPE_LADDER), 5, DynamicObject(wall))
            }
            player.faceTile(if (to == WALL_WEST) Tile(2558, 3267) else Tile(2557, 3267))
            player.animate(Anims.LADDER_CLIMB)
            wait(2)
            player.moveTo(to) // NOT-QUEST-TRAVEL: the rope ladder over the wall
            player.message("You climb over the wall with the rope ladder.")
            if (progress(player) == Progress.CROSS) advance(player, Progress.HQ)
        }
    }

    fun searchJericosCupboard(player: Player) {
        val now = progress(player)
        if ((now == Progress.IDEAS || now == Progress.PIGEONS) && player.attr[feedKey] != 1 && !owns(player, Items.BIRD_FEED)) {
            FoundationRewards.grant(player, Items.BIRD_FEED, 1)
            player.message("You search the cupboard and find some bird feed.")
        } else {
            player.message("You search the cupboard but find nothing of interest.")
        }
    }

    fun throwFeed(player: Player): Boolean {
        if (progress(player) != Progress.PIGEONS || player.attr[feedKey] == 1) {
            player.message("Nothing interesting happens.")
            return false
        }
        if (!player.inventory.remove(Items.BIRD_FEED).hasSucceeded()) return false
        player.attr[feedKey] = 1
        player.animate(Anims.REACH_OUT_GRAB)
        player.message("You throw a handful of bird feed onto the watchtower.")
        QuestHelper.start(player)
        return true
    }

    /** False = not the watchtower, or not now: the cage's own line. */
    fun openCage(player: Player): Boolean {
        if (progress(player) != Progress.PIGEONS || player.attr[feedKey] != 1) return false
        val here = player.tile
        if (here.height != 0 || here.x !in 2556..2566 || here.z !in 3298..3309) return false
        if (!player.inventory.remove(Items.PIGEON_CAGE).hasSucceeded()) return false
        player.inventory.add(Items.PIGEON_CAGE_425)
        for (roof in listOf(Tile(2558, 3304), Tile(2558, 3307), Tile(2560, 3307))) {
            player.world.spawn(
                Projectile.Builder().setTiles(start = here, target = roof).setGfx(gfx = PIGEON_GFX)
                    .setHeights(startHeight = 20, endHeight = 100).setSlope(angle = 16, steepness = 64)
                    .setTimes(delay = 0, lifespan = 90).build(),
            )
        }
        advance(player, Progress.CROSS)
        player.message("The pigeons fly to the watchtower and start eating. The guards are distracted!")
        return true
    }

    // ---- West Ardougne: the Mourner headquarters ---------------------------------------------------------------------------

    fun spoilStew(player: Player): Boolean {
        if (progress(player) != Progress.HQ) {
            player.message("Nothing interesting happens.")
            return false
        }
        if (!player.inventory.remove(Items.ROTTEN_APPLE).hasSucceeded()) return false
        player.animate(Anims.REACH_OUT_GRAB)
        player.playSound(Sfx.PLAGUE_TOMATO)
        advance(player, Progress.POISONED)
        player.message("You drop the rotten apple into the mourners' stew. That should keep them busy.")
        return true
    }

    fun searchSarahsBox(player: Player) {
        val now = progress(player)
        if (now != null && now in Progress.HQ..Progress.DISTILLATOR && !owns(player, Items.DOCTORS_GOWN)) {
            FoundationRewards.grant(player, Items.DOCTORS_GOWN, 1)
            player.message("You search the box and find a doctors' gown.")
        } else {
            player.message("You search the box but find nothing of interest.")
        }
    }

    /** Which side of the quest's doors is the room; leaving is always allowed. */
    fun isInside(door: Tile, from: Tile): Boolean =
        when {
            door.height == 1 -> from.x >= door.x
            door == GUIDOR_DOOR -> from.x > door.x
            else -> from.x in 2542..2546 && from.z in 3324..3327 || from.x in 2547..2555 && from.z in 3321..3327
        }

    suspend fun QueueTask.openDoor(door: GameObject, openedId: Int) {
        if (isInside(door.tile, player.tile) || mayEnter(door)) DoorCrossing.enter(this, player, door, openedId = openedId)
    }

    private suspend fun QueueTask.mayEnter(door: GameObject): Boolean {
        val now = progress(player)
        val later = isFinished(player) || now != null && now > Progress.DISTILLATOR
        return when (door.id) {
            Objs.DOOR_2036 ->
                when {
                    later -> true
                    now == null || now < Progress.POISONED -> {
                        player.message("The door is locked. You can hear the mourners eating inside.")
                        if (now == Progress.HQ) player.message("Their stew is cooking in the cauldron behind the building.")
                        false
                    }
                    disguised(player) -> true
                    else -> {
                        chatNpc("Go away! We are all sick to our stomachs. Only a", "doctor may come in.", npc = Npcs.MOURNER_370, facialExpression = FacialExpression.SAD)
                        false
                    }
                }
            Objs.GATE_2058, Objs.GATE_2060 ->
                when {
                    later -> true
                    player.inventory.contains(Items.KEY) -> {
                        player.message("The key fits the gate.")
                        true
                    }
                    else -> {
                        player.message("The gate is locked. One of the mourners up here must have the key.")
                        false
                    }
                }
            Objs.BEDROOM_DOOR -> guidorsDoor(now, later && (now == null || now > Progress.VIALS))
            else -> true
        }
    }

    /** A mourner of the upper floor died: his key, one at a time and only while the distillator is not found. */
    fun mournerKilled(player: Player) {
        val now = progress(player) ?: return
        if (now !in Progress.POISONED..Progress.DISTILLATOR || owns(player, Items.KEY) || owns(player, Items.DISTILLATOR)) return
        FoundationRewards.grant(player, Items.KEY, 1)
        player.message("You search the mourner and find a key.")
    }

    fun searchHqCrate(player: Player) {
        val now = progress(player)
        if (now == null || now !in Progress.POISONED..Progress.DISTILLATOR || owns(player, Items.DISTILLATOR)) {
            player.message("You search the crate but find nothing.")
            return
        }
        FoundationRewards.grant(player, Items.DISTILLATOR, 1)
        player.inventory.remove(Items.KEY)
        player.message("You search the crate and find Elena's distillator.")
        if (now == Progress.POISONED) advance(player, Progress.DISTILLATOR)
    }

    private suspend fun QueueTask.returnDistillator(): Boolean {
        chatNpc("Did you find my distillator?", facialExpression = FacialExpression.WORRIED)
        if (!player.inventory.contains(Items.DISTILLATOR)) {
            chatPlayer("Not with me, I'm afraid.")
            if (FoundationRewards.waitingInBank(player, listOf(Items.DISTILLATOR))) {
                player.message(FoundationRewards.IN_BANK_LINE)
            } else {
                chatNpc("The mourners kept it upstairs in their", "headquarters, in a crate behind a gate.", facialExpression = FacialExpression.CALM_TALK)
            }
            return false
        }
        chatPlayer("Yes, here it is.")
        if (!player.inventory.remove(Items.DISTILLATOR).hasSucceeded()) return false
        chatNpc("Thank you! Now I can work on the sample. My old", "teacher Guidor in Varrock can finish the test.", facialExpression = FacialExpression.HAPPY)
        chatNpc("Take him this sample and these three vials. You", "also need touch paper from the chemist in", "Rimmington.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("They are fragile, so don't use teleport magic. And", "tell nobody about the sample!", facialExpression = FacialExpression.WORRIED)
        player.attr[progressKey] = Progress.CHEMIST.name
        ERRANDS.forEach { player.attr.remove(it.carries) }
        restock(player)
        itemMessageBox("Elena gives you a plague sample and three vials.", Items.PLAGUE_SAMPLE)
        return true
    }

    /** Hands out only what the player has nowhere and no errand boy carries. */
    fun restock(player: Player) {
        missingSupplies(player).forEach { FoundationRewards.grant(player, it, 1) }
    }

    // ---- Rimmington and Varrock: the vials ---------------------------------------------------------------------------------

    private suspend fun QueueTask.talkToChemist(now: Progress) {
        if (now == Progress.VIALS) {
            chatNpc("Let my errand boys carry the vials into Varrock,", "one each. The guard at the east gate only searches", "travellers.", facialExpression = FacialExpression.CALM_TALK)
            if (!owns(player, Items.TOUCH_PAPER)) {
                chatPlayer("I lost the touch paper.")
                FoundationRewards.grant(player, Items.TOUCH_PAPER, 1)
                itemMessageBox("The chemist gives you another sheet.", Items.TOUCH_PAPER)
            }
            offerTravel("Varrock's east gate", VARROCK_GATE)
            return
        }
        chatNpc("I'm sorry, we are about to close. Come back later.", facialExpression = FacialExpression.CALM_TALK)
        if (options("This can't wait, I have a plague sample here!", "It's OK, I'm Elena's friend.") != 2) {
            loseSample()
            return
        }
        chatPlayer("It's OK, I'm Elena's friend.")
        chatNpc("Oh, that's different. What can I do for you?", facialExpression = FacialExpression.HAPPY)
        when (options("I need help with a plague sample.", "Just some touch paper for Guidor.")) {
            2 -> {
                chatPlayer("Just some touch paper for Guidor.")
                chatNpc("Of course, take this. But listen: since the plague", "started, the guard at Varrock's east gate takes", "every vial he finds.", facialExpression = FacialExpression.WORRIED)
                chatNpc("My errand boys outside can carry them for you. Give", "them one each, and meet them in the Dancing Donkey", "Inn. They all have their weak spots, so choose well!", facialExpression = FacialExpression.THINKING)
                if (progress(player) != Progress.CHEMIST) return
                if (!owns(player, Items.TOUCH_PAPER)) FoundationRewards.grant(player, Items.TOUCH_PAPER, 1)
                advance(player, Progress.VIALS)
                itemMessageBox("The chemist gives you the touch paper.", Items.TOUCH_PAPER)
            }
            else -> loseSample()
        }
    }

    private suspend fun QueueTask.loseSample() {
        if (!player.inventory.contains(Items.PLAGUE_SAMPLE)) {
            chatNpc("Plague? Don't even joke about that!", facialExpression = FacialExpression.ANGRY)
            return
        }
        chatNpc("A plague sample? Are you mad? That belongs behind", "lock and key! Give it to me.", facialExpression = FacialExpression.ANGRY)
        if (player.inventory.remove(Items.PLAGUE_SAMPLE).hasSucceeded()) {
            itemMessageBox("He takes the sample. Elena will have to give you another.", Items.PLAGUE_SAMPLE)
        }
    }

    private suspend fun QueueTask.sendErrand(boy: Errand) {
        if (player.attr[boy.carries] != null) {
            chatNpc("I have your vial. I'll meet you in the Dancing", "Donkey Inn, in Varrock.", facialExpression = FacialExpression.HAPPY)
            return
        }
        chatNpc("I'm off to Varrock soon. Can I take something with", "me for you?", facialExpression = FacialExpression.HAPPY)
        val held = VIALS.filter { player.inventory.contains(it) }
        if (held.isEmpty()) {
            chatPlayer("No, thank you.")
            return
        }
        val names = held.map { "The ${player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, it).name.lowercase()}." }
        val vial = held.getOrNull(options(*(names + "Nothing, thanks.").toTypedArray(), title = "Which vial?") - 1) ?: return
        if (handOver(player, boy.outside, vial)) {
            itemMessageBox("You give him the vial.", vial)
            chatNpc("I'll meet you in the Dancing Donkey Inn.", facialExpression = FacialExpression.HAPPY)
        }
    }

    /** [vial] goes from the player to the errand boy [npc]; one each. */
    fun handOver(player: Player, npc: Int, vial: Int): Boolean {
        val boy = ERRANDS.firstOrNull { it.outside == npc } ?: return false
        if (vial !in VIALS || player.attr[boy.carries] != null || !player.inventory.remove(vial).hasSucceeded()) return false
        player.attr[boy.carries] = vial
        QuestHelper.start(player)
        return true
    }

    private suspend fun QueueTask.collectErrand(boy: Errand) {
        if (player.attr[boy.carries] == null) {
            chatNpc("Hello again! I have nothing for you.", facialExpression = FacialExpression.CALM_TALK)
            return
        }
        chatPlayer("Hello. Do you have my vial?")
        if (!player.inventory.hasSpace) {
            chatNpc("Yes, but your hands are full. Make some room first.", facialExpression = FacialExpression.CALM_TALK)
            return
        }
        val vial = takeBack(player, boy.inTown)
        if (vial == null) {
            chatNpc(*boy.lost.toTypedArray(), facialExpression = FacialExpression.SAD)
            player.message("The vial is gone. Elena can give you a new one.")
        } else {
            chatNpc("Here it is, safe and sound.", facialExpression = FacialExpression.HAPPY)
            itemMessageBox("He gives you the vial.", vial)
        }
    }

    /** The vial that came through safely, or null when this boy lost it. */
    fun takeBack(player: Player, npc: Int): Int? {
        val boy = ERRANDS.firstOrNull { it.inTown == npc } ?: return null
        val vial = player.attr[boy.carries] ?: return null
        player.attr.remove(boy.carries)
        QuestHelper.start(player)
        if (vial != boy.safe) return null
        player.inventory.add(vial)
        return vial
    }

    /** Varrock's east gate: the guard takes loose vials from a player who walks in with them, never on the way out. */
    suspend fun QueueTask.varrockGate(door: GameObject, openedId: Int) {
        if (player.tile.x < door.tile.x && takeVials(player) > 0) {
            chatNpc("Halt! I have to search you before you come in.", npc = Npcs.GUARD_368, facialExpression = FacialExpression.ANGRY)
            chatNpc("Vials? With this plague about? I'm taking those.", npc = Npcs.GUARD_368, facialExpression = FacialExpression.ANGRY)
        }
        DoorCrossing.enter(this, player, door, openedId = openedId)
    }

    fun takeVials(player: Player): Int {
        val now = progress(player) ?: return 0
        if (now !in Progress.CHEMIST..Progress.VIALS) return 0
        return VIALS.count { player.inventory.remove(it, player.inventory.getItemCount(it).coerceAtLeast(1)).hasSucceeded() }
    }

    /** OSRS: the sample and the ethenea do not survive teleport magic. The quest's own trips carry them safely. */
    fun onTeleport(player: Player) {
        val now = progress(player) ?: return
        if (now !in Progress.CHEMIST..Progress.VIALS) return
        val broken = listOf(Items.PLAGUE_SAMPLE, Items.ETHENEA).count { player.inventory.remove(it).hasSucceeded() }
        if (broken > 0) player.message("The vials from Elena are too delicate for teleport magic and break. She can give you new ones.")
    }

    private suspend fun QueueTask.guidorsDoor(now: Progress?, open: Boolean): Boolean {
        if (open) return true
        if (now != Progress.VIALS) {
            player.message("I have no reason to walk into this bedroom.")
            return false
        }
        if (!priest(player)) {
            talkToGuidorsWife()
            return false
        }
        chatNpc("Father, thank you for coming! My husband is in", "here. Please go in.", npc = Npcs.GUIDORS_WIFE, facialExpression = FacialExpression.SAD)
        return true
    }

    private suspend fun QueueTask.talkToGuidorsWife() {
        if (priest(player)) {
            chatNpc("Please, Father, he is in the bedroom.", npc = Npcs.GUIDORS_WIFE, facialExpression = FacialExpression.SAD)
            return
        }
        chatPlayer("I need to speak to your husband.")
        chatNpc("He is far too ill for visitors. The only one I", "will let in is a priest, for his last rites.", npc = Npcs.GUIDORS_WIFE, facialExpression = FacialExpression.SAD)
        player.message("Thessalia's clothes shop in Varrock sells priest gowns.")
    }

    private suspend fun QueueTask.talkToGuidor(now: Progress) {
        if (now == Progress.ELENA) {
            chatNpc("Tell Elena at once: there is no plague!", facialExpression = FacialExpression.ANGRY)
            offerTravel("East Ardougne", ELENA_HOUSE, Npcs.ELENA)
            return
        }
        chatPlayer("Guidor? Elena sent me with a plague sample. She", "needs your help to test it.")
        chatNpc("Elena? She was my best student! What do you have", "for me?", facialExpression = FacialExpression.HAPPY)
        val needed = listOf(Items.PLAGUE_SAMPLE, Items.TOUCH_PAPER) + VIALS
        if (now != Progress.VIALS || !needed.all { player.inventory.contains(it) }) {
            chatNpc("I need the sample, touch paper, liquid honey,", "ethenea and sulphuric broline. Come back when you", "have all five.", facialExpression = FacialExpression.CALM_TALK)
            if (FoundationRewards.waitingInBank(player, needed)) player.message(FoundationRewards.IN_BANK_LINE)
            return
        }
        if (!testSample(player)) return
        messageBox("Guidor mixes the vials with the sample and holds the touch paper in it.")
        chatNpc("That's strange. Nothing happens...", facialExpression = FacialExpression.THINKING)
        chatPlayer("What does that mean?")
        chatNpc("It means there is no plague in here. There is no", "plague at all! Somebody has fooled us all.", facialExpression = FacialExpression.ANGRY)
        chatNpc("And here I am in bed, thinking I was dying! Go,", "tell Elena.", facialExpression = FacialExpression.HAPPY)
        offerTravel("East Ardougne", ELENA_HOUSE, Npcs.ELENA)
    }

    /** All five things at once, or nothing. */
    fun testSample(player: Player): Boolean {
        val needed = listOf(Items.PLAGUE_SAMPLE, Items.TOUCH_PAPER) + VIALS
        if (progress(player) != Progress.VIALS || !needed.all { player.inventory.contains(it) }) return false
        needed.forEach { player.inventory.remove(it) }
        ERRANDS.forEach { player.attr.remove(it.carries) }
        advance(player, Progress.ELENA)
        return true
    }

    // ---- the end -----------------------------------------------------------------------------------------------------------

    private suspend fun QueueTask.tellKing(): Boolean {
        chatPlayer("Your majesty, the plague of West Ardougne is a", "hoax!")
        chatNpc("I know.", facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("You know? Then why is there a wall?")
        chatNpc("To protect my people. My brother Tyras rules the", "west. On his travels he drank from the Chalice of", "Eternity, and it has turned him to darkness.", facialExpression = FacialExpression.SAD)
        chatNpc("If he returns, he will bring an army of evil. The", "plague is the only story that keeps everybody away", "from the pass he will come through.", facialExpression = FacialExpression.WORRIED)
        chatPlayer("What can we do?")
        chatNpc("My men will look for a way through the pass. I may", "need your help then. Until that day, the gate to", "West Ardougne is open to you.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("You may use my training camp too, north-west of", "the city. Get stronger!", facialExpression = FacialExpression.HAPPY)
        return true
    }

    /** West Ardougne's big gate: anybody may leave, only who finished the quest walks in. */
    fun mayPassCityGate(player: Player, door: Tile): Boolean = player.tile.x <= door.x || isFinished(player)
}
