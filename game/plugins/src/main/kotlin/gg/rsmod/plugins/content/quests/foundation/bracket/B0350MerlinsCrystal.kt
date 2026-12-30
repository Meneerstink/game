package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.message.impl.LocAddChangeMessage
import gg.rsmod.game.message.impl.LocDelMessage
import gg.rsmod.game.message.impl.UpdateZonePartialFollowsMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.FoundationRewards
import gg.rsmod.plugins.content.quests.foundation.QuestFight
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.ShortQuest

private val CAMELOT = Tile(2761, 3512)
private val GAWAIN = Tile(2760, 3501)
private val LANCELOT = Tile(2758, 3516, 1)
private val MORDRED = Tile(2769, 3402, 2)
private val CANDLEMAKER = Tile(2799, 3438)
private val LADY = Tile(2924, 3405)
private val BEGGAR = Tile(3016, 3247)
private val ALTAR = Tile(3259, 3381)
private val CRYSTAL = Tile(2767, 3493, 2)

/** Adapts the Darkan crate, Morgan, beggar and Thrantax sequence to the existing four saved steps. */
object MerlinsCrystal : ShortQuest(
    name = "Merlin's Crystal",
    startPoint = "Speak to King Arthur in Camelot Castle.",
    rewards = "6 Quest Points, 1,000 Firemaking XP, Excalibur.",
    pointReward = 6,
    questId = Varps.MERLINS_CRYSTAL_PROGRESS,
    slot = 72,
    completedValue = 5,
    usesVarbits = false,
    startNpc = Npcs.KING_ARTHUR,
    startNpcName = "King Arthur",
    startPlace = "Camelot Castle",
    startLocation = CAMELOT,
) {
    private enum class Progress { LANCELOT, CRATE, KEEP, CANDLE, LADY, BEGGAR, RITUAL, WORDS, CRYSTAL, FREED, LEGACY_FINISH }

    private val progressKey = AttributeKey<String>(persistenceKey = "merlins_crystal_progress")
    private val repelledHive = AttributeKey<Tile>()
    private val beggar = AttributeKey<Npc>()
    private val spirit = AttributeKey<Npc>()
    private val candleRequested = AttributeKey<Boolean>(persistenceKey = "merlins_crystal_candle_requested")
    val crate = Tile(2801, 3441)
    val keepCrate = Tile(2779, 3401, 1)
    val star = Tile(2780, 3515)
    val jewelleryShop = Tile(3016, 3246)
    val crystal = CRYSTAL

    override val ownSteps = true
    override val reward = QuestReward(
        icon = Items.EXCALIBUR,
        xp = listOf(Skills.FIREMAKING to 1000.0),
        lines = listOf("1,000 Firemaking XP", "Excalibur (from the Lady of the Lake)"),
    )

    override val steps = listOf(
        QuestStep(
            npc = Npcs.SIR_GAWAIN,
            journal = listOf("Ask Sir Gawain how Merlin was trapped."),
            done = listOf("Sir Gawain explained what happened to Merlin."),
            place = "Camelot Castle",
            location = GAWAIN,
            talk = {
                chatNpc("Morgan Le Faye trapped him by magic.", "Ask Lancelot how you can get into her keep.")
                player.attr[progressKey] = Progress.LANCELOT.name
                true
            },
        ),
        QuestStep(
            npc = -1,
            journal = listOf("Ask Lancelot how to enter Keep Le Faye.", "Sir Mordred (level 39) guards the top floor."),
            done = listOf("Morgan revealed how to free Merlin."),
            place = "Camelot Castle",
            location = LANCELOT,
            fight = QuestFight(Npcs.SIR_MORDRED, "Sir Mordred", 39, MORDRED, "", challenge = true),
        ),
        QuestStep(
            npc = -1,
            journal = listOf("Get a black candle and seek Excalibur."),
            done = listOf("I earned Excalibur from the Lady of the Lake."),
            place = "Catherby",
            location = CANDLEMAKER,
        ),
        QuestStep(
            npc = Npcs.KING_ARTHUR,
            journal = listOf("Tell King Arthur that Merlin is free."),
            done = listOf("I freed Merlin and told King Arthur."),
            place = "Camelot Castle",
            location = CAMELOT,
            talk = {
                when (progress(player)) {
                    Progress.FREED -> {
                        chatNpc("Merlin is back! You have my thanks.")
                        true
                    }
                    Progress.LEGACY_FINISH -> {
                        if (player.inventory.contains(Items.EXCALIBUR) || player.equipment.contains(Items.EXCALIBUR)) {
                            chatNpc("You brought Excalibur as promised. Camelot thanks you.")
                            true
                        } else {
                            chatNpc("Bring Excalibur with you.")
                            false
                        }
                    }
                    else -> {
                        chatNpc("Merlin is still trapped. Free him from the crystal first.")
                        false
                    }
                }
            },
        ),
    )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("Merlin is trapped in a crystal. If you mean to join", "my knights, speak to Sir Gawain and help him.")
        return options("I'll help free Merlin.", "Not right now.", title = "Start Merlin's Crystal?") == 1
    }

    private fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 2..4) return null
        player.attr[progressKey]?.let { return Progress.valueOf(it) }
        return when (stage) {
            2 -> Progress.KEEP
            3 -> Progress.CANDLE
            4 -> Progress.LEGACY_FINISH
            else -> null
        }
    }

    private fun advance(player: Player, next: Progress, step: Int = stage(player)) {
        player.attr[progressKey] = next.name
        if (stage(player) != step) setStage(player, step)
        player.message("Your quest journal has been updated: Merlin's Crystal.")
        QuestHelper.start(player)
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        player.attr.remove(repelledHive)
        player.attr.remove(readInscription)
        player.attr.remove(candleRequested)
        dismissBeggar(player)
        dismissSpirit(player)
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val progress = progress(player, stage)
        return when {
            npc == Npcs.SIR_LANCELOT && progress == Progress.LANCELOT -> ({ talkToLancelot() })
            npc == Npcs.SIR_GAWAIN && stage == 2 && player.attr[progressKey] == null -> ({
                chatNpc("Mordred is on the top floor of the keep.")
                with(this@MerlinsCrystal) { offerTravel("Keep Le Faye", MORDRED) }
            })
            npc == Npcs.CANDLEMAKER && (progress == Progress.CANDLE || progress in listOf(Progress.LADY, Progress.BEGGAR, Progress.RITUAL)) ->
                ({ talkToCandleMaker() })
            npc == Npcs.THE_LADY_OF_THE_LAKE && progress == Progress.LADY -> ({ speakToLady() })
            npc == Npcs.THE_LADY_OF_THE_LAKE && stage == 4 -> ({ reclaimSword() })
            npc == Npcs.BEGGAR && progress == Progress.BEGGAR -> ({ feedBeggar() })
            else -> null
        }
    }

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (progress(player, stage)) {
            Progress.LANCELOT -> clue(Npcs.SIR_LANCELOT, "Ask Lancelot how to enter the keep.", "Camelot Castle", LANCELOT)
            Progress.CRATE -> clue(-1, "Hide in the crate behind the candle shop.", "Catherby", crate)
            Progress.KEEP -> clue(Npcs.SIR_MORDRED, "Defeat Mordred and speak to Morgan.", "Keep Le Faye", MORDRED)
            Progress.CANDLE -> clue(Npcs.CANDLEMAKER, "Ask the candle maker about black candles.", "Catherby", CANDLEMAKER)
            Progress.LADY -> clue(Npcs.THE_LADY_OF_THE_LAKE, "Ask the Lady of the Lake for Excalibur.", "the lake in Taverley", LADY)
            Progress.BEGGAR -> clue(Npcs.BEGGAR, "Bring bread to the Port Sarim jeweller.", "Port Sarim", jewelleryShop)
            Progress.RITUAL -> if (player.attr[readInscription] == true) {
                clue(-1, "Light the candle and drop bat bones on the star.", "Camelot ritual site", star)
            } else clue(-1, "Check the Varrock Chaos Altar inscription.", "the Zamorakian temple", ALTAR)
            Progress.WORDS -> clue(-1, "Recite the words at the Camelot ritual star.", "Camelot ritual site", star)
            Progress.CRYSTAL -> clue(-1, "Use Excalibur on Merlin's crystal.", "Camelot's south-east tower", CRYSTAL)
            Progress.FREED -> steps[3]
            Progress.LEGACY_FINISH -> clue(Npcs.KING_ARTHUR, "Bring Excalibur to King Arthur.", "Camelot Castle", CAMELOT)
            null -> super.helperStep(player, stage)
        }

    private val readInscription = AttributeKey<Boolean>(persistenceKey = "merlins_crystal_inscription")

    override fun getObjective(player: Player, stage: Int): QuestStage =
        if (stage in 1 until completedValue) {
            val base = steps.take(stage - 1).flatMap { it.done }
            QuestStage(base + helperStep(player, stage)?.journal.orEmpty())
        } else super.getObjective(player, stage)

    private fun clue(npc: Int, text: String, place: String, tile: Tile) = QuestStep(npc, listOf(text), emptyList(), place, tile)

    private suspend fun QueueTask.talkToLancelot() {
        chatNpc("A ship takes supplies from Catherby to the keep.", "Try the crate behind the candle maker's shop.")
        advance(player, Progress.CRATE)
    }

    /** Also while Mordred still has to be beaten: a player who died or left the keep has no other way back in. */
    fun canRideCrate(player: Player): Boolean = progress(player).let { it == Progress.CRATE || it == Progress.KEEP }

    suspend fun QueueTask.hideInCrate(tile: Tile) {
        val current = progress(player)
        if (tile.sameAs(crate) && canRideCrate(player)) {
            if (options("Hide in the crate.", "Stay outside.") != 1) return
            if (!gg.rsmod.plugins.content.mechanics.pvp.DangerWarning.confirmQuestTravel(this, keepCrate)) return
            player.message("You crouch among the supplies. Footsteps approach.")
            wait(3)
            player.moveTo(keepCrate.transform(0, -1))
            if (current == Progress.CRATE) advance(player, Progress.KEEP)
            player.message("The crate has arrived at Keep Le Faye.")
            messageBox("You climb out and hear guards on the stairs.")
        } else if (tile.sameAs(keepCrate)) {
            player.message("The crate is empty.")
        } else {
            player.message("You have no reason to hide in this crate.")
        }
    }

    fun mordredDefeated(player: Player, tile: Tile) {
        if (progress(player) != Progress.KEEP || tile.height != MORDRED.height || !tile.isWithinRadius(MORDRED, 12)) return
        appear(player, Npcs.MORGAN_LE_FAYE, tile)
        player.queue {
            if (progress(player) != Progress.KEEP) return@queue
            chatNpc("Spare my son and I will tell you how to free Merlin.", npc = Npcs.MORGAN_LE_FAYE)
            if (options("Tell me how to save Merlin.", "Walk away.") != 1) return@queue
            chatNpc("Light a black candle at Camelot's star and drop bat bones.", "Bind the summoned spirit with the altar's words.", "Then break the crystal with Excalibur.", npc = Npcs.MORGAN_LE_FAYE)
            advance(player, Progress.CANDLE, 3)
        }
    }

    private suspend fun QueueTask.talkToCandleMaker() {
        val current = progress(player)
        if (player.inventory.contains(Items.BLACK_CANDLE) || player.inventory.contains(Items.LIT_BLACK_CANDLE)) {
            chatNpc("You've already got a black candle.")
            if (current == Progress.CANDLE) advance(player, Progress.LADY)
        } else if (player.attr[candleRequested] != true || !player.inventory.remove(Items.BUCKET_OF_WAX).hasSucceeded()) {
            player.attr[candleRequested] = true
            chatNpc("For a black candle I'll need a bucket of wax.", "Use repellent on a hive before taking any wax.")
        } else {
            player.inventory.add(Items.BLACK_CANDLE)
            if (current == Progress.CANDLE) advance(player, Progress.LADY)
            chatNpc("Here is your black candle.")
        }
    }

    fun repelBees(player: Player, tile: Tile) {
        player.attr[repelledHive] = tile
        player.message("The bees retreat into the hive.")
    }

    fun takeWax(player: Player, tile: Tile) {
        if (!player.inventory.contains(Items.BUCKET)) {
            player.message("You need an empty bucket for the wax.")
        } else if (player.attr[repelledHive]?.sameAs(tile) != true) {
            sting(player)
        } else if (player.inventory.remove(Items.BUCKET).hasSucceeded()) {
            player.inventory.add(Items.BUCKET_OF_WAX)
            player.attr.remove(repelledHive)
            player.message("You scoop wax into the bucket.")
        }
    }

    /**
     * "Take-honey" is the 2008 Summoning option (honey badger pouch): with insect repellent in the backpack, one honeycomb a time
     * (RuneScape Wiki, Honeycomb and Beehive; text of 2009scape's BeehivePlugin).
     */
    fun takeHoney(player: Player) {
        if (!player.inventory.contains(Items.INSECT_REPELLENT)) {
            sting(player)
        } else if (!player.inventory.add(Items.HONEYCOMB).hasSucceeded()) {
            player.message("You don't have enough space in your inventory.")
        } else {
            player.filterableMessage("You take a chunk of honeycomb from the hive.")
        }
    }

    /** OSRS Wiki, Transcript:Beehive (Take-from without protection): 2 damage. */
    private fun sting(player: Player) {
        player.message("Bees fly out of the hive and sting you!")
        player.hit(2)
        player.message("Maybe you can find something to drive them away briefly.")
    }

    private suspend fun QueueTask.speakToLady() {
        chatNpc("Excalibur is for someone who shows kindness.", "Visit the jeweller in Port Sarim. Bring a loaf of bread.")
        advance(player, Progress.BEGGAR)
    }

    fun showBeggar(player: Player) {
        if (progress(player) != Progress.BEGGAR || player.attr[beggar]?.isSpawned() == true) return
        val actor = Npc(player, Npcs.BEGGAR, BEGGAR, player.world).apply { respawnOverride = false }
        if (player.world.spawn(actor)) player.attr[beggar] = actor
    }

    fun dismissBeggar(player: Player) {
        val actor = player.attr[beggar]
        if (actor?.isSpawned() == true) player.world.remove(actor)
        player.attr.remove(beggar)
    }

    private suspend fun QueueTask.feedBeggar() {
        chatNpc("Please, could you spare something to eat?", npc = Npcs.BEGGAR)
        if (options("Offer a loaf of bread.", "Keep walking.") != 1) return
        if (!player.inventory.remove(Items.BREAD).hasSucceeded()) {
            chatNpc("If you find some bread, I'd be grateful.", npc = Npcs.BEGGAR)
            return
        }
        dismissBeggar(player)
        appear(player, Npcs.THE_LADY_OF_THE_LAKE, BEGGAR)
        if (!ownsSword(player)) FoundationRewards.grant(player, Items.EXCALIBUR, 1)
        advance(player, Progress.RITUAL, 4)
        chatNpc("You offered food to a stranger. Excalibur is yours.", npc = Npcs.THE_LADY_OF_THE_LAKE)
    }

    private suspend fun QueueTask.reclaimSword() {
        if (ownsSword(player)) {
            chatNpc("You still have Excalibur. Bring it to the crystal.")
            return
        }
        FoundationRewards.grant(player, Items.EXCALIBUR, 1)
        chatNpc("Take Excalibur back. You still have work to do.")
    }

    private fun ownsSword(player: Player) = Possessions.owns(player, setOf(Items.EXCALIBUR))

    fun checkAltar(player: Player) {
        player.attr[readInscription] = true
        player.message("The inscription reads: Snarthon Candtrick Termanto.")
    }

    /** A drop on the star offers the bones to the spirit. Normal drops elsewhere use the standard handler. */
    fun dropBonesNormally(player: Player): Boolean {
        if (!player.tile.sameAs(star)) return true
        if (progress(player) == Progress.WORDS) {
            player.queue { reciteWords() }
            return false
        }
        if (progress(player) != Progress.RITUAL || !player.inventory.contains(Items.LIT_BLACK_CANDLE)) return true
        if (!player.inventory.remove(Items.BAT_BONES).hasSucceeded()) return false
        advance(player, Progress.WORDS)
        showSpirit(player)
        player.queue { reciteWords() }
        return false
    }

    fun showSpirit(player: Player) {
        if (progress(player) != Progress.WORDS || player.attr[spirit]?.isSpawned() == true) return
        val actor = Npc(player, Npcs.THRANTAX_THE_MIGHTY, star.transform(0, 1), player.world).apply { respawnOverride = false }
        if (player.world.spawn(actor)) player.attr[spirit] = actor
    }

    fun dismissSpirit(player: Player) {
        val actor = player.attr[spirit]
        if (actor?.isSpawned() == true) player.world.remove(actor)
        player.attr.remove(spirit)
    }

    suspend fun QueueTask.reciteWords() {
        if (progress(player) != Progress.WORDS || !player.tile.isWithinRadius(star, 2)) return
        chatNpc("Who calls me here?", npc = Npcs.THRANTAX_THE_MIGHTY)
        while (player.tile.isWithinRadius(star, 2)) {
            when (options("Candtrick Termanto Snarthon", "Snarthon Candtrick Termanto", "Termanto Snarthon Candtrick", "Leave")) {
                2 -> {
                    chatPlayer("Release the spell that holds Merlin.")
                    chatNpc("The binding is lifted. You may break his crystal.", npc = Npcs.THRANTAX_THE_MIGHTY)
                    dismissSpirit(player)
                    advance(player, Progress.CRYSTAL)
                    return
                }
                1, 3 -> chatNpc("Say the words in the right order.", npc = Npcs.THRANTAX_THE_MIGHTY)
                else -> return
            }
        }
    }

    fun smashCrystal(player: Player, tile: Tile): Boolean {
        if (!tile.sameAs(CRYSTAL)) return false
        if (progress(player) != Progress.CRYSTAL || !player.inventory.contains(Items.EXCALIBUR) && !player.equipment.contains(Items.EXCALIBUR)) {
            player.message("You need Excalibur and the spirit's help to break the crystal.")
            return false
        }
        advance(player, Progress.FREED)
        showShards(player)
        player.message("Excalibur shatters the crystal. Merlin steps free.")
        appear(player, Npcs.MERLIN, tile.transform(0, 2))
        return true
    }

    fun showShards(player: Player) {
        if (player.tile.height != CRYSTAL.height || !player.tile.isWithinRadius(CRYSTAL, 8)) return
        if (progress(player) != Progress.FREED && !isFinished(player)) return
        val local = player.lastKnownRegionBase?.toLocal(CRYSTAL) ?: return
        val zone = UpdateZonePartialFollowsMessage(local.x shr 3, local.z shr 3, CRYSTAL.height)
        val hash = (CRYSTAL.chunkOffsetX shl 4) or CRYSTAL.chunkOffsetZ
        val settings = 10 shl 2
        player.write(zone, LocDelMessage(settings, hash))
        player.write(zone, LocAddChangeMessage(Objs.SHARDS, settings, hash))
    }

    private fun appear(player: Player, id: Int, tile: Tile) {
        val actor = Npc(player, id, tile, player.world).apply { respawnOverride = false }
        if (player.world.spawn(actor)) {
            player.world.queue {
                wait(30)
                if (actor.isSpawned()) player.world.remove(actor)
            }
        }
    }
}
