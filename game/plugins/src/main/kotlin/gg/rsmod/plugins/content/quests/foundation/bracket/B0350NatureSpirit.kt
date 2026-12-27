package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Gfx
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Sfx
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

private val DREZEL_BASEMENT = Tile(3440, 9895)
private val LOGS = Tile(3423, 3336)
private val GROTTO_INSIDE = Tile(3442, 9734)
private val SPIRIT_POST = Tile(3442, 9738)
private val ORANGE_STONE = Tile(3440, 3335)

/** Ports the Darkan and 2009scape grotto scenes onto the existing four saved quest steps. */
object NatureSpirit : ShortQuest(
    name = "Nature Spirit",
    startPoint = "Speak to Drezel in the basement of Paterdomus Temple.",
    rewards = "2 Quest Points, 3,000 Crafting XP, 2,000 Defence XP, 2,000 Hitpoints XP, access to the Nature Grotto altar.",
    pointReward = 2,
    questId = Varps.NATURE_SPIRIT_PROGRESS,
    slot = 80,
    completedValue = 5,
    usesVarbits = false,
    startNpc = Npcs.DREZEL_7707,
    startNpcName = "Drezel",
    startPlace = "Paterdomus Temple's basement",
    startLocation = DREZEL_BASEMENT,
) {
    private enum class Progress { FIND, MIRROR, JOURNAL, BLESS, BLOOM, STONES, SICKLE, GHASTS, RETURN, LEGACY_FINISH }

    private val progressKey = AttributeKey<String>(persistenceKey = "nature_spirit_progress")
    private val gateOpened = AttributeKey<Boolean>(persistenceKey = "nature_spirit_gate")
    private val entranceTried = AttributeKey<Boolean>(persistenceKey = "nature_spirit_entrance")
    private val bowlLifted = AttributeKey<Boolean>(persistenceKey = "nature_spirit_bowl")
    private val stones = AttributeKey<Int>(persistenceKey = "nature_spirit_stones")
    private val ghastKills = AttributeKey<Int>(persistenceKey = "nature_spirit_ghasts")
    private val ghastOwner = AttributeKey<Player>()
    private val visitor = AttributeKey<Npc>()
    private val pouchItems = setOf(Items.DRUID_POUCH, Items.DRUID_POUCH_2958)
    val entrance = Tile(3440, 3337)
    val altar = Tile(3441, 9740)
    val bench = Tile(3437, 3337)
    private val brownStone = Tile(3439, 3336)
    private val greyStone = Tile(3441, 3336)
    private val gates = setOf(Tile(3443, 3458), Tile(3444, 3458))

    override val ownSteps = true
    override val needs = QuestRequirements(quests = listOf("Priest in Peril", "The Restless Ghost"))
    override val recommendation = Recommendation.combat(20)
    override val reward = QuestReward(
        icon = Items.SILVER_SICKLE_B,
        xp = listOf(Skills.CRAFTING to 3_000.0, Skills.DEFENCE to 2_000.0, Skills.CONSTITUTION to 2_000.0),
        lines = listOf("3,000 Crafting XP", "2,000 Defence XP", "2,000 Hitpoints XP", "Access to the Nature Grotto altar"),
    )
    override val steps = listOf(
        QuestStep(-1, listOf("Wear an amulet of ghostspeak and find Filliman."), listOf("I returned Filliman's journal."), "Mort Myre", entrance),
        QuestStep(
            npc = Npcs.DREZEL_7707,
            journal = listOf("Ask Drezel for his blessing."),
            done = listOf("Drezel blessed me."),
            place = "Paterdomus",
            location = DREZEL_BASEMENT,
            talk = {
                if (!Possessions.owns(player, setOf(Items.WOLFBANE))) {
                    if (player.inventory.isFull) {
                        chatNpc("Make room for a Wolfbane dagger and come back.")
                        return@QuestStep false
                    }
                    FoundationRewards.grant(player, Items.WOLFBANE, 1)
                    chatNpc("Here is a replacement Wolfbane. Speak to me once more for the blessing.")
                    return@QuestStep false
                }
                chatNpc("Kneel. May Saradomin guide you safely through the swamp.")
                giveOnce(player, Items.DRUIDIC_SPELL)
                player.attr[progressKey] = Progress.BLOOM.name
                true
            },
        ),
        QuestStep(
            npc = -1,
            journal = listOf("Solve the ritual and hunt three ghasts (level 30)."),
            done = listOf("I killed three ghasts in Mort Myre."),
            place = "Mort Myre",
            location = LOGS,
            fight = QuestFight(Npcs.GHAST_1053, "Ghast", 30, LOGS, "", challenge = true),
        ),
        QuestStep(
            npc = Npcs.NATURE_SPIRIT,
            journal = listOf("Return to the Nature Spirit inside the grotto."),
            done = listOf("The Nature Spirit restored his grotto."),
            place = "Nature Grotto",
            location = SPIRIT_POST,
            talk = {
                chatNpc("You have driven back the ghasts. The grotto can live again.", npc = Npcs.NATURE_SPIRIT)
                player.moveTo(GROTTO_INSIDE.transform(0, 0, 1)) // NOT-QUEST-TRAVEL: in and out of the grotto on the spot
                dismissVisitor(player)
                showVisitor(player, Npcs.NATURE_SPIRIT, SPIRIT_POST.transform(0, 0, 1))
                true
            },
        ),
    )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("Filliman went into Mort Myre and never came back.", "Find him, and bring an amulet of ghostspeak.")
        if (options("I'll look for Filliman.", "Not right now.", title = "Start Nature Spirit?") != 1) return false
        FoundationRewards.grant(player, Items.MEAT_PIE, 3)
        FoundationRewards.grant(player, Items.APPLE_PIE, 3)
        player.attr[progressKey] = Progress.FIND.name
        chatNpc("Take these pies for the journey through the swamp.")
        return true
    }

    private fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1..4) return null
        player.attr[progressKey]?.let { return Progress.valueOf(it) }
        return when (stage) {
            1 -> Progress.FIND
            2 -> Progress.BLESS
            3 -> Progress.BLOOM
            else -> Progress.LEGACY_FINISH
        }
    }

    private fun advance(player: Player, next: Progress, step: Int = stage(player)) {
        player.attr[progressKey] = next.name
        if (stage(player) != step) setStage(player, step)
        player.message("Your quest journal has been updated: Nature Spirit.")
        QuestHelper.start(player)
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        player.attr.remove(gateOpened)
        player.attr.remove(entranceTried)
        player.attr.remove(bowlLifted)
        player.attr.remove(stones)
        player.attr.remove(ghastKills)
        dismissVisitor(player)
    }

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (progress(player, stage)) {
            Progress.FIND -> if (player.attr[progressKey] == null || player.attr[gateOpened] == true) {
                clue(Npcs.FILLIMAN_TARLOCK, "Try to enter the grotto with ghostspeak.", "Nature Grotto", entrance)
            } else clue(-1, "Enter Mort Myre through the north gate.", "Mort Myre gate", Tile(3444, 3458))
            Progress.MIRROR -> clue(Npcs.FILLIMAN_TARLOCK, "Lift the bowl and show Filliman the mirror.", "the grotto bench", bench)
            Progress.JOURNAL -> clue(-1, "Search the grotto tree for Filliman's journal.", "Nature Grotto", entrance)
            Progress.BLESS -> steps[1]
            Progress.BLOOM -> if (player.inventory.contains(Items.A_USED_SPELL)) {
                clue(-1, "Pick the mushroom and return to Filliman.", "Mort Myre", LOGS)
            } else clue(-1, "Cast the druidic spell beside a rotting log.", "Mort Myre", LOGS)
            Progress.STONES -> clue(Npcs.FILLIMAN_TARLOCK, "Use fungus west, card east, then stand south.", "the three grotto stones", ORANGE_STONE)
            Progress.SICKLE -> clue(Npcs.NATURE_SPIRIT, "Take a silver sickle into the grotto.", "Nature Grotto", SPIRIT_POST)
            Progress.GHASTS -> clue(-1, "Fill the pouch and reveal and kill three ghasts.", "Mort Myre", LOGS)
            Progress.RETURN -> steps[3]
            Progress.LEGACY_FINISH -> clue(Npcs.FILLIMAN_TARLOCK, "Speak to Filliman at the grotto.", "Nature Grotto", entrance)
            null -> super.helperStep(player, stage)
        }

    override fun getObjective(player: Player, stage: Int): QuestStage =
        if (stage in 1 until completedValue) {
            QuestStage(steps.take(stage - 1).flatMap { it.done } + helperStep(player, stage)?.journal.orEmpty())
        } else super.getObjective(player, stage)

    private fun clue(npc: Int, line: String, place: String, tile: Tile) = QuestStep(npc, listOf(line), emptyList(), place, tile)

    fun mayEnterSwamp(player: Player, tile: Tile) = tile !in gates || stage(player) > 0

    fun crossedGate(player: Player, tile: Tile) {
        if (tile in gates && player.tile.z < tile.z && player.attr[gateOpened] != true) {
            player.attr[gateOpened] = true
            QuestHelper.start(player)
        }
    }

    fun enterGrotto(player: Player) {
        when (progress(player)) {
            Progress.FIND -> {
                if (player.attr[progressKey] != null && player.attr[gateOpened] != true) {
                    player.message("Enter the swamp through its north gate first.")
                    return
                }
                callFilliman(player)
            }
            Progress.MIRROR, Progress.JOURNAL, Progress.BLOOM, Progress.STONES, Progress.LEGACY_FINISH -> callFilliman(player)
            Progress.SICKLE, Progress.GHASTS, Progress.RETURN -> player.moveTo(GROTTO_INSIDE) // NOT-QUEST-TRAVEL: in and out of the grotto on the spot
            else -> if (isFinished(player)) {
                player.moveTo(GROTTO_INSIDE.transform(0, 0, 1))
                showVisitor(player, Npcs.NATURE_SPIRIT, SPIRIT_POST.transform(0, 0, 1))
            } else player.message("You cannot enter the grotto yet.")
        }
    }

    private fun callFilliman(player: Player) {
        player.attr[entranceTried] = true
        if (progress(player) == Progress.MIRROR && player.attr[bowlLifted] == true) revealMirror(player)
        player.message("Filliman is waiting beside the grotto.")
    }

    private fun showVisitor(player: Player, id: Int, tile: Tile) {
        if (player.attr[visitor]?.isSpawned() == true) return
        val actor = Npc(player, id, tile, player.world).apply { respawnOverride = false }
        if (player.world.spawn(actor)) player.attr[visitor] = actor
    }

    fun dismissVisitor(player: Player) {
        val actor = player.attr[visitor]
        if (actor?.isSpawned() == true) player.world.remove(actor)
        player.attr.remove(visitor)
    }

    fun cleanUpVisitor(player: Player) {
        val actor = player.attr[visitor] ?: return
        if (actor.tile.regionId != player.tile.regionId) dismissVisitor(player)
    }

    fun exitGrotto(player: Player) {
        dismissVisitor(player)
        player.moveTo(entrance.transform(0, -1)) // NOT-QUEST-TRAVEL: in and out of the grotto on the spot
    }

    fun restoreVisitor(player: Player) {
        if (isFinished(player) && player.tile.height == 1 && player.tile.isWithinRadius(SPIRIT_POST.transform(0, 0, 1), 8)) {
            showVisitor(player, Npcs.NATURE_SPIRIT, SPIRIT_POST.transform(0, 0, 1))
        }
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val current = progress(player, stage)
        return when {
            npc == Npcs.FILLIMAN_TARLOCK && current != null -> ({ talkToFilliman(current) })
            npc == Npcs.NATURE_SPIRIT && current == Progress.SICKLE -> ({ blessSickle() })
            npc == Npcs.NATURE_SPIRIT && current == Progress.GHASTS -> ({ prepareForGhasts() })
            npc == Npcs.DREZEL_7707 && current == Progress.BLOOM -> ({
                if (this.player.inventory.contains(Items.A_USED_SPELL)) chatNpc("Take your spell card and a fungus to Filliman.")
                else {
                    giveOnce(this.player, Items.DRUIDIC_SPELL)
                    chatNpc("You still have my blessing. Cast the spell next to a rotting log.")
                }
            })
            else -> null
        }
    }

    private fun hasAmulet(player: Player) = player.equipment.contains(Items.GHOSTSPEAK_AMULET)

    private suspend fun QueueTask.talkToFilliman(current: Progress) {
        if (!hasAmulet(player)) {
            chatNpc("Wooo... woo...", "Wear an amulet of ghostspeak to understand him.")
            return
        }
        when (current) {
            Progress.FIND -> {
                if (player.attr[progressKey] != null && player.attr[entranceTried] != true) {
                    chatNpc("Try the grotto entrance and I will show you where I used to live.")
                    return
                }
                chatNpc("Did you bring something to eat?", "I cannot remember the last time I left this place.")
                chatPlayer("Filliman, how long have you been a ghost?")
                chatNpc("A ghost? Find me a mirror and I'll see for myself.")
                advance(player, Progress.MIRROR)
                if (player.inventory.contains(Items.WASHING_BOWL)) {
                    player.attr[bowlLifted] = true
                    revealMirror(player)
                }
            }
            Progress.MIRROR -> {
                chatNpc("Look under the bowl on the bench.")
                if (player.attr[bowlLifted] == true) revealMirror(player)
            }
            Progress.JOURNAL -> chatNpc("I used to keep a journal in the grotto tree. Could you find it?")
            Progress.BLOOM -> {
                if (player.inventory.contains(Items.A_USED_SPELL) && player.inventory.contains(Items.MORT_MYRE_FUNGUS)) {
                    chatNpc("Put the fungus on the western stone, the used card on the eastern one.", "Stand on the southern stone and tell me when you're ready.")
                    advance(player, Progress.STONES)
                } else {
                    if (!player.inventory.contains(Items.MORT_MYRE_FUNGUS) || !player.inventory.contains(Items.A_USED_SPELL)) {
                        giveOnce(player, Items.DRUIDIC_SPELL)
                    }
                    chatNpc("Cast my spell beside a rotting log and bring back a fungus.")
                }
            }
            Progress.STONES -> solveStones()
            Progress.LEGACY_FINISH -> {
                giveTools(player)
                chatNpc("You already drove off the ghasts. Come inside and see the restored grotto.")
                advance(player, Progress.RETURN)
                player.moveTo(GROTTO_INSIDE) // NOT-QUEST-TRAVEL: in and out of the grotto on the spot
            }
            else -> chatNpc("We'll speak again inside the grotto.")
        }
    }

    fun revealMirrorAfterBowl(player: Player) {
        if (progress(player) != Progress.MIRROR || !player.inventory.contains(Items.WASHING_BOWL)) return
        if (player.attr[bowlLifted] != true) player.message("A mirror was lying underneath the bowl.")
        player.attr[bowlLifted] = true
        revealMirror(player)
    }

    private fun revealMirror(player: Player) {
        if (Possessions.count(player, Items.MIRROR) > 0) return
        val mirrorExists = player.world.chunks.get(bench.chunkCoords)?.getEntities<GroundItem>(EntityType.GROUND_ITEM)
            ?.any { it.item == Items.MIRROR && it.tile.sameAs(bench) && it.isOwnedBy(player) } == true
        if (!mirrorExists) player.world.spawn(GroundItem(Items.MIRROR, 1, bench, player).also { it.publicCycles = Int.MAX_VALUE })
    }

    fun searchTree(player: Player) {
        if (progress(player) != Progress.JOURNAL) {
            player.message("The tree's roots curl around the entrance.")
            return
        }
        giveOnce(player, Items.JOURNAL)
        player.message("Filliman's journal was hidden in a knot in the tree.")
    }

    suspend fun QueueTask.showQuestItem(item: Int) {
        if (!player.inventory.contains(item)) return
        val current = progress(player)
        if (!hasAmulet(player)) {
            chatNpc("Wooo... woo...", npc = Npcs.FILLIMAN_TARLOCK)
            return
        }
        if (item == Items.MIRROR && current == Progress.MIRROR) {
            chatNpc("I cannot see a reflection. You're right, I'm a ghost.", "My journal might tell me how to become a nature spirit.")
            advance(player, Progress.JOURNAL)
        } else if (item == Items.JOURNAL && current == Progress.JOURNAL) {
            chatNpc("My journal describes the ritual and a spell to grow things.", "Have Drezel bless you so you can cast it.")
            giveOnce(player, Items.DRUIDIC_SPELL)
            advance(player, Progress.BLESS, 2)
        } else player.message("Filliman has no use for that just now.")
    }

    fun castSpell(player: Player) {
        val current = progress(player)
        if (current != Progress.BLOOM && current != Progress.STONES) {
            player.message("You need Drezel's blessing to cast the spell.")
            return
        }
        if (player.tile.height != 0 || !player.tile.isWithinRadius(LOGS, 85)) return
        val nearbyTiles = (-1..1).flatMap { dx -> (-1..1).map { dz -> player.tile.transform(dx, dz) } }
        val log = nearbyTiles.asSequence().filterNot { it.sameAs(player.tile) }.flatMap { tile ->
            player.world.chunks.getOrCreate(tile)
                .getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT).asSequence()
        }.firstOrNull { it.id == Objs.ROTTING_LOG }
        if (log == null) {
            player.message("Stand next to an empty rotting log.")
            return
        }
        if (player.skills.getCurrentLevel(Skills.PRAYER) < 1) {
            player.message("Recharge your Prayer points before casting the spell.")
            return
        }
        if (!player.inventory.remove(Items.DRUIDIC_SPELL).hasSucceeded()) return
        if (!player.inventory.contains(Items.A_USED_SPELL)) player.inventory.add(Items.A_USED_SPELL)
        player.animate(Anims.HUMANOID_1100)
        player.graphic(Gfx.GFX_264)
        player.playSound(Sfx.CAST_BLOOM)
        player.skills.setCurrentLevel(Skills.PRAYER, player.skills.getCurrentLevel(Skills.PRAYER) - 1)
        player.world.spawnTemporaryObject(DynamicObject(Objs.FUNGI_ON_LOG, log.type, log.rot, log.tile), 50, DynamicObject(log))
        player.world.spawn(TileGraphic(log.tile, Gfx.GFX_263, 0))
        QuestHelper.start(player)
    }

    fun placeOnStone(player: Player, tile: Tile, item: Int) {
        if (progress(player) != Progress.STONES) return
        val bit = when {
            tile.sameAs(brownStone) && item == Items.MORT_MYRE_FUNGUS -> 1
            tile.sameAs(greyStone) && item == Items.A_USED_SPELL -> 2
            else -> {
                player.message("That does not fit the marking on this stone.")
                return
            }
        }
        val placed = player.attr[stones] ?: 0
        if (placed and bit != 0 || !player.inventory.remove(item).hasSucceeded()) return
        player.attr[stones] = placed or bit
        player.animate(Anims.REACH_DOWN)
        player.message("You set the offering on the stone.")
    }

    private suspend fun QueueTask.solveStones() {
        if (player.attr[stones] != 3 || !player.tile.sameAs(ORANGE_STONE)) {
            chatNpc("Place the fungus to the west and the card to the east.", "Then stand on the orange stone yourself.")
            val placed = player.attr[stones] ?: 0
            val missingFungus = placed and 1 == 0 && !player.inventory.contains(Items.MORT_MYRE_FUNGUS)
            val missingCard = placed and 2 == 0 && !player.inventory.contains(Items.A_USED_SPELL)
            if (missingFungus || missingCard) {
                giveOnce(player, Items.DRUIDIC_SPELL)
            }
            return
        }
        if (options("I've solved the puzzle.", "I'm still working on it.") != 1) return
        player.graphic(Gfx.GFX_264)
        chatNpc("The offerings worked. Meet me inside the grotto.")
        dismissVisitor(player)
        advance(player, Progress.SICKLE)
    }

    suspend fun QueueTask.searchGrotto() {
        when (progress(player)) {
            Progress.SICKLE, Progress.GHASTS -> {
                showVisitor(player, Npcs.NATURE_SPIRIT, SPIRIT_POST)
                if (progress(player) == Progress.SICKLE) blessSickle() else prepareForGhasts()
            }
            Progress.RETURN -> {
                showVisitor(player, Npcs.NATURE_SPIRIT, SPIRIT_POST)
                gg.rsmod.plugins.content.quests.foundation.FoundationQuests.talk(this, Npcs.NATURE_SPIRIT)
            }
            else -> player.message("The grotto is quiet.")
        }
    }

    private suspend fun QueueTask.blessSickle() {
        if (Possessions.count(player, Items.SILVER_SICKLE_B) == 0 && !player.inventory.remove(Items.SILVER_SICKLE).hasSucceeded()) {
            chatNpc("Bring me a silver sickle so I can bless it.", npc = Npcs.NATURE_SPIRIT)
            return
        }
        giveTools(player)
        chatNpc("Use your blessed sickle to grow swamp plants.", "Fill your pouch with them and reveal three ghasts.", npc = Npcs.NATURE_SPIRIT)
        advance(player, Progress.GHASTS)
    }

    private suspend fun QueueTask.prepareForGhasts() {
        giveTools(player)
        chatNpc("Expose and defeat three ghasts in the swamp.", npc = Npcs.NATURE_SPIRIT)
    }

    private fun giveTools(player: Player) {
        giveOnce(player, Items.SILVER_SICKLE_B)
        if (!Possessions.owns(player, pouchItems)) FoundationRewards.grant(player, Items.DRUID_POUCH, 1)
    }

    private fun giveOnce(player: Player, item: Int) {
        if (Possessions.count(player, item) == 0) FoundationRewards.grant(player, item, 1)
    }

    fun markRevealed(ghast: Npc, player: Player) {
        if (progress(player) == Progress.GHASTS) ghast.attr[ghastOwner] = player
    }

    fun ghastKilled(player: Player, ghast: Npc) {
        if (progress(player) != Progress.GHASTS || ghast.attr[ghastOwner] !== player) return
        ghast.attr.remove(ghastOwner)
        val kills = (player.attr[ghastKills] ?: 0) + 1
        player.attr[ghastKills] = kills
        player.message("You have slain $kills of the 3 ghasts.")
        if (kills >= 3) advance(player, Progress.RETURN, 4)
    }
}
