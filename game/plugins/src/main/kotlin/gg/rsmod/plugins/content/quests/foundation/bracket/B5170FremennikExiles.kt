package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.announceQuestStart
import gg.rsmod.plugins.content.quests.foundation.OsrsQuestSlots
import gg.rsmod.plugins.content.quests.foundation.OsrsQuestVarps
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

// Outside the object: Part reads these while FremennikExiles itself may still be loading.
private val BRUNDT_POST = Tile(2658, 3667, 0)
private val FREYGERD_POST = Tile(2667, 3701, 0)
private val MARKET = Tile(2644, 3677, 0)

/**
 * QUESTS-VOLLEDIG: The Fremennik Exiles as on OSRS (donor TSPS-241 FremennikExiles.Quest.js, OSRS Wiki transcripts), on OSRS' own stages
 * (ExilesTalk's constants). Conversations: ExilesTalk.kt. Objects, fights and the lock: ExilesWorld.kt. The Island of Stone does not
 * exist here; the frozen shore north of Rellekka stands in (owner 22-11). V's shield cannot be kept: it is the quest's own item.
 */
object FremennikExiles : ShortQuest(
    name = "The Fremennik Exiles",
    startPoint = "Speak to Brundt the Chieftain in the Rellekka longhall.",
    rewards = "2 Quest Points, 50,000 Slayer XP, 50,000 Crafting XP, 30,000 Runecraft XP.",
    pointReward = 2,
    questId = OsrsQuestVarps.THE_FREMENNIK_EXILES,
    slot = OsrsQuestSlots.THE_FREMENNIK_EXILES,
    completedValue = ExilesTalk.COMPLETE,
    usesVarbits = false,
    startNpc = Npcs.BRUNDT_THE_CHIEFTAIN,
    startNpcName = "Brundt the Chieftain",
    startPlace = "the Rellekka longhall",
    startLocation = Tile(2658, 3667, 0),
) {
    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.CRAFTING to 65, Skills.SLAYER to 60, Skills.SMITHING to 60, Skills.FISHING to 60, Skills.RUNECRAFTING to 55, Skills.MINING to 60),
            quests = listOf("The Fremennik Isles", "Lunar Diplomacy", "Mountain Daughter", "Heroes' Quest"),
            boostable = setOf(Skills.MINING),
        )

    override val recommendation = Recommendation.combat(110)

    override val reward =
        QuestReward(
            icon = Items.MIRROR_SHIELD,
            xp = listOf(Skills.SLAYER to 50_000.0, Skills.CRAFTING to 50_000.0, Skills.RUNECRAFTING to 30_000.0),
            lines = listOf("2 Quest Points", "50,000 Slayer XP", "50,000 Crafting XP", "30,000 Runecraft XP"),
        )

    /** What the player is on from stage [from]; [step] is the numbered step the Quest Helper lists it under. */
    enum class Part(val from: Int, val step: Int, val place: String, val tile: Tile, vararg val journal: String) {
        LOOK(ExilesTalk.STARTED, 1, "the north of Rellekka", FREYGERD_POST, "I should speak to ${red("Freygerd")} and ${red("Reeso")} by the sand pit", "in the north of Rellekka."),
        SEARCH(
            ExilesTalk.INVESTIGATING, 1, "the north of Rellekka", FREYGERD_POST,
            "I should search the ${red("boxes")}, the ${red("rockslide")} and the ${red("sand")} outside", "Freygerd's house and show her what I find.",
        ),
        REPORT(ExilesTalk.REPORTED, 1, "the Rellekka longhall", BRUNDT_POST, "I should report to ${red("Brundt the Chieftain")} in the longhall."),
        EXILE(ExilesTalk.EXILED, 2, "the camp south-east of Rellekka", ExilesWorld.EXILE_POST, "The Council exiled me. I should find ${red("Brundt")} south-east", "of Rellekka."),
        PARTS(ExilesTalk.EXILED_BRIEFED, 2, "the camp south-east of Rellekka", ExilesWorld.EXILE_POST, "I should ask ${red("Brundt")} about the four parts of V's shield."),
        SHIELD(
            ExilesTalk.COMPONENTS, 2, "the camp south-east of Rellekka", ExilesWorld.EXILE_POST,
            "I should make V's shield and bring it to ${red("Brundt")}:",
            "shield: ${red("Bardur")} in the Waterbirth dungeon",
            "lunar glass: ${red("molten glass")}, ${red("Baba Yaga")} and 100 ${red("astral runes")} at the altar",
            "polishing rock: my ${red("pet rock")} in the large ${red("geyser")} by the camp",
            "sigil: 3 ${red("lunar bars")} on an anvil, then the ${red("Fossegrimen")}'s altar",
            "I join them with a ${red("glassblowing pipe")}.",
        ),
        KEGS(ExilesTalk.SHIELD_GIVEN, 2, "the camp south-east of Rellekka", ExilesWorld.EXILE_POST, "I should bring ${red("Brundt")} two ${red("kegs of beer")}."),
        MARKET_TALK(ExilesTalk.MARKET, 3, "the Rellekka longhall", BRUNDT_POST, "I should speak to ${red("Brundt")} in the longhall."),
        INVASION(ExilesTalk.MARKET_FIGHT, 3, "the market of Rellekka", MARKET, "I must defeat the ${red("basilisks")} in the market. If I left, ${red("Brundt")}", "can send me back."),
        BOAT(ExilesTalk.MARKET_DONE, 3, "the Rellekka longhall", BRUNDT_POST, "The market is safe. I should speak to ${red("Brundt")} in the longhall."),
        DOOR(ExilesTalk.BOAT, 4, "the frozen shore", ExilesWorld.SHORE, "${red("Brundt")} can sail me north. There I should open the ${red("rune lock")}", "of the Jormungand's prison."),
        PRISON(ExilesTalk.DOOR_OPEN, 4, "the frozen shore", ExilesWorld.SHORE, "I should enter the prison and defeat ${red("Typhor")}."),
        KING(ExilesTalk.TYPHOR_DEAD, 4, "the frozen shore", ExilesWorld.SHORE, "I must defeat ${red("the Jormungand")}."),
        AFTER(ExilesTalk.JORMUNGAND_DEAD, 4, "the frozen shore", ExilesWorld.SHORE, "The Jormungand is dead. I should speak to ${red("Brundt")}."),
        FEAST(ExilesTalk.CELEBRATION, 5, "the Rellekka longhall", BRUNDT_POST, "I should celebrate with ${red("Brundt")} in the longhall."),
    }

    fun part(player: Player): Part? = stage(player).let { now -> if (now in ExilesTalk.STARTED until ExilesTalk.COMPLETE) Part.values().last { it.from <= now } else null }

    override fun stepNumber(stage: Int): Int =
        when {
            stage >= ExilesTalk.COMPLETE -> steps.size + 1
            stage < ExilesTalk.STARTED -> stage
            else -> Part.values().last { it.from <= stage }.step
        }

    /** The short version stored 1..9: converted once, to where that step stands in the full quest. */
    private val convertedKey = AttributeKey<Boolean>(persistenceKey = "exiles_full")
    private val OLD_STAGES =
        mapOf(
            1 to ExilesTalk.STARTED, 2 to ExilesTalk.INVESTIGATING, 3 to ExilesTalk.REPORTED, 4 to ExilesTalk.COMPONENTS, 5 to ExilesTalk.SHIELD_GIVEN,
            6 to ExilesTalk.MARKET, 7 to ExilesTalk.PRISON, 8 to ExilesTalk.TYPHOR_DEAD, 9 to ExilesTalk.CELEBRATION,
        )

    fun convertOldStage(player: Player) {
        if (player.attr[convertedKey] == true) return
        player.attr[convertedKey] = true
        OLD_STAGES[stage(player)]?.let { setStage(player, it) }
    }

    fun begin(player: Player) {
        if (stage(player) != 0) return
        player.attr[convertedKey] = true
        setStage(player, ExilesTalk.STARTED)
        player.announceQuestStart(name)
        QuestHelper.onStarted(player, this)
    }

    fun moveOn(player: Player, stage: Int) {
        if (stage(player) >= stage) return
        setStage(player, stage)
        ExilesWorld.sync(player)
        player.message("Your quest journal has been updated: <col=5861e9>The Fremennik Exiles")
        QuestHelper.start(player)
    }

    override fun onReset(player: Player) {
        ExilesTalk.reset(player)
        ExilesWorld.reset(player)
    }

    /** Brundt's own transcript; its "Yes." starts the quest ([begin]). */
    override suspend fun QueueTask.intro(): Boolean {
        ExilesTalk.talk(this, Npcs.BRUNDT_THE_CHIEFTAIN)
        return false
    }

    override val steps =
        listOf(
            step(1, "Freygerd was right: a basilisk youngling hid in the sand pit, with", "a letter about an attack on Rellekka."),
            step(2, "The Council exiled me, until I made a new V's shield."),
            step(3, "I drove the basilisks out of the market of Rellekka."),
            step(4, "I defeated Typhor and the Jormungand."),
            step(5, "Rellekka sang of my victory."),
        )

    private fun step(number: Int, vararg done: String): QuestStep {
        val first = Part.values().first { it.step == number }
        return QuestStep(npc = -1, journal = first.journal.toList(), done = done.toList(), place = first.place, location = first.tile, tip = TIPS[number])
    }

    override fun helperStep(player: Player, stage: Int): QuestStep? = part(player)?.let { QuestStep(-1, it.journal.toList(), emptyList(), it.place, it.tile, tip = TIPS[it.step]) }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        val now = part(player) ?: return super.getObjective(player, stage)
        return QuestStage(steps.take(now.step - 1).flatMap { it.done } + now.journal)
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val atHall = npc == Npcs.BRUNDT_THE_CHIEFTAIN && !ExilesTalk.atShore(player.tile)
        if (atHall && ExilesWorld.mayTravel(player)) {
            return { if (options("Sail north with Brundt.", "Not yet.", title = "The Fremennik Exiles") == 1) ExilesWorld.ferry(player, ExilesWorld.SHORE) }
        }
        if (!ExilesTalk.answers(player, npc)) return null
        return {
            ExilesTalk.talk(this, npc)
            if (atHall) ExilesWorld.resumeMarket(player)
        }
    }

    private val TIPS: Map<Int, String> get() =
        mapOf(
            3 to "Wear a mirror shield. The basilisks come in waves.",
            4 to "Typhor and the Jormungand hit up to 22 with melee and magic. Bring food.",
        )
}
