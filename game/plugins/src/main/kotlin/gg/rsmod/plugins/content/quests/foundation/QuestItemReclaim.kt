package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.plugins.api.ext.takeCoins
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.itemMessageBox
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.mechanics.deadman.items.DmmItems
import gg.rsmod.plugins.content.mechanics.ownership.Possessions
import gg.rsmod.plugins.content.quests.QuestStatus

/**
 * Owner 22-12-2026 ("andere quest items wij willen alle quest npcs op hun juiste locatie", "laten we osrs deadman volgen"): the real quest
 * npc gives a lost quest item back after the quest, for the price on the item's OSRS Wiki page. Works for every account that has the quest,
 * next to the Combat Tutors ([TutorQuestItems]). Father Urhney, Mawnis, Brimstail and Ilfeen have their own dialogue.
 *
 * Where OSRS uses something this map does not have: Osman also sells for Selim (not in the 667 cache), and Filliman hands over what lies in
 * the Nature Grotto (druid pouch) and in the Myreque crate (blessed sickle). The Dark Mage's price is his repair of the broken staff.
 */
object QuestItemReclaim {
    class Offer(val npc: Int, val item: Int, val quest: String, val price: Int = 0, val variants: Set<Int> = emptySet())

    val OFFERS: List<Offer> by lazy {
        listOfNotNull(
            Offer(Npcs.MALIGNIUS_MORTIFER, Items.MAGIC_SECATEURS, "Fairy Tale I - Growing Pains", 40_000),
            Offer(Npcs.FILLIMAN_TARLOCK, Items.SILVER_SICKLE_B, "Nature Spirit"),
            Offer(Npcs.FILLIMAN_TARLOCK, Items.DRUID_POUCH, "Nature Spirit", variants = setOf(Items.DRUID_POUCH_2958)),
            Offer(Npcs.NATURE_SPIRIT, Items.SILVER_SICKLE_B, "Nature Spirit"),
            Offer(Npcs.NATURE_SPIRIT, Items.DRUID_POUCH, "Nature Spirit", variants = setOf(Items.DRUID_POUCH_2958)),
            Offer(Npcs.BRUNDT_THE_CHIEFTAIN, Items.SEAL_OF_PASSAGE, "Lunar Diplomacy"),
            Offer(Npcs.DARK_MAGE, Items.IBANS_STAFF, "Underground Pass", 200_000, setOf(Items.IBANS_STAFF_1410)),
            Offer(Npcs.KING_BOLREN, Items.GNOME_AMULET, "Tree Gnome Village"),
            Offer(Npcs.ZOOKNOCK, Items.MSPEAK_AMULET, "Monkey Madness"),
            Offer(Npcs.ZOOKNOCK, Items.MONKEY_GREEGREE, "Monkey Madness"),
            // AUDIT-2612: the greegree of the agility course; OSRS has Zooknock make it from ninja monkey bones, which nobody drops here (ADAPTED).
            Offer(Npcs.ZOOKNOCK, Items.NINJA_MONKEY_GREEGREE, "Monkey Madness", variants = setOf(Items.NINJA_MONKEY_GREEGREE_4025)),
            Offer(Npcs.KING_NARNODE_SHAREEN, DmmItems.ROYAL_SEED_POD, "Monkey Madness II"),
            Offer(Npcs.LAZIM, Items.CAMULET, "Enakhra's Lament"),
            Offer(Npcs.SPHINX, Items.CATSPEAK_AMULET, "Icthlarin's Little Helper"),
            Offer(Npcs.OSMAN, Items.KERIS, "Contact!", 20_000, setOf(Items.KERIS_P, Items.KERIS_P_10583, Items.KERIS_P_10584)),
            KERIS_PARTISAN?.let { Offer(Npcs.OSMAN, it, "Beneath Cursed Sands", 60_000) },
            CIRCLET_OF_WATER?.let { Offer(Npcs.HIGH_PRIEST_1986, it, "Beneath Cursed Sands", 10_000) },
            Offer(Npcs.KAEL_FORSHAW_7675, Items.DRAKANS_MEDALLION, "A Taste of Hope"),
            Offer(Npcs.YANNI_SALIKA, Items.STEEL_KEY_RING, "One Small Favour", 500),
            Offer(Npcs.APOTHECARY, Items.DOCTORS_HAT, "A Tail of Two Cats"),
            Offer(Npcs.APOTHECARY, Items.NURSE_HAT, "A Tail of Two Cats"),
            Offer(Npcs.BOB_2635, Items.MOUSE_TOY, "A Tail of Two Cats"),
            Offer(GENERALS_SHADOW_GHOST, Items.SHADOW_SWORD, "The General's Shadow"),
        )
    }

    /** The friendly ghost of The General's Shadow (667 cache npc 5572 "Ghost", between the quest's Sin Seer and Bouncer). */
    const val GENERALS_SHADOW_GHOST = 5572

    /** What [npc] can give back to [player] now: the quest is done and the item is nowhere in the player's possession. */
    fun lost(player: Player, npc: Int): List<Offer> =
        OFFERS.filter { it.npc == npc && QuestStatus.isCompleted(player, it.quest) && !Possessions.owns(player, it.variants + it.item) }

    /** What [player] pays to get [itemId] back from its quest npc, or null when no npc gives it back to them. */
    fun price(player: Player, itemId: Int): Int? =
        OFFERS.firstOrNull { (it.item == itemId || itemId in it.variants) && QuestStatus.isCompleted(player, it.quest) }?.price

    /** True when the talk was about a lost item; false = the npc's normal talk goes on. */
    suspend fun talk(task: QueueTask, npc: Int): Boolean {
        val player = task.player
        val lost = lost(player, npc).take(4)
        if (lost.isEmpty()) return false
        fun name(offer: Offer) = player.world.definitions.get(ItemDef::class.java, offer.item).name.lowercase()
        val labels = lost.map { "I've lost my ${name(it)}." } + "Something else."
        val offer = lost.getOrNull(task.options(*labels.toTypedArray()) - 1) ?: return false
        task.chatPlayer("I've lost my ${name(offer)}.")
        if (offer.price > 0) {
            val price = "%,d".format(offer.price)
            task.chatNpc("I can get you another one for $price coins.")
            if (task.options("Pay $price coins.", "No, thanks.") != 1) return true
            if (player.inventory.getItemCount(Items.COINS_995) < offer.price || !player.takeCoins(offer.price, assureFullRemoval = true).hasSucceeded()) {
                task.chatNpc("You don't have enough coins with you.")
                return true
            }
        } else {
            task.chatNpc("Not to worry, here is another one.")
        }
        FoundationRewards.grant(player, offer.item, 1)
        task.itemMessageBox("You receive your ${name(offer)}.", item = offer.item)
        return true
    }
}
