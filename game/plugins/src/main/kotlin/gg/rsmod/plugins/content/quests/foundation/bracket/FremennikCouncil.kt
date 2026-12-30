package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.ownership.Possessions

// QUESTS-VOLLEDIG: The Fremennik Trials, the seven votes of the council (2009scape thefremenniktrials, OSRS Wiki). The votes decide; the
// saved steps of the old short version only carry the two fights (2 Draugen, 4 Koschei) and the last talk with Brundt (5).
object FremennikCouncil {
    enum class Trial(val npc: Int, val title: String, val task: String, val post: Tile) {
        MANNI(Npcs.MANNI_THE_REVELLER, "Manni the Reveller", "beat him in a drinking contest", Tile(2658, 3674, 0)),
        OLAF(Npcs.OLAF_THE_BARD, "Olaf the Bard", "perform on the longhall stage with a lyre", Tile(2673, 3682, 0)),
        SIGMUND(Npcs.SIGMUND_THE_MERCHANT, "Sigmund the Merchant", "bring him an exotic flower", Tile(2642, 3680, 0)),
        SIGLI(Npcs.SIGLI_THE_HUNTSMAN, "Sigli the Huntsman", "hunt the Draugen", Tile(2660, 3653, 0)),
        SWENSEN(Npcs.SWENSEN_THE_NAVIGATOR, "Swensen the Navigator", "find the way through his maze", Tile(2646, 3660, 0)),
        PEER(Npcs.PEER_THE_SEER, "Peer the Seer", "solve the puzzle of his house", Tile(2633, 3669, 0)),
        THORVALD(Npcs.THORVALD_THE_WARRIOR, "Thorvald the Warrior", "face Koschei without weapons or armour", Tile(2666, 3693, 0)),
    }

    /** One link of Sigmund's chain: [npc] gives [give] for [want] (-1: coins). */
    class Trade(val npc: Int, val who: String, val want: Int, val give: Int, val wantName: String, val giveName: String)

    val CHAIN =
        listOf(
            Trade(Npcs.ASKELADDEN, "Askeladden", -1, Items.PROMISSORY_NOTE, "5,000 coins", "a promissory note to stay out of the longhall"),
            Trade(Npcs.THORA_THE_BARKEEP, "Thora the Barkeep", Items.PROMISSORY_NOTE, Items.LEGENDARY_COCKTAIL, "a written promise from Askeladden to leave her in peace", "the legendary cocktail"),
            Trade(Npcs.MANNI_THE_REVELLER, "Manni the Reveller", Items.LEGENDARY_COCKTAIL, Items.CHAMPIONS_TOKEN, "Thora's legendary cocktail", "a champion's token"),
            Trade(Npcs.THORVALD_THE_WARRIOR, "Thorvald the Warrior", Items.CHAMPIONS_TOKEN, Items.WARRIORS_CONTRACT, "a champion's token for the longhall table", "a warrior's contract"),
            Trade(Npcs.PEER_THE_SEER, "Peer the Seer", Items.WARRIORS_CONTRACT, Items.WEATHER_FORECAST, "a warrior to guard him", "a weather forecast"),
            Trade(Npcs.SWENSEN_THE_NAVIGATOR, "Swensen the Navigator", Items.WEATHER_FORECAST, Items.SEA_FISHING_MAP, "a weather forecast from Peer", "a sea fishing map"),
            Trade(Npcs.FISHERMAN_1302, "the fisherman on the docks", Items.SEA_FISHING_MAP, Items.UNUSUAL_FISH, "a map of the deep sea fishing spots", "an unusual fish"),
            Trade(Npcs.SKULGRIMEN, "Skulgrimen", Items.UNUSUAL_FISH, Items.CUSTOM_BOW_STRING, "an unusual fish to eat", "a custom bow string"),
            Trade(Npcs.SIGLI_THE_HUNTSMAN, "Sigli the Huntsman", Items.CUSTOM_BOW_STRING, Items.TRACKING_MAP, "a finely balanced bow string", "a map of the hunting grounds"),
            Trade(Npcs.BRUNDT_THE_CHIEFTAIN, "Brundt the Chieftain", Items.TRACKING_MAP, Items.FISCAL_STATEMENT, "a map to unspoiled hunting grounds", "a reduction of sales tax"),
            Trade(Npcs.YRSA, "Yrsa", Items.FISCAL_STATEMENT, Items.STURDY_BOOTS, "lower sales taxes from the chieftain", "a pair of sturdy boots"),
            Trade(Npcs.OLAF_THE_BARD, "Olaf the Bard", Items.STURDY_BOOTS, Items.FREMENNIK_BALLAD, "sturdy boots", "a love ballad"),
            Trade(Npcs.SAILOR, "the sailor on the docks", Items.FREMENNIK_BALLAD, Items.EXOTIC_FLOWER, "a ballad for a lady", "an exotic flower"),
        )

