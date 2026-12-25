package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.cfg.Varps
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStage
import gg.rsmod.plugins.content.quests.foundation.QuestHelper
import gg.rsmod.plugins.content.quests.foundation.QuestRequirements
import gg.rsmod.plugins.content.quests.foundation.QuestReward
import gg.rsmod.plugins.content.quests.foundation.QuestStep
import gg.rsmod.plugins.content.quests.foundation.Recommendation
import gg.rsmod.plugins.content.quests.foundation.ShortQuest
import gg.rsmod.plugins.content.quests.red

/**
 * PROJECT48 Q35 + QUESTS-VOLLEDIG 21: Murder Mystery as in OSRS (donor: Darkan quests/murdermystery on this 667 map; OSRS Wiki walkthrough and
 * transcript 25-12-2026). No requirements; 3 QP, 1,406 Crafting XP, 2,000 coins. The murderer is drawn once per account. Three proofs, in
 * any order: the thread at the study window, the murderer's finger prints (flour + flypaper on the dagger and the silver items), and the
 * suspect whose story about the poison is a lie. The guard closes the case when he sees all three.
 * One open stage: accounts that stood on stage 2 or 3 of the old short version are on the case again.
 */
object MurderMystery : ShortQuest(
    name = "Murder Mystery",
    startPoint = "Speak to the guard outside Sinclair Mansion, north of Seers' Village.",
    rewards = "3 Quest Points, 1,406 Crafting XP, 2,000 coins.",
    pointReward = 3,
    questId = Varps.MURDER_MYSTERY_PROGRESS,
    slot = 78,
    completedValue = 2, // internal: steps.size + 1 (ownSteps)
    usesVarbits = false,
    startNpc = Npcs.GUARD_812,
    startNpcName = "the guard",
    startPlace = "the Sinclair Mansion",
    startLocation = Tile(2742, 3562, 0),
) {
    val GUARD_POST = Tile(2742, 3562, 0)
    private val SALESMAN_POST = Tile(2697, 3496, 0)

    /**
     * The six Sinclairs: their silver item, that item covered in flour, their print, the barrel it lies in, the thread of their trousers, and the
     * place they say they used the poison on. [quiet] = what it says before the case gets there, [lie] = nobody used poison here, [used] = it is true.
     */
    enum class Suspect(
        val label: String,
        val woman: Boolean,
        val npc: Int,
        val npcTile: Tile,
        val silver: Int,
        val dusted: Int,
        val print: Int,
        val thing: String,
        val barrel: Int,
        val thread: Int,
        val spot: Int,
        val spotTile: Tile,
        val place: String,
        val quiet: String,
        val lie: String,
        val used: String,
    ) {
        ANNA(
            "Anna", true, Npcs.ANNA, Tile(2734, 3575, 0), Items.SILVER_NECKLACE, Items.SILVER_NECKLACE_1797, Items.ANNAS_PRINT, "necklace", Objs.ANNAS_BARREL,
            Items.CRIMINALS_THREAD_1809, Objs.SINCLAIR_FAMILY_COMPOST_HEAP, Tile(2730, 3572, 0), "compost heap",
            "It's a heap of compost.",
            "The compost is teeming with maggots. Somebody should really do something about it. It's certainly clear nobody's used poison here.",
            "There is a faint smell of poison behind the smell of the compost.",
        ),
        BOB(
            "Bob", false, Npcs.BOB_815, Tile(2748, 3560, 0), Items.SILVER_CUP, Items.SILVER_CUP_1799, Items.BOBS_PRINT, "cup", Objs.BOBS_BARREL,
            Items.CRIMINALS_THREAD, Objs.SINCLAIR_FAMILY_BEEHIVE, Tile(2730, 3559, 0), "beehive",
            "It's a very old beehive.",
            "The beehive buzzes with activity. These bees definitely don't seem poisoned at all.",
            "The hive is empty. There are a few dead bees and a faint smell of poison.",
        ),
        CAROL(
            "Carol", true, Npcs.CAROL, Tile(2735, 3582, 1), Items.SILVER_BOTTLE, Items.SILVER_BOTTLE_1801, Items.CAROLS_PRINT, "bottle", Objs.CAROLS_BARREL,
            Items.CRIMINALS_THREAD, Objs.SINCLAIR_MANSION_DRAIN, Tile(2736, 3573, 0), "drain",
            "It's the drains from the kitchen.",
            "The drain is totally blocked. It really stinks. No, it REALLY smells bad. It's certainly clear nobody's cleaned it recently.",
            "The drain seems to have been recently cleaned. You can still smell the faint aroma of poison.",
        ),
        DAVID(
            "David", false, Npcs.DAVID, Tile(2740, 3581, 0), Items.SILVER_BOOK, Items.SILVER_BOOK_1803, Items.DAVIDS_PRINT, "book", Objs.DAVIDS_BARREL,
            Items.CRIMINALS_THREAD_1809, Objs.SPIDERS_NEST, Tile(2740, 3574, 1), "spiders' nest",
            "It looks like a spiders' nest of some kind...",
            "There is a spiders' nest here. You estimate there must be at least a few hundred spiders ready to hatch. It's certainly clear nobody's used poison here.",
            "A faint smell of poison and a few dead spiders is all that remains of the spiders nest.",
        ),
        ELIZABETH(
            "Elizabeth", true, Npcs.ELIZABETH, Tile(2746, 3582, 1), Items.SILVER_NEEDLE, Items.SILVER_NEEDLE_1805, Items.ELIZABETHS_PRINT, "needle", Objs.ELIZABETHS_BARREL,
            Items.CRIMINALS_THREAD_1810, Objs.SINCLAIR_FAMILY_FOUNTAIN, Tile(2747, 3563, 0), "fountain",
            "A fountain with large numbers of insects around the base.",
            "The fountain is swarming with mosquitos. There's a nest of them underneath the fountain.",
            "There are a lot of dead mosquitos around the base of the fountain. A faint smell of poison is in the air, but the water seems clean.",
        ),
        FRANK(
            "Frank", false, Npcs.FRANK, Tile(2742, 3578, 0), Items.SILVER_POT, Items.SILVER_POT_1807, Items.FRANKS_PRINT, "pot", Objs.FRANKS_BARREL,
            Items.CRIMINALS_THREAD_1810, Objs.SINCLAIR_FAMILY_CREST, Tile(2746, 3573, 0), "family crest",
            "The Sinclair Family Crest is hung up here.",
            "It looks like the Sinclair family crest but it is very dirty. You can barely make it out under all of the grime. It's certainly clear nobody's cleaned it recently.",
            "The Sinclair family crest. It's shiny and freshly polished and has a slight smell of poison.",
        ),
    }

    val THREADS = listOf(Items.CRIMINALS_THREAD, Items.CRIMINALS_THREAD_1809, Items.CRIMINALS_THREAD_1810)
    const val DAGGER = Items.CRIMINALS_DAGGER
    const val DUSTED_DAGGER = Items.CRIMINALS_DAGGER_1814
    val DAGGER_TILE = Tile(2746, 3578, 0)
    val POT_TILE = Tile(2747, 3579, 0)
    val WINDOW_TILE = Tile(2748, 3577, 0)
    val SACKS_TILE = Tile(2731, 3582, 0)
    private val FLOUR_TILE = Tile(2733, 3582, 0)

    /** Everything the guard takes at the end. */
    private val EVIDENCE =
        THREADS + Suspect.values().flatMap { listOf(it.silver, it.dusted, it.print) } +
            listOf(DAGGER, DUSTED_DAGGER, Items.UNKNOWN_PRINT, Items.KILLERS_PRINT, Items.PUNGENT_POT, Items.FLYPAPER)

    private val culpritKey = AttributeKey<Int>(persistenceKey = "murder_mystery_culprit")
    private val buyersKey = AttributeKey<Boolean>(persistenceKey = "murder_mystery_buyers")
    private val claimsKey = AttributeKey<Int>(persistenceKey = "murder_mystery_claims")
    private val lieKey = AttributeKey<Boolean>(persistenceKey = "murder_mystery_lie")
    private val threadKey = AttributeKey<Boolean>(persistenceKey = "murder_mystery_thread")

    override val ownSteps: Boolean get() = true

    override val needs = QuestRequirements()

    override val recommendation = Recommendation.combat(3)

    override val reward =
        QuestReward(
            icon = Items.COINS_995,
            xp = listOf(Skills.CRAFTING to 1_406.0),
            items = listOf(Items.COINS_995 to 2_000),
            lines = listOf("3 Quest Points", "1,406 Crafting XP", "2,000 coins"),
        )

    override suspend fun QueueTask.intro(): Boolean = with(MurderTalk) { guardIntro() }

    override val steps =
        listOf(
            QuestStep(
                npc = Npcs.GUARD_812,
                journal = listOf("I should give the ${red("guard")} all three proofs."),
                done = listOf("I proved who murdered Lord Sinclair."),
                place = "the Sinclair Mansion",
                location = GUARD_POST,
                tip = "Bring an empty pot (or a pot of flour) and leave about 16 inventory slots free.",
                talk = { with(MurderTalk) { guard() } },
            ),
        )

    fun onCase(player: Player): Boolean = stage(player) == 1

    /** The murderer of this account, drawn the first time it matters. */
    fun culprit(player: Player): Suspect =
        Suspect.values()[player.attr[culpritKey] ?: Suspect.values().indices.random().also { player.attr[culpritKey] = it }]

    fun hasThread(player: Player): Boolean = player.inventory.contains(culprit(player).thread)

    fun knowsBuyers(player: Player): Boolean = player.attr[buyersKey] == true

    fun heardClaim(player: Player, suspect: Suspect): Unit = player.attr.set(claimsKey, (player.attr[claimsKey] ?: 0) or (1 shl suspect.ordinal))

    fun knowsClaim(player: Player, suspect: Suspect): Boolean = (player.attr[claimsKey] ?: 0) and (1 shl suspect.ordinal) != 0

    fun foundPoisonLie(player: Player): Boolean = player.attr[lieKey] == true

    fun heardBuyers(player: Player) {
        if (!onCase(player) || knowsBuyers(player)) return
        player.attr[buyersKey] = true
        updated(player)
    }

    private fun updated(player: Player) {
        player.message("Your quest journal has been updated: Murder Mystery.")
        QuestHelper.start(player)
    }

    override fun onReset(player: Player) = listOf(culpritKey, buyersKey, claimsKey, lieKey, threadKey).forEach { player.attr.remove(it) }

    // ------------------------------------------------------------------------------------------------ journal and helper

    private fun clue(npc: Int, line: String, place: String, tile: Tile) = QuestStep(npc, listOf(line), emptyList(), place, tile, tip = steps[0].tip)

    override fun helperStep(player: Player, stage: Int): QuestStep? {
        if (stage != 1) return super.helperStep(player, stage)
        val bag = player.inventory
        val culprit = culprit(player)
        val murderPrint = bag.contains(Items.KILLERS_PRINT)
        return when {
            !hasThread(player) -> clue(-1, "Investigate the smashed window of the study for a thread.", "the study", WINDOW_TILE)
            !murderPrint && !bag.contains(DAGGER) && !bag.contains(DUSTED_DAGGER) && !bag.contains(Items.UNKNOWN_PRINT) ->
                clue(-1, "Take the criminal's dagger from the floor of the study.", "the study", DAGGER_TILE)
            !murderPrint && !bag.contains(Items.FLYPAPER) && Suspect.values().none { bag.contains(it.print) } ->
                clue(-1, "Investigate the sacks in the gardener's shed for flypaper (seven pieces).", "the gardener's shed", SACKS_TILE)
            !murderPrint -> clue(
                -1,
                "Put flour on the dagger and the silver items from the six barrels, lift the prints with flypaper and use them on the dagger's print.",
                "the kitchen's flour barrel",
                FLOUR_TILE,
            )
            !knowsBuyers(player) -> clue(Npcs.POISON_SALESMAN, "Ask the Poison Salesman in Seers' Village who bought his poison.", "Seers' Village", SALESMAN_POST)
            !knowsClaim(player, culprit) -> clue(culprit.npc, "Ask ${culprit.label} why the poison was bought.", "the Sinclair Mansion", culprit.npcTile)
            !foundPoisonLie(player) -> clue(-1, "Investigate the ${culprit.place}: was poison really used there?", "the Sinclair Mansion", culprit.spotTile)
            else -> steps[0]
        }
    }

    override fun getObjective(player: Player, stage: Int): QuestStage {
        if (stage != 1) return super.getObjective(player, stage)
        val lines = mutableListOf("Lord Sinclair has been murdered. The ${red("guard")} asked me to", "find out who did it. I need three proofs:")
        lines += if (hasThread(player)) "- I have the thread from the study window." else "- something from the ${red("study")} where he was found;"
        lines += if (player.inventory.contains(Items.KILLERS_PRINT)) "- I have the finger prints of the murderer." else "- whose ${red("finger prints")} are on the dagger;"
        lines += if (foundPoisonLie(player)) "- I know who lied about the poison." else "- who used ${red("poison")}, and on what."
        lines += helperStep(player, stage)?.journal.orEmpty()
        return QuestStage(lines)
    }

    override fun extraDialogue(player: Player, stage: Int, npc: Int): (suspend QueueTask.() -> Unit)? =
        when {
            stage != 1 -> null
            npc == Npcs.GOSSIP -> ({ with(MurderTalk) { gossip() } })
            npc == Npcs.POISON_SALESMAN -> ({ with(MurderTalk) { salesman() } })
            npc in MurderTalk.INHABITANTS -> ({ with(MurderTalk) { inhabitant(npc) } })
            else -> null
        }

    /** The guard and the salesman when the case is closed (false = nothing to say about it). */
    suspend fun afterwards(task: QueueTask, npc: Int): Boolean {
        if (!isFinished(task.player)) return false
        if (npc == Npcs.GUARD_812) with(MurderTalk) { task.guardAfter() } else task.chatNpc("I hear you're pretty smart to have solved the Sinclair Murder!")
        return true
    }

    // ------------------------------------------------------------------------------------------------ the scene

    private const val NOT_ALLOWED = "I need the guards' permission to do that."

    /** The dagger and the pungent pot lie in the study for whoever is on the case and has lost or never had them. */
    fun reveal(player: Player) {
        if (!onCase(player)) return
        if (listOf(DAGGER, DUSTED_DAGGER, Items.UNKNOWN_PRINT, Items.KILLERS_PRINT).none { Possessions.count(player, it) > 0 }) place(player, DAGGER, DAGGER_TILE)
        if (Possessions.count(player, Items.PUNGENT_POT) == 0) place(player, Items.PUNGENT_POT, POT_TILE)
    }

    private fun lying(player: Player, item: Int, tile: Tile): GroundItem? =
        player.world.chunks.get(tile.chunkCoords)?.getEntities<GroundItem>(EntityType.GROUND_ITEM)?.firstOrNull { it.item == item && it.tile.sameAs(tile) && it.isOwnedBy(player) }

    private fun place(player: Player, item: Int, tile: Tile) {
        if (lying(player, item, tile) == null) player.world.spawn(GroundItem(item, 1, tile, player).also { it.publicCycles = Int.MAX_VALUE; it.despawnCycles = 6_000 }) // an hour
    }

    fun pickedUp(player: Player, item: Int): String? =
        when {
            !onCase(player) -> null
            item == DAGGER -> "This knife doesn't seem sturdy enough to have killed Lord Sinclair."
            item == Items.PUNGENT_POT -> "It seems like Lord Sinclair was drinking from this before he died."
            else -> null
        }

    /** The smashed window: the thread, again when it was lost. */
    fun window(player: Player): String {
        if (!onCase(player)) return "You need the guards' permission to do that."
        val thread = culprit(player).thread
        player.message("Some thread seems to have been caught on a loose nail on the window.")
        if (player.inventory.contains(thread)) return "You have already taken the thread."
        if (!player.inventory.hasSpace) return "You don't have enough inventory space."
        player.inventory.add(thread)
        QuestHelper.start(player)
        if (player.attr[threadKey] == true) return "Lucky for you there's some thread left. You should be less careless in future."
        player.attr[threadKey] = true
        return "You take the thread."
    }

    fun gate(player: Player): String =
        if (!onCase(player)) {
            NOT_ALLOWED
        } else {
            "As you approach the gate the guard dog starts barking loudly at you. There is no way an intruder could have committed the murder. It must have been someone the dog knew to get past it quietly."
        }

    fun searchBarrel(player: Player, suspect: Suspect): String {
        if (!onCase(player)) return NOT_ALLOWED
        val bag = player.inventory
        if (bag.contains(suspect.silver) || bag.contains(suspect.dusted) || bag.contains(suspect.print)) return "I already have ${suspect.label}'s ${suspect.thing}."
        if (!bag.hasSpace) return "You don't have enough inventory space."
        bag.add(suspect.silver)
        return "There's something shiny hidden at the bottom. You take ${suspect.label}'s silver ${suspect.thing}."
    }

    suspend fun sacks(task: QueueTask) {
        val player = task.player
        if (!onCase(player)) return player.message(NOT_ALLOWED)
        task.messageBox("There's some flypaper in there. Should I take it?")
        if (task.options("Yes, it might be useful.", "No, I don't see any need for it.") != 1) return
        if (player.inventory.add(Items.FLYPAPER).hasSucceeded()) {
            task.messageBox("You take a piece of fly paper. There is still plenty of fly paper left.")
        } else {
            player.message("You don't have enough inventory space.")
        }
    }

    /** The kitchen's flour barrel works for everybody. */
    fun takeFlour(player: Player) {
        val slot = player.inventory.getItemIndex(Items.EMPTY_POT, skipAttrItems = false)
        if (slot < 0) return player.message("You need something to put the flour in.")
        player.inventory[slot] = Item(Items.POT_OF_FLOUR)
        player.message("You take some flour from the barrel.")
        player.message("There's still plenty of flour left.")
    }

    /** Flour on the murder weapon, the pungent pot or a silver item. */
    fun dust(player: Player, item: Int) {
        val bag = player.inventory
        val flour = bag.getItemIndex(Items.POT_OF_FLOUR, skipAttrItems = false)
        val slot = bag.getItemIndex(item, skipAttrItems = false)
        if (flour < 0 || slot < 0) return
        bag[flour] = Item(Items.EMPTY_POT)
        val suspect = Suspect.values().firstOrNull { it.silver == item }
        when {
            item == Items.PUNGENT_POT -> {
                player.message("You sprinkle a small amount of flour on the strange smelling pot.")
                player.message("The surface isn't shiny enough to take a fingerprint from.")
            }
            item == DAGGER -> {
                bag[slot] = Item(DUSTED_DAGGER)
                player.message("You sprinkle a small amount of flour on the murder weapon.")
                player.message("The murder weapon is now coated with a thin layer of flour.")
            }
            suspect != null -> {
                bag[slot] = Item(suspect.dusted)
                player.message("You sprinkle the flour on ${suspect.label}'s ${suspect.thing}.")
                player.message("The ${suspect.thing} is now coated with a thin layer of flour.")
            }
        }
    }

    /** Flypaper on something floury: the print, and the clean item back. */
    fun lift(player: Player, dusted: Int) {
        val bag = player.inventory
        val paper = bag.getItemIndex(Items.FLYPAPER, skipAttrItems = false)
        val slot = bag.getItemIndex(dusted, skipAttrItems = false)
        if (paper < 0 || slot < 0) return
        val suspect = Suspect.values().firstOrNull { it.dusted == dusted }
        bag[slot] = Item(suspect?.silver ?: DAGGER)
        bag[paper] = Item(suspect?.print ?: Items.UNKNOWN_PRINT)
        player.message("You use the flypaper on the ${if (suspect == null) "floury dagger" else "flour covered ${suspect.thing}"}.")
        player.message("You have a clean impression of ${if (suspect == null) "the murderer" else suspect.label}'s finger prints.")
    }

    /** A suspect's print on the murder weapon's: a match, or that suspect is cleared. The message box, or null for the match. */
    fun compare(player: Player, suspect: Suspect): String? {
        val bag = player.inventory
        val unknown = bag.getItemIndex(Items.UNKNOWN_PRINT, skipAttrItems = false)
        if (unknown < 0 || !bag.contains(suspect.print) || !onCase(player)) return null
        if (suspect == culprit(player)) {
            bag[unknown] = Item(Items.KILLERS_PRINT)
            player.message("The finger prints are an exact match to ${suspect.label}'s.")
            updated(player)
            return null
        }
        bag.remove(suspect.print)
        return "They don't seem to be the same. I guess that clears ${suspect.label} of the crime. You destroy the useless fingerprint."
    }

    /** One of the six places the poison is said to have been used on; the text, and whether it goes in a box. */
    fun investigate(player: Player, suspect: Suspect): Pair<String, Boolean> {
        if (!onCase(player) || !knowsClaim(player, suspect)) return suspect.quiet to false
        if (suspect != culprit(player)) return suspect.used to true
        if (!foundPoisonLie(player)) {
            player.attr[lieKey] = true
            updated(player)
        }
        return suspect.lie to true
    }

    /** The guard takes all the evidence; false when some of it is no longer carried. */
    fun solved(player: Player): Boolean {
        if (!onCase(player) || !hasThread(player) || !foundPoisonLie(player) || !player.inventory.contains(Items.KILLERS_PRINT)) return false
        EVIDENCE.forEach { item -> player.inventory.getItemCount(item).takeIf { it > 0 }?.let { player.inventory.remove(item, it) } }
        listOfNotNull(lying(player, DAGGER, DAGGER_TILE), lying(player, Items.PUNGENT_POT, POT_TILE)).forEach { player.world.remove(it) }
        return true
    }

    override fun onStepDone(player: Player, stage: Int) = onReset(player)
}
