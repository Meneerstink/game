package gg.rsmod.plugins.content.items

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.messageBox
import gg.rsmod.plugins.api.ext.optionText
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport

/**
 * DIARIES-OSRS 61-65 + the enchanted lyre itself (OSRS Wiki "Enchanted lyre", "Enchanted lyre(i)", "Fossegrimen", "Transcript:Fossegrimen",
 * read 25-12-2026): after The Fremennik Trials a fish on the Fossegrimen's altar charges a lyre - raw shark 2, raw manta ray 3, raw sea
 * turtle 4, raw bass 2 with a worn ring of charos(a), one more with the easy Fremennik diary. Playing it teleports to Rellekka, with the
 * hard diary also to Waterbirth Island and with the elite diary to Jatizso and Neitiznot; the last charge leaves a plain lyre.
 * The permanent enchantment asks for 1,000 of each of the four fish (800 / 600 / 400 / 200 with the easy / medium / hard / elite diary),
 * handed in over as many visits as you like, noted or not.
 * ADAPTED: this cache has no "Enchanted lyre(i)"; the permanent one is the "Enchanted lyre" without a number, which never wears out for a
 * player who made the offering. The altar has no option here: use the lyre or a fish on it.
 */
object EnchantedLyre {
    /** Index = charges - 1. */
    val CHARGED =
        listOf(Items.ENCHANTED_LYRE_1, Items.ENCHANTED_LYRE_2, Items.ENCHANTED_LYRE_3, Items.ENCHANTED_LYRE_4, Items.ENCHANTED_LYRE_5, Items.ENCHANTED_LYRE_6)
    const val PERMANENT = Items.ENCHANTED_LYRE

    enum class Fish(val raw: Int, val noted: Int, val charges: Int, val label: String) {
        SHARK(Items.RAW_SHARK, Items.RAW_SHARK_NOTED, 2, "raw shark"),
        MANTA_RAY(Items.RAW_MANTA_RAY, Items.RAW_MANTA_RAY_NOTED, 3, "raw manta ray"),
        SEA_TURTLE(Items.RAW_SEA_TURTLE, Items.RAW_SEA_TURTLE_NOTED, 4, "raw sea turtle"),
        BASS(Items.RAW_BASS, Items.RAW_BASS_NOTED, 2, "raw bass"),
    }

    private val OFFERED = Fish.values().associateWith { AttributeKey<Int>(persistenceKey = "lyre_offered_${it.name.lowercase()}") }
    private val UNLOCKED = AttributeKey<Boolean>(persistenceKey = "lyre_permanent")

    class Destination(val name: String, val tile: Tile, val tier: Int)

    /** The Wiki's teleport table; the number = the Fremennik diary tier that opens it. */
    val DESTINATIONS =
        listOf(
            Destination("Rellekka", Tile(2662, 3644), 0),
            Destination("Waterbirth Island", Tile(2551, 3755), 3),
            Destination("Jatizso", Tile(2409, 3809), 4),
            Destination("Neitiznot", Tile(2336, 3802), 4),
        )

    fun tier(player: Player): Int = Diaries.claimed(player, Diary.FREMENNIK)

    fun destinations(player: Player): List<Destination> = DESTINATIONS.filter { tier(player) >= it.tier }

    /** Fish of each kind the permanent enchantment takes. */
    fun required(tier: Int): Int = if (tier <= 0) 1000 else 1000 - 200 * tier.coerceAtMost(4)

    fun permanent(player: Player): Boolean = player.attr[UNLOCKED] == true

    fun stillNeeded(player: Player, fish: Fish): Int = maxOf(0, required(tier(player)) - (player.attr[OFFERED.getValue(fish)] ?: 0))

    fun charges(player: Player, fish: Fish): Int = fish.charges + if (tier(player) >= 1) 1 else 0

