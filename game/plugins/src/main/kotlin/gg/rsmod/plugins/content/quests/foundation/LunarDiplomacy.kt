package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.announceQuestStart
import gg.rsmod.plugins.content.quests.foundation.bracket.LunarDream
import gg.rsmod.plugins.content.quests.foundation.bracket.LunarTalk
import gg.rsmod.plugins.content.quests.foundation.bracket.LunarWorld
import gg.rsmod.plugins.content.quests.red
import gg.rsmod.plugins.content.unlocks.UnlockNpcRewards

// Outside the object: Part reads these while LunarDiplomacy itself may still be loading.
private val LOKAR = Tile(2620, 3687, 0)
private val LONGHALL = Tile(2658, 3667, 0)
private val COVE_DOCK = Tile(2213, 3795, 0)
private val SHIP_DECK = Tile(2222, 3796, 2)
private val ISLE_DOCK = Tile(2118, 3895, 0)
private val ONEIROMANCER = Tile(2151, 3868, 0)
private val BABA = Tile(2090, 3930, 0)
private val BRAZIER = Tile(2074, 3911, 0)

/**
 * QUESTS-VOLLEDIG: Lunar Diplomacy as on OSRS (donor TSPS-241 LunarDiplomacy.Quest.js, OSRS Wiki transcripts). The stage is varbit 2448 with
 * its live OSRS values (LunarTalk's constants), so the cache npcs that change on it (Lokar, Bentley, the cabin boy) follow the quest.
 * Conversations: LunarTalk.kt. Ships, brazier and items on objects: LunarWorld.kt. The Dream World: LunarDream.kt.
 */
