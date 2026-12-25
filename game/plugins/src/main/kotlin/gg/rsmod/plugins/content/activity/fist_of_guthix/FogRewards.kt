package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.cfg.FacialExpression
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.items.armor.DegradeRow

/**
 * One row of Reggie's shop (interface 732). [button] is the row in the window, [cost] and [recharge] the prices printed in it. [stages] are
 * the charged ids 100, 80, 60, 40 and 20; [empty] is what is left when the charge is gone.
 */
enum class FogReward(val button: Int, val item: Int, val cost: Int, val recharge: Int = 0, val empty: Int = -1) {
    DRUIDIC_TOP(2, 12894, 300, 30, 12899),
    DRUIDIC_BOTTOM(7, 12901, 200, 20, 12906),
    DRUIDIC_HOOD(12, 12887, 100, 10, 12892),
    COMBAT_TOP(19, 12971, 150, 15, 12976),
    COMBAT_BOTTOM(24, 12978, 100, 10, 12983),
    COMBAT_HOOD(29, 12964, 50, 5, 12969),
    BATTLE_TOP(36, 12873, 1500, 150, 12878),
    BATTLE_BOTTOM(41, 12880, 1000, 100, 12885),
    BATTLE_HOOD(46, 12866, 250, 25, 12871),
    GREEN_COIF(53, 12936, 150, 15, 12941),
    BLUE_COIF(58, 12943, 200, 20, 12948),
    RED_COIF(63, 12950, 300, 30, 12955),
    BLACK_COIF(68, 12957, 500, 50, 12962),
    BRONZE_GAUNTLETS(75, 12985, 15, 3, 12986),
    IRON_GAUNTLETS(80, 12988, 30, 5, 12989),
    STEEL_GAUNTLETS(85, 12991, 50, 8, 12992),
    BLACK_GAUNTLETS(90, 12994, 75, 13, 12995),
    MITHRIL_GAUNTLETS(95, 12997, 100, 17, 12998),
    ADAMANT_GAUNTLETS(100, 13000, 150, 25, 13001),
    RUNE_GAUNTLETS(105, 13003, 200, 35, 13004),
    DRAGON_GAUNTLETS(110, 13006, 300, 50, 13007),
    ADAMANT_SPIKESHIELD(117, 12908, 50, 5, 12913),
    ADAMANT_BERSERKER_SHIELD(122, 12915, 100, 10, 12920),
    RUNE_SPIKESHIELD(127, 12922, 200, 20, 12927),
    RUNE_BERSERKER_SHIELD(132, 12929, 300, 30, 12934),
    IRIT_GLOVES(139, 12856, 75),
    AVANTOE_GLOVES(144, 12857, 100),
    KWUARM_GLOVES(149, 12858, 200),
    CADANTINE_GLOVES(154, 12859, 200),
    SWORDFISH_GLOVES(161, 12860, 200),
    SHARK_GLOVES(166, 12861, 200),
    DRAGON_SLAYER_GLOVES(171, 12862, 200),
    AIR_GLOVES(176, 12863, 75),
    WATER_GLOVES(181, 12864, 75),
    EARTH_GLOVES(186, 12865, 75),
    ;

    /** Robes, coifs and shields wear out in five stages; gauntlets have none. */
    val stages: List<Int> get() = if (empty - item == STAGES) (item until empty).toList() else listOf(item)

    /** Gloves crumble instead of losing their charge: one pair at a time ([FogGloves]). */
    val single: Boolean get() = empty == -1

    companion object {
        private const val STAGES = 5
        private val BY_ID = values().filter { !it.single }.flatMap { reward -> (reward.stages + reward.empty).map { it to reward } }.toMap()
        val RECHARGEABLE: Set<Int> get() = BY_ID.keys

        fun forItem(id: Int): FogReward? = BY_ID[id]
    }
}

/** Reggie's Fist of Guthix Reward Shop: window, prices and options are the ones of interface 732 (2009scape `FOGRewardsInterface` has the same). */
object FogRewards {
    const val SHOP = 732
    private const val REGGIE = 7601

    /** Six hours of combat from full to empty (RuneScape Wiki "Battle robe top"; donor darkanrs), the same share for each of the five stages. */
    const val STAGE_TICKS = 6 * 60 * 100 / 5

    fun open(player: Player) {
        player.openInterface(SHOP, InterfaceDestination.MAIN_SCREEN)
        player.message("You have ${player.inventory.getItemCount(FistOfGuthix.TOKEN)} Fist of Guthix tokens.")
    }

