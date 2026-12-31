package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import java.util.concurrent.ThreadLocalRandom

/**
 * SPELER-20261231-18/-19 (owner 'head trophy space kq head wordt niet herkend controleer dit allemaal', 'big shark big swordfish big bass
 * poh hebben we niet in item tool'): the skill hall's trophies from the monster or the water to the wall. A head or big fish has to be
 * stuffed before it can be mounted, and nobody stuffed them: the Taxidermist of Canifis had no words at all, both items carried the same
 * name, and no fishing spot gave a big fish.
 *
 * Her words, prices and "Unstuff" after the donor TSPS-241 `npcs/Taxidermist.plugin.js` (OSRS transcript and rsprox captures; Void and
 * 2009scape have the same lines); the big fish odds are the OSRS Wiki's ("a 1/1,000 chance to receive a big bass in place of a raw
 * bass", swordfish 1/2,500, shark 1/5,000).
 */
object PohTrophies {
    class Trophy(val raw: Int, val stuffed: Int, val stuffedName: String, val price: Int, val lines: List<String>)

    val TROPHIES =
        listOf(
            Trophy(7975, 7982, "Stuffed crawling hand", 1_000, listOf("That's a very fine crawling hand.")),
            Trophy(7976, 7983, "Stuffed cockatrice head", 2_000, listOf("A cockatrice! Beautiful, isn't it? Look at the plumage!")),
            Trophy(7977, 7984, "Stuffed basilisk head", 4_000, listOf("My, he's a scary-looking fellow, isn't he? He'll look good on your wall!")),
            Trophy(7978, 7985, "Stuffed kurask head", 6_000, listOf("A kurask? Splendid! Look at those horns!")),
            Trophy(7979, 7986, "Stuffed abyssal head", 12_000, listOf("Goodness, an abyssal demon!", "See how it's still glowing? I'll have to use some magic to preserve that.")),
            Trophy(7980, 7987, "Stuffed kbd heads", 50_000, listOf("Three?! This must be a King Black Dragon!", "I'll have to get out my heavy duty tools -- this skin's as tough as iron!")),
            Trophy(7981, 7988, "Stuffed kq head", 50_000, listOf("That must be the biggest kalphite I've ever seen!", "Preserving insects is always tricky. I'll have to be careful...")),
            Trophy(7989, 7990, "Stuffed big bass", 1_000, listOf("That's a mighty fine sea bass you've caught there.")),
            Trophy(7991, 7992, "Stuffed big swordfish", 2_500, listOf("Don't point that thing at me!")),
            Trophy(7993, 7994, "Stuffed big shark", 5_000, listOf("That's quite a fearsome shark! You've done everyone a service by removing it from the sea!")),
        )

    val BY_RAW = TROPHIES.associateBy { it.raw }
    val BY_STUFFED = TROPHIES.associateBy { it.stuffed }

    private const val NPC = Npcs.TAXIDERMIST

    private val ORDINARY_FISH =
        setOf(
            Items.RAW_SHRIMPS, Items.RAW_ANCHOVIES, Items.RAW_SARDINE, Items.RAW_SALMON, Items.RAW_TROUT, Items.RAW_COD, Items.RAW_HERRING, Items.RAW_PIKE,
            Items.RAW_MACKEREL, Items.RAW_TUNA, Items.RAW_BASS, Items.RAW_SWORDFISH, Items.RAW_LOBSTER, Items.RAW_SHARK, Items.RAW_MANTA_RAY, Items.RAW_SEA_TURTLE,
            Items.RAW_KARAMBWAN, Items.RAW_MONKFISH, Items.RAW_RAINBOW_FISH, Items.RAW_CRAYFISH, Items.RAW_CAVEFISH, 15270,
        )

    suspend fun talk(task: QueueTask) {
        task.chatNpc("Oh, hello. Have you got something you want preserving?", npc = NPC, facialExpression = FacialExpression.NORMAL)
        when (task.options("Yes please", "Not right now", "What?")) {
            1 -> {
                task.chatPlayer("Yes please.")
                task.chatNpc("Give it to me to look at then.", npc = NPC, facialExpression = FacialExpression.NORMAL)
            }
            2 -> {
                task.chatPlayer("Not right now.", facialExpression = FacialExpression.NORMAL)
                task.chatNpc("Well, you go kill things so I can stuff them, eh?", npc = NPC, facialExpression = FacialExpression.NORMAL)
            }
            3 -> {
                task.chatPlayer("What?", facialExpression = FacialExpression.CONFUSED)
                task.chatNpc("If you bring me a monster head or a very big fish, I can preserve it for you so you can mount it in your house.", npc = NPC, facialExpression = FacialExpression.NORMAL)
                task.chatNpc("I hear there are all sorts of exotic creatures in the Slayer Tower -- I'd like a chance to stuff one of them!", npc = NPC, facialExpression = FacialExpression.NORMAL)
            }
        }
    }

