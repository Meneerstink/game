package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Hit
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest

private val CAMELOT_COURT = Tile(2761, 3512)
private val GALAHAD_HOUSE = Tile(2612, 3474)
private val ENTRANA_CHAPEL = Tile(2851, 3349)
/** The east end of the bridge: the Titan himself stands on the water tile 2791,4722, where nobody else can stand. */
private val TITAN_BRIDGE = Tile(2792, 4722)
private val FISHERMAN = Tile(2798, 4705)
private val FISHER_KING = Tile(2764, 4684, 1)
private val BRIMHAVEN_TOWER = Tile(2742, 3236)
private val FAILED_REALM = Tile(2803, 4713)
private val RESTORED_REALM = Tile(2678, 4713)
private val PERCIVAL = Tile(2961, 3504)

/** The Fisher Realm sequence follows the OSRS guide, using the existing 667 map and the Darkan scene anchors. */
object HolyGrail : ShortQuest(
    name = "Holy Grail",
    startPoint = "Speak to King Arthur in Camelot Castle.",
    rewards = "2 Quest Points, 11,000 Prayer XP, 15,300 Defence XP, access to the Fisher Realm.",
    pointReward = 2,
    questId = Varps.HOLY_GRAIL_PROGRESS,
    slot = 61,
    completedValue = 5,
    usesVarbits = false,
    startNpc = Npcs.KING_ARTHUR,
    startNpcName = "King Arthur",
    startPlace = "Camelot Castle",
    startLocation = CAMELOT_COURT,
) {
    private enum class Progress { MERLIN, PRIEST, NAPKIN, WHISTLES, TITAN, FISHERMAN, BELL, KING, ARTHUR, PERCIVAL, GRAIL, LEGACY_FINISH }

    private val progressKey = AttributeKey<String>(persistenceKey = "holy_grail_progress")
    private val kingTopics = AttributeKey<Int>(persistenceKey = "holy_grail_king_topics")
    private val merlin = AttributeKey<Npc>()
    private val percival = AttributeKey<Npc>()
    val merlinRoom = Tile(2766, 3501, 1)
    val whistleTable = Tile(3107, 3359, 2)
    val bellPickup = Tile(2762, 4694)
    val grailTable = Tile(2649, 4684, 2)
    val percivalSack = Tile(2962, 3505)
    val fisherRealmRegions = setOf(FAILED_REALM.regionId, RESTORED_REALM.regionId)
    private val excaliburs = setOf(Items.EXCALIBUR, Items.ENHANCED_EXCALIBUR)

    override val ownSteps = true
    override val needs = QuestRequirements(
        skills = listOf(Skills.ATTACK to 20),
        quests = listOf("Merlin's Crystal"),
        extra = listOf("Must be able to defeat a level 120 Black Knight Titan."),
    )
    override val recommendation = Recommendation.combat(50)
    override val reward = QuestReward(
        icon = Items.HOLY_GRAIL,
        xp = listOf(Skills.PRAYER to 11_000.0, Skills.DEFENCE to 15_300.0),
        lines = listOf("11,000 Prayer XP", "15,300 Defence XP", "Access to the Fisher Realm"),
    )
    override val steps = listOf(
        QuestStep(-1, listOf("Speak to Merlin on Camelot's first floor."), listOf("I learned how to find the Fisher Realm."), "Camelot Castle", merlinRoom),
        QuestStep(-1, listOf("Ask Sir Galahad for a relic from the realm."), listOf("Galahad gave me a holy table napkin."), "Galahad's house", GALAHAD_HOUSE),
        QuestStep(
            npc = -1,
            journal = listOf("Use a magic whistle to reach the Fisher Realm.", "The Black Knight Titan (level 120) guards the bridge."),
            done = listOf("I brought Sir Percival back to the Fisher Realm."),
            place = "the Fisher Realm",
            location = TITAN_BRIDGE,
            fight = QuestFight(Npcs.BLACK_KNIGHT_TITAN, "Black Knight Titan", 120, TITAN_BRIDGE, "", challenge = true),
        ),
        QuestStep(
            npc = Npcs.KING_ARTHUR,
            journal = listOf("Bring the Grail to King Arthur."),
            done = listOf("King Arthur received the Grail."),
            place = "Camelot Castle",
            location = CAMELOT_COURT,
            talk = {
                if (!player.inventory.contains(Items.HOLY_GRAIL)) {
                    chatNpc("Find the Grail in the east tower of the Fisher King's castle.")
                    if (FoundationRewards.waitingInBank(player, listOf(Items.HOLY_GRAIL))) chatNpc(FoundationRewards.IN_BANK_LINE)
                    false
                } else {
                    FoundationRewards.handOver(this, Items.HOLY_GRAIL to 1) { chatNpc("You have found the Grail. Camelot thanks you.") }
                }
            },
        ),
    )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("I would like you to seek the Holy Grail.", "Merlin is upstairs in the east room. Ask him where to begin.")
        return options("I'll look for the Grail.", "Not right now.", title = "Start Holy Grail?") == 1
    }

    private fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1..4) return null
        player.attr[progressKey]?.let { return Progress.valueOf(it) }
        return when (stage) {
            1 -> Progress.MERLIN
            2 -> Progress.NAPKIN
            3 -> Progress.WHISTLES
            else -> Progress.LEGACY_FINISH
        }
    }

    private fun advance(player: Player, next: Progress, step: Int = stage(player)) {
        player.attr[progressKey] = next.name
        if (stage(player) != step) setStage(player, step)
        player.message("Your quest journal has been updated: Holy Grail.")
        QuestHelper.start(player)
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        player.attr.remove(kingTopics)
        dismissVisitors(player)
    }

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (progress(player, stage)) {
            Progress.MERLIN -> clue(Npcs.MERLIN, "Speak to Merlin in Camelot's east room.", "Camelot first floor", merlinRoom)
            Progress.PRIEST -> clue(Npcs.HIGH_PRIEST, "Ask the High Priest on Entrana.", "Entrana", ENTRANA_CHAPEL)
            Progress.NAPKIN -> clue(Npcs.GALAHAD, "Ask Galahad for a relic from the realm.", "Galahad's house", GALAHAD_HOUSE)
            Progress.WHISTLES -> if (player.inventory.contains(Items.MAGIC_WHISTLE)) {
                clue(-1, "Blow a whistle under the Brimhaven tower.", "north-west Brimhaven", BRIMHAVEN_TOWER)
            } else clue(-1, "Take two whistles from Draynor Manor.", "Draynor Manor top floor", whistleTable)
            Progress.TITAN -> clue(Npcs.BLACK_KNIGHT_TITAN, "Finish the Titan with Excalibur equipped.", "the Fisher Realm bridge", TITAN_BRIDGE)
            Progress.FISHERMAN -> clue(Npcs.FISHERMAN, "Ask the fisherman how to enter the castle.", "the Fisher Realm river", FISHERMAN)
            Progress.BELL -> clue(-1, "Ring the Grail bell outside the castle.", "the Fisher King's castle", bellPickup)
            Progress.KING -> clue(Npcs.THE_FISHER_KING, "Ask the Fisher King about his health and the Grail.", "the Fisher King's castle", FISHER_KING)
            Progress.ARTHUR -> clue(Npcs.KING_ARTHUR, "Ask King Arthur how to find Sir Percival.", "Camelot Castle", CAMELOT_COURT)
            Progress.PERCIVAL -> clue(-1, "Open the sacks and give Percival a whistle.", "east Goblin Village", percivalSack)
            Progress.GRAIL, Progress.LEGACY_FINISH -> if (player.inventory.contains(Items.HOLY_GRAIL)) steps[3]
            else clue(-1, "Take the Grail from the east tower.", "the restored Fisher Realm", grailTable)
            null -> super.helperStep(player, stage)
        }

    override fun getObjective(player: Player, stage: Int): QuestStage =
        if (stage in 1 until completedValue) {
            QuestStage(steps.take(stage - 1).flatMap { it.done } + helperStep(player, stage)?.journal.orEmpty())
        } else super.getObjective(player, stage)

    private fun clue(npc: Int, line: String, place: String, tile: Tile) = QuestStep(npc, listOf(line), emptyList(), place, tile)

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val current = progress(player, stage)
        return when {
            npc == Npcs.MERLIN && current == Progress.MERLIN -> ({
                chatNpc("Start on Entrana. The High Priest knows the Grail's keepers.")
                advance(this.player, Progress.PRIEST)
            })
            npc == Npcs.HIGH_PRIEST && current == Progress.PRIEST -> ({
                chatNpc("A relic from the Fisher Realm will show you the way.", "Galahad once visited the castle. Ask him what he brought back.")
                advance(this.player, Progress.NAPKIN, 2)
            })
            npc == Npcs.GALAHAD && current == Progress.NAPKIN -> ({ giveNapkin() })
            npc == Npcs.GALAHAD && stage >= 3 && current != null -> ({
                if (Possessions.count(this.player, Items.HOLY_TABLE_NAPKIN) == 0) giveNapkin()
                else chatNpc("Keep that napkin with you in the top room at Draynor Manor.")
            })
            npc == Npcs.FISHERMAN && current == Progress.FISHERMAN -> ({
                chatNpc("The castle folk leave a bell by the bricks.", "Stand in front of the walls and ring it.")
                advance(this.player, Progress.BELL)
            })
            npc == Npcs.THE_FISHER_KING && current == Progress.KING -> ({ speakToFisherKing() })
            npc == Npcs.KING_ARTHUR && current == Progress.ARTHUR -> ({ giveFeather() })
            npc == Npcs.KING_ARTHUR && current == Progress.PERCIVAL && Possessions.count(player, Items.MAGIC_GOLD_FEATHER) == 0 ->
                ({ giveFeather() })
            npc == Npcs.SIR_PERCIVAL && current == Progress.PERCIVAL -> ({ recruitPercival() })
            else -> null
        }
    }

    private suspend fun QueueTask.giveNapkin() {
        val firstVisit = progress(player) == Progress.NAPKIN
        if (Possessions.count(player, Items.HOLY_TABLE_NAPKIN) == 0) FoundationRewards.grant(player, Items.HOLY_TABLE_NAPKIN, 1)
        chatNpc("This napkin came from the Grail's table.", "Take it to the top floor of Draynor Manor and look for the whistles.")
        if (firstVisit) advance(player, Progress.WHISTLES, 3)
    }

    fun revealMerlin(player: Player) {
        if (player.tile.height != merlinRoom.height || progress(player) != Progress.MERLIN) return
        showVisitor(player, merlin, Npcs.MERLIN, merlinRoom)
    }

    fun dismissMerlin(player: Player) = removeVisitor(player, merlin)

    fun dismissPercival(player: Player) = removeVisitor(player, percival)

    private fun dismissVisitors(player: Player) {
        dismissMerlin(player)
        dismissPercival(player)
    }

    private fun showVisitor(player: Player, key: AttributeKey<Npc>, id: Int, tile: Tile) {
        if (player.attr[key]?.isSpawned() == true) return
        val actor = Npc(player, id, tile, player.world).apply { respawnOverride = false }
        if (player.world.spawn(actor)) player.attr[key] = actor
    }

    private fun removeVisitor(player: Player, key: AttributeKey<Npc>) {
        val actor = player.attr[key]
        if (actor?.isSpawned() == true) player.world.remove(actor)
        player.attr.remove(key)
    }

    fun revealRoomItems(player: Player) {
        val current = progress(player)
        if (player.tile.height == whistleTable.height && player.tile.isWithinRadius(whistleTable, 6) &&
            player.inventory.contains(Items.HOLY_TABLE_NAPKIN) && current != null && stage(player) >= 3
        ) placeItem(player, Items.MAGIC_WHISTLE, whistleTable, limit = 2)
        if (player.tile.height == bellPickup.height && player.tile.isWithinRadius(bellPickup, 8) &&
            (current == Progress.BELL || current == Progress.KING)
        ) placeItem(player, Items.GRAIL_BELL, bellPickup)
        if (player.tile.height == grailTable.height && player.tile.isWithinRadius(grailTable, 5) &&
            (current == Progress.GRAIL || current == Progress.LEGACY_FINISH)
        ) placeItem(player, Items.HOLY_GRAIL, grailTable)
    }

    private fun placeItem(player: Player, id: Int, tile: Tile, limit: Int = 1) {
        val onGround = player.world.chunks.get(tile.chunkCoords)?.getEntities<GroundItem>(EntityType.GROUND_ITEM)
            ?.count { it.item == id && it.tile.sameAs(tile) && it.isOwnedBy(player) } ?: 0
        repeat((limit - Possessions.count(player, id) - onGround).coerceIn(0, limit)) {
            player.world.spawn(GroundItem(id, 1, tile, player).also { it.publicCycles = Int.MAX_VALUE })
        }
    }

    suspend fun blowWhistle(task: QueueTask) {
        val player = task.player
        val current = progress(player)
        when {
            player.tile.regionId in fisherRealmRegions -> {
                whistleTo(task, BRIMHAVEN_TOWER) {
                    if (current in listOf(Progress.FISHERMAN, Progress.BELL, Progress.KING)) advance(player, Progress.TITAN)
                }
            }
            player.tile.height == 0 && player.tile.x in 2740..2743 && player.tile.z in 3234..3237 -> {
                if (canUseFairyRing(player)) {
                    whistleTo(task, RESTORED_REALM)
                } else if (stage(player) == 3 && current != Progress.NAPKIN) {
                    whistleTo(task, FAILED_REALM) {
                        if (current in listOf(Progress.WHISTLES, Progress.FISHERMAN, Progress.BELL, Progress.KING)) advance(player, Progress.TITAN)
                    }
                } else player.message("The whistle does not respond to you yet.")
            }
            else -> player.message("The whistle makes a faint sound.")
        }
    }

    /** The whistle's journey: asks first when it ends in a Dangerous area; [leaving] only happens when the player goes. */
    private suspend fun whistleTo(task: QueueTask, tile: Tile, leaving: () -> Unit = {}) {
        if (!gg.rsmod.plugins.content.mechanics.pvp.DangerWarning.confirmQuestTravel(task, tile)) return
        leaving()
        task.player.moveTo(tile)
    }

    fun canUseFairyRing(player: Player): Boolean = stage(player) >= 4

    fun modifyTitanHit(titan: Npc, hit: Hit) {
        val hp = titan.getCurrentLifepoints()
        val attacker = hit.source as? Player
        val weapon = attacker?.getEquipment(EquipmentType.WEAPON)?.id
        if (hp <= 0 || hit.hitmarks.sumOf { it.damage } < hp || weapon != null && weapon in excaliburs) return
        titan.setCurrentLifepoints(titan.combatDef.lifepoints)
        hit.hitmarks.forEach { it.damage = 0 }
        attacker?.message("The Titan recovers. You need Excalibur for the final blow.")
    }

    fun titanDefeated(player: Player) {
        val current = progress(player)
        if (current != Progress.TITAN && !(current == Progress.WHISTLES && player.attr[progressKey] == null)) return
        player.message("You have defeated the Black Knight Titan.")
        advance(player, Progress.FISHERMAN)
        if (player.tile.isWithinRadius(TITAN_BRIDGE, 3) && player.tile.x >= TITAN_BRIDGE.x) player.moveTo(Tile(2790, 4722)) // NOT-QUEST-TRAVEL: a step inside the Fisher Realm
    }

    suspend fun QueueTask.ringBell() {
        if (player.tile.height != 0 || !player.tile.isWithinRadius(bellPickup, 1) ||
            (progress(player) != Progress.BELL && progress(player) != Progress.KING)
        ) {
            player.message("The bell rings softly.")
            return
        }
        chatNpc("I heard the bell. Come inside.", npc = Npcs.GRAIL_MAIDEN)
        player.moveTo(Tile(2762, 4692)) // NOT-QUEST-TRAVEL: a step inside the Fisher Realm
        if (progress(player) == Progress.BELL) advance(player, Progress.KING)
    }

    private suspend fun QueueTask.speakToFisherKing() {
        chatNpc("Visitors rarely find their way here. What brings you?")
        while (true) {
            val known = player.attr[kingTopics] ?: 0
            val learned = when (options("I am looking for the Holy Grail.", "You look unwell.", "I'll come back.")) {
                1 -> {
                    chatNpc("The Grail stays in the castle while my people need it.")
                    known or 1
                }
                2 -> {
                    chatNpc("I am dying. My son Percival must come home and take the throne.")
                    known or 2
                }
                else -> return
            }
            player.attr[kingTopics] = learned
            if (learned == 3) {
                chatNpc("Ask King Arthur where Percival went. He may have heard something.")
                advance(player, Progress.ARTHUR)
                return
            }
        }
    }

    private suspend fun QueueTask.giveFeather() {
        if (Possessions.count(player, Items.MAGIC_GOLD_FEATHER) == 0) FoundationRewards.grant(player, Items.MAGIC_GOLD_FEATHER, 1)
        chatNpc("Percival disappeared on a journey.", "Blow on this feather. It will point towards him.")
        if (progress(player) == Progress.ARTHUR) advance(player, Progress.PERCIVAL)
    }

    fun blowFeather(player: Player) {
        if (progress(player) != Progress.PERCIVAL || player.tile.height != 0) {
            player.message("The feather does not move.")
            return
        }
        val northSouth = when {
            player.tile.z < percivalSack.z -> "north"
            player.tile.z > percivalSack.z -> "south"
            else -> ""
        }
        val eastWest = when {
            player.tile.x < percivalSack.x -> "east"
            player.tile.x > percivalSack.x -> "west"
            else -> ""
        }
        val direction = northSouth + eastWest
        player.message(if (direction.isEmpty()) "The feather points down at the sacks." else "The feather points $direction.")
    }

    fun openSack(player: Player, tile: Tile, open: Boolean) {
        if (!tile.sameAs(percivalSack) || progress(player) != Progress.PERCIVAL) {
            player.message("It is an ordinary sack.")
            return
        }
        if (open) {
            player.message("Sir Percival climbs out of the sack.")
            showVisitor(player, percival, Npcs.SIR_PERCIVAL, PERCIVAL)
        } else player.message("The sack moves. Someone is inside.")
    }

    private suspend fun QueueTask.recruitPercival() {
        chatNpc("Are you here to get me out of this place?")
        if (options("Come with me. Your father needs you.", "I'll be back.") != 1) return
        if (!player.inventory.remove(Items.MAGIC_WHISTLE).hasSucceeded()) {
            chatNpc("Bring me a magic whistle so I can travel home.")
            return
        }
        chatNpc("Thank you. I'll meet you at the castle.")
        dismissPercival(player)
        advance(player, Progress.GRAIL, 4)
    }
}
