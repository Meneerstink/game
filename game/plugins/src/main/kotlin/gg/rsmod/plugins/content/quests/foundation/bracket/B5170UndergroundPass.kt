package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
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

// PROJECT48 Q14: Underground Pass (bracket 51-70). OSRS Wiki: Ranged 25 (boostable), Biohazard; 5 QP; 3,000 Agility + 3,000 Attack XP;
// Iban's staff (the Iban Blast spell needs it, OsrsQuestRequirements.WEAR) and Klank's gauntlets.
// QUESTS-VOLLEDIG 09: the whole route after Darkan's underground_pass package, inside the six saved steps of the old short version.
// The caves themselves: UndergroundPassCaves.kt.

private val LATHAS_UP = Tile(2575, 3297, 1)
private val KOFTIK_POST = Tile(2438, 3313, 0)
private val BRIDGE_VIEW = Tile(2447, 9720, 0)
private val ORB_FURNACE = Tile(2454, 9682, 0)
private val ORB_WELL = Tile(2416, 9674, 0)
private val PALADIN_CAMP = Tile(2415, 9688, 0)
private val DWARF_CAMP = Tile(2322, 9797, 0)
private val TEMPLE_DOOR = Tile(2145, 4648, 1)

object UndergroundPass : ShortQuest(
    name = "Underground Pass",
    startPoint = "Speak to King Lathas in Ardougne Castle.",
    rewards = "5 Quest Points, 3,000 Agility XP, 3,000 Attack XP, Iban's staff (Iban Blast), Klank's gauntlets.",
    pointReward = 5,
    questId = Varps.UNDERGROUND_PASS_PROGRESS,
    slot = 114,
    completedValue = 7, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.KING_LATHAS,
    startNpcName = "King Lathas",
    startPlace = "Ardougne Castle",
    startLocation = LATHAS_UP,
) {
    /** In the order they are played, with the saved [step] each belongs to. */
    enum class Progress(val step: Int) {
        KOFTIK(1), BRIDGE(1), ORBS(1), UNICORN(1),
        PALADINS(2),
        DWARVES(3),
        DOLL(4),
        TEMPLE(5),
        LATHAS(6),
    }

    /** What the player has done inside the pass; one saved bit each (keep the order). */
    enum class Flag {
        KOFTIK_CHAT, GRID_FOOD, CRATE_FOOD, ORB_1, ORB_2, ORB_3, ORB_4, HORN, BADGE_1, BADGE_2, BADGE_3, DWARF_WARNING,
        CAT, BOOK, BLOOD, CONSCIENCE, FLESH, SHADOW, TOMB_BREW, TOMB_LIT, SEEN_TEMPLE,
        UNICORN_DEAD, PALADIN_FOOD, NILOOF_FOOD, CHEST_LOOTED, SHADOW_RELEASED,
    }

    private val progressKey = AttributeKey<String>(persistenceKey = "underground_pass_progress")
    private val flagKey = AttributeKey<Int>(persistenceKey = "underground_pass_flags")

    val ORB_FLAGS = listOf(Flag.ORB_1, Flag.ORB_2, Flag.ORB_3, Flag.ORB_4)
    /** The horn and the badges once they dissolved in the second well. */
    val WELL_FLAGS = listOf(Flag.HORN, Flag.BADGE_1, Flag.BADGE_2, Flag.BADGE_3)
    val DOLL_FLAGS = listOf(Flag.BLOOD, Flag.CONSCIENCE, Flag.FLESH, Flag.SHADOW)

    override val ownSteps: Boolean get() = true

    override val needs =
        QuestRequirements(
            skills = listOf(Skills.RANGED to 25),
            quests = listOf("Biohazard"),
            boostable = setOf(Skills.RANGED),
        )

    override val recommendation = Recommendation.combat(50)

    override val reward =
        QuestReward(
            icon = Items.IBANS_STAFF,
            xp = listOf(Skills.AGILITY to 3_000.0, Skills.ATTACK to 3_000.0),
            lines = listOf("3,000 Agility XP", "3,000 Attack XP", "Iban's staff and the Iban Blast spell", "Klank's gauntlets"),
        )

    override suspend fun QueueTask.intro(): Boolean {
        chatNpc("My scouts found only one way west through the", "mountains: the Underground Pass. Few who enter it", "return with their minds intact.", facialExpression = FacialExpression.WORRIED)
        chatNpc("A Zamorakian named Iban lives there. His followers", "call him the son of Zamorak. I need someone to find", "a route through to the western lands.", facialExpression = FacialExpression.WORRIED)
        if (options("I'll do it.", "Not right now.", title = "Start Underground Pass?") != 1) return false
        chatPlayer("I'll do it.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Excellent. My scout Koftik waits at the entrance,", "at the far west end of West Ardougne.", facialExpression = FacialExpression.HAPPY)
        chatNpc("Take a bow, arrows, a rope, a spade, a tinderbox and", "plenty of food.", facialExpression = FacialExpression.CALM_TALK)
        return true
    }

    override val steps =
        listOf(
            QuestStep(
                npc = -1,
                journal = listOf("I should speak to ${red("Koftik")} at the entrance of the Underground", "Pass, west of West Ardougne."),
                done = listOf("I crossed the first chasm of the Underground Pass, destroyed", "the four orbs of light and got past Iban's unicorn."),
                place = "the Underground Pass entrance",
                location = KOFTIK_POST,
                tip = "Bring a bow, arrows, a rope, a spade, a tinderbox and food.",
            ),
            QuestStep(
                npc = -1,
                journal = listOf("Three ${red("paladins")} guard the next well. Their badges and the", "unicorn's horn should open it."),
                done = listOf("I passed the paladins and went down to the great cavern."),
                place = "the Underground Pass",
                location = PALADIN_CAMP,
                tip = "Bring food for the three paladins.",
            ),
            QuestStep(
                npc = -1,
                journal = listOf("The ${red("dwarves")} in the great cavern may know how to defeat Iban."),
                done = listOf("I learned that a doll made in Iban's image can destroy him."),
                place = "the Underground Pass",
                location = DWARF_CAMP,
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should put Iban's blood, conscience, flesh and shadow into", "the ${red("Doll of Iban")}."),
                done = listOf("The Doll of Iban carries his blood, conscience, flesh and", "shadow."),
                place = "the Underground Pass",
                location = DWARF_CAMP,
                tip = "Kalrag is a level 89 spider and the three demons hit hard. Bring food.",
            ),
            QuestStep(
                npc = -1,
                journal = listOf("I should throw the doll into the well in ${red("Iban's temple")}."),
                done = listOf("The doll fell into the well; Iban is destroyed."),
                place = "Iban's temple",
                location = TEMPLE_DOOR,
                tip = "Wear a Zamorak robe top and bottom to enter the temple.",
            ),
            QuestStep(
                npc = Npcs.KING_LATHAS,
                journal = listOf("I should tell ${red("King Lathas")} that Iban is destroyed."),
                done = listOf("King Lathas thanked me."),
                place = "Ardougne Castle",
                location = LATHAS_UP,
                talk = {
                    chatNpc("The adventurer returns! Any news?", facialExpression = FacialExpression.CALM_TALK)
                    chatPlayer("I defeated Iban and his followers. The Underground", "Pass is open.", facialExpression = FacialExpression.HAPPY)
                    chatNpc("Excellent! Then the way west is clear?", facialExpression = FacialExpression.HAPPY)
                    chatPlayer("Not yet. The portal broke when Iban fell.", facialExpression = FacialExpression.THINKING)
                    chatNpc("I will send my finest mages at once. You have done", "more than I could have hoped. Ardougne thanks you.", facialExpression = FacialExpression.HAPPY)
                    listOf(Items.IBANS_STAFF, Items.KLANKS_GAUNTLETS).forEach { giveUnique(player, it) }
                    player.timers[RegicideWorld.messengerTimer] = 1000 // the King's messenger; checks for itself whether he is still needed
                    true
                },
            ),
        )

    // ---- progress -----------------------------------------------------------------------------------------------------------

    /** Without saved progress for this step (the old short version) the account continues at the matching point. */
    fun progress(player: Player, stage: Int = stage(player)): Progress? {
        if (stage !in 1..6) return null
        player.attr[progressKey]?.let { saved -> Progress.values().firstOrNull { it.name == saved && it.step == stage } }?.let { return it }
        return Progress.values().first { it.step == stage }
    }

    /** True from [point] on, also after the quest. */
    fun reached(player: Player, point: Progress): Boolean = isFinished(player) || progress(player)?.let { it >= point } == true

    /** Moves the quest forward to [next]; never back and never without the quest started. */
    fun advance(player: Player, next: Progress) {
        val now = progress(player) ?: return
        if (now >= next) return
        player.attr[progressKey] = next.name
        if (stage(player) != next.step) setStage(player, next.step)
        player.message("Your quest journal has been updated: <col=5861e9>Underground Pass")
        QuestHelper.start(player)
    }

    fun has(player: Player, flag: Flag): Boolean = (player.attr[flagKey] ?: 0) and (1 shl flag.ordinal) != 0

    fun mark(player: Player, flag: Flag) {
        player.attr[flagKey] = (player.attr[flagKey] ?: 0) or (1 shl flag.ordinal)
    }

    /** One part of the doll is done; with all four the doll is ready for the temple. */
    fun markDoll(player: Player, flag: Flag) {
        mark(player, flag)
        if (progress(player) == Progress.DOLL && DOLL_FLAGS.all { has(player, it) }) advance(player, Progress.TEMPLE)
    }

    fun owns(player: Player, item: Int): Boolean = Possessions.owns(player, setOf(item))

    /** A quest item the player has nowhere yet. */
    fun giveUnique(player: Player, item: Int): Boolean {
        if (owns(player, item)) return false
        FoundationRewards.grant(player, item, 1)
        return true
    }

    override fun onReset(player: Player) {
        player.attr.remove(progressKey)
        player.attr.remove(flagKey)
        UndergroundPassCaves.forget(player)
    }

    private fun clue(npc: Int, text: String, place: String, tile: Tile) = QuestStep(npc, listOf(text), emptyList(), place, tile)

    override fun helperStep(player: Player, stage: Int): QuestStep? =
        when (progress(player, stage)) {
            null -> super.helperStep(player, stage)
            Progress.KOFTIK ->
                if (has(player, Flag.KOFTIK_CHAT)) {
                    clue(-1, "Enter the Underground Pass.", "west of West Ardougne", KOFTIK_POST)
                } else {
                    clue(Npcs.KOFTIK, "Speak to Koftik at the entrance.", "west of West Ardougne", KOFTIK_POST)
                }
            Progress.BRIDGE -> clue(-1, "Shoot a lit fire arrow at the guide rope.", "the Underground Pass", BRIDGE_VIEW)
            Progress.ORBS -> clue(-1, "Destroy the four orbs of light in the furnace.", "the Underground Pass", ORB_FURNACE)
            Progress.UNICORN -> clue(-1, "Climb down the well and get past the unicorn.", "the Underground Pass", ORB_WELL)
            else -> steps.getOrNull(stage - 1)
        }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        val now = progress(player, stage) ?: return super.getObjective(player, stage)
        val parts =
            when (now) {
                Progress.ORBS -> listOf("First", "Second", "Third", "Fourth").zip(ORB_FLAGS).map { (name, flag) -> line(player, "$name orb of light", flag) }
                Progress.DOLL ->
                    listOf(
                        line(player, "Iban's blood: Kalrag, the giant spider", Flag.BLOOD),
                        line(player, "Iban's conscience: his dove", Flag.CONSCIENCE),
                        line(player, "Iban's flesh: ashes from his tomb", Flag.FLESH),
                        line(player, "Iban's shadow: guarded by three demons", Flag.SHADOW),
                    )
                else -> emptyList()
            }
        return QuestStage(steps.take(stage - 1).flatMap { it.done } + helperStep(player, stage)?.journal.orEmpty() + parts)
    }

    private fun line(player: Player, text: String, flag: Flag): String = if (has(player, flag)) "<str>$text</str>" else text

    // ---- conversations -----------------------------------------------------------------------------------------------------

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? {
        val now = progress(player, stage) ?: return null
        return when (npc) {
            Npcs.KING_LATHAS -> if (now == Progress.LATHAS) null else ({ remindByLathas() })
            Npcs.KOFTIK -> ({ koftikAtEntrance(now) })
            Npcs.KOFTIK_973 -> ({ koftikAtBridge(now) })
            Npcs.KOFTIK_974 -> ({ koftikAtGrid(now) })
            Npcs.KOFTIK_975 -> if (now == Progress.DWARVES) ({ koftikInCavern() }) else null
            Npcs.KOFTIK_976 -> if (now == Progress.LATHAS) ({ koftikLeadsOut() }) else null
            else -> null
        }
    }

    private suspend fun QueueTask.remindByLathas() {
        chatNpc("How goes your search for a route through the", "Underground Pass?", facialExpression = FacialExpression.CALM_TALK)
        chatPlayer("I'm still working my way through it.")
        chatNpc("Be careful. Iban's influence is said to break even", "the strongest minds.", facialExpression = FacialExpression.WORRIED)
        if (progress(player) == Progress.KOFTIK) offerTravel("Koftik", KOFTIK_POST, Npcs.KOFTIK)
    }

    private fun giveCloth(player: Player) {
        FoundationRewards.grant(player, Items.DAMP_CLOTH, 1)
        player.message("Koftik gives you a damp cloth.")
    }

    private suspend fun QueueTask.koftikAtEntrance(now: Progress) {
        when {
            now == Progress.KOFTIK && !has(player, Flag.KOFTIK_CHAT) -> {
                chatPlayer("Hello. You must be Koftik.")
                chatNpc("King Lathas told me to expect you. Your goal lies", "beyond these caves, but the darkness in there", "changes people.", facialExpression = FacialExpression.WORRIED)
                if (options("I'll take my chances.", "Tell me more about the caves.") == 2) {
                    chatPlayer("Tell me more about the caves.")
                    chatNpc("My friend Randas went in with me. The deeper we", "went, the more a voice filled his thoughts. At last", "he turned on me.", facialExpression = FacialExpression.WORRIED)
                }
                chatPlayer("I'll take my chances.")
                chatNpc("Then take this cloth. Wrap it around an arrow and", "light it. Fire may get you over the first chasm.", facialExpression = FacialExpression.CALM_TALK)
                if (!has(player, Flag.KOFTIK_CHAT)) {
                    mark(player, Flag.KOFTIK_CHAT)
                    giveCloth(player)
                    QuestHelper.start(player)
                }
            }
            now <= Progress.BRIDGE -> {
                chatNpc("I know it's scary in there, but you'll have to go in", "alone. I'll catch up as soon as I can.", facialExpression = FacialExpression.WORRIED)
                if (!player.inventory.contains(Items.DAMP_CLOTH)) giveCloth(player)
            }
            now == Progress.ORBS -> chatNpc("Once you're over the bridge keep going straight", "ahead. I'll meet you further up.", facialExpression = FacialExpression.CALM_TALK)
            now == Progress.LATHAS -> {
                chatPlayer("Thanks for showing me the way out, Koftik.")
                chatNpc("Always a pleasure. Go and tell the King that Iban is", "dead!", facialExpression = FacialExpression.HAPPY)
                offerTravel("Ardougne Castle", LATHAS_UP, Npcs.KING_LATHAS)
            }
            else -> {
                chatNpc("It scares me in there... The voices, don't you hear", "them?", facialExpression = FacialExpression.WORRIED)
                chatPlayer("You'll be okay, Koftik.")
            }
        }
    }

    private suspend fun QueueTask.koftikAtBridge(now: Progress) {
        if (now > Progress.BRIDGE) {
            chatNpc("Hello adventurer. I'll catch up with you further on.", facialExpression = FacialExpression.CALM_TALK)
        } else {
            chatNpc("The bridge is raised, but that guide rope holds it", "up on the far side.", facialExpression = FacialExpression.WORRIED)
            chatNpc("Wrap an arrow in the cloth I gave you, light it and", "fire it at the rope. My fire is right here.", facialExpression = FacialExpression.CALM_TALK)
        }
        if (!player.inventory.contains(Items.DAMP_CLOTH)) giveCloth(player)
    }

    private suspend fun QueueTask.koftikAtGrid(now: Progress) {
        chatNpc("I can't remember the safe path. Iban's voice keeps", "breaking my thoughts.", facialExpression = FacialExpression.WORRIED)
        chatNpc("Watch every step. The wrong one drops you onto the", "spikes below.", facialExpression = FacialExpression.WORRIED)
        if (now != Progress.ORBS || has(player, Flag.GRID_FOOD)) return
        mark(player, Flag.GRID_FOOD)
        FoundationRewards.grant(player, Items.MEAT_PIE, 1)
        itemMessageBox("Koftik gives you some food.", Items.MEAT_PIE)
    }

    private suspend fun QueueTask.koftikInCavern() {
        chatNpc("The voice is stronger here. It promises that Iban", "will make us whole.", facialExpression = FacialExpression.WORRIED)
        chatPlayer("Fight it, Koftik. Remember why King Lathas sent us.")
    }

    private suspend fun QueueTask.koftikLeadsOut() {
        chatNpc("Traveller, where am I? I can't remember a thing!", facialExpression = FacialExpression.WORRIED)
        chatPlayer("Iban had you under his influence, but he is dead. I", "destroyed him.")
        chatNpc("The voices... they've stopped! Thank you for saving", "me.", facialExpression = FacialExpression.HAPPY)
        chatNpc("The King must know. Follow me, I'll lead you out.", facialExpression = FacialExpression.CALM_TALK)
        player.moveTo(UndergroundPassCaves.SURFACE) // NOT-QUEST-TRAVEL: the cave exit
    }

    /** Koftik in the great cavern, once, on the way to the dwarves (Darkan showKoftikDwarfWarning). */
    fun warnAboutDwarves(player: Player) {
        if (progress(player) != Progress.DWARVES || has(player, Flag.DWARF_WARNING)) return
        mark(player, Flag.DWARF_WARNING)
        player.queue {
            chatNpc("Traveller, is that you? My friend on a mission!", npc = Npcs.KOFTIK_975, facialExpression = FacialExpression.WORRIED)
            chatPlayer("Koftik, you should leave these caverns.")
            chatNpc("Leave? This is my home now. Home with my lord, he", "talks to me.", npc = Npcs.KOFTIK_975, facialExpression = FacialExpression.WORRIED)
            chatNpc("Only the foolish dwarves in the south still resist", "him. No one resists Iban!", npc = Npcs.KOFTIK_975, facialExpression = FacialExpression.WORRIED)
        }
    }
}
