package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.mechanics.deadman.NigelRewardStore
import gg.rsmod.plugins.content.skills.SkillcapeSeller
import gg.rsmod.plugins.content.skills.Skillcapes

/** The Estate agent's conversation = OSRS Wiki Transcript:Estate agent (REWARD-STORE-2512). Bound in estate_agent.plugin.kts. */
object EstateAgent {
    /** Transcript:Estate agent 'Standard dialogue', word for word (every player here already owns a house). */
    suspend fun estateAgentChat(task: QueueTask) {
        val player = task.player
        val master = SkillcapeSeller.has99(player, Skillcapes.CONSTRUCTION)
        val cape = if (master) "Can you sell me a Skillcape of Construction?" else "Tell me about that skillcape you're wearing."
        task.chatNpc("Hello. Welcome to the Gielinor Housing Agency! What can I do for you?", facialExpression = FacialExpression.HAPPY)
        when (
            task.options(
                "Can you move my house please?",
                "Can you redecorate my house please?",
                "Could I have a Construction guide book?",
                "Tell me about houses!",
                cape,
            )
        ) {
            1 -> {
                task.chatPlayer("Can you move my house please?")
                moveHouse(task)
            }
            2 -> {
                task.chatPlayer("Can you redecorate my house please?")
                redecorate(task)
            }
            3 -> {
                task.chatPlayer("Could I have a Construction guide book?")
                when {
                    player.inventory.contains(Items.CONSTRUCTION_GUIDE) -> task.chatNpc("You've already got one!")
                    player.inventory.add(Items.CONSTRUCTION_GUIDE).hasSucceeded() -> task.chatNpc("Certainly.")
                    else -> task.chatNpc("Not until you free up some inventory space.")
                }
            }
            4 -> {
                task.chatPlayer("Tell me about houses!")
                task.chatNpc("It all came out of the wizards' experiments. They found a way to fold space, so that they could pack many acres of land into an area only a foot across.")
                task.chatNpc("They created several folded-space regions across Gielinor. Each one contains hundreds of small plots where people can build houses.")
                task.chatPlayer("Ah, so that's how everyone can have a house without them cluttering up the world!")
                task.chatNpc("Quite. The wizards didn't want to get bogged down in the business side of things so they hired me to sell the houses.")
                task.chatNpc("There are various other people across Gielinor who can help you furnish your house.")
                // OSRS also names Hosidius and Prifddinas here; this world has neither.
                task.chatNpc("You should start by buying planks from a sawmill operator. A sawmill is located in north-east Varrock.")
            }
            5 -> {
                task.chatPlayer(cape)
                if (master) {
                    SkillcapeSeller.sell(task, Skillcapes.CONSTRUCTION)
                } else {
                    task.chatNpc("As you may know, skillcapes are only available to masters in a skill. I have spent my entire life building houses and now I spend my time selling them! As a sign of my abilities I wear this Skillcape of Construction.")
                    task.chatNpc("If you ever have enough skill to build a demonic throne, come and talk to me and I'll sell you a skillcape like mine.")
                }
            }
        }
    }

    fun coins(amount: Int): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(amount)

    /** OSRS opens the 'House style' list again after a refusal ('opens2=House style'); a chosen style or Cancel ends it. */
    suspend fun redecorate(task: QueueTask) {
        val player = task.player
        task.chatNpc("Certainly. My magic can rebuild the house in a completely new style! What style would you like?", facialExpression = FacialExpression.HAPPY)
        repeat(20) {
            val styles = PlayerHouse.Style.values().filter { it != PlayerHouse.Style.WILDERNESS || blueprintsId() != null }
            val labels = styles.map { if (it == PlayerHouse.Style.WILDERNESS) it.displayName else "${it.displayName} (${coins(it.cost)} coins)" }
            val style = styles.getOrNull(task.options(*(labels + "Cancel").toTypedArray(), title = "House style") - 1) ?: return
            if (applyStyle(task, style)) return
        }
    }

