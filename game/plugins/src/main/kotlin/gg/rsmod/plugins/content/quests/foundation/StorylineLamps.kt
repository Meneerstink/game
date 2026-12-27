package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket
import gg.rsmod.plugins.content.quests.tab.QuestTab

/**
 * QUEST-LAMP (owner 22-12-2026, "begin maar"): the quest lamps of OSRS Deadman.
 *
 * - The plain "Quest lamp" (Armageddon): one per new combat bracket with a storyline choice. Rubbing it opens "Choose a storyline to
 *   complete" with the two storylines of the lowest bracket still open. A storyline in the Quest List makes the same choice
 *   ([fromQuestList]); a choice made there uses up a lamp too, so a player never holds more lamps than choices.
 * - The named lamps (Annihilation) are sold in Nigel's Skull Store and complete exactly their own storyline, also after the free choice.
 *
 * Only accounts that follow the brackets ([QuestBrackets.applies]) use them; older accounts have every quest already.
 */
object StorylineLamps {
    /**
     * The lamps for sale. PRICES IN DEADMAN POINTS (OSRS Wiki "Deadman: Annihilation" reward shop) - provisional until the points system
     * is set up (owner 22-12); this column is the only place to change them.
     */
    enum class Lamp(val itemId: Int, val bracket: Bracket, val option: Int, val price: Int) {
        FREMENNIK(Items.FREMENNIK_QUEST_LAMP, Bracket.B51_70, 1, 250),
        ELF(Items.ELF_QUEST_LAMP, Bracket.B51_70, 2, 500),
        GNOME(Items.GNOME_QUEST_LAMP, Bracket.B71_90, 1, 5_000),
        MAHJARRAT_1(Items.MAHJARRAT_1_QUEST_LAMP, Bracket.B71_90, 2, 1_500),
        KHARIDIAN(Items.KHARIDIAN_QUEST_LAMP, Bracket.B91_110, 1, 1_500),
        MYREQUE(Items.MYREQUE_QUEST_LAMP, Bracket.B91_110, 2, 1_000),
        DRAGONKIN(Items.DRAGONKIN_QUEST_LAMP, Bracket.B111_PLUS, 1, 5_000),
        MAHJARRAT_2(Items.MAHJARRAT_2_QUEST_LAMP, Bracket.B111_PLUS, 2, 5_000),
        ;

        val storyline: QuestBrackets.Storyline get() = QuestBrackets.step(bracket).options[option - 1]
        val label: String get() = name.split('_').joinToString(" ") { it.lowercase().replaceFirstChar(Char::uppercase) } + " quest lamp"
    }

    private val ITEMS: Set<Int> = Lamp.values().map { it.itemId }.toSet() + Items.QUEST_LAMP

    fun isLamp(itemId: Int): Boolean = itemId in ITEMS

    const val TITLE = "Choose a storyline to complete"

    /** OSRS Deadman: Armageddon, said after the plain lamp. */
    const val WISH = "<col=ef1020>Your wish has been granted!</col> Check the Quest List to see your new unlocks."

    /** The menu lines of Armageddon ("Full Completion of the Fremennik storyline. (Up to Fremennik Exiles)"). */
    val MENU: Map<String, String> =
        mapOf(
            "Fremennik storyline" to "Full Completion of the Fremennik storyline.<br>(Up to Fremennik Exiles)",
            "Elf storyline" to "Partial Completion of the Elf storyline.<br>(Up to Roving Elves)",
            "Gnome storyline" to "Full Completion of the Gnome storyline.<br>(Up to Monkey Madness 2)",
            "Mahjarrat storyline #1-#6" to "Partial Completion of the Mahjarrat storyline.<br>(Up to Desert Treasure)",
            "Desert storyline" to "Full Completion of the Desert storyline.<br>(Up to Beneath Cursed Sands)",
            "Myreque storyline" to "Partial Completion of the Myreque storyline.<br>(Up to Night at the Theatre)",
            "Dragonkin storyline" to "Full Completion of the Dragonkin storyline.<br>(Up to Dragon Slayer 2)",
            "Mahjarrat storyline #7-#11" to "Partial Completion of the Mahjarrat storyline.<br>(Up to His Faithful Servants)",
        )

    /** Brackets whose lamp was handed out by itself (bit = bracket ordinal): a destroyed lamp does not come back at every login. */
    private val GIVEN = AttributeKey<Int>(persistenceKey = "quest_lamps_given")

    private fun held(player: Player) = Possessions.count(player, Items.QUEST_LAMP)

    /** Lamps a Combat Tutor still holds for this player: one per open choice, minus the ones already owned. */
    fun missing(player: Player): Int = (QuestBrackets.openChoices(player).size - held(player)).coerceAtLeast(0)

    /** A new bracket, or a login with an open choice: its lamp, once (inventory, else bank). Returns how many were given. */
    fun giveNew(player: Player): Int {
        val given = player.attr[GIVEN] ?: 0
        val open = QuestBrackets.openChoices(player).filter { given and (1 shl it.bracket.ordinal) == 0 }
        if (open.isEmpty()) return 0
        player.attr[GIVEN] = open.fold(given) { bits, step -> bits or (1 shl step.bracket.ordinal) }
        return give(player, minOf(open.size, missing(player)))
    }