    private val stateKey = AttributeKey<String>(persistenceKey = "fremennik_votes")

    // ---- votes and flags --------------------------------------------------------------------------------------------------------

    private fun state(player: Player): Set<String> {
        val saved = player.attr[stateKey]
        if (saved != null) return saved.split(',').filter { it.isNotEmpty() }.toSet()
        // An account that was busy with the short version: what it had done counts as votes.
        return when (FremennikTrials.stage(player)) {
            3, 4 -> setOf("VOTE_SIGLI")
            5 -> Trial.values().map { "VOTE_$it" }.toSet()
            else -> emptySet()
        }
    }

    fun has(player: Player, flag: String): Boolean = flag in state(player)

    fun set(player: Player, vararg flags: String) {
        player.attr[stateKey] = (state(player) + flags).joinToString(",")
    }

    fun clear(player: Player, vararg flags: String) {
        player.attr[stateKey] = (state(player) - flags.toSet()).joinToString(",")
    }

    fun reset(player: Player) = player.attr.remove(stateKey)

    fun busy(player: Player): Boolean = FremennikTrials.stage(player) in 1..5

    fun voted(player: Player, trial: Trial): Boolean = has(player, "VOTE_$trial")

    fun started(player: Player, trial: Trial): Boolean = busy(player) && has(player, "START_$trial") && !voted(player, trial)

    fun votes(player: Player): Int = Trial.values().count { voted(player, it) }

    fun vote(player: Player, trial: Trial) {
        if (!busy(player) || voted(player, trial)) return
        set(player, "VOTE_$trial")
        val left = Trial.values().size - votes(player)
        player.message("<col=5861e9>${trial.title} will vote for you. " + if (left == 0) "You have all the votes: speak to Brundt the Chieftain." else "You need $left more vote${if (left == 1) "" else "s"}.")
        if (left == 0 && FremennikTrials.stage(player) != 5) FremennikTrials.setStage(player, 5)
    }

    internal fun owns(player: Player, item: Int): Boolean = Possessions.owns(player, setOf(item))

    /** Hands [item] over in the inventory; false (with a message) without room. */
    internal fun give(player: Player, item: Int): Boolean {
        if (player.inventory.add(item).hasSucceeded()) return true
        player.message("You don't have enough inventory space.")
        return false
    }

    // ---- Sigmund's chain --------------------------------------------------------------------------------------------------------

    fun trade(npc: Int): Trade? = CHAIN.firstOrNull { it.npc == npc }

    /** This npc still matters in the chain: the player has nothing from here on yet. */
    fun tradeOpen(player: Player, trade: Trade): Boolean =
        started(player, Trial.SIGMUND) && CHAIN.dropWhile { it !== trade }.none { owns(player, it.give) }

    fun exchange(player: Player, trade: Trade): Boolean {
        if (!tradeOpen(player, trade)) return false
        val paid = if (trade.want == -1) player.inventory.remove(Items.COINS_995, 5_000, assureFullRemoval = true) else player.inventory.remove(trade.want, 1, assureFullRemoval = true)
        if (!paid.hasSucceeded()) return false
        giveOrDrop(player, Item(trade.give))
        return true
    }

    suspend fun QueueTask.tradeTalk(trade: Trade) {
        chatPlayer(if (trade.npc == Npcs.SAILOR) "Sigmund is looking for an exotic flower. Do you have one?" else "Can you help me? I need ${trade.giveName}.")
        val ready = if (trade.want == -1) player.inventory.getItemCount(Items.COINS_995) >= 5_000 else player.inventory.contains(trade.want)
        if (!ready) {
            chatNpc("I could give you ${trade.giveName}, but I want something for it: ${trade.wantName}.", npc = trade.npc, facialExpression = FacialExpression.THINKING)
            val before = CHAIN.firstOrNull { it.give == trade.want }
            chatPlayer("Do you know where I can get that?")
            chatNpc(if (before == null) "That is your problem, outerlander. Come back when you have it." else "Try ${before.who}.", npc = trade.npc, facialExpression = FacialExpression.CALM_TALK)
            return
        }
        chatNpc("I could give you ${trade.giveName}, in return for ${trade.wantName}.", npc = trade.npc, facialExpression = FacialExpression.THINKING)
        if (options("Agreed.", "No thanks.", title = "Trade?") != 1) return
        if (exchange(player, trade)) {
            itemMessageBox("You receive ${trade.giveName}.", trade.give)
            chatNpc("A fair trade.", npc = trade.npc, facialExpression = FacialExpression.HAPPY)
        }
    }