    /** True = the conversation is over; false = refused, the style list opens again. */
    suspend fun applyStyle(
        task: QueueTask,
        style: PlayerHouse.Style,
    ): Boolean {
        val player = task.player
        if (PlayerHouse.styleOf(player) == style) {
            // The blueprints are permanent: a house already in this style keeps the player's second set.
            task.chatNpc("Your house is already in that style!")
            return false
        }
        if (player.skills.getMaxLevel(Skills.CONSTRUCTION) < style.level) {
            task.chatNpc("I'm afraid you don't have a high enough Construction level for that style. You need to have level ${style.level}.")
            return false
        }
        if (style == PlayerHouse.Style.WILDERNESS && !wildernessUnlocked(player)) {
            if (!wildernessOffered(player)) {
                task.chatNpc("I'm afraid I'd need some blueprints for that.")
                return false
            }
            task.chatNpc("Absolutely, let me take your blueprints and I'll make it happen!", facialExpression = FacialExpression.HAPPY)
            if (task.options("Yes", "No", title = "Hand in your blueprints for the Wilderness theme?") != 1) return true
            if (!unlockWilderness(task)) return true
            PlayerHouse.setStyle(player, style)
            Diaries.event(player, "estate:${style.displayName.lowercase()}")
            task.chatNpc("If you'd like, you can build a new exit portal with these blueprints. Talk to Nigel if you need more.", facialExpression = FacialExpression.HAPPY)
            task.chatNpc("Your house has been redecorated.", facialExpression = FacialExpression.HAPPY)
            return true
        }
        if (style.cost > 0 && player.inventory.remove(Items.COINS_995, style.cost, assureFullRemoval = true).hasFailed()) {
            task.chatNpc("Hmph. Come back when you have ${coins(style.cost)} coins.")
            return false
        }
        PlayerHouse.setStyle(player, style)
        Diaries.event(player, "estate:${style.displayName.lowercase()}")
        task.chatNpc("Your house has been redecorated.", facialExpression = FacialExpression.HAPPY)
        return true
    }

    /**
     * "Can you move my house please?": every town the cache has a house portal for, at its OSRS level and price. Yanille is listed but
     * refused with the OSRS Deadman Mode line.
     */
    suspend fun moveHouse(task: QueueTask) {
        val player = task.player
        task.chatNpc("Where would you like it moved to?")
        val towns = PlayerHouse.Location.values()
        val labels = towns.map { "${it.displayName} (${coins(it.cost)} coins)" } + "Cancel"
        val town = towns.getOrNull(task.options(*labels.toTypedArray(), title = "House relocation") - 1) ?: return
        task.chatPlayer("To ${town.displayName} please!")
        when {
            !town.offered -> task.chatNpc("I'm sorry but it's impossible to move your house to ${town.displayName} with all those guards around.")
            player.skills.getMaxLevel(Skills.CONSTRUCTION) < town.level ->
                task.chatNpc("I'm afraid you don't have a high enough Construction level to move there. You need to have level ${town.level}.")
            PlayerHouse.locationOf(player) == town -> task.chatNpc("Your house is already there!")
            player.inventory.remove(Items.COINS_995, town.cost, assureFullRemoval = true).hasFailed() ->
                task.chatNpc("Hmph. Come back when you have ${coins(town.cost)} coins.")
            else -> {
                player.attr[PlayerHouse.LOCATION_ATTR] = town.ordinal
                task.chatNpc("Your house has been moved to ${town.displayName}.", facialExpression = FacialExpression.HAPPY)
            }
        }
    }

    /*
     * DMM2 punt 4 (Claude 18-11, wiki Annihilation blueprints): "Having the Estate agent re-decorate your house into the Wilderness house
     * style while having the blueprints in the inventory will consume them and permanently unlock the house style", and the exit portal
     * blueprints replace them in the inventory. Listed while the Deadman reward store runs; without blueprints the agent asks for them.
     */
    fun blueprintsId(): Int? = NigelRewardStore.active?.contract?.rewards?.get(NigelRewardStore.Reward.BLUEPRINTS)

    fun wildernessUnlocked(player: Player) =
        NigelRewardStore.unlocked(player, NigelRewardStore.Reward.BLUEPRINTS)

    fun wildernessOffered(player: Player): Boolean {
        val id = blueprintsId() ?: return false
        return wildernessUnlocked(player) || player.inventory.contains(id)
    }

    /** Consumes the carried blueprints (exit portal blueprints in their place) unless the style is already unlocked. */
    suspend fun unlockWilderness(task: QueueTask): Boolean {
        val player = task.player
        if (wildernessUnlocked(player)) return true
        val store = NigelRewardStore.active ?: return false
        val id = blueprintsId() ?: return false
        val slot = (0 until player.inventory.capacity).firstOrNull { player.inventory[it]?.id == id } ?: return false
        return store.unlockWildernessStyle(player, slot, id) == NigelRewardStore.Result.OK
    }
}