object LunarDiplomacy : ShortQuest(
    name = "Lunar Diplomacy",
    startPoint = "Speak to Lokar Searunner on Rellekka's western dock.",
    rewards = "2 Quest Points, 5,000 Magic XP, 5,000 Runecrafting XP, the Lunar spellbook.",
    pointReward = 2,
    questId = Varbits.LUNAR_DIPLOMACY_PROGRESS,
    slot = 70,
    completedValue = LunarTalk.COMPLETE,
    usesVarbits = true,
    startNpc = Npcs.LOKAR_SEARUNNER,
    startNpcName = "Lokar Searunner",
    startPlace = "Rellekka's western dock",
    startLocation = Tile(2620, 3687, 0),
) {
    // OSRS Wiki: Lunar Diplomacy requirements.
    override val needs = QuestRequirements(
        skills = listOf(
            Skills.HERBLORE to 5,
            Skills.CRAFTING to 61,
            Skills.DEFENCE to 40,
            Skills.FIREMAKING to 49,
            Skills.MAGIC to 65,
            Skills.MINING to 60,
            Skills.WOODCUTTING to 55,
        ),
        quests = listOf("The Fremennik Trials", "Lost City", "Rune Mysteries", "Shilo Village"),
    )

    // Owner 2026-10-10: the wiki's recommended level - OSRS Wiki "Lunar Diplomacy": Recommended 50 Combat level.
    override val recommendation = Recommendation.combat(50)

    override val reward =
        QuestReward(
            icon = Items.SEAL_OF_PASSAGE,
            xp = listOf(Skills.MAGIC to 5_000.0, Skills.RUNECRAFTING to 5_000.0),
            items = listOf(Items.ASTRAL_RUNE to 50),
            lines = listOf("5,000 Magic XP", "5,000 Runecrafting XP", "Access to the Lunar spellbook", "Access to Lunar Isle", "50 astral runes"),
            unlock = { p ->
                p.attr[UnlockNpcRewards.LUNAR_MAGIC_UNLOCKED] = true
                p.attr[UnlockNpcRewards.LUNAR_MAGIC_REWARDED] = true
            },
        )

    /** What the player is on from live stage [from]; [step] is the numbered step the Quest Helper lists it under. */
    enum class Part(val from: Int, val step: Int, val place: String, val tile: Tile, vararg val journal: String) {
        BRUNDT(LunarTalk.STARTED, 1, "the Rellekka longhall", LONGHALL, "I should ask ${red("Brundt the Chieftain")} in the Rellekka", "longhall for a ${red("Seal of passage")}."),
        SAIL(LunarTalk.SEAL, 1, "Rellekka", LOKAR, "I should show the Seal to ${red("Lokar Searunner")} on", "Rellekka's western dock so he sails me to Pirates' Cove."),
        BENTLEY(LunarTalk.SAILED, 2, "Pirates' Cove", SHIP_DECK, "I should ask ${red("Captain Bentley")} on the Lady Zay at", "Pirates' Cove to sail to Lunar Isle."),
        CIRCLES(LunarTalk.CIRCLED, 2, "Pirates' Cove", SHIP_DECK, "The ship only sails in circles. I should ask", "${red("Captain Bentley")} what is wrong."),
        JACK(LunarTalk.NAVIGATOR, 2, "Pirates' Cove", Tile(2224, 3790, 0), "The captain blames his navigator. I should speak to", "${red("Birds-Eye Jack")} below deck."),
        JINX(LunarTalk.JINX, 2, "Pirates' Cove", SHIP_DECK, "Jack thinks that the ship is jinxed. I should ask", "${red("Eagle-eye Shultz")} on the deck what a jinx is."),
        SHULTZ(LunarTalk.SHULTZ_LESSON, 2, "Pirates' Cove", SHIP_DECK, "Someone offended the Moon Clan at a feast. I should ask", "${red("Beefy Burns")} in the ship's kitchen about it."),
        FEAST(LunarTalk.FEAST, 2, "Pirates' Cove", SHIP_DECK, "The whole crew but Beefy was at the feast. I should ask", "${red("Lecherous Lee")} what happened there."),
        MATE(LunarTalk.SUSPECT_MATE, 2, "Pirates' Cove", SHIP_DECK, "I should ask ${red("First mate Davey-boy")} about the jinx."),
        BOY(LunarTalk.SUSPECT_BOY, 2, "Pirates' Cove", SHIP_DECK, "I should ask the ${red("cabin boy")} about the jinx."),
        SYMBOLS(
            LunarTalk.SYMBOLS, 2, "Pirates' Cove", SHIP_DECK,
            "The cabin boy drew five Moon Clan symbols on the ship. I should",
            "put the ${red("emerald lens")} in a bullseye lantern, light it and use it on",
            "the wall chart, the cannon, the chest, the crate and the support.",
        ),
        CURSE_GONE(LunarTalk.SYMBOLS_DONE, 2, "Pirates' Cove", SHIP_DECK, "All five symbols are gone. I should ask ${red("Captain Bentley")} to", "sail to Lunar Isle."),
        TOWN(LunarTalk.LUNAR_ISLE, 3, "Lunar Isle", ISLE_DOCK, "I should go to the Moon Clan's ${red("town")} on Lunar Isle."),
        ORACLE(LunarTalk.TOWN, 3, "Lunar Isle", ONEIROMANCER, "I should speak to the ${red("Oneiromancer")} in the south-east of", "Lunar Isle, by the Astral Altar."),
        BABA_YAGA(LunarTalk.POTION_TASK, 3, "Lunar Isle", BABA, "I need a ${red("waking sleep potion")}. ${red("Baba Yaga")}, in the chicken-legged", "house in the north of the town, knows the recipe."),
        POTION(
            LunarTalk.VIAL_GIVEN, 3, "Lunar Isle", ONEIROMANCER,
            "I should fill Baba Yaga's ${red("vial")} with water, add ${red("guam")} and ${red("marrentill")}",
            "and then a ${red("ground suqah tooth")}, and bring it to the ${red("Oneiromancer")}.",
        ),
        STAFF(
            LunarTalk.POTION_GIVEN, 3, "Lunar Isle", ONEIROMANCER,
            "I should make a ${red("lunar staff")}: use a ${red("dramen staff")} on the air, fire,",
            "water and earth altars, in that order. Then I should bring it to",
            "the ${red("Oneiromancer")}.",
        ),
        CLOTHES(
            LunarTalk.STAFF_GIVEN, 3, "Lunar Isle", ONEIROMANCER,
            "I need the eight ${red("ceremonial clothes")} of the Moon Clan:",
            "helm: ${red("lunar ore")} from the mine in the north-east, smelted and smithed",
            "torso, trousers, gloves, boots: ${red("suqah hides")} tanned by ${red("Rimae Sirsalis")}",
            "cape: ${red("Pauline Polaris")}, amulet: ${red("Meteora")}, ring: ${red("Selene")}.",
            "Then I should bring them to the ${red("Oneiromancer")}.",
        ),
        CEREMONY(
            LunarTalk.KINDLING_GIVEN, 4, "the Lunar Isle brazier", BRAZIER,
            "I should pour the ${red("waking sleep potion")} on the ${red("kindling")}, light the",
            "${red("ceremonial brazier")} in the west of the town, wear all the lunar",
            "clothes and the staff and use the soaked kindling on it.",
        ),
        BEING(LunarTalk.DREAM, 4, "the Dream World", BRAZIER, "I should speak to the ${red("Ethereal Being")} in the Dream World."),
        CHALLENGES(LunarTalk.BEING, 4, "the Dream World", BRAZIER, "I should win the ${red("six challenges")} of the Dream World and return", "to the ${red("Ethereal Being")}."),
        FIGHT(LunarTalk.FIGHT, 4, "the Dream World", BRAZIER, "I must defeat ${red("Me")} (level 79) in the Dream World."),
        RETURN(LunarTalk.DEFEATED, 5, "Lunar Isle", ONEIROMANCER, "I should tell the ${red("Oneiromancer")} that I overcame myself."),
    }

    fun part(player: Player): Part? = stage(player).let { now -> if (now in LunarTalk.STARTED until LunarTalk.COMPLETE) Part.values().last { it.from <= now } else null }

    override fun stepNumber(stage: Int): Int =
        when {
            stage >= LunarTalk.COMPLETE -> steps.size + 1
            stage < LunarTalk.STARTED -> stage
            else -> Part.values().last { it.from <= stage }.step
        }

    fun begin(player: Player) {
        if (stage(player) != 0) return
        setStage(player, LunarTalk.STARTED)
        LunarWorld.sync(player)
        player.announceQuestStart(name)
        QuestHelper.onStarted(player, this)
    }

    fun moveOn(player: Player, stage: Int) {
        if (stage(player) >= stage) return
        setStage(player, stage)
        LunarWorld.sync(player)
        player.message("Your quest journal has been updated: <col=5861e9>Lunar Diplomacy")
        QuestHelper.start(player)
    }

    /** The short version of this quest stored 1..7 in the varbit; the account continues where it was, at its live OSRS value. */
    private val OLD_STAGES =
        mapOf(1 to LunarTalk.STARTED, 2 to LunarTalk.STARTED, 3 to LunarTalk.SEAL, 4 to LunarTalk.LUNAR_ISLE, 5 to LunarTalk.TOWN, 6 to LunarTalk.TOWN, 7 to LunarTalk.DEFEATED)

    fun convertOldStage(player: Player) {
        OLD_STAGES[stage(player)]?.let { setStage(player, it) }
    }

    override fun onReset(player: Player) {
        LunarTalk.reset(player)
        LunarDream.reset(player)
        LunarWorld.sync(player)
    }

    /** Lokar's own transcript; its "Yes." starts the quest ([begin]). */
    override suspend fun QueueTask.intro(): Boolean {
        LunarTalk.talk(this, player.getInteractingNpc().id)
        return false
    }

    override val steps =
        listOf(
            step(1, "Brundt gave me a Seal of passage and Lokar sailed me to", "Pirates' Cove."),
            step(2, "I removed the jinx from the Lady Zay, and she sailed me to", "Lunar Isle."),
            step(3, "I made the potion, the staff and the ceremonial clothes for", "the Oneiromancer."),
            step(4, "I overcame the Dream World and defeated myself."),
            step(5, "The Oneiromancer made peace between our peoples and taught", "me the Lunar spells."),
        )

    private fun step(number: Int, vararg done: String): QuestStep {
        val first = Part.values().first { it.step == number }
        return QuestStep(npc = -1, journal = first.journal.toList(), done = done.toList(), place = first.place, location = first.tile, tip = TIPS[number])
    }

    override fun helperStep(player: Player, stage: Int): QuestStep? = part(player)?.let { QuestStep(-1, it.journal.toList(), emptyList(), it.place, it.tile, tip = TIPS[it.step]) }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        val now = part(player) ?: return super.getObjective(player, stage)
        return QuestStage(steps.take(now.step - 1).flatMap { it.done } + now.journal + LunarTalk.journalExtra(player) + LunarDream.journalExtra(player))
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? =
        if (LunarTalk.answers(player, npc) || LunarDream.answers(player, npc)) ({ LunarTalk.talk(this, npc) }) else null

    /** After the quest: everyone but the two npcs who have other business (Brundt, the Oneiromancer's unlocks at the Grand Exchange). */
    fun stillTalks(player: Player, npc: Int): Boolean =
        stage(player) >= LunarTalk.COMPLETE && npc != Npcs.BRUNDT_THE_CHIEFTAIN && npc != Npcs.ONEIROMANCER && LunarTalk.answers(player, npc)

    private val TIPS: Map<Int, String> get() =
        mapOf(
            3 to "Suqahs (level 111) hit with melee and magic. Bring food.",
            4 to "Bring an axe for the tree challenge. You cannot change your equipment in the fight against Me.",
        )
}