    // ---- the conversations -----------------------------------------------------------------------------------------------------

    fun dialogue(player: Player, npc: Int): (suspend QueueTask.() -> Unit)? {
        val trial = Trial.values().firstOrNull { it.npc == npc }
        val trade = trade(npc)?.takeIf { tradeOpen(player, it) }
        val own: (suspend QueueTask.() -> Unit)? =
            when {
                trial != null -> ({ trialTalk(trial) })
                npc == Npcs.BRUNDT_THE_CHIEFTAIN && votes(player) < Trial.values().size -> ({ brundt() })
                npc == Npcs.LALLI && started(player, Trial.OLAF) -> ({ with(FremennikTasks) { lalli() } })
                npc == Npcs.ASKELADDEN && started(player, Trial.OLAF) && has(player, "LALLI_MET") -> ({ with(FremennikTasks) { petRock() } })
                npc == Npcs.COUNCIL_WORKMAN && started(player, Trial.MANNI) -> ({ with(FremennikTasks) { workman() } })
                npc == Npcs.POISON_SALESMAN && started(player, Trial.MANNI) -> ({ with(FremennikTasks) { salesman() } })
                else -> null
            }
        if (trade == null) return own
        if (own == null) return { tradeTalk(trade) }
        return {
            when (options(if (trial != null) "About your vote." else "About the trials.", "I need ${trade.giveName}.", "Never mind.", title = "Fremennik Trials")) {
                1 -> own.invoke(this)
                2 -> tradeTalk(trade)
            }
        }
    }

    private suspend fun QueueTask.brundt() {
        chatNpc("You have ${votes(player)} of the seven votes you need, outerlander.", npc = Npcs.BRUNDT_THE_CHIEFTAIN, facialExpression = FacialExpression.CALM_TALK)
        val open = Trial.values().filter { !voted(player, it) }
        open.chunked(4).forEach { some -> messageBox(*some.map { "${it.title}: ${it.task}." }.toTypedArray()) }
    }

    private suspend fun QueueTask.trialTalk(trial: Trial) {
        if (voted(player, trial)) {
            chatNpc("You have my vote, outerlander. Speak with the others.", npc = trial.npc, facialExpression = FacialExpression.HAPPY)
            return
        }
        if (!started(player, trial)) {
            chatPlayer("Will you vote for me at the council of elders?")
            chatNpc(OPENING.getValue(trial), npc = trial.npc, facialExpression = FacialExpression.CALM_TALK)
            if (options("I accept your trial.", "Not right now.", title = trial.title) != 1) return
            set(player, "START_$trial")
        }
        with(FremennikTasks) { task(trial) }
    }

    private val OPENING =
        mapOf(
            Trial.MANNI to "My vote? Only for someone who can hold their drink! Beat me in a contest: one keg of beer each, down in one go.",
            Trial.OLAF to "A Fremennik must have music in the soul. Take the stage of the longhall and move us with a lyre you made yourself, and I will vote for you.",
            Trial.SIGMUND to "I look for one thing: a rare and exotic flower from a distant land. A true merchant would find someone to trade it with. Bring it and my vote is yours.",
            Trial.SIGLI to "The Draugen, the soul-eater of our lost sailors, hunts these shores. Track it down and slay it, and I will vote for you.",
            Trial.SWENSEN to "A Fremennik always finds the way. Below my house is a maze of portals. Reach the other end and you have my vote.",
            Trial.PEER to "The spirits showed me a riddle. Enter my house by the west door and leave it by the east door, with nothing but your wits. Then you have my vote.",
            Trial.THORVALD to "Courage is all that counts. Go down the ladder, without weapon, armour or runes, and fight Koschei the Deathless. Survive his third form and I will vote for you.",
        )

    // ---- the journal ------------------------------------------------------------------------------------------------------------

    fun next(player: Player): Trial? = Trial.values().filter { !voted(player, it) }.let { open -> open.firstOrNull { started(player, it) } ?: open.firstOrNull() }
}
