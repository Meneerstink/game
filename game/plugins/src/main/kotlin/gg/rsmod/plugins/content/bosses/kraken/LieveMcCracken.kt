package gg.rsmod.plugins.content.bosses.kraken

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.items.osrs.PoweredStaves
import gg.rsmod.plugins.content.items.osrs.PoweredStaves.Staff

/** Lieve McCracken at the mouth of the Kraken Cove: her talk, and ten kraken tentacles for an enhanced trident. Text: OSRS transcript. */
object LieveMcCracken {
    const val NPC = 7412
    val TILE = Tile(2280, 3609)
    val TENTACLES = AttributeKey<Int>(persistenceKey = "lieve_kraken_tentacles")
    private const val NEEDED = KrakenRules.TENTACLES_NEEDED
    private val ENHANCED = mapOf(Staff.SEAS to Staff.SEAS_E, Staff.SWAMP to Staff.SWAMP_E)
    private val ALREADY = setOf(Staff.SEAS_E, Staff.SWAMP_E, Staff.SEAS_E_O, Staff.SWAMP_E_O)

    private suspend fun QueueTask.lieve(vararg lines: String) { for (line in lines) chatNpc(line, npc = BossIds.npc(NPC)!!) }

    private enum class Topic(val line: String) {
        EARLY("Bit early to be drinking, isn't it?"), WHO("Who are you?"), CAVE("So, what's in the cave?"),
        TRIDENTS("Let's talk about tridents."), LEAVE("I'll be, heh, leaving you now..."),
    }

    suspend fun talk(it: QueueTask) = with(it) {
        lieve("*hic* G'day! Do ya... ... well, do ya need any help with yer trident? *buuurrrp*")
        var menu = listOf(Topic.EARLY, Topic.WHO, Topic.CAVE, Topic.TRIDENTS, Topic.LEAVE)
        while (true) {
            val topic = menu.getOrNull(options(*menu.map { it.line }.toTypedArray()) - 1) ?: return@with
            chatPlayer(topic.line)
            menu = when (topic) {
                Topic.EARLY -> {
                    lieve("Why?! What time *hic* is it?")
                    chatPlayer("Hmm, I've no idea.")
                    lieve("I can drink to that!")
                    listOf(Topic.WHO, Topic.CAVE, Topic.TRIDENTS, Topic.LEAVE)
                }
                Topic.WHO -> {
                    lieve("What!? Why I'm the infamous pirate Lieve McCracken! You've not heard of me?")
                    chatPlayer("Hmm, can't say I have.")
                    lieve("I'm wanted in several *hic* kingdoms - murder, armed robbery and even *hic* flag desecration!")
                    chatPlayer("Shouldn't you be in hiding?")
                    lieve("I'm sorry, but *hic* do ya see anyone here?")
                    chatPlayer("I guess you could call this hiding. If you're some famous pirate, where's you ship?")
                    lieve("*hic* My last expedition didn't end too well for my boat... or crew *hic*.")
                    listOf(Topic.CAVE, Topic.EARLY, Topic.TRIDENTS, Topic.LEAVE)
                }
                Topic.CAVE -> {
                    lieve("The fruits o' my labour... and some waterfiends, those were a surprise *hic* to be sure, but a welcome one.")
                    chatPlayer("Umm, fruits?")
                    lieve("Oh, not *hic* actual fruits, silly! A relative o' mine wanted a cave full o' Krakens, so here *hic* I am.")
                    chatPlayer("And why are you so drunk?")
                    lieve("Well, the Krakens destroyed m' ship, killed m' crew, the rum it's... all I 'ave left.")
                    chatPlayer("Sorry about that, so... Can I kill some Krakens?")
                    lieve("If you've been assigned some by a slayer master, I don't see *hic* why not.")
                    chatPlayer("And if I havn't been?")
                    lieve("Then ya can leave m' Krakens *hic* alone.")
                    chatPlayer("Umm... ok then.")
                    listOf(Topic.WHO, Topic.EARLY, Topic.TRIDENTS, Topic.LEAVE)
                }
                Topic.TRIDENTS -> {
                    tridents()
                    listOf(Topic.CAVE, Topic.WHO, Topic.LEAVE)
                }
                Topic.LEAVE -> { lieve("Wow, so original."); return@with }
            }
        }
    }