    private fun nameOf(player: Player, id: Int): String = player.world.definitions.get(ItemDef::class.java, id).name.removeSuffix(" 100")

    fun value(player: Player, reward: FogReward) = player.message("${nameOf(player, reward.item)}: costs ${reward.cost} tokens.")

    fun information(player: Player, reward: FogReward) = player.message(player.world.definitions.get(ItemDef::class.java, reward.item).examine ?: "It's a ${nameOf(player, reward.item).lowercase()}.")

    fun buy(player: Player, reward: FogReward, amount: Int) {
        val name = nameOf(player, reward.item).lowercase()
        if (reward.single && (player.inventory.contains(reward.item) || player.equipment.contains(reward.item) || player.bank.contains(reward.item))) {
            player.message("You can only have one pair of these gloves at a time.")
            return
        }
        val affordable = player.inventory.getItemCount(FistOfGuthix.TOKEN) / reward.cost
        val bought = minOf(amount, affordable, player.inventory.freeSlotCount, if (reward.single) 1 else Int.MAX_VALUE)
        when {
            affordable == 0 -> player.message("You don't have enough Fist of Guthix tokens to buy that.")
            bought == 0 -> player.message("You don't have enough space in your inventory.")
            player.inventory.remove(FistOfGuthix.TOKEN, bought * reward.cost, assureFullRemoval = true).hasSucceeded() -> {
                player.inventory.add(reward.item, bought)
                player.message("You buy ${if (bought == 1) "the" else "$bought"} $name for ${bought * reward.cost} tokens.")
            }
        }
    }

    /** Wear per stage for the shared table ([gg.rsmod.plugins.content.items.armor.DegradeTable]). */
    val DEGRADE_ROWS: List<DegradeRow> =
        FogReward.values().filter { it.stages.size > 1 }.flatMap { reward ->
            val chain = reward.stages + reward.empty
            chain.zipWithNext().map { (from, to) ->
                DegradeRow(from, to, STAGE_TICKS) { name -> if (to == reward.empty) "<col=ff0000>Your ${name.substringBeforeLast(' ').lowercase()} has lost its last charge.</col>" else null }
            }
        }

    /** Whether [item] is anything less than new. */
    fun isWorn(item: Item): Boolean = FogReward.forItem(item.id)?.let { item.id != it.item || item.attr[ItemAttribute.CHARGES] != null } == true

    /** An item used on Reggie: he fills it up for tokens, or takes the charge out for nothing. */
    suspend fun QueueTask.handOver(slot: Int, id: Int) {
        val reward = FogReward.forItem(id) ?: return
        val name = nameOf(player, reward.item).lowercase()
        val item = player.inventory[slot]?.takeIf { it.id == id } ?: return
        if (isWorn(item)) {
            chatNpc("I can recharge your $name for ${reward.recharge} tokens.", npc = REGGIE)
            when (options("Recharge it.", *listOfNotNull("Take the charge out.".takeIf { id != reward.empty }).toTypedArray(), "Not now.", title = "Recharge for ${reward.recharge} tokens?")) {
                1 -> replace(slot, id, reward.item, reward.recharge, "Reggie recharges your $name.")
                2 -> if (id != reward.empty) uncharge(slot, id, reward, name)
            }
        } else {
            chatNpc("Your $name is still full of the power of Guthix.", npc = REGGIE)
            uncharge(slot, id, reward, name)
        }
    }

    private suspend fun QueueTask.uncharge(slot: Int, id: Int, reward: FogReward, name: String) {
        chatNpc("I can take the charge out of it. You won't get anything in return, and it will cost you tokens to have it charged again.", npc = REGGIE)
        if (options("Yes, take the charge out.", "No, leave it as it is.") == 1) replace(slot, id, reward.empty, 0, "Reggie takes the charge out of your $name.")
    }

    private suspend fun QueueTask.replace(slot: Int, from: Int, to: Int, cost: Int, done: String) {
        if (player.inventory[slot]?.id != from) return
        if (cost > 0 && !player.inventory.remove(FistOfGuthix.TOKEN, cost, assureFullRemoval = true).hasSucceeded()) {
            chatNpc("You don't have enough tokens for that, my friend.", npc = REGGIE, facialExpression = FacialExpression.CALM_TALK)
            return
        }
        player.inventory[slot] = Item(to)
        player.message(done)
    }
}
