package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.itemMessageBox
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems
import gg.rsmod.plugins.content.mechanics.ownership.Possessions

/**
 * QUEST-LAMP (owner 22-12-2026): the Combat Tutors in Lumbridge hold the quest items of quests that were completed by a combat bracket or
 * a quest lamp. OSRS Wiki "Deadman: Annihilation": they "can be reclaimed indefinitely from the Combat tutors in Lumbridge, except for:
 * Iban's staff, Crystal shield, Crystal bow, which can only be obtained once".
 */
object TutorQuestItems {
    /**
     * [once] = never again after the first claim. An item that can be traded here must be [once] (TutorQuestItemsTests), or the tutors would
     * be a free supply of it. [variants] = other forms that count as owning it.
     */
    class Claim(val key: Int, val item: Int, val quest: String, val once: Boolean = false, val variants: Set<Int> = emptySet())

    /** [Claim.key] is saved for the [Claim.once] items: never renumber. */
    val CLAIMS: List<Claim> by lazy {
        listOfNotNull(
            Claim(0, Items.GHOSTSPEAK_AMULET, "The Restless Ghost", variants = setOf(Items.GHOSTSPEAK_AMULET_4250)),
            Claim(1, Items.MAGIC_SECATEURS, "Fairy Tale I - Growing Pains"),
            Claim(2, Items.SILVER_SICKLE_B, "Nature Spirit"),
            Claim(3, Items.DRUID_POUCH, "Nature Spirit"),
            Claim(4, Items.SEAL_OF_PASSAGE, "Lunar Diplomacy"),
            Claim(5, Items.HELM_OF_NEITIZNOT, "The Fremennik Isles", once = true),
            Claim(6, Items.IBANS_STAFF, "Underground Pass", once = true, variants = setOf(Items.IBANS_STAFF_1410)),
            Claim(7, Items.CRYSTAL_BOW_OSRS, "Roving Elves", once = true, variants = setOf(Items.CRYSTAL_BOW_OSRS_INACTIVE)),
            Claim(8, Items.CRYSTAL_SHIELD_FULL, "Roving Elves", once = true),
            Claim(9, Items.GNOME_AMULET, "Tree Gnome Village"),
            Claim(10, Items.MSPEAK_AMULET, "Monkey Madness"),
            Claim(11, Items.MONKEY_GREEGREE, "Monkey Madness"),
            Claim(25, Items.NINJA_MONKEY_GREEGREE, "Monkey Madness", variants = setOf(Items.NINJA_MONKEY_GREEGREE_4025)),
            Claim(12, Items.CRYSTAL_SAW, "The Eyes of Glouphrie"),
            Claim(13, DmmItems.ROYAL_SEED_POD, "Monkey Madness II"),
            Claim(14, Items.CAMULET, "Enakhra's Lament"),
            Claim(15, Items.CATSPEAK_AMULET, "Icthlarin's Little Helper"),
            Claim(16, Items.KERIS, "Contact!", variants = setOf(Items.KERIS_P, Items.KERIS_P_10583, Items.KERIS_P_10584)),
            KERIS_PARTISAN?.let { Claim(17, it, "Beneath Cursed Sands") },
            CIRCLET_OF_WATER?.let { Claim(18, it, "Beneath Cursed Sands") },
            Claim(19, Items.DRAKANS_MEDALLION, "A Taste of Hope"),
            Claim(20, Items.STEEL_KEY_RING, "One Small Favour"),
            Claim(21, Items.DOCTORS_HAT, "A Tail of Two Cats"),
            Claim(22, Items.NURSE_HAT, "A Tail of Two Cats"),
            Claim(23, Items.MOUSE_TOY, "A Tail of Two Cats"),
            Claim(24, Items.SHADOW_SWORD, "The General's Shadow"),
        )
    }

    private val CLAIMED = AttributeKey<Int>(persistenceKey = "tutor_quest_items_once")

    /** What a tutor would hand over now: unlocked by a bracket or storyline, not owned anywhere, and not already claimed when [Claim.once]. */
    fun waiting(player: Player): List<Claim> {
        if (!QuestBrackets.applies(player)) return emptyList()
        val unlocked = QuestBrackets.unlockedSlots(player)
        val claimed = player.attr[CLAIMED] ?: 0
        return CLAIMS.filter {
            QuestBrackets.slot(it.quest) in unlocked && !(it.once && claimed and (1 shl it.key) != 0) && !Possessions.owns(player, it.variants + it.item)
        }
    }

    /**
     * The tutors give [itemId] back to [player] for free every time it is lost. A PvP killer then gets no coins for it
     * (UntradeableDeathProtection.splitPvp): two friends could otherwise kill each other for the same free Keris partisan over and over.
     */
    fun freeAgain(player: Player, itemId: Int): Boolean =
        CLAIMS.any { !it.once && (it.item == itemId || itemId in it.variants) && QuestBrackets.applies(player) && QuestBrackets.slot(it.quest) in QuestBrackets.unlockedSlots(player) }

    /** Hands over everything [waiting]; a full inventory goes on to the bank. Returns the items given. */
    fun claim(player: Player): List<Claim> {
        val items = waiting(player)
        items.forEach {
            if (it.once) player.attr[CLAIMED] = (player.attr[CLAIMED] ?: 0) or (1 shl it.key)
            FoundationRewards.grant(player, it.item, 1)
        }
        return items
    }

    /** OSRS Deadman: Armageddon, said when an unlock leaves items with the tutors. */
    const val HOLDING = "Talk to any Combat Tutor in Lumbridge to receive the <col=ef1020>quest items</col> they are holding for you."

    const val OPTION = "Do you have any quest items for me?"

    suspend fun talk(task: QueueTask) {
        val player = task.player
        task.chatPlayer(OPTION)
        if (!QuestBrackets.applies(player)) {
            task.chatNpc("I only keep the items of quests that were completed for you. Your account did its own quests.")
            return
        }
        val lamps = StorylineLamps.giveMissing(player)
        val items = claim(player)
        if (lamps == 0 && items.isEmpty()) {
            task.chatNpc("I'm not holding anything for you right now. Come back when a new combat bracket or a quest lamp has completed more quests.")
            return
        }
        val names = items.map { player.world.definitions.get(gg.rsmod.game.fs.def.ItemDef::class.java, it.item).name } + List(minOf(lamps, 1)) { "Quest lamp" }
        val shown = names.take(4).joinToString(", ") + if (names.size > 4) " and ${names.size - 4} more" else ""
        task.itemMessageBox("The tutor hands you: $shown.", item = items.firstOrNull()?.item ?: Items.QUEST_LAMP)
        task.chatNpc("If you lose any of these, come back to me.")
        if (items.any { it.once }) task.chatNpc("Iban's staff, the crystal bow and shield and the helm of Neitiznot I can only give you once, so take good care of those.")
    }
}