    private suspend fun QueueTask.tridents() {
        val stored = stored(player)
        val offer = "If ya brings me a trident, I can enhance it for ya. It'll store 20,000 charges, not just 2,500."
        when {
            stored == 0 -> lieve("$offer But I wants payin' fer the job.",
                "Give me 10 kraken tentacles first. I'll hold onto 'em for ya. Then ya can bring me a trident to enhance, an' I'll get to work for ya.")
            stored < NEEDED -> lieve("$offer Ya brought me ${KrakenRules.tentacles(stored)} so far, but I'll want 10 of 'em to do the job.",
                "Just pass me ${KrakenRules.more(NEEDED - stored)}, then give me yer trident an' I'll get to work for ya.")
            else -> lieve("$offer Ya brought me ${KrakenRules.tentacles(stored)}; I'll use up 10 of 'em to do the job.",
                "Just pass me yer trident an' I'll get to work for ya.")
        }
    }

    // ------------------------------------------------------------------ items on her

    fun stored(player: Player): Int = player.attr[TENTACLES] ?: 0

    suspend fun give(it: QueueTask, slot: Int) = with(it) {
        val item = player.inventory[slot] ?: return@with
        val staff = PoweredStaves.staffFor(item.id)
        when {
            item.id == Items.KRAKEN_TENTACLE -> tentacles()
            item.id == Items.ABYSSAL_TENTACLE -> lieve("Ugh - what's that? It's got a whip stuck in it! I don't want that! Take it away!")
            staff in ALREADY -> lieve("That trident's already been enhanced, ya ninny!")
            staff in ENHANCED -> {
                val stored = stored(player)
                if (stored >= NEEDED) {
                    val better = enhance(player, slot) ?: return@with
                    itemMessageBox("Lieve enhances your trident. She has ${KrakenRules.more(stored(player))} stored for you.", item = better.id)
                } else lieve("Ya gotta bring me 10 tentacles before I'll enhance yer tridents for ya. " + when (stored) {
                    0 -> "Just hand 'em to me when ye've got 'em."
                    1 -> "So far ya brought me one."
                    else -> "So far ya brought me $stored."
                })
            }
            else -> lieve("No thanks.")
        }
    }

    /** The trident in [slot] becomes its enhanced form with the same charges, for ten stored tentacles. */
    fun enhance(player: Player, slot: Int): Item? {
        val item = player.inventory[slot] ?: return null
        val better = ENHANCED[PoweredStaves.staffFor(item.id)] ?: return null
        val stored = stored(player)
        if (stored < NEEDED) return null
        val made = PoweredStaves.withCharges(Item(better.uncharged), PoweredStaves.charges(item))
        player.attr[TENTACLES] = stored - NEEDED
        player.inventory[slot] = made
        return made
    }

    private suspend fun QueueTask.tentacles() {
        val held = player.inventory.getItemCount(Items.KRAKEN_TENTACLE)
        val had = stored(player)
        val one = held == 1
        lieve("I see ya got ${if (one) "a tentacle" else "$held tentacles"} there. Do ya want me to hold onto ${if (one) "it" else "'em"} for ya? For every 10 ya gives me, I'll enhance a trident for ya.",
            "Remember, I won't give 'em back. Once ya gives me a tentacle, I keep it." + if (had > 0) " Ya already gave me ${if (had == 1) "one" else "$had"}." else "")
        val them = if (one) "it" else "them"
        if (options("Give $them to her.", "Do not give $them to her.", title = "Lieve will not return your tentacle${if (one) "" else "s"}.") != 1) {
            chatPlayer("No, I think I'll hold onto $them myself.")
            return
        }
        val taken = player.inventory.remove(Items.KRAKEN_TENTACLE, held).completed
        if (taken == 0) return
        val now = had + taken
        player.attr[TENTACLES] = now
        lieve("Thanks. I've got ${KrakenRules.tentacles(now)} stored for ya now. " +
            if (now < NEEDED) "Once ye've brought me 10, ya can hand me a trident, an' I'll enhance it." else "For every 10, ya can hand me a trident, an' I'll enhance it.")
    }
}