    /** The Combat Tutors: every lamp that is missing (lost or destroyed while its choice is still open). */
    fun giveMissing(player: Player): Int = give(player, missing(player))

    private fun give(player: Player, amount: Int): Int {
        // One at a time: the lamp does not stack, and each one goes to the bank on its own when the inventory fills up.
        repeat(amount) { FoundationRewards.grant(player, Items.QUEST_LAMP, 1) }
        return amount
    }

    /** Never more lamps than open choices (a choice made in the Combat Brackets window, or by buying both storylines). */
    fun trim(player: Player) {
        val extra = held(player) - QuestBrackets.openChoices(player).size
        repeat(extra.coerceAtLeast(0)) {
            if (!player.inventory.remove(Items.QUEST_LAMP).hasSucceeded()) player.bank.remove(Items.QUEST_LAMP)
        }
    }

    fun resetForTest(player: Player) {
        player.attr.remove(GIVEN)
    }

    /** Rub on the plain lamp. */
    suspend fun rub(task: QueueTask) {
        val player = task.player
        val step = QuestBrackets.openChoices(player).firstOrNull()
        if (step == null) {
            player.message("There is no storyline left for you to choose, so the lamp fades away.")
            trim(player)
            return
        }
        choose(task, step) { player.inventory.contains(Items.QUEST_LAMP) }
    }

    /** "Choose a storyline to complete": the storylines of [step] the player does not have yet; [allowed] is asked again after the answer. */
    private suspend fun choose(task: QueueTask, step: QuestBrackets.Step, allowed: () -> Boolean = { true }) {
        val player = task.player
        val open = step.options.indices.filter { !QuestBrackets.hasStoryline(player, step.bracket, it + 1) }
        val picked = task.options(*open.map { MENU.getValue(step.options[it].label) }.toTypedArray(), title = TITLE)
        val option = open.getOrNull(picked - 1) ?: return
        if (!allowed()) return
        if (QuestBrackets.choose(player, step.bracket, option + 1, WISH) == QuestBrackets.Result.CHOSEN) QuestTab.refresh(player)
    }

    /**
     * A "Story: ..." row of the Quest List (SPELER-20261227-5, owner: "linkt die nog door naar de verlopen gui die eruit moet"; it opened the
     * old Combat Brackets window): the lamp's own menu while this bracket's choice is open, else which quests it holds and how you get it.
     */
    suspend fun fromQuestList(task: QueueTask, bracket: Bracket, index: Int) {
        val player = task.player
        val step = QuestBrackets.step(bracket)
        if (step in QuestBrackets.openChoices(player) && !QuestBrackets.hasStoryline(player, bracket, index + 1)) {
            choose(task, step)
            return
        }
        val (quests, state) = listLines(player, bracket, index) ?: return
        task.messageBox(quests, state)
    }

    /** What a storyline row that can not be chosen says: its quests, and why. */
    fun listLines(player: Player, bracket: Bracket, index: Int): Pair<String, String>? {
        val step = QuestBrackets.step(bracket)
        val story = step.options.getOrNull(index) ?: return null
        val state =
            when {
                !QuestBrackets.applies(player) || QuestBrackets.hasStoryline(player, bracket, index + 1) -> "You have completed this storyline."
                step !in QuestBrackets.reached(player) -> "You can choose it with a quest lamp from combat level ${bracket.levels.first}."
                else -> "You chose the other storyline. Nigel sells the ${Lamp.values().first { it.bracket == bracket && it.option == index + 1 }.label}."
            }
        return "${story.label.substringBefore(" #")}: ${story.quests.joinToString(", ")}." to state
    }

    /** Rub on a bought lamp: its own storyline, no question (OSRS). */
    fun rub(player: Player, lamp: Lamp): QuestBrackets.Result {
        if (!player.inventory.contains(lamp.itemId)) return QuestBrackets.Result.BAD_OPTION
        val result = QuestBrackets.unlockBought(player, lamp.bracket, lamp.option)
        when (result) {
            QuestBrackets.Result.CHOSEN -> {
                player.inventory.remove(lamp.itemId)
                trim(player)
                QuestTab.refresh(player)
            }
            QuestBrackets.Result.NOT_REACHED -> player.message(needBracket(lamp))
            else -> player.message("You have already completed this storyline.")
        }
        return result
    }

    fun needBracket(lamp: Lamp) = "You need to reach the ${lamp.bracket.label} combat bracket first."

    /** The store sells a storyline once: not when it is unlocked, and not while its lamp is still in the player's hands. */
    fun forSale(player: Player, lamp: Lamp): Boolean =
        QuestBrackets.applies(player) && !QuestBrackets.hasStoryline(player, lamp.bracket, lamp.option) && Possessions.count(player, lamp.itemId) == 0

    fun reached(player: Player, lamp: Lamp): Boolean = QuestBrackets.step(lamp.bracket) in QuestBrackets.reached(player)

    /** The store's description: the Wiki examine, the quests and what you need. */
    fun storeText(lamp: Lamp): String =
        "Rub the lamp to complete:<br>" + lamp.storyline.quests.joinToString("<br>") { "- $it" } +
            "<br><br>Requires the ${lamp.bracket.label} combat bracket. Gives no quest XP; quest items are with the Combat Tutors in Lumbridge."
}
