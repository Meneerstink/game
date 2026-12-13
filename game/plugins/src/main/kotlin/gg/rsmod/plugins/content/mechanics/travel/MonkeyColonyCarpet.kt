package gg.rsmod.plugins.content.mechanics.travel

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.setVarbit
import gg.rsmod.plugins.content.quests.QuestStatus

/** The 667 Monkey Colony station connects to Shantay Pass and southern Pollnivneach. */
object MonkeyColonyCarpet {
    const val MERCHANT = Npcs.RUG_MERCHANT_13238
    val departure = Tile(3228, 2988)

    enum class Destination(val option: String) {
        SHANTAY_PASS("I want to travel to Shantay Pass."),
        SOUTH_POLLNIVNEACH("I want to travel to Pollnivneach."),
    }

    fun destinations(player: Player): List<Destination> =
        if (QuestStatus.isCompleted(player, "Do No Evil")) Destination.values().toList() else emptyList()

    fun showUnlockedMerchant(player: Player) {
        if (QuestStatus.isCompleted(player, "Do No Evil")) player.setVarbit(Varbits.VARBIT_8628, 1)
    }
}