    /**
     * Fremennik sea boots, "Contact the Fossegrimen" (RuneScape Wiki 18-02-2012): "remotely contact the Fossegrimen to recharge the
     * Enchanted lyre, receiving one less charge than normal" - the best fish in the pack, one charge below the plain altar's.
     */
    suspend fun contact(task: QueueTask) {
        val player = task.player
        val fish = Fish.values().sortedByDescending { it.charges }.firstOrNull { player.inventory.contains(it.raw) }
        val answer = if (fish == null) "You have no fish with you to offer me." else offerOne(player, fish, fish.charges - 1)
        task.chatNpc(answer, npc = Npcs.FOSSEGRIMEN)
    }

    /** One fish and a plain lyre become a charged one; the message when it cannot be done. */
    fun offerOne(player: Player, fish: Fish, charges: Int = charges(player, fish)): String {
        val inventory = player.inventory
        if (!inventory.contains(fish.raw)) return "You do not have a ${fish.label} to offer."
        if (fish == Fish.BASS && !player.equipment.contains(Items.RING_OF_CHAROS_A)) return "A raw bass? You should know that is not a worthy offering, outerlander."
        val slot = inventory.getItemIndex(plain(player) ?: return NO_LYRE, skipAttrItems = false)
        if (!inventory.remove(fish.raw).hasSucceeded()) return NO_LYRE
        inventory[slot] = gg.rsmod.game.model.item.Item(CHARGED[charges - 1])
        player.message("Your lyre is now enchanted. You can use it to teleport to Rellekka.")
        player.message("When the enchantment wears off you will need to re-enchant it.")
        return "I offer you this enchantment for your worthy offering."
    }

    /** The lyre the altar can enchant: a strung one, or the quest's enchanted one that has no charges. */
    private fun plain(player: Player): Int? =
        listOf(Items.LYRE, PERMANENT).firstOrNull { player.inventory.contains(it) && !(it == PERMANENT && permanent(player)) }

    const val NO_LYRE = "You do not have a lyre with you that I can enchant. It must have been strung, but it cannot bear any existing enchantment."

    /** Hands in every fish the permanent enchantment still needs, noted ones first; true when at least one was taken. */
    fun offerAll(player: Player): Boolean {
        var taken = 0
        for (fish in Fish.values()) {
            for (id in intArrayOf(fish.noted, fish.raw)) {
                val amount = minOf(stillNeeded(player, fish), player.inventory.getItemCount(id))
                if (amount <= 0) continue
                val removed = player.inventory.remove(id, amount).completed
                player.attr[OFFERED.getValue(fish)] = (player.attr[OFFERED.getValue(fish)] ?: 0) + removed
                taken += removed
            }
        }
        if (Fish.values().all { stillNeeded(player, it) == 0 }) player.attr[UNLOCKED] = true
        return taken > 0
    }

    /** The favour once earned: a plain lyre becomes the permanent one. */
    fun bless(player: Player): Boolean {
        val slot = player.inventory.getItemIndex(Items.LYRE, skipAttrItems = false)
        if (!permanent(player) || slot == -1) return false
        player.inventory[slot] = gg.rsmod.game.model.item.Item(PERMANENT)
        return true
    }

    /** What is left of a lyre that was played: one charge less, a plain lyre after the last, the permanent one stays. */
    fun after(lyre: Int): Int = if (lyre == PERMANENT) PERMANENT else CHARGED.getOrNull(CHARGED.indexOf(lyre) - 1) ?: Items.LYRE

    fun teleports(player: Player, lyre: Int): Boolean = lyre in CHARGED || lyre == PERMANENT && permanent(player)

    suspend fun play(task: QueueTask, lyre: Int) {
        val player = task.player
        val open = destinations(player)
        val destination =
            if (open.size == 1) {
                open.first()
            } else {
                open.getOrNull(task.options(*open.map { it.name }.toTypedArray(), "Nowhere.", title = "Where would you like to teleport to?") - 1) ?: return
            }
        player.canTeleport(TeleportType.LYRE) {
            val slot = player.inventory.getItemIndex(lyre, skipAttrItems = false)
            if (slot == -1) return@canTeleport
            if (after(lyre) != lyre) player.inventory[slot] = gg.rsmod.game.model.item.Item(after(lyre))
            player.queue(TaskPriority.STRONG) { player.teleport(destination.tile, TeleportType.LYRE) }
        }
    }