    /** An item used on her: a head or big fish is stuffed for its price, in its own place in the inventory. */
    suspend fun offer(
        task: QueueTask,
        item: Int,
    ) {
        val player = task.player
        val trophy = BY_RAW[item]
        if (trophy == null) {
            when (item) {
                Items.RAW_CHICKEN -> task.chatNpc("Killing a chicken is hardly worth boasting about!", npc = NPC, facialExpression = FacialExpression.NORMAL)
                in ORDINARY_FISH -> {
                    task.chatNpc("That's a pretty ordinary fish, isn't it? Not really worth preserving.", npc = NPC, facialExpression = FacialExpression.NORMAL)
                    task.chatPlayer("You should have seen the one that got away!", facialExpression = FacialExpression.SAD)
                }
                else -> task.chatNpc("Don't be silly, I can't preserve that!", npc = NPC, facialExpression = FacialExpression.LAUGH)
            }
            return
        }
        trophy.lines.forEach { task.chatNpc(it, npc = NPC, facialExpression = FacialExpression.SHOCK) }
        task.chatNpc("I can preserve that for you for ${"%,d".format(java.util.Locale.US, trophy.price)} coins.", npc = NPC, facialExpression = FacialExpression.NORMAL)
        if (player.inventory.getItemCount(Items.COINS_995) < trophy.price) {
            task.chatPlayer("Maybe another time.", facialExpression = FacialExpression.SAD)
            return
        }
        if (task.options("Yes please", "No thanks") != 1) {
            task.chatPlayer("No thanks.", facialExpression = FacialExpression.NORMAL)
            task.chatNpc("All right, come back if you change your mind, eh?", npc = NPC, facialExpression = FacialExpression.NORMAL)
            return
        }
        task.chatPlayer("Yes please.")
        if (!stuff(player, trophy)) return
        task.chatNpc("There you go!", npc = NPC)
    }

    /** Takes the price and turns one raw trophy into its stuffed copy; false when either is no longer there. */
    internal fun stuff(
        player: Player,
        trophy: Trophy,
    ): Boolean {
        val slot = player.inventory.rawItems.indexOfFirst { it?.id == trophy.raw }
        if (slot < 0 || player.inventory.getItemCount(Items.COINS_995) < trophy.price) return false
        if (!player.inventory.remove(Items.COINS_995, trophy.price).hasSucceeded()) return false
        player.inventory[slot] = gg.rsmod.game.model.item.Item(trophy.stuffed)
        return true
    }

    /** "Unstuff" on a stuffed trophy (OSRS inventory option). */
    suspend fun unstuff(
        task: QueueTask,
        trophy: Trophy,
    ) {
        val player = task.player
        val title = "Re-stuffing it will cost ${"%,d".format(java.util.Locale.US, trophy.price)} coins."
        if (task.options("Remove the stuffing.", "Cancel", title = title) != 1) return
        val slot = player.inventory.rawItems.indexOfFirst { it?.id == trophy.stuffed }
        if (slot < 0) return
        player.inventory[slot] = gg.rsmod.game.model.item.Item(trophy.raw)
        task.itemMessageBox("You carefully unstuff it.", item = trophy.raw)
    }

    // ---- the mounted heads that talk ----

    private const val KURASK_HEAD = 13484
    private const val KQ_HEAD = 13487
    private const val KURASK_NPC = 1608
    private const val KQ_NPC = 1158

    /** "Talk-to" on a mounted head (TSPS-241 Trophies.Construction.js, OSRS transcripts); false = this head says nothing. */
    fun talkToHead(
        player: Player,
        loc: Int,
    ): Boolean {
        when (loc) {
            KURASK_HEAD -> player.queue { chatNpc("I KILL YOU!!!", npc = KURASK_NPC, facialExpression = FacialExpression.ANGRY) }
            KQ_HEAD -> player.queue { kqHead(this) }
            else -> return false
        }
        return true
    }

    private suspend fun kqHead(task: QueueTask) {
        val player = task.player
        suspend fun queen(text: String) = task.chatNpc(text, npc = KQ_NPC, facialExpression = FacialExpression.NONE)
        // DIARIES-OSRS Desert elite 4 (OSRS Wiki: "Speak to the KQ head in your POH"); only in your own house.
        if (PlayerHouse.ownsHouseAt(player)) gg.rsmod.plugins.content.diaries.Diaries.event(player, "poh_talk:kq head")
        queen("Soft-thing! How dare you approach the queen of the kalphite?")
        task.chatPlayer("I killed you, remember?", facialExpression = FacialExpression.NORMAL)
        queen("Yes, you killed this queen, but by now another will have risen up! One kalphite may die but the hive goes on!")
        queen("The kalphite race grows stronger every day, and our young feed on the blood of the soft-things that invade from above!")
        queen("Someday we will overrun the world again and all soft creatures will die. But we will reserve the worst fate for those who have killed a queen and hung her head in their house.")
        queen("We will lay our eggs in your brain and you will not die until it explodes and a million kalphite emerge to make a grand hive of all the world!")
        if (task.options("You don't scare me!", "Please don't kill me!") == 1) {
            task.chatPlayer("You don't scare me!", facialExpression = FacialExpression.ANGRY)
            queen("Your pitiful misplaced confidence is irrelevant. You will all die!")
        } else {
            task.chatPlayer("Please don't kill me!", facialExpression = FacialExpression.SAD)
            queen("Ha ha ha! It is too late for pleading now, pathetic mammal! Your fate is sealed!")
        }
    }

    // ---- big fish ----

    private class Big(val item: Int, val oneIn: Int, val label: String)

    private val BIG = mapOf(Items.RAW_BASS to Big(7989, 1_000, "bass"), Items.RAW_SWORDFISH to Big(7991, 2_500, "swordfish"), Items.RAW_SHARK to Big(7993, 5_000, "shark"))

    /** The big fish this catch of [rawFish] turns into, or null for the usual fish. */
    fun rollBigFish(
        rawFish: Int,
        random: (Int) -> Int = { ThreadLocalRandom.current().nextInt(it) },
    ): Int? = BIG[rawFish]?.takeIf { random(it.oneIn) == 0 }?.item

    /** Gives the big fish in place of the raw one (on the floor when the inventory is full). */
    fun giveBigFish(
        player: Player,
        big: Int,
    ) {
        player.message("You catch an enormous ${BIG.values.first { it.item == big }.label}!")
        if (!player.inventory.add(big, 1).hasSucceeded()) player.world.spawn(GroundItem(big, 1, player.tile, player))
    }
}