    private fun list(count: (Fish) -> Int): String = Fish.values().map { "${count(it)} ${it.label}" }.let { it.dropLast(1).joinToString() + " and " + it.last() }

    /** OSRS Wiki "Transcript:Fossegrimen". */
    suspend fun talk(task: QueueTask) {
        val player = task.player
        val npc = Npcs.FOSSEGRIMEN
        if (permanent(player)) {
            task.chatNpc(if (bless(player)) "I offer you this enchantment as you have earned my favour." else NO_LYRE, npc = npc)
            return
        }
        task.chatNpc("What can I do for you?", npc = npc)
        task.chatPlayer("I hear that I can present you with an offering and you will enchant my lyre for me.")
        task.chatNpc("This is true. For a simple enchantment, you may place an offering on my Altar. Can I help you with anything else?", npc = npc)
        when (task.options("Present offering of a single fish.", "Ask about a permanent lyre enchantment.", "Nothing.")) {
            1 -> {
                val choice = task.options(*Fish.values().map { it.label.replaceFirstChar(Char::uppercase) + "." }.toTypedArray())
                Fish.values().getOrNull(choice - 1)?.let { answer(task, offerOne(player, it)) }
            }
            2 -> permanentTalk(task)
            3 -> {
                task.chatPlayer("Nothing, sorry.")
                task.chatNpc("Do not summon me for idle conversation! Come back when you have an offering.", npc = npc)
            }
        }
    }

    suspend fun answer(task: QueueTask, text: String) {
        if (text.startsWith("You do not have a raw")) task.messageBox(text) else task.chatNpc(text, npc = Npcs.FOSSEGRIMEN)
        if (text.startsWith("A raw bass?")) task.chatPlayer("Yes, you're right - I'll find something more worthy of you.")
    }

    suspend fun permanentTalk(task: QueueTask) {
        val player = task.player
        val npc = Npcs.FOSSEGRIMEN
        task.chatPlayer("Can you enchant my lyre so that the enchantment will never fade?")
        task.chatNpc("If the offering is great enough, I would be happy to offer you such a powerful enchantment.", npc = npc)
        task.chatNpc("Depending on your familiarity of the area, I will require less of an offering.", npc = npc)
        val tier = tier(player)
        val next = listOf("easy", "medium", "hard", "elite").getOrNull(tier)
        task.chatNpc(
            "But for you, I would have you offer me ${list { required(tier) }.replace("${required(tier)} ", "").let { "${required(tier)} $it" }}." +
                if (next == null) "" else " But if you had completed the Fremennik $next diary, it would have been ${required(tier + 1)}.",
            npc = npc,
        )
        task.chatNpc("You still need to offer me ${list { stillNeeded(player, it) }}.", npc = npc)
        when (task.optionText(listOf("Present offering.", "Goodbye."))) {
            "Present offering." -> {
                task.messageBox("You present your offering.")
                val some = offerAll(player)
                when {
                    permanent(player) -> {
                        task.chatNpc(
                            "You have given me a worthy offering, and I will bestow my enchantment whenever you bring me a suitable lyre. I regret I cannot return " +
                                "any of your fish in future, even if you become closer to the Fremenniks.",
                            npc = npc,
                        )
                        if (bless(player)) task.chatNpc("I offer you this enchantment as you have earned my favour.", npc = npc)
                    }
                    some -> task.chatNpc("Many thanks for your offering. You still need to offer me ${list { stillNeeded(player, it) }}.", npc = npc)
                    else -> task.chatNpc("While I appreciate the thought of offering me fish, I am afraid I am unable to use the air you have offered me.", npc = npc)
                }
            }
            "Goodbye." -> {
                task.chatPlayer("I will come back when I have an offering worthy of this power. Goodbye.")
                task.chatNpc("Farewell then.", npc = npc)
            }
        }
    }
}
